package com.example.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.game.data.AiDifficulty
import com.example.game.data.AppLanguage
import com.example.game.data.BattleRecord
import com.example.game.data.BattleStats
import com.example.game.data.CampaignId
import com.example.game.data.CloudRepository
import com.example.game.data.CommanderProfile
import com.example.game.data.GameSettings
import com.example.game.data.NationId
import com.example.game.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudViewModel(
    private val repository: CloudRepository,
    val currentUserId: String,
    private val displayName: String?
) : ViewModel() {

    val profileState: StateFlow<UiState<CommanderProfile?>> =
        repository.observeProfile(currentUserId)
            .map<CommanderProfile?, UiState<CommanderProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load commander profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val battlesState: StateFlow<UiState<List<BattleRecord>>> =
        repository.observeBattles(currentUserId)
            .map<List<BattleRecord>, UiState<List<BattleRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing battle history", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load battle history"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _lastSyncSaved = MutableStateFlow(false)
    val lastSyncSaved: StateFlow<Boolean> = _lastSyncSaved.asStateFlow()

    private val _syncError = MutableStateFlow<String?>(null)
    val syncError: StateFlow<String?> = _syncError.asStateFlow()

    private var savedMatchKeys = mutableSetOf<String>()
    private var profileBootstrapped = false

    fun bootstrapProfile(
        settings: GameSettings,
        nation: NationId,
        campaign: CampaignId,
        difficulty: AiDifficulty
    ) {
        if (profileBootstrapped) return
        profileBootstrapped = true
        viewModelScope.launch {
            repository.ensureProfile(
                displayName = displayName,
                language = settings.language,
                muted = settings.muted,
                edgeScroll = settings.edgeScroll,
                favoriteNation = nation,
                lastCampaign = campaign,
                lastDifficulty = difficulty
            ).onFailure { err ->
                _syncError.value = err.localizedMessage
            }
        }
    }

    fun syncPreferences(
        settings: GameSettings,
        nation: NationId,
        campaign: CampaignId,
        difficulty: AiDifficulty
    ) {
        viewModelScope.launch {
            repository.updateProfilePreferences(
                language = settings.language,
                muted = settings.muted,
                edgeScroll = settings.edgeScroll,
                favoriteNation = nation,
                lastCampaign = campaign,
                lastDifficulty = difficulty
            ).onFailure { err ->
                _syncError.value = err.localizedMessage
            }
        }
    }

    fun recordBattleOnce(
        matchSignature: String,
        settings: GameSettings,
        playerNation: NationId,
        difficulty: AiDifficulty,
        victory: Boolean,
        stats: BattleStats
    ) {
        if (!savedMatchKeys.add(matchSignature)) return
        _lastSyncSaved.value = false
        _syncError.value = null
        viewModelScope.launch {
            repository.recordCompletedBattle(
                displayName = displayName,
                language = settings.language,
                muted = settings.muted,
                edgeScroll = settings.edgeScroll,
                playerNation = playerNation,
                difficulty = difficulty,
                victory = victory,
                stats = stats
            ).onSuccess {
                _lastSyncSaved.value = true
            }.onFailure { err ->
                savedMatchKeys.remove(matchSignature)
                _syncError.value = err.localizedMessage
            }
        }
    }

    fun deleteBattle(battleId: String) {
        viewModelScope.launch {
            repository.deleteBattle(battleId).onFailure { err ->
                _syncError.value = err.localizedMessage
            }
        }
    }

    fun clearTransientSyncState() {
        _syncError.value = null
    }

    private companion object {
        const val TAG = "CloudVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
