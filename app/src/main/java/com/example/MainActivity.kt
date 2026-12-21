package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.CloudViewModel
import com.example.game.GameViewModel
import com.example.game.data.AiDifficulty
import com.example.game.data.CampaignId
import com.example.game.data.CloudRepository
import com.example.game.data.GamePhase
import com.example.game.data.GameSettings
import com.example.game.data.GameStrings
import com.example.game.data.HudSnapshot
import com.example.game.data.NationId
import com.example.game.data.NetworkMonitor
import com.example.game.data.TouchMode
import com.example.game.render.BattlefieldRenderer
import com.example.game.render.BattlefieldSurfaceView
import com.example.ui.components.BattlefieldOverlayCanvas
import com.example.ui.components.authStateFlow
import com.example.ui.components.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BattleHistoryDialog
import com.example.ui.screens.BattleHudScreen
import com.example.ui.screens.EndBattleDialog
import com.example.ui.screens.StartLauncherScreen
import com.example.ui.theme.IronFrontTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()
    private var glView: BattlefieldSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            IronFrontTheme {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val hud by viewModel.hudState.collectAsStateWithLifecycle()
                val selectedNation by viewModel.selectedNation.collectAsStateWithLifecycle()
                val selectedCampaign by viewModel.selectedCampaign.collectAsStateWithLifecycle()
                val selectedDifficulty by viewModel.selectedDifficulty.collectAsStateWithLifecycle()
                val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
                val touchMode by viewModel.touchMode.collectAsStateWithLifecycle()
                val pendingBuilding by viewModel.pendingBuilding.collectAsStateWithLifecycle()
                val drawerOpen by viewModel.drawerOpen.collectAsStateWithLifecycle()
                val projectedItems by viewModel.projectedItems.collectAsStateWithLifecycle()
                val selectionBox by viewModel.selectionBox.collectAsStateWithLifecycle()
                val renderSnap by viewModel.renderSnapFlow.collectAsStateWithLifecycle()

                val auth = remember { Firebase.auth }
                val currentUser by remember(auth) { auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = auth.currentUser)

                val appContext = LocalContext.current.applicationContext
                val networkMonitor = remember(appContext) { NetworkMonitor(appContext) }
                val isOnline by remember(networkMonitor) { networkMonitor.isOnline }
                    .collectAsStateWithLifecycle(initialValue = networkMonitor.isCurrentlyOnline())

                val layoutDir = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Full-bleed native OpenGL ES 3.0 3D battlefield
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val renderer = BattlefieldRenderer(
                                    snapshotProvider = { viewModel.getRenderSnapshot() },
                                    terrainProvider = { viewModel.getTerrain() },
                                    cameraProvider = { viewModel.getCameraStateSnapshot() },
                                    onProjectedItems = { items, vw, vh -> viewModel.onProjectedItems(items, vw, vh) },
                                    onFrameTick = { dt -> viewModel.onGlFrameTick(dt) }
                                )
                                viewModel.rendererRef = renderer
                                BattlefieldSurfaceView(
                                    context = ctx,
                                    renderer = renderer,
                                    callbacks = object : BattlefieldSurfaceView.TouchCallbacks {
                                        override fun onTap(screenX: Float, screenY: Float, isRightClick: Boolean) =
                                            viewModel.handleTap(screenX, screenY, isRightClick)

                                        override fun onDragHover(screenX: Float, screenY: Float, viewW: Int, viewH: Int) =
                                            viewModel.handleHover(screenX, screenY, viewW, viewH)

                                        override fun onBoxSelectUpdate(startX: Float, startY: Float, curX: Float, curY: Float) =
                                            viewModel.handleBoxUpdate(startX, startY, curX, curY)

                                        override fun onBoxSelectFinish(startX: Float, startY: Float, endX: Float, endY: Float) =
                                            viewModel.handleBoxFinish(startX, startY, endX, endY)

                                        override fun onPan(dx: Float, dy: Float) =
                                            viewModel.panCameraScreenDelta(dx, dy)

                                        override fun onPanInertia(vx: Float, vy: Float) =
                                            viewModel.applyPanInertia(vx, vy)

                                        override fun onZoomAt(scaleFactor: Float, screenX: Float, screenY: Float) =
                                            viewModel.zoomCameraAt(scaleFactor, screenX, screenY)

                                        override fun onRotate(deltaRad: Float) =
                                            viewModel.rotateCamera(deltaRad)

                                        override fun isSelectMode(): Boolean =
                                            viewModel.touchMode.value == TouchMode.SELECT &&
                                                viewModel.hudState.value.phase == GamePhase.PLAYING

                                        override fun isSpacePanActive(): Boolean =
                                            viewModel.isSpacePanActive()
                                    }
                                ).also { glView = it }
                            }
                        )

                        val user = currentUser
                        if (user == null) {
                            AuthScreen(
                                lang = settings.language,
                                isOnline = isOnline,
                                onToggleLanguage = viewModel::toggleLanguage,
                                onAuthSuccess = { }
                            )
                        } else {
                            key(user.uid) {
                                AuthenticatedGameContent(
                                    currentUserId = user.uid,
                                    commanderName = user.displayName
                                        ?.takeIf { it.isNotBlank() }
                                        ?: GameStrings.commanderFallback(settings.language),
                                    isOnline = isOnline,
                                    viewModel = viewModel,
                                    settings = settings,
                                    hud = hud,
                                    selectedNation = selectedNation,
                                    selectedCampaign = selectedCampaign,
                                    selectedDifficulty = selectedDifficulty,
                                    activeTab = activeTab,
                                    touchMode = touchMode,
                                    pendingBuilding = pendingBuilding,
                                    drawerOpen = drawerOpen,
                                    projectedItems = projectedItems,
                                    selectionBox = selectionBox,
                                    renderSnap = renderSnap
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glView?.onResume()
        viewModel.onActivityResumed()
        hideSystemBars()
    }

    override fun onPause() {
        viewModel.onActivityPaused()
        glView?.onPause()
        super.onPause()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val handled = when (event.action) {
            KeyEvent.ACTION_DOWN -> viewModel.handleKeyDown(event.keyCode, event)
            KeyEvent.ACTION_UP -> viewModel.handleKeyUp(event.keyCode)
            else -> false
        }
        return if (handled) true else super.dispatchKeyEvent(event)
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.decorView.post {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun AuthenticatedGameContent(
    currentUserId: String,
    commanderName: String,
    isOnline: Boolean,
    viewModel: GameViewModel,
    settings: GameSettings,
    hud: HudSnapshot,
    selectedNation: NationId,
    selectedCampaign: CampaignId,
    selectedDifficulty: AiDifficulty,
    activeTab: com.example.game.data.CommandTab,
    touchMode: TouchMode,
    pendingBuilding: com.example.game.data.BuildingType?,
    drawerOpen: Boolean,
    projectedItems: List<com.example.game.data.ProjectedItem>,
    selectionBox: androidx.compose.ui.geometry.Rect?,
    renderSnap: com.example.game.data.RenderSnapshot
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val cloudViewModel: CloudViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = CloudRepository.createFirestore(app)
                CloudViewModel(
                    repository = CloudRepository(db),
                    currentUserId = currentUserId,
                    displayName = commanderName
                )
            }
        }
    )

    val profileState by cloudViewModel.profileState.collectAsStateWithLifecycle()
    val battlesState by cloudViewModel.battlesState.collectAsStateWithLifecycle()
    val cloudSaved by cloudViewModel.lastSyncSaved.collectAsStateWithLifecycle()
    val syncError by cloudViewModel.syncError.collectAsStateWithLifecycle()

    var showHistory by remember { mutableStateOf(false) }
    var prefsInitialized by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        showHistory = false
        viewModel.returnToLauncher()
        signOut(credentialManager = credentialManager, scope = scope)
    }

    LaunchedEffect(currentUserId) {
        cloudViewModel.bootstrapProfile(
            settings = settings,
            nation = selectedNation,
            campaign = selectedCampaign,
            difficulty = selectedDifficulty
        )
    }

    LaunchedEffect(
        settings.language,
        settings.muted,
        settings.edgeScroll,
        selectedNation,
        selectedCampaign,
        selectedDifficulty
    ) {
        if (!prefsInitialized) {
            prefsInitialized = true
            return@LaunchedEffect
        }
        cloudViewModel.syncPreferences(
            settings = settings,
            nation = selectedNation,
            campaign = selectedCampaign,
            difficulty = selectedDifficulty
        )
    }

    LaunchedEffect(hud.phase) {
        if (hud.phase == GamePhase.VICTORY || hud.phase == GamePhase.DEFEAT) {
            val s = hud.stats
            val matchSig = "${s.campaignId.name}_${s.enemyNation.name}_${s.kills}_${s.losses}_${s.elapsedSeconds.toInt()}_${hud.phase.name}"
            cloudViewModel.recordBattleOnce(
                matchSignature = matchSig,
                settings = settings,
                playerNation = selectedNation,
                difficulty = selectedDifficulty,
                victory = hud.phase == GamePhase.VICTORY,
                stats = s
            )
        }
    }

    BackHandler(enabled = showHistory) {
        showHistory = false
    }

    BackHandler(enabled = !showHistory && (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED)) {
        if (pendingBuilding != null || touchMode == TouchMode.AIRSTRIKE_TARGET) {
            viewModel.cancelSpecialOrBuild()
        } else {
            viewModel.toggleDrawer()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // High-speed world-projected overlays (HP bars, unit badges, flags, popups, drag box)
        if (hud.phase == GamePhase.PLAYING || hud.phase == GamePhase.PAUSED) {
            BattlefieldOverlayCanvas(
                items = projectedItems,
                selectionBox = selectionBox,
                showHpBars = settings.showHpBars,
                showUnitIcons = settings.showUnitIcons
            )
        }

        when (hud.phase) {
            GamePhase.LAUNCHER -> StartLauncherScreen(
                lang = settings.language,
                muted = settings.muted,
                selectedNation = selectedNation,
                selectedCampaign = selectedCampaign,
                selectedDifficulty = selectedDifficulty,
                onSelectNation = viewModel::selectNation,
                onSelectCampaign = viewModel::selectCampaign,
                onSelectDifficulty = viewModel::selectDifficulty,
                onToggleLanguage = viewModel::toggleLanguage,
                onToggleMute = viewModel::toggleMute,
                onOpenHistory = { showHistory = true },
                onSignOut = handleSignOut,
                commanderName = commanderName,
                isOnline = isOnline,
                graphicsQuality = settings.graphicsQuality,
                onSelectGraphicsQuality = viewModel::setGraphicsQuality,
                onDeploy = viewModel::startBattle
            )
            GamePhase.PLAYING, GamePhase.PAUSED -> BattleHudScreen(
                hud = hud,
                settings = settings,
                selectedNation = selectedNation,
                activeTab = activeTab,
                touchMode = touchMode,
                pendingBuilding = pendingBuilding,
                drawerOpen = drawerOpen,
                renderSnapshot = renderSnap,
                terrain = viewModel.getTerrain(),
                camTargetX = viewModel.camTargetX,
                camTargetZ = viewModel.camTargetZ,
                camDistance = viewModel.camDistance,
                onSelectTab = viewModel::selectTab,
                onSetTouchMode = viewModel::setTouchMode,
                onQueueUnit = viewModel::queueUnit,
                onStartBuild = viewModel::startBuildingPlacement,
                onRotateBuild = viewModel::rotateBuildingGhost,
                onConfirmBuild = viewModel::confirmPendingBuildingAtCenter,
                onCancelMode = viewModel::cancelSpecialOrBuild,
                onUpgrade = viewModel::purchaseUpgrade,
                onSpecial = viewModel::onSpecialPressed,
                onStopSelected = viewModel::stopSelected,
                onToggleDrawer = viewModel::toggleDrawer,
                onToggleLanguage = viewModel::toggleLanguage,
                onToggleMute = viewModel::toggleMute,
                onToggleTeamColors = viewModel::toggleTeamColors,
                onToggleHpBars = viewModel::toggleHpBars,
                onToggleUnitIcons = viewModel::toggleUnitIcons,
                onToggleMinimapZoom = viewModel::toggleMinimapZoom,
                onToggleActionCamera = viewModel::toggleActionCamera,
                onToggleEdgeScroll = viewModel::toggleEdgeScroll,
                onSetGraphicsQuality = viewModel::setGraphicsQuality,
                onZoomStep = viewModel::zoomStep,
                onRotateCamera = viewModel::rotateCamera,
                onCenterHq = viewModel::centerOnHq,
                onJumpMinimap = viewModel::jumpCameraToWorld,
                onRestart = viewModel::startBattle,
                onReturnToMenu = viewModel::returnToLauncher,
                onSignOut = handleSignOut
            )
            GamePhase.VICTORY, GamePhase.DEFEAT -> EndBattleDialog(
                victory = hud.phase == GamePhase.VICTORY,
                stats = hud.stats,
                lang = settings.language,
                onNextMission = viewModel::nextMission,
                onReplay = viewModel::startBattle,
                onMenu = viewModel::returnToLauncher,
                cloudSaved = cloudSaved,
                syncError = syncError,
                isOnline = isOnline
            )
        }

        if (showHistory) {
            BattleHistoryDialog(
                lang = settings.language,
                commanderName = commanderName,
                profileState = profileState,
                battlesState = battlesState,
                onDeleteBattle = cloudViewModel::deleteBattle,
                onSignOut = handleSignOut,
                onClose = { showHistory = false },
                isOnline = isOnline
            )
        }
    }
}
