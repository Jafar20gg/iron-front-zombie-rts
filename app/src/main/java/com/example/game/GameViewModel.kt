package com.example.game

import android.app.Application
import android.content.Context
import android.view.KeyEvent
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.AndroidViewModel
import com.example.game.audio.SoundEngine
import com.example.game.data.AiDifficulty
import com.example.game.data.AppLanguage
import com.example.game.data.BuildingType
import com.example.game.data.CampaignId
import com.example.game.data.CommandTab
import com.example.game.data.GameCatalog
import com.example.game.data.GamePhase
import com.example.game.data.GameSettings
import com.example.game.data.GraphicsQuality
import com.example.game.data.HudSnapshot
import com.example.game.data.NationId
import com.example.game.data.ProjectedItem
import com.example.game.data.RenderSnapshot
import com.example.game.data.SpecialType
import com.example.game.data.TouchMode
import com.example.game.data.UnitType
import com.example.game.data.UpgradeType
import com.example.game.render.BattlefieldRenderer
import com.example.game.sim.RtsSimulation
import com.example.game.sim.TerrainMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("iron_front_prefs", Context.MODE_PRIVATE)
    val soundEngine = SoundEngine()
    val simulation = RtsSimulation(onSound = { soundEngine.play(it) })

    private val _settings = MutableStateFlow(
        GameSettings(
            language = if (prefs.getString("lang", "AR") == "EN") AppLanguage.EN else AppLanguage.AR,
            muted = prefs.getBoolean("muted", false),
            edgeScroll = prefs.getBoolean("edge_scroll", false),
            graphicsQuality = GraphicsQuality.entries.getOrElse(
                prefs.getInt("graphics_quality", GraphicsQuality.HIGH.ordinal)
            ) { GraphicsQuality.HIGH }
        )
    )
    val settings: StateFlow<GameSettings> = _settings.asStateFlow()

    private val _selectedNation = MutableStateFlow(
        NationId.entries.getOrElse(prefs.getInt("nation", 0)) { NationId.USA }
    )
    val selectedNation: StateFlow<NationId> = _selectedNation.asStateFlow()

    private val _selectedCampaign = MutableStateFlow(
        CampaignId.entries.getOrElse(prefs.getInt("campaign", 0)) { CampaignId.NORMANDY }
    )
    val selectedCampaign: StateFlow<CampaignId> = _selectedCampaign.asStateFlow()

    private val _selectedDifficulty = MutableStateFlow(
        AiDifficulty.entries.getOrElse(prefs.getInt("diff", 1)) { AiDifficulty.BALANCED }
    )
    val selectedDifficulty: StateFlow<AiDifficulty> = _selectedDifficulty.asStateFlow()

    private val _hudState = MutableStateFlow(simulation.buildHudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _activeTab = MutableStateFlow(CommandTab.UNITS)
    val activeTab: StateFlow<CommandTab> = _activeTab.asStateFlow()

    // Default mobile gesture is effortless 1-finger panning!
    private val _touchMode = MutableStateFlow(TouchMode.PAN)
    val touchMode: StateFlow<TouchMode> = _touchMode.asStateFlow()

    private val _pendingBuilding = MutableStateFlow<BuildingType?>(null)
    val pendingBuilding: StateFlow<BuildingType?> = _pendingBuilding.asStateFlow()

    private val _placementYaw = MutableStateFlow(0.78f)
    val placementYaw: StateFlow<Float> = _placementYaw.asStateFlow()

    private val _drawerOpen = MutableStateFlow(false)
    val drawerOpen: StateFlow<Boolean> = _drawerOpen.asStateFlow()

    private val _projectedItems = MutableStateFlow<List<ProjectedItem>>(emptyList())
    val projectedItems: StateFlow<List<ProjectedItem>> = _projectedItems.asStateFlow()

    private val _selectionBox = MutableStateFlow<Rect?>(null)
    val selectionBox: StateFlow<Rect?> = _selectionBox.asStateFlow()

    private val _renderSnapFlow = MutableStateFlow(simulation.buildRenderSnapshot())
    val renderSnapFlow: StateFlow<RenderSnapshot> = _renderSnapFlow.asStateFlow()

    // Smoothed camera state vs desired target state (silky exponential damping + inertia!)
    @Volatile var camTargetX = 0f
    @Volatile var camTargetZ = 0f
    @Volatile var camDistance = 42f
    @Volatile var camYaw = 0.78f
    @Volatile var camPitch = 0.76f
    @Volatile var camShake = 0f

    @Volatile private var camDesiredX = 0f
    @Volatile private var camDesiredZ = 0f
    @Volatile private var camDesiredDistance = 42f
    @Volatile private var camDesiredYaw = 0.78f

    @Volatile private var inertiaVx = 0f
    @Volatile private var inertiaVz = 0f
    @Volatile private var keyVelForward = 0f
    @Volatile private var keyVelRight = 0f
    @Volatile private var keyVelRot = 0f
    @Volatile private var edgeScrollX = 0f
    @Volatile private var edgeScrollY = 0f
    @Volatile private var spaceHeld = false
    @Volatile private var manualOverrideTimer = 0f

    @Volatile private var lastGhostWorldX = 0f
    @Volatile private var lastGhostWorldZ = 0f

    private val pressedKeys = mutableSetOf<Int>()
    private var hudEmitAccum = 0f
    private var simAccumulator = 0f
    private val fixedDt = 1f / 60f

    @Volatile private var latestRenderSnap: RenderSnapshot = simulation.buildRenderSnapshot()
    var rendererRef: BattlefieldRenderer? = null

    init {
        try {
            soundEngine.muted = _settings.value.muted
        } catch (_: Throwable) {
            // Audio hardware may be unavailable on some devices
        }
        simulation.setShowTeamColors(_settings.value.showTeamColors)
        try {
            simulation.setupBattle(_selectedCampaign.value, _selectedNation.value, _selectedDifficulty.value, startPlaying = false)
            latestRenderSnap = simulation.buildRenderSnapshot()
        } catch (_: Throwable) {
            // Ensure ViewModel construction never throws on launch
        }
    }

    fun onGlFrameTick(dt: Float) {
        updateCameraAndKeys(dt)

        simAccumulator += dt.coerceIn(0f, 0.05f)
        while (simAccumulator >= fixedDt) {
            simulation.step(fixedDt)
            simAccumulator -= fixedDt
        }

        val shake = simulation.consumeCameraShake()
        if (shake > camShake) camShake = shake
        camShake = (camShake - dt * 1.8f).coerceAtLeast(0f)

        latestRenderSnap = simulation.buildRenderSnapshot()

        hudEmitAccum += dt
        if (hudEmitAccum >= 0.1f) {
            hudEmitAccum = 0f
            _hudState.value = simulation.buildHudSnapshot()
            _renderSnapFlow.value = latestRenderSnap
        }
    }

    private fun updateCameraAndKeys(dt: Float) {
        if (simulation.phase == GamePhase.LAUNCHER) {
            val hq = simulation.terrain.playerHqPos
            camDesiredYaw += dt * 0.12f
            camYaw = camDesiredYaw
            camDesiredX = hq.first + 8f + sin(camYaw * 0.5f) * 8f
            camDesiredZ = hq.second - 8f + cos(camYaw * 0.5f) * 8f
            camTargetX += (camDesiredX - camTargetX) * (dt * 3f).coerceAtMost(1f)
            camTargetZ += (camDesiredZ - camTargetZ) * (dt * 3f).coerceAtMost(1f)
            camDistance += (52f - camDistance) * (dt * 3f).coerceAtMost(1f)
            camDesiredDistance = 52f
            return
        }

        val half = simulation.terrain.halfSize - 4f
        if (manualOverrideTimer > 0f) manualOverrideTimer -= dt

        // Read directional keys with smooth acceleration/deceleration
        var wantFwd = 0f
        var wantRight = 0f
        var wantRot = 0f
        var wantZoom = 0f
        synchronized(pressedKeys) {
            if (pressedKeys.contains(KeyEvent.KEYCODE_W) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_UP)) wantFwd += 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_S) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_DOWN)) wantFwd -= 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_D) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_RIGHT)) wantRight += 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_A) || pressedKeys.contains(KeyEvent.KEYCODE_DPAD_LEFT)) wantRight -= 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_Q) || pressedKeys.contains(KeyEvent.KEYCODE_FORWARD_DEL) || pressedKeys.contains(KeyEvent.KEYCODE_HOME)) wantRot -= 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_E) || pressedKeys.contains(KeyEvent.KEYCODE_PAGE_DOWN) || pressedKeys.contains(KeyEvent.KEYCODE_MOVE_END)) wantRot += 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_EQUALS) || pressedKeys.contains(KeyEvent.KEYCODE_PLUS) || pressedKeys.contains(KeyEvent.KEYCODE_NUMPAD_ADD)) wantZoom -= 1f
            if (pressedKeys.contains(KeyEvent.KEYCODE_MINUS) || pressedKeys.contains(KeyEvent.KEYCODE_NUMPAD_SUBTRACT)) wantZoom += 1f
        }

        if (_settings.value.edgeScroll) {
            wantRight += edgeScrollX
            wantFwd += edgeScrollY
        }

        if (wantFwd != 0f || wantRight != 0f || wantRot != 0f || wantZoom != 0f) {
            yieldActionCamera()
        }

        val accelRate = 1f - exp(-10f * dt)
        keyVelForward += (wantFwd - keyVelForward) * accelRate
        keyVelRight += (wantRight - keyVelRight) * accelRate
        keyVelRot += (wantRot - keyVelRot) * accelRate

        val panSpeed = camDistance * 0.96f * dt
        val fwdX = -cos(camYaw)
        val fwdZ = -sin(camYaw)
        val rightX = -sin(camYaw)
        val rightZ = cos(camYaw)

        if (abs(keyVelForward) > 0.01f || abs(keyVelRight) > 0.01f) {
            camDesiredX += (fwdX * keyVelForward + rightX * keyVelRight) * panSpeed
            camDesiredZ += (fwdZ * keyVelForward + rightZ * keyVelRight) * panSpeed
        }

        // Apply drag inertia coasting with natural friction
        if (abs(inertiaVx) > 0.05f || abs(inertiaVz) > 0.05f) {
            camDesiredX += inertiaVx * dt
            camDesiredZ += inertiaVz * dt
            val friction = exp(-5.4f * dt)
            inertiaVx *= friction
            inertiaVz *= friction
        }

        if (abs(keyVelRot) > 0.01f) {
            camDesiredYaw += keyVelRot * dt * 1.55f
        }
        if (wantZoom != 0f) {
            camDesiredDistance = (camDesiredDistance + wantZoom * dt * 44f).coerceIn(18f, 145f)
        }

        // Action Camera tracks heavy clashes unless player manually moved camera recently
        if (_settings.value.actionCamera && manualOverrideTimer <= 0f && simulation.actionFocusStrength > 0.14f) {
            camDesiredX += (simulation.actionFocusX - camDesiredX) * (dt * 2.2f).coerceAtMost(1f)
            camDesiredZ += (simulation.actionFocusZ - camDesiredZ) * (dt * 2.2f).coerceAtMost(1f)
        }

        camDesiredX = camDesiredX.coerceIn(-half, half)
        camDesiredZ = camDesiredZ.coerceIn(-half, half)

        // Silky exponential damping
        val posDamp = 1f - exp(-11.5f * dt)
        val zoomDamp = 1f - exp(-12.5f * dt)
        val rotDamp = 1f - exp(-10.5f * dt)
        camTargetX += (camDesiredX - camTargetX) * posDamp
        camTargetZ += (camDesiredZ - camTargetZ) * posDamp
        camDistance += (camDesiredDistance - camDistance) * zoomDamp
        camYaw += (camDesiredYaw - camYaw) * rotDamp
    }

    private fun yieldActionCamera() {
        manualOverrideTimer = 4.5f
    }

    fun isSpacePanActive(): Boolean = spaceHeld

    fun getRenderSnapshot(): RenderSnapshot = latestRenderSnap
    fun getTerrain(): TerrainMap = simulation.terrain

    fun getCameraStateSnapshot(): BattlefieldRenderer.CameraStateSnapshot =
        BattlefieldRenderer.CameraStateSnapshot(
            targetX = camTargetX,
            targetZ = camTargetZ,
            distance = camDistance,
            yaw = camYaw,
            pitch = camPitch,
            shake = camShake,
            phase = simulation.phase,
            showHpBars = _settings.value.showHpBars,
            showUnitIcons = _settings.value.showUnitIcons,
            graphicsQuality = _settings.value.graphicsQuality
        )

    fun onProjectedItems(items: List<ProjectedItem>, vw: Int, vh: Int) {
        _projectedItems.value = items
    }

    // ---- Setup / Launcher Actions ----

    fun selectNation(id: NationId) {
        _selectedNation.value = id
        prefs.edit().putInt("nation", id.ordinal).apply()
        soundEngine.play(com.example.game.data.SoundEffect.UI_CLICK)
    }

    fun selectCampaign(id: CampaignId) {
        _selectedCampaign.value = id
        prefs.edit().putInt("campaign", id.ordinal).apply()
        if (simulation.phase == GamePhase.LAUNCHER) {
            simulation.setupBattle(id, _selectedNation.value, _selectedDifficulty.value, startPlaying = false)
            latestRenderSnap = simulation.buildRenderSnapshot()
        }
        soundEngine.play(com.example.game.data.SoundEffect.UI_CLICK)
    }

    fun selectDifficulty(diff: AiDifficulty) {
        _selectedDifficulty.value = diff
        prefs.edit().putInt("diff", diff.ordinal).apply()
        soundEngine.play(com.example.game.data.SoundEffect.UI_CLICK)
    }

    fun startBattle() {
        simulation.setupBattle(_selectedCampaign.value, _selectedNation.value, _selectedDifficulty.value, startPlaying = true)
        val hq = simulation.terrain.playerHqPos
        camDesiredX = hq.first + 9f
        camDesiredZ = hq.second - 9f
        camTargetX = camDesiredX
        camTargetZ = camDesiredZ
        camDesiredDistance = 46f
        camDistance = 52f
        camDesiredYaw = 0.78f
        camYaw = 0.78f
        camPitch = 0.76f
        inertiaVx = 0f
        inertiaVz = 0f
        _pendingBuilding.value = null
        _touchMode.value = TouchMode.PAN
        _drawerOpen.value = false
        _hudState.value = simulation.buildHudSnapshot()
        latestRenderSnap = simulation.buildRenderSnapshot()
        _renderSnapFlow.value = latestRenderSnap
        soundEngine.play(com.example.game.data.SoundEffect.ORDER_MOVE)
    }

    fun centerOnHq() {
        val hq = simulation.terrain.playerHqPos
        camDesiredX = hq.first + 4f
        camDesiredZ = hq.second - 4f
        inertiaVx = 0f
        inertiaVz = 0f
        yieldActionCamera()
        soundEngine.play(com.example.game.data.SoundEffect.UI_CLICK)
    }

    fun nextMission() {
        val nextIdx = (_selectedCampaign.value.ordinal + 1) % CampaignId.entries.size
        _selectedCampaign.value = CampaignId.entries[nextIdx]
        startBattle()
    }

    fun returnToLauncher() {
        _drawerOpen.value = false
        _pendingBuilding.value = null
        _touchMode.value = TouchMode.PAN
        simulation.setupBattle(_selectedCampaign.value, _selectedNation.value, _selectedDifficulty.value, startPlaying = false)
        _hudState.value = simulation.buildHudSnapshot()
        latestRenderSnap = simulation.buildRenderSnapshot()
        _renderSnapFlow.value = latestRenderSnap
    }

    fun toggleDrawer(open: Boolean? = null) {
        val target = open ?: !_drawerOpen.value
        _drawerOpen.value = target
        if (simulation.phase == GamePhase.PLAYING && target) {
            simulation.setPhase(GamePhase.PAUSED)
        } else if (simulation.phase == GamePhase.PAUSED && !target) {
            simulation.setPhase(GamePhase.PLAYING)
        }
        _hudState.value = simulation.buildHudSnapshot()
    }

    fun onActivityPaused() {
        if (simulation.phase == GamePhase.PLAYING) {
            simulation.setPhase(GamePhase.PAUSED)
            _hudState.value = simulation.buildHudSnapshot()
        }
    }

    fun onActivityResumed() {
        if (simulation.phase == GamePhase.PAUSED && !_drawerOpen.value) {
            simulation.setPhase(GamePhase.PLAYING)
            _hudState.value = simulation.buildHudSnapshot()
        }
    }

    // ---- Settings & Toggles ----

    fun toggleLanguage() {
        val next = if (_settings.value.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR
        _settings.value = _settings.value.copy(language = next)
        prefs.edit().putString("lang", next.code).apply()
        soundEngine.play(com.example.game.data.SoundEffect.UI_CLICK)
    }

    fun toggleMute() {
        val next = !_settings.value.muted
        _settings.value = _settings.value.copy(muted = next)
        soundEngine.muted = next
        prefs.edit().putBoolean("muted", next).apply()
    }

    fun toggleTeamColors() {
        val next = !_settings.value.showTeamColors
        _settings.value = _settings.value.copy(showTeamColors = next)
        simulation.setShowTeamColors(next)
    }

    fun toggleHpBars() {
        _settings.value = _settings.value.copy(showHpBars = !_settings.value.showHpBars)
    }

    fun toggleUnitIcons() {
        _settings.value = _settings.value.copy(showUnitIcons = !_settings.value.showUnitIcons)
    }

    fun toggleMinimapZoom() {
        _settings.value = _settings.value.copy(minimapZoomed = !_settings.value.minimapZoomed)
    }

    fun toggleActionCamera() {
        val next = !_settings.value.actionCamera
        _settings.value = _settings.value.copy(actionCamera = next)
        if (next) manualOverrideTimer = 0f
    }

    fun toggleEdgeScroll() {
        val next = !_settings.value.edgeScroll
        _settings.value = _settings.value.copy(edgeScroll = next)
        prefs.edit().putBoolean("edge_scroll", next).apply()
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        _settings.value = _settings.value.copy(graphicsQuality = quality)
        prefs.edit().putInt("graphics_quality", quality.ordinal).apply()
        soundEngine.play(com.example.game.data.SoundEffect.UI_CLICK)
    }

    // ---- Command Deck Actions ----

    fun selectTab(tab: CommandTab) {
        _activeTab.value = tab
    }

    fun setTouchMode(mode: TouchMode) {
        _touchMode.value = mode
        if (mode != TouchMode.PLACE_BUILDING) {
            _pendingBuilding.value = null
            simulation.updatePlacementGhost(null, 0f, 0f, 0f)
        }
    }

    fun queueUnit(type: UnitType) {
        if (simulation.queueUnit(type)) {
            _hudState.value = simulation.buildHudSnapshot()
        }
    }

    fun startBuildingPlacement(type: BuildingType) {
        _pendingBuilding.value = type
        _touchMode.value = TouchMode.PLACE_BUILDING
        lastGhostWorldX = camTargetX
        lastGhostWorldZ = camTargetZ
        simulation.updatePlacementGhost(type, lastGhostWorldX, lastGhostWorldZ, _placementYaw.value)
    }

    fun rotateBuildingGhost() {
        _placementYaw.value = _placementYaw.value + (Math.PI.toFloat() / 4f)
        _pendingBuilding.value?.let { b ->
            simulation.updatePlacementGhost(b, lastGhostWorldX, lastGhostWorldZ, _placementYaw.value)
        }
    }

    fun confirmPendingBuildingAtCenter() {
        val b = _pendingBuilding.value ?: return
        if (simulation.confirmBuildingPlacement(b, lastGhostWorldX, lastGhostWorldZ, _placementYaw.value)) {
            val hud = simulation.buildHudSnapshot()
            _hudState.value = hud
            val cost = GameCatalog.buildingStatsMap[b]?.cost ?: Int.MAX_VALUE
            if (!b.isWall || hud.supplies < cost) {
                _pendingBuilding.value = null
                _touchMode.value = TouchMode.PAN
            } else {
                simulation.updatePlacementGhost(b, lastGhostWorldX + 4.1f, lastGhostWorldZ, _placementYaw.value)
            }
        }
    }

    fun cancelSpecialOrBuild() {
        _pendingBuilding.value = null
        simulation.updatePlacementGhost(null, 0f, 0f, 0f)
        _touchMode.value = TouchMode.PAN
    }

    fun purchaseUpgrade(type: UpgradeType) {
        if (simulation.purchaseUpgrade(type)) {
            _hudState.value = simulation.buildHudSnapshot()
        }
    }

    fun onSpecialPressed(type: SpecialType) {
        if (type == SpecialType.AIRSTRIKE) {
            val cd = simulation.buildHudSnapshot().specialCooldowns.airstrike
            if (cd <= 0f && simulation.buildHudSnapshot().supplies >= GameCatalog.specialCost(type)) {
                _touchMode.value = TouchMode.AIRSTRIKE_TARGET
                _pendingBuilding.value = null
            }
        } else {
            if (simulation.triggerSpecial(type)) {
                _hudState.value = simulation.buildHudSnapshot()
            }
        }
    }

    fun stopSelected() = simulation.stopSelectedUnits()
    fun clearSelection() = simulation.clearSelection()

    fun jumpCameraToWorld(wx: Float, wz: Float) {
        val half = simulation.terrain.halfSize - 4f
        camDesiredX = wx.coerceIn(-half, half)
        camDesiredZ = wz.coerceIn(-half, half)
        inertiaVx = 0f
        inertiaVz = 0f
        yieldActionCamera()
    }

    fun panCameraScreenDelta(dx: Float, dy: Float) {
        yieldActionCamera()
        val scale = camDistance * 0.00175f
        val rightX = -sin(camYaw)
        val rightZ = cos(camYaw)
        val fwdX = -cos(camYaw)
        val fwdZ = -sin(camYaw)
        val half = simulation.terrain.halfSize - 4f
        camDesiredX = (camDesiredX - rightX * dx * scale + fwdX * dy * scale).coerceIn(-half, half)
        camDesiredZ = (camDesiredZ - rightZ * dx * scale + fwdZ * dy * scale).coerceIn(-half, half)
        inertiaVx = 0f
        inertiaVz = 0f
    }

    fun applyPanInertia(screenVx: Float, screenVy: Float) {
        val scale = camDistance * 0.00145f
        val rightX = -sin(camYaw)
        val rightZ = cos(camYaw)
        val fwdX = -cos(camYaw)
        val fwdZ = -sin(camYaw)
        inertiaVx = -rightX * screenVx * scale + fwdX * screenVy * scale
        inertiaVz = -rightZ * screenVx * scale + fwdZ * screenVy * scale
    }

    fun zoomCameraAt(factor: Float, screenX: Float, screenY: Float) {
        yieldActionCamera()
        val before = rendererRef?.raycastScreen(screenX, screenY)
        camDesiredDistance = (camDesiredDistance / factor).coerceIn(18f, 145f)
        if (before != null && factor > 1.0f) {
            val half = simulation.terrain.halfSize - 4f
            camDesiredX = (camDesiredX + (before.first - camDesiredX) * 0.14f).coerceIn(-half, half)
            camDesiredZ = (camDesiredZ + (before.second - camDesiredZ) * 0.14f).coerceIn(-half, half)
        }
    }

    fun zoomStep(zoomIn: Boolean) {
        yieldActionCamera()
        camDesiredDistance = (camDesiredDistance + if (zoomIn) -11f else 11f).coerceIn(18f, 145f)
    }

    fun rotateCamera(deltaRad: Float) {
        yieldActionCamera()
        camDesiredYaw += deltaRad
    }

    // ---- Surface Touch Callbacks ----

    fun handleTap(sx: Float, sy: Float, isRightClick: Boolean) {
        if (simulation.phase != GamePhase.PLAYING) return
        val world = rendererRef?.raycastScreen(sx, sy) ?: return

        val pending = _pendingBuilding.value
        if (pending != null && !isRightClick) {
            lastGhostWorldX = world.first
            lastGhostWorldZ = world.second
            if (simulation.confirmBuildingPlacement(pending, world.first, world.second, _placementYaw.value)) {
                val hud = simulation.buildHudSnapshot()
                _hudState.value = hud
                val cost = GameCatalog.buildingStatsMap[pending]?.cost ?: Int.MAX_VALUE
                if (!pending.isWall || hud.supplies < cost) {
                    _pendingBuilding.value = null
                    _touchMode.value = TouchMode.PAN
                } else {
                    simulation.updatePlacementGhost(pending, world.first, world.second, _placementYaw.value)
                }
            } else {
                simulation.updatePlacementGhost(pending, world.first, world.second, _placementYaw.value)
            }
            return
        }

        if (_touchMode.value == TouchMode.AIRSTRIKE_TARGET && !isRightClick) {
            if (simulation.triggerSpecial(SpecialType.AIRSTRIKE, world.first, world.second)) {
                _touchMode.value = TouchMode.PAN
                _hudState.value = simulation.buildHudSnapshot()
            }
            return
        }

        if (isRightClick || _touchMode.value == TouchMode.MOVE_ATTACK) {
            simulation.issueOrderAt(world.first, world.second)
            return
        }

        val hitFriendly = simulation.selectSingleAt(world.first, world.second)
        if (!hitFriendly && _hudState.value.selectedUnitCount > 0) {
            simulation.issueOrderAt(world.first, world.second)
        }
        _hudState.value = simulation.buildHudSnapshot()
    }

    fun handleHover(sx: Float, sy: Float, viewW: Int, viewH: Int) {
        // Update edge-scroll velocity when cursor nears edges (desktop)
        val margin = 38f
        if (viewW > 100 && viewH > 100) {
            edgeScrollX = when {
                sx < margin -> -0.85f
                sx > viewW - margin -> 0.85f
                else -> 0f
            }
            edgeScrollY = when {
                sy < margin -> 0.85f
                sy > viewH - margin -> -0.85f
                else -> 0f
            }
        }
        val pending = _pendingBuilding.value ?: return
        val world = rendererRef?.raycastScreen(sx, sy) ?: return
        lastGhostWorldX = world.first
        lastGhostWorldZ = world.second
        simulation.updatePlacementGhost(pending, world.first, world.second, _placementYaw.value)
    }

    fun handleBoxUpdate(sx0: Float, sy0: Float, sx1: Float, sy1: Float) {
        _selectionBox.value = Rect(min(sx0, sx1), min(sy0, sy1), max(sx0, sx1), max(sy0, sy1))
    }

    fun handleBoxFinish(sx0: Float, sy0: Float, sx1: Float, sy1: Float) {
        _selectionBox.value = null
        if (sx0 == sx1 && sy0 == sy1) return
        val r = rendererRef ?: return
        simulation.selectInScreenBox(min(sx0, sx1), min(sy0, sy1), max(sx0, sx1), max(sy0, sy1)) { wx, wy, wz ->
            r.projectPoint(wx, wy, wz)
        }
        _hudState.value = simulation.buildHudSnapshot()
    }

    // ---- Hardware Keyboard Shortcuts ----

    fun handleKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        synchronized(pressedKeys) { pressedKeys.add(keyCode) }

        val ctrl = event.isCtrlPressed
        if (keyCode in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9) {
            val digit = keyCode - KeyEvent.KEYCODE_0
            if (ctrl) simulation.saveControlGroup(digit) else simulation.selectControlGroup(digit)
            _hudState.value = simulation.buildHudSnapshot()
            return true
        }

        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> {
                spaceHeld = true
                if (_pendingBuilding.value != null) rotateBuildingGhost()
                true
            }
            KeyEvent.KEYCODE_FORWARD_DEL, KeyEvent.KEYCODE_Q, KeyEvent.KEYCODE_E,
            KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_MOVE_END, KeyEvent.KEYCODE_PAGE_DOWN -> true
            KeyEvent.KEYCODE_ENTER -> {
                simulation.stopSelectedUnits()
                true
            }
            KeyEvent.KEYCODE_ESCAPE -> {
                if (_pendingBuilding.value != null || _touchMode.value == TouchMode.AIRSTRIKE_TARGET) {
                    cancelSpecialOrBuild()
                } else if (simulation.phase == GamePhase.PLAYING || simulation.phase == GamePhase.PAUSED) {
                    toggleDrawer()
                }
                true
            }
            KeyEvent.KEYCODE_C -> { toggleTeamColors(); true }
            KeyEvent.KEYCODE_H -> { toggleHpBars(); true }
            KeyEvent.KEYCODE_U -> { toggleUnitIcons(); true }
            KeyEvent.KEYCODE_M -> { toggleMinimapZoom(); true }
            KeyEvent.KEYCODE_T -> { toggleActionCamera(); true }
            else -> false
        }
    }

    fun handleKeyUp(keyCode: Int): Boolean {
        synchronized(pressedKeys) { pressedKeys.remove(keyCode) }
        if (keyCode == KeyEvent.KEYCODE_SPACE) {
            spaceHeld = false
            return true
        }
        if (keyCode == KeyEvent.KEYCODE_DEL && simulation.phase == GamePhase.PLAYING) {
            simulation.clearSelection()
            _hudState.value = simulation.buildHudSnapshot()
            return true
        }
        return false
    }

    override fun onCleared() {
        soundEngine.release()
        super.onCleared()
    }
}
