package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.View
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
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.game.CloudViewModel
import com.example.game.CrashReporter
import com.example.game.GameViewModel
import com.example.game.data.AiDifficulty
import com.example.game.data.CampaignId
import com.example.game.data.CloudRepository
import com.example.game.data.FirebaseSafety
import com.example.game.data.GamePhase
import com.example.game.data.GameSettings
import com.example.game.data.GameStrings
import com.example.game.data.HudSnapshot
import com.example.game.data.NationId
import com.example.game.data.NetworkMonitor
import com.example.game.data.TouchMode
import com.example.game.data.UiState
import com.example.game.render.BattlefieldRenderer
import com.example.game.render.BattlefieldSurfaceView
import com.example.ui.components.BattlefieldOverlayCanvas
import com.example.ui.components.authStateFlow
import com.example.ui.components.signOut
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BattleHistoryDialog
import com.example.ui.screens.BattleHudScreen
import com.example.ui.screens.CrashReportScreen
import com.example.ui.screens.EndBattleDialog
import com.example.ui.screens.StartLauncherScreen
import com.example.ui.theme.IronFrontTheme
import kotlinx.coroutines.flow.flowOf

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()
    private var glView: BattlefieldSurfaceView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        CrashReporter.install(applicationContext)
        super.onCreate(savedInstanceState)
        try {
            enableEdgeToEdge()
        } catch (_: Throwable) {
            // Ignore edge-to-edge failure on older/custom vendor ROMs
        }
        hideSystemBars()

        setContent {
            IronFrontTheme {
                val appContext = LocalContext.current.applicationContext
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

                // Optional, crash-safe Firebase Auth: falls back cleanly to local offline mode if unavailable.
                val firebaseAvailable = remember(appContext) { FirebaseSafety.isAvailable(appContext) }
                val auth = remember(appContext) { FirebaseSafety.safeAuth(appContext) }
                val currentUser by remember(auth) {
                    auth?.authStateFlow() ?: flowOf(null)
                }.collectAsStateWithLifecycle(
                    initialValue = try { auth?.currentUser } catch (_: Throwable) { null }
                )

                val networkMonitor = remember(appContext) { NetworkMonitor(appContext) }
                val isOnline by remember(networkMonitor) { networkMonitor.isOnline }
                    .collectAsStateWithLifecycle(
                        initialValue = try { networkMonitor.isCurrentlyOnline() } catch (_: Throwable) { false }
                    )

                var pendingCrashLog by remember { mutableStateOf(CrashReporter.getLastCrash(appContext)) }
                var showOptionalAuth by remember { mutableStateOf(false) }

                val layoutDir = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Full-bleed native OpenGL ES 3.0 3D battlefield with safe fallback view
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                try {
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
                                } catch (t: Throwable) {
                                    CrashReporter.recordNonFatal(ctx, "GLSurfaceViewInit", t)
                                    View(ctx).apply { setBackgroundColor(0xFF101511.toInt()) }
                                }
                            }
                        )

                        // Always launch directly into the main game menu, even offline or without Firebase.
                        val user = currentUser
                        val activeUid = user?.uid
                        key(activeUid ?: "local_guest") {
                            GameContent(
                                currentUserId = activeUid,
                                commanderName = user?.displayName
                                    ?.takeIf { it.isNotBlank() }
                                    ?: if (activeUid != null) GameStrings.commanderFallback(settings.language)
                                    else GameStrings.guestCommander(settings.language),
                                isOnline = isOnline,
                                firebaseAvailable = firebaseAvailable,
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
                                renderSnap = renderSnap,
                                onRequestSignIn = { showOptionalAuth = true }
                            )
                        }

                        if (showOptionalAuth && user == null) {
                            BackHandler { showOptionalAuth = false }
                            AuthScreen(
                                lang = settings.language,
                                isOnline = isOnline,
                                onToggleLanguage = viewModel::toggleLanguage,
                                onAuthSuccess = { showOptionalAuth = false },
                                onContinueOffline = { showOptionalAuth = false }
                            )
                        }

                        // Surface any saved crash report from the previous launch instead of failing silently.
                        val crashText = pendingCrashLog
                        if (crashText != null) {
                            CrashReportScreen(
                                crashLog = crashText,
                                lang = settings.language,
                                onContinue = {
                                    CrashReporter.clearLastCrash(appContext)
                                    pendingCrashLog = null
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        try {
            glView?.onResume()
        } catch (_: Throwable) {
            // Ignore GL resume errors if view failed to initialize
        }
        viewModel.onActivityResumed()
        hideSystemBars()
    }

    override fun onPause() {
        viewModel.onActivityPaused()
        try {
            glView?.onPause()
        } catch (_: Throwable) {
            // Ignore GL pause errors
        }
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
        try {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.decorView.post {
                try {
                    val controller = WindowCompat.getInsetsController(window, window.decorView)
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } catch (_: Throwable) {
                    // Ignore window insets errors on unsupported devices
                }
            }
        } catch (_: Throwable) {
            // Ignore decor setup errors
        }
    }
}

@Composable
private fun GameContent(
    currentUserId: String?,
    commanderName: String,
    isOnline: Boolean,
    firebaseAvailable: Boolean,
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
    renderSnap: com.example.game.data.RenderSnapshot,
    onRequestSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { FirebaseSafety.safeCredentialManager(context) }

    val cloudViewModel: CloudViewModel? = if (currentUserId != null && firebaseAvailable) {
        val db = remember(context, currentUserId) { CloudRepository.createFirestore(context) }
        val auth = remember(context, currentUserId) { FirebaseSafety.safeAuth(context) }
        if (db != null) {
            viewModel(
                key = currentUserId,
                factory = viewModelFactory {
                    initializer {
                        CloudViewModel(
                            repository = CloudRepository(db, auth),
                            currentUserId = currentUserId,
                            displayName = commanderName
                        )
                    }
                }
            )
        } else {
            null
        }
    } else {
        null
    }

    val profileState = cloudViewModel?.profileState?.collectAsStateWithLifecycle()?.value
        ?: UiState.Success(null)
    val battlesState = cloudViewModel?.battlesState?.collectAsStateWithLifecycle()?.value
        ?: UiState.Success(emptyList())
    val cloudSaved = cloudViewModel?.lastSyncSaved?.collectAsStateWithLifecycle()?.value ?: false
    val syncError = cloudViewModel?.syncError?.collectAsStateWithLifecycle()?.value

    var showHistory by remember { mutableStateOf(false) }
    var prefsInitialized by remember { mutableStateOf(false) }

    val handleSignOut: () -> Unit = {
        showHistory = false
        if (currentUserId != null) {
            viewModel.returnToLauncher()
            signOut(context = context, credentialManager = credentialManager, scope = scope)
        } else if (firebaseAvailable) {
            onRequestSignIn()
        }
    }

    LaunchedEffect(currentUserId, cloudViewModel) {
        cloudViewModel?.bootstrapProfile(
            settings = settings,
            nation = selectedNation,
            campaign = selectedCampaign,
            difficulty = selectedDifficulty
        )
    }

    LaunchedEffect(
        cloudViewModel,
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
        cloudViewModel?.syncPreferences(
            settings = settings,
            nation = selectedNation,
            campaign = selectedCampaign,
            difficulty = selectedDifficulty
        )
    }

    LaunchedEffect(hud.phase, cloudViewModel) {
        if (cloudViewModel != null && (hud.phase == GamePhase.VICTORY || hud.phase == GamePhase.DEFEAT)) {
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
                isOnline = isOnline && currentUserId != null,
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
                isOnline = isOnline && currentUserId != null
            )
        }

        if (showHistory) {
            BattleHistoryDialog(
                lang = settings.language,
                commanderName = commanderName,
                profileState = profileState,
                battlesState = battlesState,
                onDeleteBattle = { id -> cloudViewModel?.deleteBattle(id) },
                onSignOut = handleSignOut,
                onClose = { showHistory = false },
                isOnline = isOnline && currentUserId != null,
                isSignedIn = currentUserId != null,
                firebaseAvailable = firebaseAvailable,
                onOpenSignIn = {
                    showHistory = false
                    onRequestSignIn()
                }
            )
        }
    }
}
