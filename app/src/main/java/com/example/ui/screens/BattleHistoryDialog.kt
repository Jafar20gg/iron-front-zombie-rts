package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.AiDifficulty
import com.example.game.data.AppLanguage
import com.example.game.data.BattleRecord
import com.example.game.data.CampaignId
import com.example.game.data.CommanderProfile
import com.example.game.data.GameStrings
import com.example.game.data.NationId
import com.example.game.data.UiState
import com.example.game.data.safeEnum
import com.example.ui.components.NationFlagBadge
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.FriendlyEmerald
import com.example.ui.theme.SlateOliveBorder
import com.example.ui.theme.SlateOliveBorderStrong
import com.example.ui.theme.SlateOliveElevated
import com.example.ui.theme.SlateOliveSurfaceGlass
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BattleHistoryDialog(
    lang: AppLanguage,
    commanderName: String,
    profileState: UiState<CommanderProfile?>,
    battlesState: UiState<List<BattleRecord>>,
    onDeleteBattle: (String) -> Unit,
    onSignOut: () -> Unit,
    onClose: () -> Unit,
    isOnline: Boolean = true,
    isSignedIn: Boolean = true,
    firebaseAvailable: Boolean = true,
    onOpenSignIn: () -> Unit = {}
) {
    val profile = (profileState as? UiState.Success)?.data
    val displayName = profile?.displayName?.ifBlank { commanderName } ?: commanderName

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA0C110D))
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateOliveSurfaceGlass)
                .border(1.5.dp, SlateOliveBorderStrong, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.MilitaryTech,
                        contentDescription = null,
                        tint = TacticalAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = GameStrings.battleHistory(lang),
                            style = MaterialTheme.typography.titleMedium,
                            color = TacticalAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (!isOnline) {
                    Surface(
                        color = TacticalAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.7f)),
                        modifier = Modifier.testTag("history_offline_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.CloudOff,
                                contentDescription = GameStrings.offlineBadge(lang),
                                tint = TacticalAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = GameStrings.offlineBadge(lang),
                                style = MaterialTheme.typography.labelSmall,
                                color = TacticalAmber
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("history_close_btn")
                ) {
                    Icon(Icons.Default.Close, contentDescription = GameStrings.close(lang), tint = TextPrimary)
                }
            }

            // Career aggregate stats bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CareerStatTile(
                    label = GameStrings.totalBattlesLabel(lang),
                    value = (profile?.totalBattles ?: 0L).toString(),
                    accent = TacticalAmber,
                    modifier = Modifier.weight(1f)
                )
                CareerStatTile(
                    label = GameStrings.totalWinsLabel(lang),
                    value = (profile?.totalVictories ?: 0L).toString(),
                    accent = FriendlyEmerald,
                    modifier = Modifier.weight(1f)
                )
                CareerStatTile(
                    label = GameStrings.kills(lang),
                    value = (profile?.totalKills ?: 0L).toString(),
                    accent = FriendlyEmerald,
                    modifier = Modifier.weight(1f)
                )
            }

            // Battle records list
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x660E1410))
                    .border(1.dp, SlateOliveBorder, RoundedCornerShape(10.dp))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                if (!isSignedIn) {
                    Text(
                        text = GameStrings.offlineLocalModeHint(lang),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TacticalAmber
                    )
                } else {
                    when (battlesState) {
                        is UiState.Loading -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = TacticalAmber, modifier = Modifier.size(28.dp))
                            Text(GameStrings.loadingText(lang), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        is UiState.Error -> Text(
                            text = battlesState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = EnemyCrimson
                        )
                        is UiState.Success -> {
                            val records = battlesState.data
                            if (records.isEmpty()) {
                                Text(
                                    text = GameStrings.noBattlesYet(lang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextMuted
                                )
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(records, key = { it.id.ifBlank { it.hashCode().toString() } }) { rec ->
                                        BattleRecordRow(
                                            record = rec,
                                            lang = lang,
                                            onDelete = { if (rec.id.isNotBlank()) onDeleteBattle(rec.id) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Footer: Sign Out / Sign In & Close
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isSignedIn) {
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, EnemyCrimson.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("history_sign_out_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = EnemyCrimson,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(GameStrings.signOutLabel(lang), color = EnemyCrimson, fontWeight = FontWeight.Bold)
                    }
                } else if (firebaseAvailable) {
                    OutlinedButton(
                        onClick = onOpenSignIn,
                        border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.8f)),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("history_sign_in_btn")
                    ) {
                        Text(GameStrings.signInWithGoogle(lang), color = TacticalAmber, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                OutlinedButton(
                    onClick = onClose,
                    border = BorderStroke(1.dp, SlateOliveBorderStrong),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("history_done_btn")
                ) {
                    Text(GameStrings.close(lang), color = TextPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CareerStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateOliveElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateOliveBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontFamily = ChakraPetchFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun BattleRecordRow(
    record: BattleRecord,
    lang: AppLanguage,
    onDelete: () -> Unit
) {
    val nation = safeEnum(record.nationId, NationId.USA)
    val campaign = safeEnum(record.campaignId, CampaignId.NORMANDY)
    val diff = safeEnum(record.difficulty, AiDifficulty.BALANCED)
    val accent = if (record.victory) FriendlyEmerald else EnemyCrimson
    val m = (record.elapsedSeconds / 60L).toInt()
    val s = (record.elapsedSeconds % 60L).toInt()

    Surface(
        color = SlateOliveElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NationFlagBadge(nation, width = 30.dp, height = 20.dp)
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = GameStrings.campaignName(campaign, lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "• ${GameStrings.difficultyName(diff, lang)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1
                    )
                    Text(
                        text = if (record.victory) GameStrings.victory(lang) else GameStrings.defeat(lang),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Text(
                    text = "${GameStrings.kills(lang)}: ${record.kills}  •  ${GameStrings.losses(lang)}: ${record.losses}  •  ${GameStrings.flagsCaptured(lang)}: ${record.flagsCaptured}  •  %02d:%02d".format(m, s),
                    fontFamily = ChakraPetchFontFamily,
                    fontSize = 11.sp,
                    color = TacticalAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_battle_${record.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = GameStrings.deleteRecord(lang),
                    tint = TextMuted
                )
            }
        }
    }
}
