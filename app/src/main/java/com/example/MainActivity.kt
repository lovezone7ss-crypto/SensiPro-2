package com.example

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.outlined.AdsClick
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.rounded.AdsClick
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Feedback
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.AuthResult
import com.example.auth.GoogleAuthManager
import com.example.auth.SensiSession
import com.example.auth.SessionManager
import com.example.model.fmt
import com.example.permissions.NotificationHelper
import com.example.scanner.CalibrationStage
import com.example.ui.components.SensiProTopBar
import com.example.ui.components.rememberHapticClick
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ComparisonScreen
import com.example.ui.screens.FeedbackScreen
import com.example.ui.screens.ScanDiagnosticsScreen
import com.example.ui.screens.SensitivityScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WeaponsScreen
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.SensiProTheme
import com.example.viewmodel.SensiProViewModel
import com.proshakib.sensipro.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Local copy of the Activity-from-Context resolver.
 * Kept here so MainActivity never depends on a separate auth-package helper.
 */
private fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

enum class SensiTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SENSI(R.string.tab_sensi, Icons.Rounded.CenterFocusStrong, Icons.Outlined.CenterFocusStrong, "nav_tab_sensi"),
    SCAN(R.string.tab_scan, Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_tab_scan"),
    WEAPONS(R.string.tab_weapons, Icons.Rounded.AdsClick, Icons.Outlined.AdsClick, "nav_tab_weapons"),
    FEEDBACK(R.string.tab_feedback, Icons.Rounded.Feedback, Icons.Outlined.Feedback, "nav_tab_feedback"),
    COMPARE(R.string.tab_compare, Icons.AutoMirrored.Rounded.CompareArrows, Icons.AutoMirrored.Outlined.CompareArrows, "nav_tab_compare")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannel(applicationContext)
        setContent {
            SensiProTheme {
                AppRoot()
            }
        }
    }
}

@Composable
fun AppRoot() {
    val context = LocalContext.current
    val authManager = remember(context.applicationContext) {
        GoogleAuthManager(context.applicationContext)
    }
    val sessionManager = remember(context.applicationContext) {
        SessionManager(context.applicationContext)
    }

    var session by remember { mutableStateOf<SensiSession>(SensiSession.Checking) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        val startMs = System.currentTimeMillis()
        val resolved = sessionManager.resolveInitialSession(authManager, context)
        val elapsed = System.currentTimeMillis() - startMs
        if (elapsed < 350L) {
            delay(350L - elapsed)
        }
        session = resolved.session
        if (!resolved.noticeMessage.isNullOrBlank()) {
            authError = resolved.noticeMessage
        }
    }

    LaunchedEffect(session) {
        if (session is SensiSession.Google) {
            authManager.authStateFlow().collectLatest { fbUser ->
                if (fbUser == null && session is SensiSession.Google) {
                    sessionManager.clearSession()
                    session = SensiSession.Unauthenticated
                }
            }
        }
    }

    when (val current = session) {
        is SensiSession.Checking -> {
            SplashScreen()
        }

        is SensiSession.Unauthenticated -> {
            AuthScreen(
                isSigningIn = isSigningIn,
                errorMessage = authError,
                onGoogleSignInClick = {
                    scope.launch {
                        isSigningIn = true
                        authError = null
                        when (val res = authManager.signInWithGoogle(context)) {
                            is AuthResult.Success -> {
                                session = sessionManager.persistGoogleSession(res.user)
                                authError = null
                            }
                            is AuthResult.Error -> {
                                if (!res.isUserCancelled) {
                                    authError = res.message
                                }
                            }
                        }
                        isSigningIn = false
                    }
                },
                onContinueAsGuestClick = {
                    authError = null
                    session = sessionManager.persistGuestSession()
                }
            )
        }

        is SensiSession.Google -> {
            key("google_${current.uid}") {
                SessionScopedSensiProApp(
                    userId = current.uid,
                    isGuest = false,
                    email = current.email,
                    displayName = current.displayName,
                    onSignOut = {
                        scope.launch {
                            authManager.signOut()
                            sessionManager.clearSession()
                            authError = null
                            session = SensiSession.Unauthenticated
                        }
                    }
                )
            }
        }

        is SensiSession.Guest -> {
            key("guest_${current.guestId}") {
                SessionScopedSensiProApp(
                    userId = current.guestId,
                    isGuest = true,
                    email = "",
                    displayName = current.displayName,
                    onSignOut = {
                        sessionManager.clearSession()
                        authError = null
                        session = SensiSession.Unauthenticated
                    }
                )
            }
        }
    }
}

@Composable
private fun SessionScopedSensiProApp(
    userId: String,
    isGuest: Boolean,
    email: String,
    displayName: String,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val viewModel: SensiProViewModel = viewModel(
        key = "${if (isGuest) "guest" else "google"}_$userId",
        factory = SensiProViewModel.Factory(
            application = app,
            userId = userId,
            isGuest = isGuest,
            userEmail = email,
            userDisplayName = displayName
        )
    )
    SensiProApp(
        viewModel = viewModel,
        onSignOut = onSignOut
    )
}

@Composable
fun SensiProApp(
    viewModel: SensiProViewModel,
    onSignOut: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val tabHaptic = rememberHapticClick()

    var currentTab by rememberSaveable {
        mutableStateOf(if (state.isSensitivityUnlocked) SensiTab.SENSI else SensiTab.SCAN)
    }
    var previousStage by remember { mutableStateOf(state.stage) }

    LaunchedEffect(state.stage) {
        val prev = previousStage
        val now = state.stage
        if (prev != CalibrationStage.SENSITIVITY_READY &&
            now == CalibrationStage.SENSITIVITY_READY &&
            currentTab == SensiTab.SCAN
        ) {
            currentTab = SensiTab.SENSI
        }
        previousStage = now
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeRefresh(context.findActivity())
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(state.scanWarning) {
        val w = state.scanWarning
        if (w != null) {
            snackbarHostState.showSnackbar(w)
            viewModel.clearScanWarning()
        }
    }

    val homeTab = if (state.isSensitivityUnlocked) SensiTab.SENSI else SensiTab.SCAN
    if (currentTab != homeTab) {
        BackHandler {
            currentTab = homeTab
        }
    }

    fun shareResults() {
        val text = viewModel.buildShareText()
        if (text == null) {
            Toast.makeText(context, context.getString(R.string.error_wait_scan), Toast.LENGTH_SHORT).show()
            return
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(send, context.getString(R.string.share_chooser_title)))
    }

    val hw = state.hardware
    val lv = state.live
    val deviceSpecLine = if (hw != null && lv != null) {
        "${hw.model} • ${lv.display.densityDpi} DPI • ${fmt("%.0f", lv.display.refreshHz)}Hz"
    } else {
        "Device verification pending"
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color(0xFF060B12),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    val navShape = RoundedCornerShape(28.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .shadow(
                                elevation = 12.dp,
                                shape = navShape,
                                ambientColor = ElectricBlue.copy(alpha = 0.45f),
                                spotColor = ElectricCyan.copy(alpha = 0.55f)
                            )
                            .clip(navShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF0A121B), Color(0xFF0D1A24))
                                ),
                                navShape
                            )
                            .border(
                                width = 1.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        ElectricBlue.copy(alpha = 0.55f),
                                        ElectricCyan.copy(alpha = 0.65f),
                                        CyberMint.copy(alpha = 0.55f)
                                    )
                                ),
                                shape = navShape
                            )
                    ) {
                        NavigationBar(
                            containerColor = Color.Transparent,
                            windowInsets = WindowInsets(0, 0, 0, 0)
                        ) {
                            SensiTab.values().forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        tabHaptic()
                                        currentTab = tab
                                    },
                                    icon = {
                                        Box(
                                            modifier = if (selected) {
                                                Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .border(1.dp, ElectricCyan.copy(alpha = 0.60f), CircleShape)
                                            } else {
                                                Modifier.size(32.dp)
                                            },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = stringResource(tab.labelRes)
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(tab.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = CyberMint,
                                        selectedTextColor = CyberMint,
                                        indicatorColor = ElectricCyan.copy(alpha = 0.20f),
                                        unselectedIconColor = Color(0xFF7A8797),
                                        unselectedTextColor = Color(0xFF7A8797)
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                SensiProTopBar(
                    stage = state.stage,
                    deviceSpecLine = deviceSpecLine,
                    isSyncing = state.syncStatus.isSyncing
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        NavigationRail(containerColor = SurfaceGraphite) {
                            SensiTab.values().forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        tabHaptic()
                                        currentTab = tab
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = stringResource(tab.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = CyberMint,
                                        selectedTextColor = CyberMint,
                                        indicatorColor = CyberMint.copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(tab.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 880.dp).fillMaxSize()) {
                            when (currentTab) {
                                SensiTab.SENSI -> SensitivityScreen(
                                    state = state,
                                    onSelectGame = viewModel::selectGame,
                                    onSelectStyle = viewModel::selectPlayStyle,
                                    onFullScan = {
                                        currentTab = SensiTab.SCAN
                                        viewModel.startMandatoryScan(full = true)
                                    },
                                    onOpenScanTab = { currentTab = SensiTab.SCAN },
                                    onOpenWeaponsTab = { currentTab = SensiTab.WEAPONS },
                                    onOpenFeedbackTab = { currentTab = SensiTab.FEEDBACK },
                                    onOpenCompareTab = { currentTab = SensiTab.COMPARE },
                                    onDismissDpiNotice = viewModel::dismissDpiChangeNotice,
                                    onResolveReinstallMatch = viewModel::resolveReinstallDeviceMatch,
                                    onSyncNow = { viewModel.syncCloudNow(silent = false) },
                                    onSignOut = onSignOut,
                                    onShare = ::shareResults
                                )

                                SensiTab.SCAN -> ScanDiagnosticsScreen(
                                    state = state,
                                    onFullScan = { viewModel.startMandatoryScan(full = true) },
                                    onRefreshLive = { viewModel.startMandatoryScan(full = false) },
                                    onOpenSensitivity = { currentTab = SensiTab.SENSI },
                                    onFrameProbeFinished = viewModel::onFrameProbeFinished,
                                    onTouchSamples = viewModel::onTouchSamples
                                )

                                SensiTab.WEAPONS -> WeaponsScreen(
                                    state = state,
                                    onToggleWeapon = viewModel::toggleWeaponSelection,
                                    onSelectAllWeapons = viewModel::selectAllWeapons,
                                    onFocusWeapon = viewModel::focusWeapon,
                                    onToggleWeaponFeedback = viewModel::toggleWeaponFeedbackProblem,
                                    onApplyWeaponFeedback = viewModel::applyWeaponFeedback,
                                    onClearWeaponFeedback = viewModel::clearWeaponFeedback,
                                    onToggleWeaponFeedbackDrawer = viewModel::toggleWeaponFeedbackDrawer,
                                    onGoToScan = { currentTab = SensiTab.SCAN },
                                    onStartScanNow = {
                                        currentTab = SensiTab.SCAN
                                        viewModel.startMandatoryScan(full = true)
                                    }
                                )

                                SensiTab.FEEDBACK -> FeedbackScreen(
                                    state = state,
                                    onToggleProblem = viewModel::toggleFeedbackProblem,
                                    onClearSelection = viewModel::clearFeedbackSelection,
                                    onResetAndGenerateNew = {
                                        val ok = viewModel.resetAndGenerateNewSensitivity()
                                        if (ok) {
                                            currentTab = SensiTab.COMPARE
                                            uiScope.launch {
                                                snackbarHostState.showSnackbar("New adaptive sensitivity version generated.")
                                            }
                                        }
                                    },
                                    onOpenCompare = { currentTab = SensiTab.COMPARE },
                                    onGoToScan = { currentTab = SensiTab.SCAN },
                                    onStartScanNow = {
                                        currentTab = SensiTab.SCAN
                                        viewModel.startMandatoryScan(full = true)
                                    }
                                )

                                SensiTab.COMPARE -> ComparisonScreen(
                                    state = state,
                                    onRefreshPermissions = { viewModel.refreshPermissions(context.findActivity()) },
                                    onOpenFeedbackTab = { currentTab = SensiTab.FEEDBACK },
                                    onShare = ::shareResults
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
