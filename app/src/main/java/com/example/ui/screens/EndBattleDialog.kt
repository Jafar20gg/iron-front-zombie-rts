package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.AppLanguage
import com.example.game.data.BattleStats
import com.example.game.data.GameStrings
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.FriendlyEmerald
import com.example.ui.theme.SlateOliveBg
import com.example.ui.theme.SlateOliveBorder
import com.example.ui.theme.SlateOliveBorderStrong
import com.example.ui.theme.SlateOliveElevated
import com.example.ui.theme.SlateOliveSurfaceGlass
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun EndBattleDialog(
    victory: Boolean,
    stats: BattleStats,
    lang: AppLanguage,
    onNextMission: () -> Unit,
    onReplay: () -> Unit,
    onMenu: () -> Unit,
    cloudSaved: Boolean = false,
    syncError: String? = null,
    isOnline: Boolean = true
) {
    val accent = if (victory) FriendlyEmerald else EnemyCrimson
    val m = (stats.elapsedSeconds / 60f).toInt()
    val s = (stats.elapsedSeconds % 60f).toInt()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA0C110D)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth(0.88f)
                .clip(RoundedCornerShape(16.dp))
                .background(SlateOliveSurfaceGlass)
                .border(1.5.dp, accent, RoundedCornerShape(16.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (victory) GameStrings.victory(lang) else GameStrings.defeat(lang),
                style = MaterialTheme.typography.displaySmall,
                color = accent
            )
            Text(
                text = "${GameStrings.campaignName(stats.campaignId, lang)} • ${GameStrings.aiMode(lang)}: ${GameStrings.adaptationModeName(stats.aiAdaptationMode, lang)}",
                style = MaterialTheme.typography.bodySmall,
                color = TacticalAmber
            )
            if (cloudSaved || !isOnline || syncError != null) {
                val badgeColor = when {
                    syncError != null -> EnemyCrimson
                    !isOnline -> TacticalAmber
                    else -> FriendlyEmerald
                }
                val badgeText = when {
                    syncError != null -> syncError
                    !isOnline -> GameStrings.savedLocallyQueued(lang)
                    else -> GameStrings.cloudSynced(lang)
                }
                Surface(
                    color = badgeColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("end_sync_status_badge")
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCell(GameStrings.kills(lang), stats.kills.toString(), FriendlyEmerald, Modifier.weight(1f))
                StatCell(GameStrings.losses(lang), stats.losses.toString(), EnemyCrimson, Modifier.weight(1f))
                StatCell(GameStrings.time(lang), "%02d:%02d".format(m, s), TacticalAmber, Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatCell(GameStrings.airstrikes(lang), stats.airstrikesCalled.toString(), TacticalAmber, Modifier.weight(1f))
                StatCell(GameStrings.flagsCaptured(lang), stats.flagsCaptured.toString(), FriendlyEmerald, Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (victory) {
                    Button(
                        onClick = onNextMission,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateOliveBg),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("end_next_btn")
                    ) {
                        Text(GameStrings.nextMission(lang), fontWeight = FontWeight.Bold)
                    }
                }
                Button(
                    onClick = onReplay,
                    colors = ButtonDefaults.buttonColors(containerColor = if (victory) SlateOliveElevated else TacticalAmber, contentColor = if (victory) TextPrimary else SlateOliveBg),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("end_replay_btn")
                ) {
                    Text(GameStrings.restart(lang), fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = onMenu,
                    border = BorderStroke(1.dp, SlateOliveBorderStrong),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("end_menu_btn")
                ) {
                    Text(GameStrings.backToMenu(lang), color = TextPrimary)
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        color = SlateOliveElevated,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SlateOliveBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = accent)
            Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
        }
    }
}
