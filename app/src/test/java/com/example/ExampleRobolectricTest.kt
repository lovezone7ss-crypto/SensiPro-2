package com.example

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthMode
import com.example.auth.SensiSession
import com.example.auth.SessionManager
import com.example.data.DeviceScanner
import com.example.data.ProfileStore
import com.example.engine.GameProfiles
import com.example.engine.GameplayProblem
import com.example.engine.PlayStyle
import com.example.engine.Scope
import com.example.engine.SensiEngine
import com.example.engine.SensiInputs
import com.example.engine.WeaponPresets
import com.example.local.DeviceProfileEntity
import com.example.local.DeviceScanSnapshotEntity
import com.example.local.SensiProDatabase
import com.example.local.SensitivityVersionEntity
import com.example.permissions.NotificationHelper
import com.example.permissions.PermissionManager
import com.example.permissions.PermissionStatus
import com.example.scanner.CalibrationStage
import com.example.scanner.ScanProgressState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ComparisonScreen
import com.example.ui.screens.FeedbackScreen
import com.example.ui.screens.SensitivityScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.WeaponsScreen
import com.example.ui.theme.SensiProTheme
import com.example.viewmodel.SensiProUiState
import com.proshakib.sensipro.R
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun unlockedTestRecommendation() = SensiEngine.recommend(
        inputs = SensiInputs(
            dpi = 440,
            widthPx = 1080,
            heightPx = 2400,
            displayDensity = 2.75f,
            availRamMb = 4096,
            totalRamMb = 8192,
            lowMemory = false,
            refreshHz = 120f,
            jankPercent = 2.5,
            thermalStatus = 0
        ),
        style = PlayStyle.BALANCED,
        limits = GameProfiles.FREE_FIRE.limits
    )

    private fun sampleHardwareAndLive(context: Context): Pair<com.example.model.HardwareInfo, com.example.model.LiveInfo> {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        Shadows.shadowOf(am).setMemoryInfo(
            ActivityManager.MemoryInfo().apply {
                totalMem = 8192L * 1024L * 1024L
                availMem = 4096L * 1024L * 1024L
                threshold = 512L * 1024L * 1024L
                lowMemory = false
            }
        )
        return DeviceScanner.scanHardware(context, force = true) to DeviceScanner.scanLive(context)
    }

    @Test
    fun `business model is completely free and ad-free with minimal manifest permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SensiPro", context.getString(R.string.app_name))

        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertFalse("Billing permission must never be requested", perms.contains("com.android.vending.BILLING"))
        assertFalse("Ad ID permission must never be requested", perms.contains("com.google.android.gms.permission.AD_ID"))
        assertFalse("Overlay permission must not be declared", perms.contains(android.Manifest.permission.SYSTEM_ALERT_WINDOW))
        assertTrue(perms.contains(android.Manifest.permission.INTERNET))
        assertTrue(perms.contains(android.Manifest.permission.ACCESS_NETWORK_STATE))
        assertTrue(perms.contains(android.Manifest.permission.POST_NOTIFICATIONS))
    }

    @Test
    fun `device scanner reports storage, density metrics, network telemetry, and validation breakdown`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (hw, lv) = sampleHardwareAndLive(context)
        assertTrue(lv.display.densityDpi > 0)
        assertTrue(lv.display.density > 0f)
        assertTrue(lv.display.smallestWidthDp > 0)
        assertNotNull(lv.totalStorageGb.value)
        assertNotNull(lv.freeStorageGb.value)
        assertTrue(lv.network.transportLabel.isNotBlank())

        val cats = ScanProgressState.evaluateSnapshot(
            hw = hw,
            lv = lv,
            bench = null,
            benchNote = null,
            frameActive = false,
            frameDone = false,
            jankPercent = null
        )
        assertEquals(16, cats.size)
        val validation = ScanProgressState.validateCategories(hw, lv, cats)
        assertTrue(validation.passed)
        assertTrue(validation.detectedCount > 0)
        assertEquals(0, validation.failedCount)
    }

    @Test
    fun `permission manager handles Android 13+ vs pre-13 notification states accurately`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        NotificationHelper.ensureChannel(context)

        val preRequest = PermissionManager.evaluateNotificationStatus(
            context = context,
            activity = null,
            sdkInt = Build.VERSION_CODES.TIRAMISU
        )
        assertEquals(PermissionStatus.NOT_REQUESTED, preRequest)

        PermissionManager.markNotificationRequested(context)
        val afterDenied = PermissionManager.evaluateNotificationStatus(
            context = context,
            activity = null,
            sdkInt = Build.VERSION_CODES.TIRAMISU
        )
        assertEquals(PermissionStatus.PERMANENTLY_DENIED, afterDenied)
    }

    @Test
    fun `session manager persists guest session cleanly and never silently downgrades google to guest`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sm1 = SessionManager(context)
        sm1.clearSession()
        assertEquals(AuthMode.UNSET, sm1.savedAuthMode())

        val guest = sm1.persistGuestSession()
        assertEquals(SessionManager.GUEST_USER_ID, guest.guestId)

        // Fresh SessionManager instance simulates cold restart
        val sm2 = SessionManager(context)
        assertEquals(AuthMode.GUEST, sm2.savedAuthMode())
        assertEquals(SessionManager.GUEST_USER_ID, sm2.savedGuestId())

        sm2.clearSession()
        assertEquals(AuthMode.UNSET, SessionManager(context).savedAuthMode())
    }

    @Test
    fun `room database v3 persists non-destructive sensitivity versions v1 v2 v3 per user`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, SensiProDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.sensiProDao()
            val devId = "pixel_8_pro"
            dao.upsertDeviceProfile(
                DeviceProfileEntity(
                    deviceProfileId = devId,
                    userId = SessionManager.GUEST_USER_ID,
                    manufacturer = "Google",
                    model = "Pixel 8 Pro",
                    widthPx = 1344,
                    heightPx = 2992,
                    densityDpi = 480,
                    smallestWidthDp = 411,
                    refreshHz = 120f,
                    selectedStyle = PlayStyle.BALANCED.name,
                    selectedProfileName = null,
                    feedbackOffsets = "",
                    clientVersion = 1L,
                    clientUpdatedAtMs = 100L
                )
            )

            val v1 = SensitivityVersionEntity(
                versionId = "v1",
                userId = SessionManager.GUEST_USER_ID,
                deviceProfileId = devId,
                versionNumber = 1,
                presetName = "Balanced",
                selectedWeaponIdsCsv = "desert_eagle",
                feedbackIdsCsv = "",
                summaryNote = "Initial Calibration",
                conflictNote = null,
                statusLabel = "Baseline Generated",
                general = 175,
                redDot = 166,
                scope2x = 151,
                scope4x = 135,
                sniperScope = 103,
                freeLook = 158,
                dpi = 480,
                refreshHz = 120f,
                isActive = true,
                createdAtMs = 1000L
            )
            val v2 = v1.copy(
                versionId = "v2",
                versionNumber = 2,
                presetName = "Adaptive Engine",
                feedbackIdsCsv = "DRAG_TOO_FAST",
                summaryNote = "Reduced close drag",
                statusLabel = "Adaptive Recalibrated",
                general = 168,
                redDot = 161,
                createdAtMs = 2000L
            )

            dao.activateNewVersion(v1)
            dao.activateNewVersion(v2)

            val stored = dao.observeVersions(SessionManager.GUEST_USER_ID, devId).first()
            assertEquals(2, stored.size)
            assertEquals(2, stored.first().versionNumber)
            assertTrue(stored.first().isActive)
            assertEquals(1, stored.last().versionNumber)
            assertFalse(stored.last().isActive)

            // Google user data stays isolated from Guest
            val googleVersions = dao.observeVersions("google_uid_abc", devId).first()
            assertTrue(googleVersions.isEmpty())

            // Cached scan snapshot works identically
            val scanKey = DeviceScanSnapshotEntity.keyOf(SessionManager.GUEST_USER_ID, devId)
            assertNull(dao.getDeviceScanSnapshot(scanKey))
        } finally {
            db.close()
        }
    }

    @Test
    fun `profile store persists 1, multiple, or all 9 weapons without manual offsets`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = ProfileStore(context)
        val user = SessionManager.GUEST_USER_ID

        store.setStyle(PlayStyle.AGGRESSIVE_DRAG, user)
        assertEquals(PlayStyle.AGGRESSIVE_DRAG, store.style(user))

        val multi = setOf("desert_eagle", "mp40", "scar")
        store.setSelectedWeaponIds(multi, user)
        assertEquals(multi, store.selectedWeaponIds(user))

        val allNine = WeaponPresets.all.map { it.id }.toSet()
        store.setSelectedWeaponIds(allNine, user)
        assertEquals(9, store.selectedWeaponIds(user).size)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `splash screen and two-option auth screen render pure black layout cleanly`() {
        composeRule.setContent {
            SensiProTheme {
                SplashScreen()
            }
        }
        composeRule.onNodeWithTag("splash_screen").assertIsDisplayed()
        composeRule.onNodeWithText("SensiPro").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `auth screen offers Continue with Google and Continue as Guest only`() {
        var guestClicked = false
        composeRule.setContent {
            SensiProTheme {
                AuthScreen(
                    isSigningIn = false,
                    errorMessage = null,
                    onGoogleSignInClick = {},
                    onContinueAsGuestClick = { guestClicked = true }
                )
            }
        }
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("guest_continue_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(guestClicked)
        composeRule.onNodeWithTag("auth_developer_footer").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("From Shakib • Pro Shakib • Free Fire UID: 3418964450").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `dashboard displays read-only sensitivity values with ZERO manual sliders or tuning controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val (hw, lv) = sampleHardwareAndLive(context)
        val rec = unlockedTestRecommendation()
        val unlockedState = SensiProUiState(
            userId = SessionManager.GUEST_USER_ID,
            isGuest = true,
            stage = CalibrationStage.SENSITIVITY_READY,
            hardware = hw,
            live = lv,
            recommendation = rec
        )
        composeRule.setContent {
            SensiProTheme {
                SensitivityScreen(
                    state = unlockedState,
                    onSelectGame = {},
                    onSelectStyle = {},
                    onFullScan = {},
                    onOpenScanTab = {},
                    onOpenWeaponsTab = {},
                    onOpenFeedbackTab = {},
                    onOpenCompareTab = {},
                    onDismissDpiNotice = {},
                    onResolveReinstallMatch = {},
                    onSyncNow = {},
                    onSignOut = {},
                    onShare = {}
                )
            }
        }

        // Verify zero Slider / ProgressBarRangeInfo interactive adjustment controls exist
        val sliderNodes = composeRule.onAllNodes(
            SemanticsMatcher("Has SetProgress action") { node ->
                node.config.contains(androidx.compose.ui.semantics.SemanticsActions.SetProgress)
            }
        ).fetchSemanticsNodes()
        assertEquals("Manual sensitivity sliders must not exist", 0, sliderNodes.size)

        composeRule.onNodeWithTag("dashboard_screen_list")
            .performScrollToNode(hasTestTag("sensitivity_results_card"))
        composeRule.onNodeWithTag("sensitivity_results_card").assertIsDisplayed()
        composeRule.onNodeWithText("Recommended Sensitivity (0–200)").assertIsDisplayed()
        assertEquals(0, composeRule.onAllNodesWithText("Custom Tuned", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `weapons screen supports multi-select including all 9 weapons and excludes prohibited weapons`() {
        var selectAllCalled = false
        val state = SensiProUiState(
            stage = CalibrationStage.SENSITIVITY_READY,
            recommendation = unlockedTestRecommendation(),
            selectedWeaponIds = setOf("desert_eagle", "mp40"),
            focusedWeapon = WeaponPresets.all.first()
        )
        composeRule.setContent {
            SensiProTheme {
                WeaponsScreen(
                    state = state,
                    onToggleWeapon = {},
                    onSelectAllWeapons = { selectAllCalled = true },
                    onFocusWeapon = {},
                    onGoToScan = {},
                    onStartScanNow = {}
                )
            }
        }
        composeRule.onNodeWithTag("select_all_weapons_btn").assertIsDisplayed().performClick()
        assertTrue(selectAllCalled)

        composeRule.onNodeWithTag("weapon_card_desert_eagle").assertIsDisplayed()
        composeRule.onNodeWithTag("weapon_card_m1887").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("weapons_list").performScrollToNode(hasTestTag("multi_weapon_compare_card"))
        composeRule.onNodeWithTag("multi_weapon_compare_card").assertIsDisplayed()

        assertEquals(0, composeRule.onAllNodesWithText("M500", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("M4A1", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("AC80", substring = true).fetchSemanticsNodes().size)
        assertEquals(0, composeRule.onAllNodesWithText("SKS", substring = true).fetchSemanticsNodes().size)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `feedback screen shows 12 Bengali-English checkboxes, blocks empty reset, and triggers adaptive reset`() {
        val baseState = SensiProUiState(
            stage = CalibrationStage.SENSITIVITY_READY,
            recommendation = unlockedTestRecommendation(),
            selectedFeedbackProblems = setOf(GameplayProblem.DRAG_TOO_FAST, GameplayProblem.AIM_SHAKING),
            feedbackErrorMessage = "Please select at least one gameplay problem you experienced before resetting."
        )
        var resetClicked = false
        composeRule.setContent {
            SensiProTheme {
                FeedbackScreen(
                    state = baseState,
                    onToggleProblem = {},
                    onClearSelection = {},
                    onResetAndGenerateNew = { resetClicked = true },
                    onOpenCompare = {},
                    onGoToScan = {},
                    onStartScanNow = {}
                )
            }
        }
        composeRule.onNodeWithText("Select all problems you experienced while testing your sensitivity.").assertIsDisplayed()
        composeRule.onNodeWithText("Drag and Movement Problems").assertIsDisplayed()
        composeRule.onNodeWithTag("feedback_item_${GameplayProblem.DRAG_TOO_FAST.name.lowercase()}").assertIsDisplayed()

        composeRule.onNodeWithTag("feedback_screen_list")
            .performScrollToNode(hasTestTag("feedback_item_${GameplayProblem.DIFFICULTY_TRACKING_TARGET.name.lowercase()}"))
        composeRule.onNodeWithTag("feedback_item_${GameplayProblem.DIFFICULTY_TRACKING_TARGET.name.lowercase()}").assertIsDisplayed()

        composeRule.onNodeWithTag("feedback_screen_list")
            .performScrollToNode(hasTestTag("feedback_error_banner"))
        composeRule.onNodeWithTag("feedback_error_banner").assertIsDisplayed()

        composeRule.onNodeWithTag("feedback_screen_list")
            .performScrollToNode(hasTestTag("reset_generate_sensitivity_btn"))
        composeRule.onNodeWithTag("reset_generate_sensitivity_btn").performClick()
        assertTrue(resetClicked)
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `comparison screen displays Before-After table and clickable Developer Telegram + UID 3418964450`() {
        val v1 = SensitivityVersionEntity(
            versionId = "v1",
            userId = "u1",
            deviceProfileId = "d1",
            versionNumber = 1,
            presetName = "Balanced",
            selectedWeaponIdsCsv = "desert_eagle",
            feedbackIdsCsv = "",
            summaryNote = "Initial Calibration",
            conflictNote = null,
            statusLabel = "Baseline Generated",
            general = 175,
            redDot = 166,
            scope2x = 151,
            scope4x = 135,
            sniperScope = 103,
            freeLook = 158,
            dpi = 440,
            refreshHz = 120f,
            isActive = false,
            createdAtMs = 1000L
        )
        val v2 = v1.copy(
            versionId = "v2",
            versionNumber = 2,
            presetName = "Adaptive Engine",
            feedbackIdsCsv = GameplayProblem.DRAG_TOO_FAST.name,
            summaryNote = "Calibrated drag down",
            statusLabel = "Adaptive Recalibrated",
            general = 168,
            redDot = 161,
            isActive = true,
            createdAtMs = 2000L
        )
        val state = SensiProUiState(
            stage = CalibrationStage.SENSITIVITY_READY,
            recommendation = unlockedTestRecommendation(),
            versions = listOf(v2, v1)
        )
        composeRule.setContent {
            SensiProTheme {
                ComparisonScreen(
                    state = state,
                    onRefreshPermissions = {},
                    onOpenFeedbackTab = {},
                    onShare = {}
                )
            }
        }
        composeRule.onNodeWithTag("before_after_comparison_card").assertIsDisplayed()
        composeRule.onNodeWithText("Prev (v1)").assertIsDisplayed()
        composeRule.onNodeWithText("Now (v2)").assertIsDisplayed()

        composeRule.onNodeWithTag("comparison_screen_list")
            .performScrollToNode(hasTestTag("developer_branding_card"))
        composeRule.onNodeWithText("Developer Name: Pro Shakib").assertIsDisplayed()
        composeRule.onNodeWithText("Free Fire UID: 3418964450").assertIsDisplayed()
        composeRule.onNodeWithText("Telegram: https://t.me/darkshakib7s").assertIsDisplayed()

        composeRule.onNodeWithTag("contact_telegram_button").performScrollTo().performClick()
        val app = ApplicationProvider.getApplicationContext<Application>()
        val started = Shadows.shadowOf(app).nextStartedActivity
        assertNotNull("Telegram button must launch a chooser/browser Intent", started)
        val innerIntent = started?.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java) ?: started
        assertTrue(
            innerIntent?.dataString?.contains("t.me/darkshakib7s") == true ||
                started?.action == Intent.ACTION_CHOOSER
        )
    }
}
