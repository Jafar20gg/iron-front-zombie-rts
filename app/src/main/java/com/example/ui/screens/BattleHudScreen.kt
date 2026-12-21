package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.RotateLeft
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.example.game.data.AppLanguage
import com.example.game.data.BuildingType
import com.example.game.data.CommandTab
import com.example.game.data.GameCatalog
import com.example.game.data.GameSettings
import com.example.game.data.GameStrings
import com.example.game.data.GraphicsQuality
import com.example.game.data.HudSnapshot
import com.example.game.data.NationId
import com.example.game.data.RenderSnapshot
import com.example.game.data.SpecialType
import com.example.game.data.TouchMode
import com.example.game.data.UnitType
import com.example.game.data.UpgradeType
import com.example.game.sim.TerrainMap
import com.example.ui.components.MinimapWidget
import com.example.ui.components.NationFlagBadge
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.EnemyCrimson
import com.example.ui.theme.FriendlyEmerald
import com.example.ui.theme.HighGroundCyan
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
fun BattleHudScreen(
    hud: HudSnapshot,
    settings: GameSettings,
    selectedNation: NationId,
    activeTab: CommandTab,
    touchMode: TouchMode,
    pendingBuilding: BuildingType?,
    drawerOpen: Boolean,
    renderSnapshot: RenderSnapshot,
    terrain: TerrainMap,
    camTargetX: Float,
    camTargetZ: Float,
    camDistance: Float,
    onSelectTab: (CommandTab) -> Unit,
    onSetTouchMode: (TouchMode) -> Unit,
    onQueueUnit: (UnitType) -> Unit,
    onStartBuild: (BuildingType) -> Unit,
    onRotateBuild: () -> Unit,
    onConfirmBuild: () -> Unit,
    onCancelMode: () -> Unit,
    onUpgrade: (UpgradeType) -> Unit,
    onSpecial: (SpecialType) -> Unit,
    onStopSelected: () -> Unit,
    onToggleDrawer: (Boolean) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTeamColors: () -> Unit,
    onToggleHpBars: () -> Unit,
    onToggleUnitIcons: () -> Unit,
    onToggleMinimapZoom: () -> Unit,
    onToggleActionCamera: () -> Unit,
    onToggleEdgeScroll: () -> Unit,
    onSetGraphicsQuality: (GraphicsQuality) -> Unit = {},
    onZoomStep: (Boolean) -> Unit,
    onRotateCamera: (Float) -> Unit,
    onCenterHq: () -> Unit,
    onJumpMinimap: (Float, Float) -> Unit,
    onRestart: () -> Unit,
    onReturnToMenu: () -> Unit,
    onSignOut: () -> Unit = {}
) {
    val lang = settings.language
    val nationDef = GameCatalog.nationById(selectedNation)

    Box(modifier = Modifier.fillMaxSize()) {
        // ---- TOP COMMAND BAR ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .safeDrawingPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left/Start cluster: Two-line drawer button + Nation + Resources
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateOliveSurfaceGlass)
                    .border(1.dp, SlateOliveBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                // Signature crisp two-line menu/settings toggle button
                IconButton(
                    onClick = { onToggleDrawer(!drawerOpen) },
                    modifier = Modifier.testTag("hud_menu_drawer_btn")
                ) {
                    Canvas(modifier = Modifier.size(20.dp)) {
                        val stroke = 2.6.dp.toPx()
                        if (drawerOpen) {
                            drawLine(TacticalAmber, Offset(3f, 3f), Offset(size.width - 3f, size.height - 3f), stroke, cap = StrokeCap.Round)
                            drawLine(TacticalAmber, Offset(size.width - 3f, 3f), Offset(3f, size.height - 3f), stroke, cap = StrokeCap.Round)
                        } else {
                            drawLine(TextPrimary, Offset(2f, size.height * 0.34f), Offset(size.width - 2f, size.height * 0.34f), stroke, cap = StrokeCap.Round)
                            drawLine(TacticalAmber, Offset(2f, size.height * 0.68f), Offset(size.width - 2f, size.height * 0.68f), stroke, cap = StrokeCap.Round)
                        }
                    }
                }
                NationFlagBadge(selectedNation, width = 24.dp, height = 16.dp)
                ResourceChip(Icons.Default.LocalGasStation, "${hud.supplies}", "+${hud.incomePerSec.toInt()}", TacticalAmber)
                ResourceChip(Icons.Default.Groups, "${hud.playerUnitCount}/${hud.maxUnits}", null, OliveBrassBright)
                ResourceChip(Icons.Default.Flag, "${hud.playerFlags}/${hud.totalFlags}", null, FriendlyEmerald)
            }

            // Center compact Wave + LTR timer + HQ / Boss health
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateOliveSurfaceGlass)
                    .border(
                        1.dp,
                        if (hud.waveWarningActive || hud.bossAlive) EnemyCrimson else SlateOliveBorder,
                        RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                MiniHqBar(FriendlyEmerald, hud.playerHqHpRatio)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "W${hud.waveNumber}/${hud.totalWaves}",
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (hud.bossAlive) Color(0xFF9BFF5A) else TextPrimary,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = if (hud.waveActive) "${hud.zombiesAlive}☠" else formatTime(hud.waveTimer),
                            fontFamily = ChakraPetchFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (hud.waveWarningActive || hud.bossAlive) EnemyCrimson else TacticalAmber,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.testTag("hud_timer_text")
                        )
                    }
                }
                MiniHqBar(if (hud.bossAlive) Color(0xFF8EF04E) else EnemyCrimson, hud.enemyHqHpRatio)
            }

            // Right/End quick utility toggles
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateOliveSurfaceGlass)
                    .border(1.dp, SlateOliveBorder, RoundedCornerShape(10.dp))
                    .padding(horizontal = 4.dp)
            ) {
                IconButton(onClick = onToggleActionCamera, modifier = Modifier.testTag("hud_action_cam_btn")) {
                    Icon(
                        Icons.Default.Videocam,
                        contentDescription = GameStrings.actionCamera(lang),
                        tint = if (settings.actionCamera) TacticalAmber else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleMinimapZoom, modifier = Modifier.testTag("hud_minimap_zoom_btn")) {
                    Icon(
                        Icons.Default.ZoomIn,
                        contentDescription = GameStrings.minimapZoom(lang),
                        tint = if (settings.minimapZoomed) TacticalAmber else TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onToggleLanguage, modifier = Modifier.testTag("hud_lang_btn")) {
                    Icon(Icons.Default.Language, contentDescription = "Language", tint = TextPrimary, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onToggleMute, modifier = Modifier.testTag("hud_mute_btn")) {
                    Icon(
                        if (settings.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Mute",
                        tint = if (settings.muted) TextMuted else TacticalAmber,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // ---- WAVE / BOSS WARNING BANNER ----
        if ((hud.waveWarningActive || hud.hasNotification != null) && pendingBuilding == null && touchMode != TouchMode.AIRSTRIKE_TARGET) {
            val isBossAlert = hud.bossAlive || hud.hasNotification?.startsWith("BOSS") == true || hud.waveNumber % 3 == 0 || hud.waveNumber == hud.totalWaves
            Surface(
                color = (if (isBossAlert) Color(0xDD4C1612) else Color(0xDD3D2810)),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.5.dp, if (isBossAlert) EnemyCrimson else TacticalAmber),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = 56.dp)
                    .testTag("wave_warning_banner")
            ) {
                Text(
                    text = GameStrings.waveWarning(hud.waveNumber, isBossAlert, lang),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBossAlert) Color(0xFFFFD0CA) else TacticalAmber,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                )
            }
        }

        // ---- MODE / PLACEMENT / AIRSTRIKE BANNER ----
        if (pendingBuilding != null || touchMode == TouchMode.AIRSTRIKE_TARGET) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .safeDrawingPadding()
                    .padding(top = 56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(SlateOliveSurfaceGlass)
                    .border(1.5.dp, if (pendingBuilding != null) TacticalAmber else EnemyCrimson, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column {
                    Text(
                        text = if (pendingBuilding != null) GameStrings.buildingName(pendingBuilding, lang) else GameStrings.modeLabel(TouchMode.AIRSTRIKE_TARGET, lang),
                        style = MaterialTheme.typography.titleSmall,
                        color = if (pendingBuilding != null) TacticalAmber else EnemyCrimson,
                        maxLines = 1
                    )
                    if (pendingBuilding?.isWall == true) {
                        Text(
                            text = GameStrings.snapHint(lang),
                            style = MaterialTheme.typography.labelSmall,
                            color = FriendlyEmerald,
                            fontSize = 9.5.sp,
                            maxLines = 1
                        )
                    }
                }
                if (pendingBuilding != null) {
                    Surface(
                        color = SlateOliveElevated,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_rotate_building").clickable(onClick = onRotateBuild)
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Icon(Icons.Default.RotateRight, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                            Text(GameStrings.rotate(lang), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                    Surface(
                        color = FriendlyEmerald,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.testTag("btn_confirm_building").clickable(onClick = onConfirmBuild)
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(GameStrings.modeLabel(TouchMode.PLACE_BUILDING, lang), style = MaterialTheme.typography.labelMedium, color = SlateOliveBg)
                        }
                    }
                }
                Surface(
                    color = EnemyCrimson.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("btn_cancel_mode").clickable(onClick = onCancelMode)
                ) {
                    Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                        Text(GameStrings.cancel(lang), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                }
            }
        }

        // ---- FLOATING CAMERA CONTROLS PILL (Compact horizontal row, clear of minimap) ----
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .safeDrawingPadding()
                .padding(top = 56.dp, end = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(SlateOliveSurfaceGlass.copy(alpha = 0.90f))
                .border(1.dp, SlateOliveBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            IconButton(
                onClick = { onSetTouchMode(if (touchMode == TouchMode.PAN) TouchMode.SELECT else TouchMode.PAN) },
                modifier = Modifier.testTag("cam_pan_select_toggle")
            ) {
                Icon(
                    if (touchMode == TouchMode.PAN) Icons.Default.OpenWith else Icons.Default.TouchApp,
                    contentDescription = if (touchMode == TouchMode.PAN) GameStrings.modeLabel(TouchMode.PAN, lang) else GameStrings.modeLabel(TouchMode.SELECT, lang),
                    tint = TacticalAmber,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = { onZoomStep(true) }, modifier = Modifier.testTag("cam_zoom_in")) {
                Icon(Icons.Default.Add, contentDescription = "Zoom In", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onZoomStep(false) }, modifier = Modifier.testTag("cam_zoom_out")) {
                Icon(Icons.Default.Remove, contentDescription = "Zoom Out", tint = TextPrimary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onRotateCamera(-0.42f) }, modifier = Modifier.testTag("cam_rot_left")) {
                Icon(Icons.Default.RotateLeft, contentDescription = "Rotate Left", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { onRotateCamera(0.42f) }, modifier = Modifier.testTag("cam_rot_right")) {
                Icon(Icons.Default.RotateRight, contentDescription = "Rotate Right", tint = TextSecondary, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = onCenterHq, modifier = Modifier.testTag("cam_center_hq")) {
                Icon(Icons.Default.MyLocation, contentDescription = GameStrings.centerHq(lang), tint = FriendlyEmerald, modifier = Modifier.size(18.dp))
            }
        }

        // ---- BOTTOM TACTICAL COMMAND CONSOLE ----
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            // Command Deck (Tabs + Action Cards)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SlateOliveSurfaceGlass)
                    .border(1.dp, SlateOliveBorderStrong, RoundedCornerShape(12.dp))
                    .padding(6.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Tab bar + Touch Mode switches + Selection chip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CommandTab.entries.forEach { tab ->
                            val selected = tab == activeTab
                            Surface(
                                color = if (selected) TacticalAmber else SlateOliveElevated,
                                shape = RoundedCornerShape(7.dp),
                                modifier = Modifier
                                    .testTag("tab_${tab.name.lowercase()}")
                                    .clickable { onSelectTab(tab) }
                            ) {
                                Text(
                                    text = GameStrings.tabName(tab, lang),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) SlateOliveBg else TextPrimary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Selection summary + high-ground badge
                    if (hud.selectedUnitCount > 0) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = "${hud.selectedUnitCount}x",
                                fontFamily = ChakraPetchFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = TacticalAmber
                            )
                            if (hud.selectedHighGroundCount > 0) {
                                Text(
                                    text = GameStrings.highGroundBadge(lang),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HighGroundCyan,
                                    maxLines = 1
                                )
                            }
                            Surface(
                                color = SlateOliveElevated,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("btn_stop_units").clickable(onClick = onStopSelected)
                            ) {
                                Icon(Icons.Default.Stop, contentDescription = GameStrings.stop(lang), tint = EnemyCrimson, modifier = Modifier.padding(5.dp).size(16.dp))
                            }
                        }
                    } else {
                        Text(
                            text = GameStrings.noSelectionHint(lang),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }

                    // Touch interaction mode pills (Pan / Select / Move-Attack)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TouchModePill(
                            active = touchMode == TouchMode.PAN,
                            label = GameStrings.modeLabel(TouchMode.PAN, lang),
                            icon = Icons.Default.OpenWith,
                            tag = "mode_pan"
                        ) { onSetTouchMode(TouchMode.PAN) }
                        TouchModePill(
                            active = touchMode == TouchMode.SELECT,
                            label = GameStrings.modeLabel(TouchMode.SELECT, lang),
                            icon = Icons.Default.TouchApp,
                            tag = "mode_select"
                        ) { onSetTouchMode(TouchMode.SELECT) }
                        TouchModePill(
                            active = touchMode == TouchMode.MOVE_ATTACK,
                            label = GameStrings.modeLabel(TouchMode.MOVE_ATTACK, lang),
                            icon = Icons.Default.GpsFixed,
                            tag = "mode_move_attack"
                        ) { onSetTouchMode(TouchMode.MOVE_ATTACK) }
                    }
                }

                // Dynamic Tab Content Row
                when (activeTab) {
                    CommandTab.UNITS -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GameCatalog.buildableUnits) { ut ->
                            val stats = GameCatalog.unitStatsMap[ut]!!
                            val canAfford = hud.supplies >= stats.cost && hud.factoryCount > 0
                            DeckActionCard(
                                title = GameStrings.unitName(ut, nationDef, lang),
                                subtitle = "${stats.cost}",
                                accent = if (ut == UnitType.SPECIAL_HEAVY) TacticalAmber else OliveBrassBright,
                                enabled = canAfford,
                                badge = if (ut == UnitType.COMMANDER) "AURA" else if (ut == UnitType.KATYUSHA) "AOE" else if (ut == UnitType.SPECIAL_HEAVY) "★" else null,
                                testTag = "train_${ut.name.lowercase()}",
                                onClick = { onQueueUnit(ut) }
                            )
                        }
                    }
                    CommandTab.BUILD -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(GameCatalog.buildableBuildings) { bt ->
                            val stats = GameCatalog.buildingStatsMap[bt]!!
                            val canAfford = hud.supplies >= stats.cost
                            val badge = when (bt) {
                                BuildingType.MINEFIELD -> "!"
                                BuildingType.ARMORED_GATE -> "GATE"
                                BuildingType.WATCHTOWER -> "RNG"
                                BuildingType.CONCRETE_WALL, BuildingType.SANDBAG_BUNKER -> "DEF"
                                BuildingType.BARRACKS -> "INF"
                                else -> null
                            }
                            DeckActionCard(
                                title = GameStrings.buildingName(bt, lang),
                                subtitle = "${stats.cost}",
                                accent = if (pendingBuilding == bt) TacticalAmber else if (bt.isWall) Color(0xFF81C784) else FriendlyEmerald,
                                enabled = canAfford,
                                badge = badge,
                                testTag = "build_${bt.name.lowercase()}",
                                onClick = { onStartBuild(bt) }
                            )
                        }
                    }
                    CommandTab.UPGRADES -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UpgradeType.entries) { up ->
                            val lvl = hud.upgrades.levelOf(up)
                            val cost = hud.upgrades.costOf(up)
                            val maxed = lvl >= 5
                            DeckActionCard(
                                title = GameStrings.upgradeName(up, lang),
                                subtitle = if (maxed) "MAX" else "$cost",
                                accent = if (maxed) FriendlyEmerald else TacticalAmber,
                                enabled = !maxed && hud.supplies >= cost,
                                badge = "Lv.$lvl",
                                testTag = "upgrade_${up.name.lowercase()}",
                                onClick = { onUpgrade(up) }
                            )
                        }
                    }
                    CommandTab.SPECIALS -> LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SpecialType.entries) { sp ->
                            val cost = GameCatalog.specialCost(sp)
                            val cd = hud.specialCooldowns.remaining(sp)
                            val ready = cd <= 0f && hud.supplies >= cost
                            DeckActionCard(
                                title = GameStrings.specialName(sp, lang),
                                subtitle = if (cd > 0f) "${cd.toInt()}s" else "$cost",
                                accent = if (sp == SpecialType.AIRSTRIKE) EnemyCrimson else TacticalAmber,
                                enabled = ready,
                                badge = if (sp == SpecialType.AIRSTRIKE) "✈" else "+",
                                testTag = "special_${sp.name.lowercase()}",
                                onClick = { onSpecial(sp) }
                            )
                        }
                    }
                }
            }

            // Interactive Minimap anchored cleanly
            MinimapWidget(
                snapshot = renderSnapshot,
                terrain = terrain,
                camTargetX = camTargetX,
                camTargetZ = camTargetZ,
                camDistance = camDistance,
                zoomed = settings.minimapZoomed,
                onJump = onJumpMinimap,
                modifier = Modifier.testTag("battle_minimap")
            )
        }

        // ---- SLIDE-IN SETTINGS / PAUSE / CONTROLS DRAWER ----
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x88000000))
                    .clickable { onToggleDrawer(false) }
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { if (lang.isRtl) it else -it }),
            exit = slideOutHorizontally(targetOffsetX = { if (lang.isRtl) it else -it }),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(300.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(SlateOliveSurfaceGlass)
                    .border(1.dp, SlateOliveBorderStrong)
                    .safeDrawingPadding()
                    .padding(14.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(GameStrings.pauseTitle(lang), style = MaterialTheme.typography.titleMedium, color = TacticalAmber)
                    IconButton(onClick = { onToggleDrawer(false) }, modifier = Modifier.testTag("drawer_close_btn")) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = TextPrimary)
                    }
                }

                // AI Adaptation Live Indicator
                Surface(
                    color = SlateOliveElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, SlateOliveBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Memory, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                            Text(GameStrings.aiMode(lang), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                        Text(
                            GameStrings.adaptationModeName(hud.aiAdaptationMode, lang),
                            style = MaterialTheme.typography.labelMedium,
                            color = EnemyCrimson
                        )
                    }
                }

                // Primary Pause Actions
                Button(
                    onClick = { onToggleDrawer(false) },
                    colors = ButtonDefaults.buttonColors(containerColor = TacticalAmber, contentColor = SlateOliveBg),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("drawer_resume_btn")
                ) {
                    Text(GameStrings.resume(lang), fontWeight = FontWeight.Bold)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        color = SlateOliveElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, SlateOliveBorder),
                        modifier = Modifier.weight(1f).testTag("drawer_restart_btn").clickable(onClick = onRestart)
                    ) {
                        Row(modifier = Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Refresh, contentDescription = null, tint = TacticalAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(GameStrings.restart(lang), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                    Surface(
                        color = SlateOliveElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, SlateOliveBorder),
                        modifier = Modifier.weight(1f).testTag("drawer_menu_btn").clickable(onClick = onReturnToMenu)
                    ) {
                        Row(modifier = Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Home, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(GameStrings.backToMenu(lang), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                }

                // Graphics Quality Selector (Medium / High / Ultra)
                Column(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = GameStrings.graphicsQualityLabel(lang),
                        style = MaterialTheme.typography.bodySmall,
                        color = TacticalAmber,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        GraphicsQuality.entries.forEach { q ->
                            val selected = settings.graphicsQuality == q
                            Surface(
                                color = if (selected) TacticalAmber else SlateOliveElevated,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, if (selected) TacticalAmber else SlateOliveBorder),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("gfx_${q.name.lowercase()}")
                                    .clickable { onSetGraphicsQuality(q) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Text(
                                        text = GameStrings.graphicsQualityName(q, lang),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) SlateOliveBg else TextPrimary,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Display Toggles
                DrawerToggleRow(GameStrings.actionCamera(lang) + " (T)", settings.actionCamera, onToggleActionCamera)
                DrawerToggleRow(GameStrings.edgeScroll(lang), settings.edgeScroll, onToggleEdgeScroll)
                DrawerToggleRow(GameStrings.teamColors(lang) + " (C)", settings.showTeamColors, onToggleTeamColors)
                DrawerToggleRow(GameStrings.hpBars(lang) + " (H)", settings.showHpBars, onToggleHpBars)
                DrawerToggleRow(GameStrings.unitIcons(lang) + " (U)", settings.showUnitIcons, onToggleUnitIcons)
                DrawerToggleRow(GameStrings.minimapZoom(lang) + " (M)", settings.minimapZoomed, onToggleMinimapZoom)

                // Keyboard Controls Reference
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SlateOliveElevated.copy(alpha = 0.7f))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GameStrings.controlsLegend(lang).forEach { (k, desc) ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(k, fontFamily = ChakraPetchFontFamily, fontSize = 10.sp, color = TacticalAmber, fontWeight = FontWeight.Bold)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = TextSecondary, fontSize = 10.sp)
                        }
                    }
                }

                // Sign out action
                Surface(
                    color = EnemyCrimson.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, EnemyCrimson.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("drawer_sign_out_btn")
                        .clickable(onClick = onSignOut)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = EnemyCrimson, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(GameStrings.signOutLabel(lang), style = MaterialTheme.typography.labelMedium, color = EnemyCrimson, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResourceChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    rate: String?,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Text(value, fontFamily = ChakraPetchFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = TextPrimary)
        if (rate != null) {
            Text(rate, fontFamily = ChakraPetchFontFamily, fontSize = 10.sp, color = accent)
        }
    }
}

@Composable
private fun MiniHqBar(color: Color, ratio: Float) {
    LinearProgressIndicator(
        progress = { ratio.coerceIn(0f, 1f) },
        modifier = Modifier.width(38.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = color,
        trackColor = Color(0xFF0E1410)
    )
}

@Composable
private fun TouchModePill(
    active: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (active) TacticalAmber.copy(alpha = 0.25f) else SlateOliveElevated,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, if (active) TacticalAmber else SlateOliveBorder),
        modifier = Modifier.testTag(tag).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = if (active) TacticalAmber else TextSecondary, modifier = Modifier.size(15.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) TacticalAmber else TextSecondary, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun DeckActionCard(
    title: String,
    subtitle: String,
    accent: Color,
    enabled: Boolean,
    badge: String?,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        color = if (enabled) SlateOliveElevated else Color(0x88161D18),
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(1.dp, if (enabled) accent.copy(alpha = 0.7f) else SlateOliveBorder),
        modifier = Modifier
            .width(96.dp)
            .height(50.dp)
            .testTag(testTag)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(horizontal = 7.dp, vertical = 5.dp)) {
            Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (enabled) TextPrimary else TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 10.5.sp
                )
                Text(
                    text = subtitle,
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) accent else TextMuted,
                    fontSize = 11.sp
                )
            }
            if (badge != null) {
                Text(
                    text = badge,
                    fontFamily = ChakraPetchFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    fontSize = 9.sp,
                    modifier = Modifier.align(Alignment.BottomEnd)
                )
            }
        }
    }
}

@Composable
private fun DrawerToggleRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = SlateOliveBg,
                checkedTrackColor = TacticalAmber,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = SlateOliveElevated
            )
        )
    }
}

private fun formatTime(sec: Float): String {
    val total = sec.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return String.format(Locale.US, "%02d:%02d", m, s)
}
