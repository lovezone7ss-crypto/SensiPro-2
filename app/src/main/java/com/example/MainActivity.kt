package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Help
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.CalibrationScreen
import com.example.ui.screens.GuideScreen
import com.example.ui.screens.ScanDiagnosticsScreen
import com.example.ui.screens.SensitivityScreen
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SensiProTheme
import com.example.ui.theme.SurfaceGraphite
import com.example.viewmodel.SensiProViewModel

enum class SensiTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    SENSI(R.string.tab_sensi, Icons.Rounded.CenterFocusStrong, Icons.Outlined.CenterFocusStrong, "nav_tab_sensi"),
    SCAN(R.string.tab_scan, Icons.Rounded.Radar, Icons.Outlined.Radar, "nav_tab_scan"),
    CALIBRATE(R.string.tab_calibrate, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_tab_calibrate"),
    GUIDE(R.string.tab_guide, Icons.Rounded.Help, Icons.Outlined.HelpOutline, "nav_tab_guide")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SensiProTheme {
                SensiProApp()
            }
        }
    }
}

@Composable
fun SensiProApp(viewModel: SensiProViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(SensiTab.SENSI) }

    // Returning from Display/Battery Settings: re-read live telemetry automatically.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeRefresh()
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

    if (currentTab != SensiTab.SENSI) {
        BackHandler {
            currentTab = SensiTab.SENSI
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = SurfaceGraphite,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        SensiTab.values().forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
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
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = SurfaceGraphite) {
                        SensiTab.values().forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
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
                    Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        when (currentTab) {
                            SensiTab.SENSI -> SensitivityScreen(
                                state = state,
                                onSelectGame = viewModel::selectGame,
                                onSelectStyle = viewModel::selectPlayStyle,
                                onFullScan = {
                                    currentTab = SensiTab.SCAN
                                    viewModel.scan(full = true)
                                },
                                onOpenCalibrate = { currentTab = SensiTab.CALIBRATE },
                                onShare = ::shareResults
                            )
                            SensiTab.SCAN -> ScanDiagnosticsScreen(
                                state = state,
                                onFullScan = { viewModel.scan(full = true) },
                                onRefreshLive = { viewModel.scan(full = false) },
                                onFrameProbeFinished = viewModel::onFrameProbeFinished,
                                onTouchSamples = viewModel::onTouchSamples,
                                onSaveDpiBaseline = viewModel::saveDpiBaseline,
                                onClearDpiBaseline = viewModel::clearDpiBaseline
                            )
                            SensiTab.CALIBRATE -> CalibrationScreen(
                                state = state,
                                feedbackMaxOffset = viewModel.config.feedbackMaxOffset,
                                onFeedback = viewModel::submitFeedback,
                                onResetFeedback = viewModel::resetFeedback,
                                onAdjustDraft = viewModel::adjustCustomDraft,
                                onCopyRecommended = viewModel::copyRecommendedToDraft,
                                onSaveProfile = viewModel::saveCustomProfile,
                                onLoadProfile = viewModel::loadProfile,
                                onDeleteProfile = viewModel::deleteProfile
                            )
                            SensiTab.GUIDE -> GuideScreen(
                                onShare = ::shareResults
                            )
                        }
                    }
                }
            }
        }
    }
}
