package com.example.game.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class CommanderProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Commander",
    val language: String = "AR",
    val muted: Boolean = false,
    val edgeScroll: Boolean = false,
    val favoriteNation: String = NationId.USA.name,
    val lastCampaign: String = CampaignId.NORMANDY.name,
    val lastDifficulty: String = AiDifficulty.BALANCED.name,
    val totalBattles: Long = 0L,
    val totalVictories: Long = 0L,
    val totalKills: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BattleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nationId: String = NationId.USA.name,
    val enemyNationId: String = NationId.GERMANY.name,
    val campaignId: String = CampaignId.NORMANDY.name,
    val difficulty: String = AiDifficulty.BALANCED.name,
    val victory: Boolean = false,
    val kills: Long = 0L,
    val losses: Long = 0L,
    val enemyBuildingsDestroyed: Long = 0L,
    val elapsedSeconds: Long = 0L,
    val airstrikesCalled: Long = 0L,
    val flagsCaptured: Long = 0L,
    val aiAdaptationMode: String = AiAdaptationMode.BALANCED_PUSH.name,
    @ServerTimestamp val createdAt: Timestamp? = null
)

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default
