package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceScanner
import com.example.data.ProfileStore
import com.example.engine.BenchResult
import com.example.engine.Calibration
import com.example.engine.CpuBenchmark
import com.example.engine.DpiCompare
import com.example.engine.DpiComparison
import com.example.engine.DpiSnapshot
import com.example.engine.Feel
import com.example.engine.FrameAnalyzer
import com.example.engine.FrameStats
import com.example.engine.GameProfile
import com.example.engine.ModelConfig
import com.example.engine.PlayStyle
import com.example.engine.ReadinessReport
import com.example.engine.Recommendation
import com.example.engine.Scope
import com.example.engine.Scoring
import com.example.engine.ScoreInputs
import com.example.engine.SensiEngine
import com.example.engine.SensiInputs
import com.example.engine.SensiSet
import com.example.engine.TouchRate
import com.example.model.HardwareInfo
import com.example.model.LiveInfo
import com.example.model.fmt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SensiProUiState(
    val hardware: HardwareInfo? = null,
    val live: LiveInfo? = null,
    val bench: BenchResult? = null,
    val benchNote: String? = null,
    val frameStats: FrameStats? = null,
    val touchHz: Int? = null,
    val touchSamplesCount: Int = 0,
    val touchStatusText: String = "এখনও টেস্ট করা হয়নি",
    val report: ReadinessReport? = null,
    val style: PlayStyle = PlayStyle.BALANCED,
    val game: GameProfile = com.example.engine.GameProfiles.FREE_FIRE,
    val recommendation: Recommendation = SensiEngine.recommend(
        SensiInputs(null, null, null, null, -1),
        PlayStyle.BALANCED,
        com.example.engine.GameProfiles.FREE_FIRE.limits,
        null,
        emptyMap()
    ),
    val customDraft: Map<Scope, Int> = emptyMap(),
    val savedProfiles: Map<String, SensiSet> = emptyMap(),
    val selectedProfileName: String? = null,
    val dpiBaseline: DpiSnapshot? = null,
    val dpiComparison: DpiComparison? = null,
    val busyMessage: String? = null,
    val isFrameProbeActive: Boolean = false,
    val scanWarning: String? = null
) {
    val isBusy: Boolean get() = busyMessage != null || isFrameProbeActive
}

class SensiProViewModel(application: Application) : AndroidViewModel(application) {
    private val store = ProfileStore(application)
    val config = ModelConfig()

    private val _uiState = MutableStateFlow(SensiProUiState())
    val uiState: StateFlow<SensiProUiState> = _uiState.asStateFlow()

    init {
        val style = store.style()
        val game = store.game()
        val profiles = store.profiles()
        val selectedProfile = store.selectedProfile()
        val rec = computeRecommendation(null, null, style, game, selectedProfile, profiles)
        _uiState.update {
            it.copy(
                style = style,
                game = game,
                savedProfiles = profiles,
                selectedProfileName = selectedProfile,
                dpiBaseline = store.dpiBaseline(),
                recommendation = rec,
                customDraft = Scope.values().associateWith { sc -> rec.values[sc] }
            )
        }
        scan(full = false)
    }

    fun onResumeRefresh() {
        val st = _uiState.value
        if (st.hardware != null && !st.isBusy) {
            scan(full = false)
        }
    }

    fun scan(full: Boolean) {
        val current = _uiState.value
        if (current.isBusy) return
        _uiState.update {
            it.copy(
                busyMessage = if (full) "বিস্তারিত স্ক্যান চলছে… (বেঞ্চমার্ক ১-২ সেকেন্ড)" else "লাইভ ডেটা পড়া হচ্ছে…",
                scanWarning = null
            )
        }
        viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val result = withContext(Dispatchers.IO) {
                val hw = try { DeviceScanner.scanHardware(ctx, force = full) } catch (_: Exception) { null }
                val lv = try { DeviceScanner.scanLive(ctx) } catch (_: Exception) { null }
                var bench: BenchResult? = null
                var benchNote: String? = null
                if (full && lv != null) {
                    if (lv.thermal.status >= 3) {
                        benchNote = "ফোন অনেক গরম — নিরাপত্তার জন্য বেঞ্চমার্ক স্কিপ করা হয়েছে"
                    } else {
                        bench = try { CpuBenchmark.run(Runtime.getRuntime().availableProcessors()) } catch (_: Exception) { null }
                        if (bench == null) benchNote = "বেঞ্চমার্ক শেষ করা যায়নি (ফোন খুব ধীর বা ত্রুটি)"
                    }
                }
                Triple(hw, lv, Pair(bench, benchNote))
            }
            val (hw, lv, benchPair) = result
            val warning = if (hw == null || lv == null) "কিছু তথ্য স্ক্যান করা যায়নি; আগের তথ্য দেখানো হচ্ছে" else null

            _uiState.update { state ->
                val nextHw = hw ?: state.hardware
                val nextLv = lv ?: state.live
                val nextBench = if (full) benchPair.first else state.bench
                val nextBenchNote = if (full) benchPair.second else state.benchNote
                val nextFrame = if (full) null else state.frameStats
                val startFrameProbe = full && lv != null
                recomputeDerived(
                    state.copy(
                        hardware = nextHw,
                        live = nextLv,
                        bench = nextBench,
                        benchNote = nextBenchNote,
                        frameStats = nextFrame,
                        busyMessage = if (startFrameProbe) "ফ্রেম স্থিরতা টেস্ট চলছে (৩ সেকেন্ড)…" else null,
                        isFrameProbeActive = startFrameProbe,
                        scanWarning = warning
                    )
                )
            }
        }
    }

    fun onFrameProbeFinished(stampsNs: List<Long>) {
        _uiState.update { state ->
            val refreshHz = state.live?.display?.refreshHz ?: 60f
            val stats = FrameAnalyzer.analyze(stampsNs, refreshHz)
            recomputeDerived(
                state.copy(
                    frameStats = stats,
                    isFrameProbeActive = false,
                    busyMessage = null
                )
            )
        }
    }

    fun onTouchSamples(timesMs: List<Long>) {
        val hz = TouchRate.estimateHz(timesMs)
        val n = timesMs.size
        _uiState.update { state ->
            state.copy(
                touchHz = hz ?: state.touchHz,
                touchSamplesCount = n,
                touchStatusText = if (hz != null) {
                    "আনুমানিক ~$hz Hz ($n নমুনা, ১ ms রেজোলিউশন)"
                } else {
                    "নমুনা কম ($n) — আরও কয়েকবার লম্বা করে ঘষো"
                }
            )
        }
    }

    fun selectGame(gameProfile: GameProfile) {
        store.setGame(gameProfile)
        _uiState.update { state ->
            recomputeDerived(state.copy(game = gameProfile))
        }
    }

    fun selectPlayStyle(playStyle: PlayStyle) {
        store.setStyle(playStyle)
        _uiState.update { state ->
            recomputeDerived(state.copy(style = playStyle))
        }
    }

    fun submitFeedback(scope: Scope, feel: Feel) {
        val style = _uiState.value.style
        val cur = store.offsets(style).getValue(scope)
        val next = Calibration.update(cur, feel, config.feedbackStep, config.feedbackMaxOffset)
        store.setOffset(style, scope, next)
        _uiState.update { state ->
            recomputeDerived(state)
        }
    }

    fun resetFeedback() {
        val style = _uiState.value.style
        store.resetOffsets(style)
        _uiState.update { state ->
            recomputeDerived(state)
        }
    }

    fun adjustCustomDraft(scope: Scope, delta: Int) {
        _uiState.update { state ->
            val limits = state.game.limits
            val cur = state.customDraft[scope] ?: state.recommendation.values[scope]
            val updated = state.customDraft + (scope to limits.clamp(cur + delta))
            state.copy(customDraft = updated)
        }
    }

    fun copyRecommendedToDraft() {
        _uiState.update { state ->
            val updated = Scope.values().associateWith { state.recommendation.values[it] }
            state.copy(customDraft = updated)
        }
    }

    fun saveCustomProfile(rawName: String): String? {
        val draft = _uiState.value.customDraft
        val set = SensiSet(Scope.values().associateWith { draft[it] ?: 0 })
        val savedName = store.saveProfile(rawName, set) ?: return null
        store.setSelectedProfile(savedName)
        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    savedProfiles = store.profiles(),
                    selectedProfileName = savedName
                )
            )
        }
        return savedName
    }

    fun loadProfile(name: String) {
        val profiles = store.profiles()
        val set = profiles[name] ?: return
        store.setSelectedProfile(name)
        _uiState.update { state ->
            val limits = state.game.limits
            val updatedDraft = Scope.values().associateWith { limits.clamp(set[it]) }
            recomputeDerived(
                state.copy(
                    savedProfiles = profiles,
                    selectedProfileName = name,
                    customDraft = updatedDraft
                )
            )
        }
    }

    fun deleteProfile(name: String) {
        store.deleteProfile(name)
        _uiState.update { state ->
            recomputeDerived(
                state.copy(
                    savedProfiles = store.profiles(),
                    selectedProfileName = store.selectedProfile()
                )
            )
        }
    }

    fun saveDpiBaseline() {
        val state = _uiState.value
        val d = state.live?.display ?: return
        val snap = DpiSnapshot(
            dpi = d.densityDpi,
            widthPx = d.widthPx,
            heightPx = d.heightPx,
            refreshHz = d.refreshHz,
            values = state.recommendation.values,
            savedAtMs = System.currentTimeMillis()
        )
        store.setDpiBaseline(snap)
        _uiState.update { recomputeDerived(it.copy(dpiBaseline = snap)) }
    }

    fun clearDpiBaseline() {
        store.setDpiBaseline(null)
        _uiState.update { recomputeDerived(it.copy(dpiBaseline = null, dpiComparison = null)) }
    }

    fun clearScanWarning() {
        _uiState.update { it.copy(scanWarning = null) }
    }

    fun buildShareText(): String? {
        val state = _uiState.value
        val hw = state.hardware ?: return null
        val lv = state.live ?: return null
        val rec = state.recommendation
        return buildString {
            appendLine("SensiPro: ${hw.manufacturer} ${hw.model}")
            appendLine("Chipset: ${hw.cpu.chipset.marketingName ?: hw.cpu.chipset.rawCode ?: "N/A"}")
            appendLine("GPU: ${hw.gpu.renderer.value ?: "N/A"}")
            appendLine("DPI ${lv.display.densityDpi}, ${fmt("%.0f", lv.display.refreshHz)}Hz, RAM ${lv.ram.totalMb}MB")
            state.report?.overall?.let { appendLine("Readiness: ${it.score?.toString() ?: "N/A"} (${it.status.label})") }
            appendLine("${state.game.label} • ${state.style.label} (প্রস্তাবিত শুরুর পয়েন্ট)")
            Scope.values().forEach { appendLine("${it.label}: ${rec.values[it]}") }
        }.trim()
    }

    private fun computeRecommendation(
        lv: LiveInfo?,
        frame: FrameStats?,
        style: PlayStyle,
        game: GameProfile,
        selectedProfile: String?,
        profiles: Map<String, SensiSet>
    ): Recommendation {
        val d = lv?.display
        val inputs = SensiInputs(
            dpi = d?.densityDpi,
            inches = d?.inches?.value,
            refreshHz = d?.refreshHz,
            jankPercent = frame?.jankPercent,
            thermalStatus = lv?.thermal?.status ?: -1
        )
        val customBase = selectedProfile?.let { profiles[it] }
        return SensiEngine.recommend(inputs, style, game.limits, customBase, store.offsets(style), config)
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

        val rec = computeRecommendation(
            lv,
            state.frameStats,
            state.style,
            state.game,
            state.selectedProfileName,
            state.savedProfiles
        )

        val baseline = state.dpiBaseline
        val comparison = if (baseline != null && lv != null) {
            val nowSnap = DpiSnapshot(
                dpi = lv.display.densityDpi,
                widthPx = lv.display.widthPx,
                heightPx = lv.display.heightPx,
                refreshHz = lv.display.refreshHz,
                values = rec.values,
                savedAtMs = System.currentTimeMillis()
            )
            DpiCompare.compare(baseline, nowSnap)
        } else null

        val draft = if (state.customDraft.isEmpty()) {
            Scope.values().associateWith { rec.values[it] }
        } else {
            state.customDraft
        }

        return state.copy(
            report = report,
            recommendation = rec,
            dpiComparison = comparison,
            customDraft = draft
        )
    }
}
