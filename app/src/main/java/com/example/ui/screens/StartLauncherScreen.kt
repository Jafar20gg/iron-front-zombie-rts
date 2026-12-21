package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.data.AiDifficulty
import com.example.game.data.AppLanguage
import com.example.game.data.CampaignId
import com.example.game.data.GameCatalog
import com.example.game.data.GameStrings
import com.example.game.data.GraphicsQuality
import com.example.game.data.NationId
import com.example.ui.components.NationFlagBadge
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.OliveBrassBright
import com.example.ui.theme.SlateOliveBg
import com.example.ui.theme.SlateOliveBorder
import com.example.ui.theme.SlateOliveBorderStrong
import com.example.ui.theme.SlateOliveElevated
import com.example.ui.theme.SlateOliveSurfaceGlass
import com.example.ui.theme.TacticalAmber
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun StartLauncherScreen(
    lang: AppLanguage,
    muted: Boolean,
    selectedNation: NationId,
    selectedCampaign: CampaignId,
    selectedDifficulty: AiDifficulty,
    onSelectNation: (NationId) -> Unit,
    onSelectCampaign: (CampaignId) -> Unit,
    onSelectDifficulty: (AiDifficulty) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onSignOut: () -> Unit = {},
    commanderName: String? = null,
    isOnline: Boolean = true,
    graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    onSelectGraphicsQuality: (GraphicsQuality) -> Unit = {},
    onDeploy: () -> Unit
) {
    val activeNation = GameCatalog.nationById(selectedNation)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xA60F1510), Color(0x6E101612), Color(0xCC0D120E))
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(TacticalAmber.copy(alpha = 0.2f))
                                .border(1.dp, TacticalAmber, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(20.dp))
                        }
                        Column {
                            Text(
                                text = GameStrings.appTitle(lang),
                                style = MaterialTheme.typography.headlineMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = GameStrings.appSubtitle(lang),
                                style = MaterialTheme.typography.bodySmall,
                                color = TacticalAmber,
                                maxLines = 1
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (!isOnline) {
                        Surface(
                            color = TacticalAmber.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, TacticalAmber.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("launcher_offline_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.CloudOff,
                                    contentDescription = GameStrings.offlineBadge(lang),
                                    tint = TacticalAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = GameStrings.offlineBadge(lang),
                                    color = TacticalAmber,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    Surface(
                        color = SlateOliveSurfaceGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateOliveBorder),
                        modifier = Modifier
                            .testTag("launcher_history_btn")
                            .clickable(onClick = onOpenHistory)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Default.History, contentDescription = GameStrings.battleHistory(lang), tint = TacticalAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = commanderName?.take(12)?.ifBlank { null } ?: GameStrings.battleHistory(lang),
                                color = TextPrimary,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = SlateOliveSurfaceGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateOliveBorder),
                        modifier = Modifier
                            .testTag("launcher_lang_toggle")
                            .clickable(onClick = onToggleLanguage)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Language, contentDescription = "Language", tint = TacticalAmber, modifier = Modifier.size(18.dp))
                            Text(
                                text = if (lang == AppLanguage.AR) "EN" else "عربي",
                                color = TextPrimary,
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Surface(
                        color = SlateOliveSurfaceGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateOliveBorder)
                    ) {
                        IconButton(onClick = onToggleMute, modifier = Modifier.testTag("launcher_mute_btn")) {
                            Icon(
                                if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Mute",
                                tint = if (muted) TextMuted else TacticalAmber
                            )
                        }
                    }
                    Surface(
                        color = SlateOliveSurfaceGlass,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, SlateOliveBorder)
                    ) {
                        IconButton(onClick = onSignOut, modifier = Modifier.testTag("launcher_sign_out_btn")) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = GameStrings.signOutLabel(lang),
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Nation Picker (All 9 nations with flag badges, bonus, special heavy tank)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateOliveSurfaceGlass)
                    .border(1.dp, SlateOliveBorder, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = GameStrings.chooseNation(lang),
                        style = MaterialTheme.typography.titleSmall,
                        color = TacticalAmber
                    )
                    Text(
                        text = "${GameStrings.nationName(activeNation.id, lang)} • ${GameStrings.specialUnitName(activeNation, lang)} (${GameStrings.nationBonus(activeNation.id, lang)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = OliveBrassBright,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GameCatalog.nations) { n ->
                        val active = n.id == selectedNation
                        Surface(
                            color = if (active) TacticalAmber.copy(alpha = 0.22f) else SlateOliveElevated,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) TacticalAmber else SlateOliveBorder),
                            modifier = Modifier
                                .width(114.dp)
                                .testTag("nation_${n.id.name.lowercase()}")
                                .clickable { onSelectNation(n.id) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    NationFlagBadge(n.id, width = 26.dp, height = 17.dp)
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(n.primaryColor)
                                    )
                                }
                                Text(
                                    text = GameStrings.nationName(n.id, lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = GameStrings.specialUnitName(n, lang),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (active) TacticalAmber else TextSecondary,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Bottom row: Campaign selector + AI difficulty + Deploy CTA
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Campaigns (4 maps)
                Column(
                    modifier = Modifier
                        .weight(1.45f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SlateOliveSurfaceGlass)
                        .border(1.dp, SlateOliveBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Default.Terrain, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                        Text(GameStrings.chooseCampaign(lang), style = MaterialTheme.typography.titleSmall, color = TacticalAmber)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        CampaignId.entries.forEach { cid ->
                            val active = cid == selectedCampaign
                            Surface(
                                color = if (active) TacticalAmber.copy(alpha = 0.22f) else SlateOliveElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) TacticalAmber else SlateOliveBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("campaign_${cid.name.lowercase()}")
                                    .clickable { onSelectCampaign(cid) }
                            ) {
                                Column(modifier = Modifier.padding(horizontal = 7.dp, vertical = 7.dp)) {
                                    Text(
                                        GameStrings.campaignName(cid, lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        GameStrings.campaignDesc(cid, lang),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted,
                                        fontSize = 9.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Difficulty & Deploy button
                Column(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SlateOliveSurfaceGlass)
                        .border(1.dp, SlateOliveBorderStrong, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(GameStrings.chooseDifficulty(lang), style = MaterialTheme.typography.titleSmall, color = TacticalAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                        AiDifficulty.entries.forEach { d ->
                            val active = d == selectedDifficulty
                            Surface(
                                color = if (active) TacticalAmber else SlateOliveElevated,
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(1.dp, if (active) TacticalAmber else SlateOliveBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("diff_${d.name.lowercase()}")
                                    .clickable { onSelectDifficulty(d) }
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 3.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = GameStrings.difficultyName(d, lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (active) SlateOliveBg else TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = GameStrings.graphicsQualityLabel(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1
                        )
                        GraphicsQuality.entries.forEach { q ->
                            val active = q == graphicsQuality
                            Surface(
                                color = if (active) TacticalAmber.copy(alpha = 0.25f) else SlateOliveElevated,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, if (active) TacticalAmber else SlateOliveBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .testTag("launcher_gfx_${q.name.lowercase()}")
                                    .clickable { onSelectGraphicsQuality(q) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = GameStrings.graphicsQualityName(q, lang),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) TacticalAmber else TextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = onDeploy,
                        colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateOliveBg),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("deploy_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = GameStrings.deploy(lang),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
