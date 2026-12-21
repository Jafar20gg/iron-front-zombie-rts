package com.example.game.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(createFirestore(context))

    companion object {
        private const val OFFLINE_CACHE_BYTES = 50L * 1024L * 1024L

        @Volatile
        private var cacheConfigured = false

        fun createFirestore(context: Context): FirebaseFirestore {
            val appContext = context.applicationContext
            val db = FirebaseFirestore.getInstance(
                appContext.getString(R.string.firestore_database_id)
            )
            if (!cacheConfigured) {
                synchronized(this) {
                    if (!cacheConfigured) {
                        try {
                            db.firestoreSettings = firestoreSettings {
                                setLocalCacheSettings(
                                    persistentCacheSettings {
                                        setSizeBytes(OFFLINE_CACHE_BYTES)
                                    }
                                )
                            }
                        } catch (_: IllegalStateException) {
                            // Already initialized; existing persistent cache remains active.
                        } finally {
                            cacheConfigured = true
                        }
                    }
                }
            }
            return db
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizedDisplayName(raw: String?): String {
        val cleaned = raw?.trim().orEmpty().ifBlank { "Commander" }
        return cleaned.take(60)
    }

    fun observeProfile(userId: String): Flow<CommanderProfile?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        CommanderProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.GET, path)
                }
                throw error
            }
    }

    fun observeBattles(userId: String): Flow<List<BattleRecord>> {
        val path = "users/$userId/battles"
        return db.collection("users").document(userId).collection("battles")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(30)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    BattleRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun ensureProfile(
        displayName: String?,
        language: AppLanguage,
        muted: Boolean,
        edgeScroll: Boolean,
        favoriteNation: NationId,
        lastCampaign: CampaignId,
        lastDifficulty: AiDifficulty
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to sanitizedDisplayName(displayName),
                    "language" to language.code,
                    "muted" to muted,
                    "edgeScroll" to edgeScroll,
                    "favoriteNation" to favoriteNation.name,
                    "lastCampaign" to lastCampaign.name,
                    "lastDifficulty" to lastDifficulty.name,
                    "totalBattles" to 0L,
                    "totalVictories" to 0L,
                    "totalKills" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        language: AppLanguage,
        muted: Boolean,
        edgeScroll: Boolean,
        favoriteNation: NationId,
        lastCampaign: CampaignId,
        lastDifficulty: AiDifficulty
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                return ensureProfile(
                    displayName = auth.currentUser?.displayName,
                    language = language,
                    muted = muted,
                    edgeScroll = edgeScroll,
                    favoriteNation = favoriteNation,
                    lastCampaign = lastCampaign,
                    lastDifficulty = lastDifficulty
                )
            }
            ref.update(
                mapOf(
                    "language" to language.code,
                    "muted" to muted,
                    "edgeScroll" to edgeScroll,
                    "favoriteNation" to favoriteNation.name,
                    "lastCampaign" to lastCampaign.name,
                    "lastDifficulty" to lastDifficulty.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordCompletedBattle(
        displayName: String?,
        language: AppLanguage,
        muted: Boolean,
        edgeScroll: Boolean,
        playerNation: NationId,
        difficulty: AiDifficulty,
        victory: Boolean,
        stats: BattleStats
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/battles"
        return try {
            val uid = requireUserId()
            val profileRef = db.collection("users").document(uid)
            val battleRef = profileRef.collection("battles").document()
            docPath = battleRef.path

            val safeKills = stats.kills.coerceIn(0, 100_000).toLong()
            val safeLosses = stats.losses.coerceIn(0, 100_000).toLong()
            val safeBuildings = stats.enemyBuildingsDestroyed.coerceIn(0, 10_000).toLong()
            val safeElapsed = stats.elapsedSeconds.toInt().coerceIn(0, 86_400).toLong()
            val safeAirstrikes = stats.airstrikesCalled.coerceIn(0, 10_000).toLong()
            val safeFlags = stats.flagsCaptured.coerceIn(0, 1_000).toLong()

            val battlePayload = mapOf(
                "userId" to uid,
                "nationId" to playerNation.name,
                "enemyNationId" to stats.enemyNation.name,
                "campaignId" to stats.campaignId.name,
                "difficulty" to difficulty.name,
                "victory" to victory,
                "kills" to safeKills,
                "losses" to safeLosses,
                "enemyBuildingsDestroyed" to safeBuildings,
                "elapsedSeconds" to safeElapsed,
                "airstrikesCalled" to safeAirstrikes,
                "flagsCaptured" to safeFlags,
                "aiAdaptationMode" to stats.aiAdaptationMode.name,
                "createdAt" to FieldValue.serverTimestamp()
            )

            // Prefer offline-friendly WriteBatch when the profile already exists (locally cached or online)
            val cachedProfileExists = try {
                profileRef.get(Source.CACHE).await().exists()
            } catch (_: Exception) {
                false
            }

            if (cachedProfileExists) {
                val batch = db.batch()
                batch.set(battleRef, battlePayload)
                batch.update(
                    profileRef,
                    mapOf(
                        "totalBattles" to FieldValue.increment(1L),
                        "totalVictories" to FieldValue.increment(if (victory) 1L else 0L),
                        "totalKills" to FieldValue.increment(safeKills),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                val batch = db.batch()
                batch.set(
                    profileRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to sanitizedDisplayName(displayName),
                        "language" to language.code,
                        "muted" to muted,
                        "edgeScroll" to edgeScroll,
                        "favoriteNation" to playerNation.name,
                        "lastCampaign" to stats.campaignId.name,
                        "lastDifficulty" to difficulty.name,
                        "totalBattles" to 1L,
                        "totalVictories" to if (victory) 1L else 0L,
                        "totalKills" to safeKills,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(battleRef, battlePayload)
                batch.commit().await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBattle(battleId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/battles/$battleId"
        return try {
            val uid = requireUserId()
            require(battleId.isNotBlank()) { "Battle ID must not be blank" }
            val ref = db.collection("users").document(uid).collection("battles").document(battleId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
