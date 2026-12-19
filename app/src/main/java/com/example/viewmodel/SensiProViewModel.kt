package com.example.viewmodel

import android.app.Activity
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudSyncRepository
import com.example.cloud.CloudSyncStatus
import com.example.cloud.DeviceIdentityManager
import com.example.cloud.ReinstallDeviceMatchCandidate
import com.example.data.DeviceScanner
import com.example.data.ProfileStore
import com.example.engine.AdaptiveFeedbackEngine
import com.example.engine.BenchResult
import com.example.engine.CpuBenchmark
import com.example.engine.DpiCompare
import com.example.engine.DpiComparison
import com.example.engine.DpiDetector
import com.example.engine.DpiSnapshot
import com.example.engine.FrameAnalyzer
import com.example.engine.FrameStats
import com.example.engine.GameProfile
import com.example.engine.GameProfiles
import com.example.engine.GameplayProblem
import com.example.engine.ModelConfig
import com.example.engine.PlayStyle
import com.example.engine.ReadinessReport
import com.example.engine.RecalibrationInput
import com.example.engine.RecalibrationOutcome
import com.example.engine.Recommendation
import com.example.engine.Scope
import com.example.engine.ScoreInputs
import com.example.engine.Scoring
import com.example.engine.SensiEngine
import com.example.engine.SensiInputs
import com.example.engine.SensiSet
import com.example.engine.TouchRate
import com.example.engine.WeaponPreset
import com.example.engine.WeaponPresets
import com.example.local.DeviceProfileEntity
import com.example.local.DeviceScanSnapshotEntity
import com.example.local.SensiProDatabase
import com.example.local.SensitivityHistoryEntity
import com.example.local.SensitivityVersionEntity
import com.example.model.DeviceAccuracyReport
import com.example.model.HardwareInfo
import com.example.model.LiveInfo
import com.example.model.fmt
import com.example.permissions.NotificationHelper
import com.example.permissions.PermissionCenterState
import com.example.permissions.PermissionManager
import com.example.scanner.CalibrationStage
import com.example.scanner.ScanCategoryStatus
import com.example.scanner.ScanProgressState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

data class SensiProUiState(
    val userId: String = "",
    val isGuest: Boolean = false,
    val userEmail: String = "",
    val userDisplayName: String = "",
    val deviceProfileId: String = "",
    val stage: CalibrationStage = CalibrationStage.SCAN_REQUIRED,
    val hardware: HardwareInfo? = null,
    val live: LiveInfo? = null,
    val bench: BenchResult? = null,
    val benchNote: String? = null,
    val frameStats: FrameStats? = null,
    val touchHz: Int? = null,
    val touchSamplesCount: Int = 0,
    val touchStatusText: String = "Not tested yet",
    val report: ReadinessReport? = null,
    val accuracyReport: DeviceAccuracyReport? = null,
    val permissionState: PermissionCenterState? = null,
    val scanProgress: ScanProgressState = ScanProgressState(),
    val scanFailureReason: String? = null,
    val style: PlayStyle = PlayStyle.BALANCED,
    val game: GameProfile = GameProfiles.FREE_FIRE,
    val selectedWeaponIds: Set<String> = setOf(WeaponPresets.all.first().id),
    val focusedWeapon: WeaponPreset = WeaponPresets.all.first(),
    val recommendation: Recommendation? = null,
    val versions: List<SensitivityVersionEntity> = emptyList(),
    val historyEntries: List<SensitivityHistoryEntity> = emptyList(),
    val selectedFeedbackProblems: Set<GameplayProblem> = emptySet(),
    val weaponFeedbackProblems: Set<GameplayProblem> = emptySet(),
    val weaponFeedbackOutcome: com.example.engine.WeaponFeedbackOutcome? = null,
    val weaponAdjustedSensi: SensiSet? = null,
    val weaponFeedbackDrawerOpen: Boolean = false,
    val feedbackErrorMessage: String? = null,
    val lastRecalibrationOutcome: RecalibrationOutcome? = null,
    val dpiBaseline: DpiSnapshot? = null,
    val dpiComparison: DpiComparison? = null,
    val dpiChangeNotice: String? = null,
    val reinstallMatchCandidate: ReinstallDeviceMatchCandidate? = null,
    val syncStatus: CloudSyncStatus = CloudSyncStatus(),
    val busyMessage: String? = null,
    val isFrameProbeActive: Boolean = false,
    val scanWarning: String? = null,
    val explanations: List<com.example.engine.ScopeExplanation> = emptyList(),
    val gripSurvey: com.example.engine.GripSurveyAnswers = com.example.engine.GripSurveyAnswers()
) {
    val isBusy: Boolean
        get() = busyMessage != null ||
            isFrameProbeActive ||
            stage == CalibrationStage.SCANNING ||
            stage == CalibrationStage.VALIDATING_SCAN ||
            stage == CalibrationStage.ANALYZING_DEVICE

    val isSensitivityUnlocked: Boolean
        get() = stage == CalibrationStage.SENSITIVITY_READY && recommendation != null

    val selectedWeapons: List<WeaponPreset>
        get() = WeaponPresets.all.filter { it.id in selectedWeaponIds }

    val activeVersion: SensitivityVersionEntity?
        get() = versions.firstOrNull { it.isActive } ?: versions.firstOrNull()

    val previousVersion: SensitivityVersionEntity?
        get() {
            val active = activeVersion ?: return null
            return versions.firstOrNull { it.versionId != active.versionId && it.versionNumber < active.versionNumber }
                ?: versions.getOrNull(1)
        }
}

class SensiProViewModel(
    application: Application,
    private val userId: String,
    private val isGuest: Boolean,
    private val userEmail: String,
    private val userDisplayName: String
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val store = ProfileStore(appContext)
    private val db = SensiProDatabase.getInstance(appContext)
    private val dao = db.sensiProDao()
    private val identityManager = DeviceIdentityManager(appContext)
    private val cloudSync = CloudSyncRepository(appContext, dao)
    val config = ModelConfig()

    private val _uiState = MutableStateFlow(
        SensiProUiState(
            userId = userId,
            isGuest = isGuest,
            userEmail = userEmail,
            userDisplayName = userDisplayName,
            deviceProfileId = identityManager.currentDeviceProfileId(),
            permissionState = PermissionManager.inspectAll(appContext)
        )
    )
    val uiState: StateFlow<SensiProUiState> = _uiState.asStateFlow()

    private var roomCollectorJob: Job? = null
    private var lastObservedDisplay: DpiSnapshot? = null

    init {
        val style = store.style(userId)
        val game = store.game(userId)
        val weaponIds = store.selectedWeaponIds(userId)
        val focused = WeaponPresets.byId(weaponIds.firstOrNull())
        val grip = store.gripSurvey(userId) ?: com.example.engine.GripSurveyAnswers()
        val storedWeaponFbIds = store.weaponFeedback(userId)
        val weaponFbSet = storedWeaponFbIds.mapNotNull { id ->
            GameplayProblem.values().firstOrNull { it.name == id }
        }.toSet()
        _uiState.update {
            it.copy(
                stage = CalibrationStage.SCAN_REQUIRED,
                style = style,
                game = game,
                selectedWeaponIds = weaponIds,
                focusedWeapon = focused,
                dpiBaseline = store.dpiBaseline(userId),
                gripSurvey = grip,
                weaponFeedbackProblems = weaponFbSet,
                recommendation = null
            )
        }
        startRoomObservers(identityManager.currentDeviceProfileId())
        viewModelScope.launch {
            checkCachedScanOnStartup()
            if (!isGuest) {
                checkReinstallDeviceMatchAndSync()
            }
        }
    }

    private fun startRoomObservers(deviceId: String) {
        roomCollectorJob?.cancel()
        roomCollectorJob = viewModelScope.launch {
            launch {
                dao.observeVersions(userId, deviceId).collectLatest { versionList ->
                    _uiState.update { state ->
                        recomputeDerived(state.copy(versions = versionList))
                    }
                }
            }
            launch {
                dao.observeHistory(userId, deviceId).collectLatest { history ->
                    _uiState.update { it.copy(historyEntries = history) }
                }
            }
        }
    }

    private suspend fun checkCachedScanOnStartup() {
        val deviceId = _uiState.value.deviceProfileId
        val scanKey = DeviceScanSnapshotEntity.keyOf(userId, deviceId)
        val cached = withContext(Dispatchers.IO) { dao.getDeviceScanSnapshot(scanKey) }
        val hw = withContext(Dispatchers.IO) {
            try { DeviceScanner.scanHardware(appContext, force = false) } catch (_: Exception) { null }
        }
        val lv = withContext(Dispatchers.IO) {
            try { DeviceScanner.scanLive(appContext) } catch (_: Exception) { null }
        }

        if (cached != null && cached.validationPassed && hw != null && lv != null) {
            val ageMs = System.currentTimeMillis() - cached.scannedAtMs
            val hardwareMatches = cached.manufacturer.equals(hw.manufacturer, ignoreCase = true) &&
                cached.model.equals(hw.model, ignoreCase = true) &&
                cached.sdkInt == hw.sdkInt
            val displayMatches = cached.densityDpi == lv.display.densityDpi &&
                cached.smallestWidthDp == lv.display.smallestWidthDp &&
                cached.widthPx == lv.display.widthPx &&
                cached.heightPx == lv.display.heightPx

            if (hardwareMatches && displayMatches && ageMs in 0L..SCAN_CACHE_TTL_MS) {
                val cats = ScanProgressState.evaluateSnapshot(
                    hw = hw,
                    lv = lv,
                    bench = null,
                    benchNote = null,
                    frameActive = false,
                    frameDone = cached.jankPercent != null,
                    jankPercent = cached.jankPercent
                )
                val validation = ScanProgressState.validateCategories(hw, lv, cats)
                if (validation.passed) {
                    _uiState.update { state ->
                        state.copy(
                            stage = CalibrationStage.VALIDATING_SCAN,
                            hardware = hw,
                            live = lv,
                            busyMessage = "Validating cached scan results…",
                            scanProgress = ScanProgressState(
                                isScanning = false,
                                progress = 0.85f,
                                currentCategoryTitle = "Validating Scan Results",
                                categories = cats,
                                validation = validation,
                                lastCompletedAtMs = cached.scannedAtMs,
                                usedCachedScan = true
                            )
                        )
                    }
                    delay(60L)
                    _uiState.update { state ->
                        state.copy(
                            stage = CalibrationStage.ANALYZING_DEVICE,
                            busyMessage = "Analyzing device configuration…"
                        )
                    }
                    delay(60L)
                    unlockSensitivityFromVerifiedTelemetry(
                        hw = hw,
                        lv = lv,
                        categories = cats,
                        validationSummary = validation,
                        usedCachedScan = true,
                        completedAtMs = cached.scannedAtMs
                    )
                    ensureBaselineVersionIfMissing()
                    return
                }
            } else {
                withContext(Dispatchers.IO) { dao.deleteDeviceScanSnapshot(scanKey) }
                val reason = when {
                    !hardwareMatches -> "Device changed (${hw.manufacturer} ${hw.model}). Run a fresh scan to calibrate."
                    !displayMatches -> "Display settings changed (${cached.densityDpi} -> ${lv.display.densityDpi} DPI). Run a fresh scan to recalibrate."
                    else -> "Saved scan expired. Run a fresh device scan to continue."
                }
                _uiState.update { state ->
                    recomputeDerived(
                        state.copy(
                            stage = CalibrationStage.SCAN_REQUIRED,
                            hardware = hw,
                            live = lv,
                            recommendation = null,
                            dpiChangeNotice = if (!displayMatches) reason else null,
                            scanWarning = reason
                        )
                    )
                }
                return
            }
        }

        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    stage = CalibrationStage.SCAN_REQUIRED,
                    hardware = hw,
                    live = lv,
                    recommendation = null,
                    scanProgress = if (hw != null && lv != null) {
                        ScanProgressState(
                            isScanning = false,
                            progress = 0f,
                            currentCategoryTitle = "Ready for Device Intelligence Scan",
                            categories = ScanProgressState.initialCategories(),
                            lastCompletedAtMs = null,
                            usedCachedScan = false
                        )
                    } else {
                        state.scanProgress
                    }
                )
            )
        }
    }

    fun refreshPermissions(activity: Activity? = null) {
        val permState = PermissionManager.inspectAll(appContext, activity)
        _uiState.update { state ->
            recomputeDerived(state.copy(permissionState = permState))
        }
    }

    fun onResumeRefresh(activity: Activity? = null) {
        refreshPermissions(activity)
        val st = _uiState.value
        if (st.isBusy) return
        viewModelScope.launch {
            if (st.stage == CalibrationStage.SENSITIVITY_READY) {
                refreshLiveAndCheckFingerprint()
            }
            if (!isGuest && cloudSync.isNetworkOnline()) {
                syncCloudNow(silent = true)
            }
        }
    }

    private suspend fun refreshLiveAndCheckFingerprint() {
        val lv = withContext(Dispatchers.IO) {
            try { DeviceScanner.scanLive(appContext) } catch (_: Exception) { null }
        } ?: return

        val currentSnap = DpiSnapshot(
            dpi = lv.display.densityDpi,
            widthPx = lv.display.widthPx,
            heightPx = lv.display.heightPx,
            refreshHz = lv.display.refreshHz,
            values = _uiState.value.recommendation?.values,
            savedAtMs = System.currentTimeMillis(),
            smallestWidthDp = lv.display.smallestWidthDp,
            density = lv.display.density
        )
        val dpiChange = DpiDetector.detectChange(lastObservedDisplay, currentSnap)
        val resChanged = lastObservedDisplay?.let {
            it.widthPx != currentSnap.widthPx || it.heightPx != currentSnap.heightPx
        } == true

        if (dpiChange != null || resChanged) {
            val msg = dpiChange?.summaryMessage
                ?: "Display resolution changed to ${currentSnap.widthPx}x${currentSnap.heightPx}. Re-scan required to recalibrate."
            invalidateScanForReanalysis(msg, liveOverride = lv)
        } else {
            _uiState.update { state ->
                recomputeDerived(state.copy(live = lv))
            }
        }
    }

    fun invalidateScanForReanalysis(reason: String, liveOverride: LiveInfo? = null) {
        val st = _uiState.value
        val scanKey = DeviceScanSnapshotEntity.keyOf(userId, st.deviceProfileId)
        lastObservedDisplay = null
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteDeviceScanSnapshot(scanKey)
        }
        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    stage = CalibrationStage.SCAN_REQUIRED,
                    live = liveOverride ?: state.live,
                    recommendation = null,
                    dpiChangeNotice = reason,
                    scanWarning = reason,
                    scanProgress = ScanProgressState(
                        isScanning = false,
                        progress = 0f,
                        currentCategoryTitle = "Re-Scan Required",
                        categories = ScanProgressState.initialCategories(),
                        validation = null,
                        lastCompletedAtMs = null,
                        usedCachedScan = false
                    )
                )
            )
        }
    }

    fun startMandatoryScan(full: Boolean = true) = scan(full)

    fun scan(full: Boolean = true) {
        val current = _uiState.value
        if (current.isBusy) return
        val initialCats = ScanProgressState.initialCategories().mapIndexed { idx, cat ->
            if (idx == 0) cat.copy(status = ScanCategoryStatus.SCANNING, detail = "Initializing hardware inspection…") else cat
        }
        _uiState.update {
            it.copy(
                stage = CalibrationStage.SCANNING,
                recommendation = null,
                scanFailureReason = null,
                scanWarning = null,
                busyMessage = if (full) "Collecting device information…" else "Verifying live display & memory…",
                scanProgress = ScanProgressState(
                    isScanning = true,
                    progress = 0.08f,
                    currentCategoryTitle = "Collecting Device Information",
                    categories = initialCats,
                    validation = null,
                    lastCompletedAtMs = it.scanProgress.lastCompletedAtMs,
                    usedCachedScan = false
                )
            )
        }

        viewModelScope.launch {
            val hw = withContext(Dispatchers.IO) {
                try { DeviceScanner.scanHardware(appContext, force = full) } catch (_: Exception) { null }
            }
            val lv = withContext(Dispatchers.IO) {
                try { DeviceScanner.scanLive(appContext) } catch (_: Exception) { null }
            }

            if (full) {
                val cats = ScanProgressState.initialCategories()
                for (index in 0 until cats.size - 2) {
                    val updated = cats.mapIndexed { idx, cat ->
                        when {
                            idx < index -> cat.copy(status = ScanCategoryStatus.DETECTED, detail = "Verified")
                            idx == index -> cat.copy(status = ScanCategoryStatus.SCANNING, detail = "Checking…")
                            else -> cat
                        }
                    }
                    _uiState.update { st ->
                        st.copy(
                            scanProgress = st.scanProgress.copy(
                                isScanning = true,
                                progress = ((index + 1).toFloat() / cats.size.toFloat()).coerceAtMost(0.80f),
                                currentCategoryTitle = "Analyzing Device Configuration",
                                categories = updated
                            )
                        )
                    }
                    delay(35L)
                }
            }

            var bench: BenchResult? = null
            var benchNote: String? = null
            if (full && lv != null) {
                if (lv.thermal.status >= 3) {
                    benchNote = "Thermal protection active — speed test paused"
                } else {
                    bench = withContext(Dispatchers.IO) {
                        try { CpuBenchmark.run(Runtime.getRuntime().availableProcessors()) } catch (_: Exception) { null }
                    }
                    if (bench == null) benchNote = "Speed check unavailable"
                }
            }

            if (full && lv != null && hw != null) {
                val evaluated = ScanProgressState.evaluateSnapshot(
                    hw = hw,
                    lv = lv,
                    bench = bench,
                    benchNote = benchNote,
                    frameActive = true,
                    frameDone = false,
                    jankPercent = null
                )
                _uiState.update { state ->
                    recomputeDerived(
                        state.copy(
                            stage = CalibrationStage.SCANNING,
                            hardware = hw,
                            live = lv,
                            bench = bench,
                            benchNote = benchNote,
                            frameStats = null,
                            busyMessage = "Analyzing display frame smoothness…",
                            isFrameProbeActive = true,
                            scanProgress = ScanProgressState(
                                isScanning = true,
                                progress = 0.88f,
                                currentCategoryTitle = "Analyzing Device Configuration",
                                categories = evaluated,
                                validation = null,
                                lastCompletedAtMs = state.scanProgress.lastCompletedAtMs,
                                usedCachedScan = false
                            )
                        )
                    )
                }
                return@launch
            }

            validateAndCompleteScan(
                hw = hw,
                lv = lv,
                bench = bench,
                benchNote = benchNote,
                frameStats = _uiState.value.frameStats,
                reasonLabel = if (full) "Full Scan" else "Quick Verify"
            )
        }
    }

    fun onFrameProbeFinished(stampsNs: List<Long>) {
        val current = _uiState.value
        val refreshHz = current.live?.display?.refreshHz ?: 60f
        val stats = FrameAnalyzer.analyze(stampsNs, refreshHz)
        viewModelScope.launch {
            validateAndCompleteScan(
                hw = current.hardware,
                lv = current.live,
                bench = current.bench,
                benchNote = current.benchNote,
                frameStats = stats,
                reasonLabel = "Full Scan"
            )
        }
    }

    private suspend fun validateAndCompleteScan(
        hw: HardwareInfo?,
        lv: LiveInfo?,
        bench: BenchResult?,
        benchNote: String?,
        frameStats: FrameStats?,
        reasonLabel: String
    ) {
        val evaluated = if (hw != null && lv != null) {
            ScanProgressState.evaluateSnapshot(
                hw = hw,
                lv = lv,
                bench = bench,
                benchNote = benchNote,
                frameActive = false,
                frameDone = frameStats != null,
                jankPercent = frameStats?.jankPercent
            )
        } else {
            ScanProgressState.initialCategories().map { cat ->
                if (cat.isEssential) {
                    cat.copy(status = ScanCategoryStatus.FAILED, detail = "Unavailable")
                } else {
                    cat.copy(status = ScanCategoryStatus.UNSUPPORTED, detail = "Skipped")
                }
            }
        }

        val validation = ScanProgressState.validateCategories(hw, lv, evaluated)
        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    stage = CalibrationStage.VALIDATING_SCAN,
                    hardware = hw ?: state.hardware,
                    live = lv ?: state.live,
                    bench = bench,
                    benchNote = benchNote,
                    frameStats = frameStats,
                    isFrameProbeActive = false,
                    busyMessage = "Validating scan results…",
                    scanProgress = ScanProgressState(
                        isScanning = false,
                        progress = 0.94f,
                        currentCategoryTitle = "Validating Scan Results",
                        categories = evaluated,
                        validation = validation,
                        lastCompletedAtMs = state.scanProgress.lastCompletedAtMs,
                        usedCachedScan = false
                    )
                )
            )
        }
        delay(100L)

        if (!validation.passed || hw == null || lv == null) {
            _uiState.update { state ->
                recomputeDerived(
                    state.copy(
                        stage = CalibrationStage.SCAN_FAILED,
                        recommendation = null,
                        busyMessage = null,
                        scanFailureReason = validation.analysisSummary,
                        scanWarning = validation.analysisSummary,
                        scanProgress = state.scanProgress.copy(
                            isScanning = false,
                            progress = 1f,
                            currentCategoryTitle = "Scan Validation Incomplete",
                            validation = validation
                        )
                    )
                )
            }
            return
        }

        _uiState.update { state ->
            state.copy(
                stage = CalibrationStage.ANALYZING_DEVICE,
                busyMessage = "Generating calibrated 0–200 recommendation…"
            )
        }
        delay(120L)

        val now = System.currentTimeMillis()
        unlockSensitivityFromVerifiedTelemetry(
            hw = hw,
            lv = lv,
            categories = evaluated,
            validationSummary = validation,
            usedCachedScan = false,
            completedAtMs = now
        )

        persistScanSnapshotToRoom(hw, lv, validation, frameStats, now)
        persistDeviceSnapshotToRoom()
        createVersionOnScan(reasonLabel)
        recordHistorySnapshot(reasonLabel)

        val snapState = _uiState.value
        val rec = snapState.recommendation
        if (rec != null) {
            NotificationHelper.showScanSummaryNotification(
                context = appContext,
                deviceLabel = "${hw.manufacturer} ${hw.model}",
                dpi = lv.display.densityDpi,
                generalSensi = rec.values[Scope.GENERAL],
                styleLabel = snapState.style.label
            )
        }
        if (!isGuest) {
            syncCloudNow(silent = true)
        }
    }

    private fun unlockSensitivityFromVerifiedTelemetry(
        hw: HardwareInfo,
        lv: LiveInfo,
        categories: List<com.example.scanner.ScanCategoryItem>,
        validationSummary: com.example.scanner.ScanValidationSummary,
        usedCachedScan: Boolean,
        completedAtMs: Long
    ) {
        var dpiChangeMsg: String? = null
        _uiState.update { state ->
            val unlockedBase = state.copy(
                stage = CalibrationStage.SENSITIVITY_READY,
                hardware = hw,
                live = lv,
                busyMessage = null,
                isFrameProbeActive = false,
                scanFailureReason = null,
                scanWarning = null,
                scanProgress = ScanProgressState(
                    isScanning = false,
                    progress = 1f,
                    currentCategoryTitle = "Scan Completed",
                    categories = categories,
                    validation = validationSummary,
                    lastCompletedAtMs = completedAtMs,
                    usedCachedScan = usedCachedScan
                )
            )
            val derived = recomputeDerived(unlockedBase)
            val d = lv.display
            val nowSnap = DpiSnapshot(
                dpi = d.densityDpi,
                widthPx = d.widthPx,
                heightPx = d.heightPx,
                refreshHz = d.refreshHz,
                values = derived.recommendation?.values,
                savedAtMs = completedAtMs,
                smallestWidthDp = d.smallestWidthDp,
                density = d.density
            )
            val change = DpiDetector.detectChange(lastObservedDisplay, nowSnap)
            if (change != null) {
                dpiChangeMsg = change.summaryMessage
            }
            lastObservedDisplay = nowSnap
            derived.copy(
                dpiChangeNotice = dpiChangeMsg ?: derived.dpiChangeNotice
            )
        }
    }

    private suspend fun ensureBaselineVersionIfMissing() {
        val st = _uiState.value
        if (!st.isSensitivityUnlocked || st.versions.isNotEmpty()) return
        createVersionOnScan("Initial Calibration")
    }

    private suspend fun createVersionOnScan(reason: String) {
        val st = _uiState.value
        val d = st.live?.display ?: return
        val existingVersions = withContext(Dispatchers.IO) { dao.getVersions(userId, st.deviceProfileId) }
        // If user already has an active adaptive version and simply re-ran a cached check or initial v1 already exists, don't overwrite active adaptive state unless explicit fresh scan without adaptive history
        if (existingVersions.isNotEmpty() && st.style == PlayStyle.CUSTOM_TUNED) return

        val rec = st.recommendation ?: return
        val nextNum = (existingVersions.maxOfOrNull { it.versionNumber } ?: 0) + 1
        val now = System.currentTimeMillis()
        val entity = SensitivityVersionEntity(
            versionId = "v_${nextNum}_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}",
            userId = userId,
            deviceProfileId = st.deviceProfileId,
            versionNumber = nextNum,
            presetName = st.style.label,
            selectedWeaponIdsCsv = st.selectedWeaponIds.joinToString(","),
            feedbackIdsCsv = "",
            summaryNote = "$reason • Calibrated from ${d.densityDpi} DPI & ${fmt("%.0f", d.refreshHz)}Hz display.",
            conflictNote = null,
            statusLabel = if (nextNum == 1) "Baseline Generated" else "Scan Recalibrated",
            general = rec.values[Scope.GENERAL],
            redDot = rec.values[Scope.RED_DOT],
            scope2x = rec.values[Scope.SCOPE_2X],
            scope4x = rec.values[Scope.SCOPE_4X],
            sniperScope = rec.values[Scope.SNIPER_SCOPE],
            freeLook = rec.values[Scope.FREE_LOOK],
            dpi = d.densityDpi,
            refreshHz = d.refreshHz,
            isActive = true,
            createdAtMs = now
        )
        withContext(Dispatchers.IO) { dao.activateNewVersion(entity) }
    }

    private suspend fun persistScanSnapshotToRoom(
        hw: HardwareInfo,
        lv: LiveInfo,
        validation: com.example.scanner.ScanValidationSummary,
        frameStats: FrameStats?,
        scannedAtMs: Long
    ) {
        val deviceId = _uiState.value.deviceProfileId
        val entity = DeviceScanSnapshotEntity(
            scanKey = DeviceScanSnapshotEntity.keyOf(userId, deviceId),
            userId = userId,
            deviceProfileId = deviceId,
            manufacturer = hw.manufacturer,
            model = hw.model,
            sdkInt = hw.sdkInt,
            densityDpi = lv.display.densityDpi,
            density = lv.display.density,
            smallestWidthDp = lv.display.smallestWidthDp,
            widthPx = lv.display.widthPx,
            heightPx = lv.display.heightPx,
            refreshHz = lv.display.refreshHz,
            totalRamMb = lv.ram.totalMb,
            availRamMb = lv.ram.availMb,
            totalStorageGb = lv.totalStorageGb.value,
            freeStorageGb = lv.freeStorageGb.value,
            thermalStatus = lv.thermal.status,
            chipsetSummary = hw.cpu.chipset.marketingName ?: hw.cpu.chipset.rawCode ?: hw.cpu.primaryAbi,
            gpuSummary = hw.gpu.renderer.value ?: hw.gpu.glEsDeclared.value ?: "Unavailable",
            networkTransport = lv.network.transportLabel,
            detectedCount = validation.detectedCount,
            estimatedCount = validation.estimatedCount,
            unavailableCount = validation.unsupportedCount + validation.restrictedCount,
            failedCount = validation.failedCount,
            validationPassed = validation.passed,
            jankPercent = frameStats?.jankPercent,
            scannedAtMs = scannedAtMs
        )
        withContext(Dispatchers.IO) {
            dao.upsertDeviceScanSnapshot(entity)
        }
    }

    fun onTouchSamples(timesMs: List<Long>) {
        val hz = TouchRate.estimateHz(timesMs)
        val n = timesMs.size
        _uiState.update { state ->
            val updated = state.copy(
                touchHz = hz ?: state.touchHz,
                touchSamplesCount = n,
                touchStatusText = if (hz != null) {
                    "Estimated ~$hz Hz ($n samples)"
                } else {
                    "Need more samples ($n) — swipe briskly for 1-2 seconds"
                }
            )
            recomputeDerived(updated)
        }
    }

    fun selectGame(gameProfile: GameProfile) {
        store.setGame(gameProfile, userId)
        _uiState.update { state -> recomputeDerived(state.copy(game = gameProfile)) }
        if (!isGuest) {
            viewModelScope.launch { syncCloudNow(silent = true) }
        }
    }

    /**
     * Switches between automated system presets (Aggressive Drag / Balanced / Precision Control).
     * Creates a new clean version without deleting any prior calibration history.
     */
    fun selectPlayStyle(playStyle: PlayStyle) {
        val targetStyle = if (playStyle == PlayStyle.CUSTOM_TUNED) PlayStyle.BALANCED else playStyle
        store.setStyle(targetStyle, userId)
        _uiState.update { state ->
            recomputeDerived(state.copy(style = targetStyle))
        }
        viewModelScope.launch {
            val st = _uiState.value
            if (st.isSensitivityUnlocked) {
                val lv = st.live ?: return@launch
                val rec = computeRecommendation(lv, st.frameStats, targetStyle, st.game, st.selectedWeapons, null)
                val existing = withContext(Dispatchers.IO) { dao.getVersions(userId, st.deviceProfileId) }
                val nextNum = (existing.maxOfOrNull { it.versionNumber } ?: 0) + 1
                val now = System.currentTimeMillis()
                val versionEntity = SensitivityVersionEntity(
                    versionId = "v_${nextNum}_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}",
                    userId = userId,
                    deviceProfileId = st.deviceProfileId,
                    versionNumber = nextNum,
                    presetName = targetStyle.label,
                    selectedWeaponIdsCsv = st.selectedWeaponIds.joinToString(","),
                    feedbackIdsCsv = "",
                    summaryNote = "Switched automated preset to ${targetStyle.label}.",
                    conflictNote = null,
                    statusLabel = "Preset Selected",
                    general = rec.values[Scope.GENERAL],
                    redDot = rec.values[Scope.RED_DOT],
                    scope2x = rec.values[Scope.SCOPE_2X],
                    scope4x = rec.values[Scope.SCOPE_4X],
                    sniperScope = rec.values[Scope.SNIPER_SCOPE],
                    freeLook = rec.values[Scope.FREE_LOOK],
                    dpi = lv.display.densityDpi,
                    refreshHz = lv.display.refreshHz,
                    isActive = true,
                    createdAtMs = now
                )
                withContext(Dispatchers.IO) { dao.activateNewVersion(versionEntity) }
                persistDeviceSnapshotToRoom()
                recordHistorySnapshot("Preset: ${targetStyle.label}")
                if (!isGuest) syncCloudNow(silent = true)
            }
        }
    }

    /**
     * Multi-weapon selection supporting 1, multiple, or ALL 9 weapons independently (PART 3).
     */
    fun toggleWeaponSelection(weapon: WeaponPreset) {
        val current = _uiState.value.selectedWeaponIds
        val next = if (weapon.id in current) {
            if (current.size > 1) current - weapon.id else current
        } else {
            current + weapon.id
        }
        val nextFocused = if (weapon.id in next) {
            weapon
        } else {
            val prevFocus = _uiState.value.focusedWeapon
            WeaponPresets.all.firstOrNull { it.id == prevFocus.id && it.id in next }
                ?: WeaponPresets.all.firstOrNull { it.id in next }
                ?: _uiState.value.focusedWeapon
        }
        store.setSelectedWeaponIds(next, userId)
        _uiState.update { state ->
            val updated = state.copy(
                selectedWeaponIds = next,
                focusedWeapon = nextFocused,
                weaponAdjustedSensi = null,
                weaponFeedbackOutcome = null
            )
            recomputeDerived(updated)
        }
    }

    fun selectAllWeapons() {
        val allIds = WeaponPresets.all.map { it.id }.toSet()
        store.setSelectedWeaponIds(allIds, userId)
        _uiState.update { state ->
            val focused = if (state.focusedWeapon.id in allIds) state.focusedWeapon
            else WeaponPresets.all.first()
            val updated = state.copy(
                selectedWeaponIds = allIds,
                focusedWeapon = focused,
                weaponAdjustedSensi = null,
                weaponFeedbackOutcome = null
            )
            recomputeDerived(updated)
        }
    }

    fun saveGripSurvey(answers: com.example.engine.GripSurveyAnswers) {
        store.setGripSurvey(answers, userId)
        _uiState.update { state ->
            recomputeDerived(state.copy(gripSurvey = answers))
        }
        if (!isGuest) {
            viewModelScope.launch { syncCloudNow(silent = true) }
        }
    }

    fun focusWeapon(weapon: WeaponPreset) {
        val selected = _uiState.value.selectedWeaponIds
        if (weapon.id !in selected) return
        _uiState.update { state ->
            val updated = state.copy(
                focusedWeapon = weapon,
                weaponAdjustedSensi = null,
                weaponFeedbackOutcome = null
            )
            recomputeDerived(updated)
        }
    }

    // -------- Multi-Select Gameplay Feedback (PART 11) --------
    fun toggleFeedbackProblem(problem: GameplayProblem) {
        _uiState.update { state ->
            val current = state.selectedFeedbackProblems
            val next = if (problem in current) current - problem else current + problem
            state.copy(
                selectedFeedbackProblems = next,
                feedbackErrorMessage = null
            )
        }
    }

    fun openWeaponFeedbackDrawer() {
        _uiState.update { it.copy(weaponFeedbackDrawerOpen = true) }
    }

    fun closeWeaponFeedbackDrawer() {
        _uiState.update { it.copy(weaponFeedbackDrawerOpen = false) }
    }

    fun toggleWeaponFeedbackDrawer() {
        _uiState.update { it.copy(weaponFeedbackDrawerOpen = !it.weaponFeedbackDrawerOpen) }
    }

    fun applyWeaponFeedback() {
        _uiState.update { state ->
            val rebuilt = recomputeDerived(state)
            rebuilt.copy(weaponFeedbackDrawerOpen = false)
        }
    }

    fun toggleWeaponFeedbackProblem(problem: GameplayProblem) {
        _uiState.update { state ->
            val current = state.weaponFeedbackProblems
            val next = if (problem in current) current - problem else current + problem
            store.setWeaponFeedback(next.map { it.name }.toSet(), userId)
            val updated = state.copy(
                weaponFeedbackProblems = next,
                weaponFeedbackOutcome = null,
                weaponAdjustedSensi = null,
                weaponFeedbackDrawerOpen = true
            )
            recomputeDerived(updated)
        }
    }

    fun clearWeaponFeedback() {
        store.setWeaponFeedback(emptySet(), userId)
        _uiState.update { state ->
            val cleared = state.copy(
                weaponFeedbackProblems = emptySet(),
                weaponFeedbackOutcome = null,
                weaponAdjustedSensi = null,
                weaponFeedbackDrawerOpen = false
            )
            recomputeDerived(cleared)
        }
    }

    fun clearFeedbackSelection() {
        _uiState.update { it.copy(selectedFeedbackProblems = emptySet(), feedbackErrorMessage = null) }
    }

    /**
     * Automatic Adaptive Sensitivity Recalibration ("Reset & Generate New Sensitivity") — PART 12.
     * - Prevents empty submission.
     * - Interprets selected feedback, prior calibration, device telemetry & selected weapons.
     * - Persists a NEW non-destructive version (v2, v3...) keeping all previous versions intact.
     */
    fun resetAndGenerateNewSensitivity(): Boolean {
        val st = _uiState.value
        if (!st.isSensitivityUnlocked || st.recommendation == null) {
            _uiState.update { it.copy(feedbackErrorMessage = "Complete a device scan first to calibrate sensitivity.") }
            return false
        }
        val selected = st.selectedFeedbackProblems
        if (selected.isEmpty()) {
            _uiState.update {
                it.copy(feedbackErrorMessage = "Please select at least one gameplay problem you experienced before resetting.")
            }
            return false
        }

        val currentValues = st.recommendation.values
        val prevVerNum = st.activeVersion?.versionNumber ?: st.versions.maxOfOrNull { it.versionNumber } ?: 1
        val priorFeedbackSets = st.versions
            .mapNotNull { ver ->
                val items = ver.feedbackIdsCsv.split(',')
                    .mapNotNull { id -> GameplayProblem.values().firstOrNull { it.name == id.trim() } }
                    .toSet()
                items.takeIf { it.isNotEmpty() }
            }

        val outcome = AdaptiveFeedbackEngine.recalibrate(
            RecalibrationInput(
                selectedProblems = selected,
                previousValues = currentValues,
                systemBaseline = st.recommendation.systemBaseline,
                activeStyle = st.style,
                selectedWeapons = st.selectedWeapons,
                dpi = st.live?.display?.densityDpi,
                refreshHz = st.live?.display?.refreshHz,
                previousVersionNumber = prevVerNum,
                priorHistoryFeedbackSets = priorFeedbackSets,
                limits = st.game.limits
            )
        )

        store.setStyle(PlayStyle.CUSTOM_TUNED, userId)
        val now = System.currentTimeMillis()
        val lv = st.live
        val versionEntity = SensitivityVersionEntity(
            versionId = "v_${outcome.nextVersionNumber}_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}",
            userId = userId,
            deviceProfileId = st.deviceProfileId,
            versionNumber = outcome.nextVersionNumber,
            presetName = PlayStyle.CUSTOM_TUNED.label,
            selectedWeaponIdsCsv = st.selectedWeaponIds.joinToString(","),
            feedbackIdsCsv = selected.joinToString(",") { it.name },
            summaryNote = outcome.interpretationSummary,
            conflictNote = outcome.conflictResolvedNote,
            statusLabel = outcome.statusLabel,
            general = outcome.nextValues[Scope.GENERAL],
            redDot = outcome.nextValues[Scope.RED_DOT],
            scope2x = outcome.nextValues[Scope.SCOPE_2X],
            scope4x = outcome.nextValues[Scope.SCOPE_4X],
            sniperScope = outcome.nextValues[Scope.SNIPER_SCOPE],
            freeLook = outcome.nextValues[Scope.FREE_LOOK],
            dpi = lv?.display?.densityDpi ?: 420,
            refreshHz = lv?.display?.refreshHz ?: 60f,
            isActive = true,
            createdAtMs = now
        )

        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    style = PlayStyle.CUSTOM_TUNED,
                    selectedFeedbackProblems = emptySet(),
                    feedbackErrorMessage = null,
                    lastRecalibrationOutcome = outcome,
                    versions = listOf(versionEntity) + state.versions.map { it.copy(isActive = false) }
                )
            )
        }

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                dao.activateNewVersion(versionEntity)
            }
            persistDeviceSnapshotToRoom()
            recordHistorySnapshot("Adaptive v${outcome.nextVersionNumber}")
            if (!isGuest) {
                syncCloudNow(silent = true)
            }
        }
        return true
    }

    fun saveDpiBaseline() {
        val state = _uiState.value
        val d = state.live?.display ?: return
        val snap = DpiSnapshot(
            dpi = d.densityDpi,
            widthPx = d.widthPx,
            heightPx = d.heightPx,
            refreshHz = d.refreshHz,
            values = state.recommendation?.values,
            savedAtMs = System.currentTimeMillis(),
            smallestWidthDp = d.smallestWidthDp,
            density = d.density
        )
        store.setDpiBaseline(snap, userId)
        _uiState.update { recomputeDerived(it.copy(dpiBaseline = snap, dpiChangeNotice = null)) }
    }

    fun clearDpiBaseline() {
        store.setDpiBaseline(null, userId)
        _uiState.update { recomputeDerived(it.copy(dpiBaseline = null, dpiComparison = null, dpiChangeNotice = null)) }
    }

    fun dismissDpiChangeNotice() {
        _uiState.update { it.copy(dpiChangeNotice = null) }
    }

    fun clearScanWarning() {
        _uiState.update { it.copy(scanWarning = null) }
    }

    fun syncCloudNow(silent: Boolean = false) {
        if (isGuest) {
            if (!silent) {
                _uiState.update {
                    it.copy(syncStatus = CloudSyncStatus(isSyncing = false, message = "Guest mode — saved locally on device"))
                }
            }
            return
        }
        viewModelScope.launch {
            val st = _uiState.value
            val deviceId = st.deviceProfileId
            if (!cloudSync.isNetworkOnline()) {
                if (!silent) {
                    _uiState.update {
                        it.copy(syncStatus = it.syncStatus.copy(isSyncing = false, message = "Offline — saved locally", isError = false))
                    }
                }
                return@launch
            }
            _uiState.update { it.copy(syncStatus = it.syncStatus.copy(isSyncing = true, message = if (silent) null else "Syncing with cloud…", isError = false)) }

            val pushRes = cloudSync.pushPendingForDevice(userId, deviceId)
            val pullRes = cloudSync.pullDeviceDataIntoRoom(userId, deviceId)
            val acctRes = cloudSync.syncAccountMetadata(
                userId = userId,
                email = userEmail,
                displayName = userDisplayName,
                preferredGameId = st.game.id,
                lastBackupDeviceId = deviceId
            )

            val err = pushRes.exceptionOrNull() ?: pullRes.exceptionOrNull() ?: acctRes.exceptionOrNull()
            _uiState.update {
                it.copy(
                    syncStatus = if (err != null) {
                        CloudSyncStatus(
                            isSyncing = false,
                            lastSyncedAtMs = it.syncStatus.lastSyncedAtMs,
                            message = err.message ?: "Cloud sync unavailable",
                            isError = true
                        )
                    } else {
                        CloudSyncStatus(
                            isSyncing = false,
                            lastSyncedAtMs = System.currentTimeMillis(),
                            message = if (silent) null else "Cloud backup up to date",
                            isError = false
                        )
                    }
                )
            }
        }
    }

    private suspend fun checkReinstallDeviceMatchAndSync() {
        if (isGuest || !cloudSync.isNetworkOnline()) return
        val currentId = _uiState.value.deviceProfileId
        if (!identityManager.isReinstallMatchPromptHandled()) {
            val cloudDevices = cloudSync.fetchUserDevices(userId).getOrNull().orEmpty()
            val candidate = cloudDevices.firstOrNull { dev ->
                dev.deviceProfileId != currentId &&
                    dev.manufacturer.equals(identityManager.manufacturer, ignoreCase = true) &&
                    dev.model.equals(identityManager.model, ignoreCase = true)
            }
            if (candidate != null) {
                _uiState.update {
                    it.copy(reinstallMatchCandidate = ReinstallDeviceMatchCandidate(candidate, currentId))
                }
                return
            } else {
                identityManager.markReinstallMatchPromptHandled()
            }
        }
        syncCloudNow(silent = true)
    }

    fun resolveReinstallDeviceMatch(restoreExisting: Boolean) {
        val candidate = _uiState.value.reinstallMatchCandidate ?: return
        if (restoreExisting) {
            val restoredId = candidate.cloudDevice.deviceProfileId
            identityManager.adoptDeviceProfileId(restoredId)
            _uiState.update {
                it.copy(
                    deviceProfileId = restoredId,
                    reinstallMatchCandidate = null
                )
            }
            startRoomObservers(restoredId)
            viewModelScope.launch {
                cloudSync.pullDeviceDataIntoRoom(userId, restoredId)
                syncCloudNow(silent = false)
            }
        } else {
            identityManager.markReinstallMatchPromptHandled()
            _uiState.update { it.copy(reinstallMatchCandidate = null) }
            viewModelScope.launch {
                if (_uiState.value.isSensitivityUnlocked) {
                    persistDeviceSnapshotToRoom()
                }
                syncCloudNow(silent = true)
            }
        }
    }

    private suspend fun persistDeviceSnapshotToRoom() {
        val st = _uiState.value
        val hw = st.hardware ?: return
        val lv = st.live ?: return
        val deviceId = st.deviceProfileId
        val existing = dao.getDeviceProfile(userId, deviceId)
        val now = System.currentTimeMillis()
        val entity = DeviceProfileEntity(
            deviceProfileId = deviceId,
            userId = userId,
            manufacturer = hw.manufacturer.ifBlank { "Unknown" }.take(80),
            model = hw.model.ifBlank { "Android" }.take(100),
            widthPx = lv.display.widthPx.coerceIn(100, 10000),
            heightPx = lv.display.heightPx.coerceIn(100, 10000),
            densityDpi = lv.display.densityDpi.coerceIn(50, 1200),
            smallestWidthDp = lv.display.smallestWidthDp.coerceIn(100, 2000),
            refreshHz = lv.display.refreshHz.coerceIn(1f, 500f),
            selectedStyle = st.style.name,
            selectedProfileName = st.activeVersion?.let { "v${it.versionNumber}" },
            feedbackOffsets = "",
            clientVersion = (existing?.clientVersion ?: 0L) + 1L,
            clientUpdatedAtMs = now,
            pendingSync = !isGuest
        )
        dao.upsertDeviceProfile(entity)
    }

    private suspend fun recordHistorySnapshot(reason: String) {
        val st = _uiState.value
        val d = st.live?.display ?: return
        val vals = st.recommendation?.values ?: return
        val now = System.currentTimeMillis()
        val hid = "h_${now}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
        dao.upsertHistory(
            SensitivityHistoryEntity(
                historyId = hid,
                userId = userId,
                deviceProfileId = st.deviceProfileId,
                reason = reason.take(40),
                dpi = d.densityDpi.coerceIn(50, 1200),
                smallestWidthDp = d.smallestWidthDp.coerceIn(100, 2000),
                refreshHz = d.refreshHz.coerceIn(1f, 500f),
                styleName = st.style.label.take(40),
                general = vals[Scope.GENERAL],
                redDot = vals[Scope.RED_DOT],
                scope2x = vals[Scope.SCOPE_2X],
                scope4x = vals[Scope.SCOPE_4X],
                sniperScope = vals[Scope.SNIPER_SCOPE],
                freeLook = vals[Scope.FREE_LOOK],
                clientVersion = 1L,
                clientUpdatedAtMs = now,
                deleted = false,
                pendingSync = !isGuest
            )
        )
    }

    fun buildShareText(): String? {
        val state = _uiState.value
        if (!state.isSensitivityUnlocked) return null
        val hw = state.hardware ?: return null
        val lv = state.live ?: return null
        val rec = state.recommendation ?: return null
        val weaponSummary = if (state.selectedWeapons.size == WeaponPresets.all.size) {
            "All 9 Weapons"
        } else {
            state.selectedWeapons.joinToString(", ") { it.name }
        }
        return buildString {
            appendLine("SensiPro • ${hw.manufacturer} ${hw.model}")
            appendLine("Display: ${lv.display.widthPx}x${lv.display.heightPx} • ${lv.display.densityDpi} DPI • ${fmt("%.0f", lv.display.refreshHz)}Hz")
            appendLine("Weapons: $weaponSummary")
            appendLine("${state.game.label} • ${state.style.label} (v${state.activeVersion?.versionNumber ?: 1}, 0–200 Scale)")
            Scope.values().forEach { appendLine("${it.label}: ${rec.values[it]}/200") }
            appendLine()
            appendLine("---- JSON export ----")
            appendLine("{")
            appendLine("  \"device\": \"${hw.manufacturer} ${hw.model}\",")
            appendLine("  \"game\": \"${state.game.id}\",")
            appendLine("  \"style\": \"${state.style.name}\",")
            appendLine("  \"version\": ${state.activeVersion?.versionNumber ?: 1},")
            appendLine("  \"values\": {")
            val scopes = Scope.values()
            scopes.forEachIndexed { idx, sc ->
                val comma = if (idx < scopes.size - 1) "," else ""
                appendLine("    \"${sc.name}\": ${rec.values[sc]}$comma")
            }
            appendLine("  }")
            appendLine("}")
        }.trim()
    }

    private fun computeRecommendation(
        lv: LiveInfo?,
        frame: FrameStats?,
        style: PlayStyle,
        game: GameProfile,
        selectedWeapons: List<WeaponPreset>,
        activeAdaptiveVersion: SensitivityVersionEntity?,
        adaptiveFallbackOverride: SensiSet? = null
    ): Recommendation {
        val d = lv?.display
        val inputs = SensiInputs(
            dpi = d?.densityDpi,
            widthPx = d?.widthPx,
            heightPx = d?.heightPx,
            displayDensity = d?.density,
            availRamMb = lv?.ram?.availMb,
            totalRamMb = lv?.ram?.totalMb,
            lowMemory = lv?.ram?.lowMemory ?: false,
            refreshHz = d?.refreshHz,
            jankPercent = frame?.jankPercent,
            thermalStatus = lv?.thermal?.status ?: -1
        )
        val adaptiveSet: SensiSet? = when {
            style != PlayStyle.CUSTOM_TUNED -> null
            activeAdaptiveVersion != null -> SensiSet(
                mapOf(
                    Scope.GENERAL to activeAdaptiveVersion.general,
                    Scope.RED_DOT to activeAdaptiveVersion.redDot,
                    Scope.SCOPE_2X to activeAdaptiveVersion.scope2x,
                    Scope.SCOPE_4X to activeAdaptiveVersion.scope4x,
                    Scope.SNIPER_SCOPE to activeAdaptiveVersion.sniperScope,
                    Scope.FREE_LOOK to activeAdaptiveVersion.freeLook
                )
            )
            adaptiveFallbackOverride != null -> adaptiveFallbackOverride
            else -> null
        }

        val gripOffset = com.example.engine.GripBias.totalOffsetPoints(
            _uiState.value.gripSurvey
        )

        return SensiEngine.recommend(
            inputs = inputs,
            style = style,
            limits = game.limits,
            selectedWeapons = selectedWeapons,
            adaptiveOverride = adaptiveSet,
            cfg = config,
            gripOffsetPoints = gripOffset
        )
    }

    private fun recomputeDerived(state: SensiProUiState): SensiProUiState {
        val hw = state.hardware
        val lv = state.live
        val report = if (hw != null && lv != null) {
            Scoring.evaluate(
                ScoreInputs(
                    benchmarkCpuScore = state.bench?.score,
                    chipsetTierScore = hw.cpu.chipset.tierScore,
                    gpuEstimateScore = hw.gpu.estimate?.score,
                    totalRamMb = lv.ram.totalMb,
                    availRamMb = lv.ram.availMb,
                    lowMemory = lv.ram.lowMemory,
                    refreshHz = lv.display.refreshHz,
                    widthPx = lv.display.widthPx,
                    heightPx = lv.display.heightPx,
                    thermalStatus = lv.thermal.status,
                    batteryTempC = lv.battery.tempC.value,
                    powerSave = lv.power.powerSave.value,
                    jankPercent = state.frameStats?.jankPercent
                )
            )
        } else null

        val accuracy = DeviceScanner.buildAccuracyReport(
            hw = hw,
            lv = lv,
            touchHz = state.touchHz,
            hasFrameStats = state.frameStats != null,
            missingPermissions = state.permissionState?.missingOptionalNames.orEmpty()
        )

        val activeAdaptive = state.versions.firstOrNull { it.isActive }
        val fallbackAdaptiveOverride = if (activeAdaptive != null) {
            null
        } else if (state.style == PlayStyle.CUSTOM_TUNED && state.lastRecalibrationOutcome != null) {
            state.lastRecalibrationOutcome.nextValues
        } else null

        val rec = if (state.stage == CalibrationStage.SENSITIVITY_READY) {
            computeRecommendation(
                lv = lv,
                frame = state.frameStats,
                style = state.style,
                game = state.game,
                selectedWeapons = state.selectedWeapons,
                activeAdaptiveVersion = activeAdaptive,
                adaptiveFallbackOverride = fallbackAdaptiveOverride
            )
        } else {
            null
        }

        val baseline = state.dpiBaseline
        val comparison = if (baseline != null && lv != null) {
            val nowSnap = DpiSnapshot(
                dpi = lv.display.densityDpi,
                widthPx = lv.display.widthPx,
                heightPx = lv.display.heightPx,
                refreshHz = lv.display.refreshHz,
                values = rec?.values,
                savedAtMs = System.currentTimeMillis(),
                smallestWidthDp = lv.display.smallestWidthDp,
                density = lv.display.density
            )
            DpiCompare.compare(baseline, nowSnap)
        } else null

        val explanations = if (rec != null && state.stage == CalibrationStage.SENSITIVITY_READY) {
            val d = lv?.display
            val inputs = SensiInputs(
                dpi = d?.densityDpi,
                widthPx = d?.widthPx,
                heightPx = d?.heightPx,
                displayDensity = d?.density,
                availRamMb = lv?.ram?.availMb,
                totalRamMb = lv?.ram?.totalMb,
                lowMemory = lv?.ram?.lowMemory ?: false,
                refreshHz = d?.refreshHz,
                jankPercent = state.frameStats?.jankPercent,
                thermalStatus = lv?.thermal?.status ?: -1
            )
            val activeVer = state.versions.firstOrNull { it.isActive }
            val summary = activeVer?.let {
                com.example.engine.SensitivityVersionEntitySummary(
                    versionNumber = it.versionNumber,
                    statusLabel = it.statusLabel,
                    summaryNote = it.summaryNote,
                    conflictNote = it.conflictNote
                )
            }
            com.example.engine.ExplanationEngine.explain(
                recommendation = rec,
                inputs = inputs,
                style = state.style,
                selectedWeapons = state.selectedWeapons,
                activeVersion = summary
            )
        } else emptyList()

        val rebuiltSelectedWeapons: List<WeaponPreset> = state.selectedWeaponIds
            .mapNotNull { id -> WeaponPresets.all.firstOrNull { it.id == id } }
        val weaponsForFeedback: List<WeaponPreset> =
            rebuiltSelectedWeapons.ifEmpty { listOfNotNull(state.focusedWeapon) }

        val weaponOutcome: com.example.engine.WeaponFeedbackOutcome? =
            if (rec != null && state.weaponFeedbackProblems.isNotEmpty() && weaponsForFeedback.isNotEmpty()) {
                com.example.engine.WeaponFeedbackEngine.apply(
                    com.example.engine.WeaponFeedbackInput(
                        selectedProblems = state.weaponFeedbackProblems,
                        baseValues = rec.values,
                        selectedWeapons = weaponsForFeedback,
                        limits = state.game.limits
                    )
                )
            } else null

        val weaponAdjustedSensi: SensiSet? = weaponOutcome?.weaponAdjustedValues

        return state.copy(
            report = report,
            accuracyReport = accuracy,
            recommendation = rec,
            dpiComparison = comparison,
            explanations = explanations,
            weaponFeedbackOutcome = weaponOutcome,
            weaponAdjustedSensi = weaponAdjustedSensi
        )
    }

    class Factory(
        private val application: Application,
        private val userId: String,
        private val isGuest: Boolean,
        private val userEmail: String,
        private val userDisplayName: String
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SensiProViewModel(application, userId, isGuest, userEmail, userDisplayName) as T
        }
    }

    companion object {
        private const val SCAN_CACHE_TTL_MS = 24L * 60L * 60L * 1000L
    }
}
