package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.engine.ChipsetFamily
import com.example.engine.Scope
import com.example.engine.Scoring
import com.example.model.DensityState
import com.example.model.PressureLevel
import com.example.model.Severity
import com.example.model.Status
import com.example.model.fmt
import com.example.ui.components.FrameProbeBanner
import com.example.ui.components.ReadingRow
import com.example.ui.components.ScoreBarRow
import com.example.ui.components.TelemetryCard
import com.example.ui.components.TelemetryRow
import com.example.ui.components.TouchProbePad
import com.example.ui.components.severityColor
import com.example.ui.theme.CyberMint
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.WarnAmber
import com.example.viewmodel.SensiProUiState

@Composable
fun ScanDiagnosticsScreen(
    state: SensiProUiState,
    onFullScan: () -> Unit,
    onRefreshLive: () -> Unit,
    onFrameProbeFinished: (List<Long>) -> Unit,
    onTouchSamples: (List<Long>) -> Unit,
    onSaveDpiBaseline: () -> Unit,
    onClearDpiBaseline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val hw = state.hardware
    val lv = state.live

    fun openDisplaySettings() {
        try {
            context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(context, context.getString(R.string.error_settings_open), Toast.LENGTH_LONG).show()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onFullScan,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scan_full_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CyberMint,
                        contentColor = Color(0xFF002920)
                    ),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_full_scan))
                }
                OutlinedButton(
                    onClick = onRefreshLive,
                    enabled = !state.isBusy,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("scan_refresh_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_refresh_live), color = ElectricCyan)
                }
            }
        }

        if (state.busyMessage != null && !state.isFrameProbeActive) {
            item {
                Text(
                    text = state.busyMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = CyberMint,
                    modifier = Modifier.testTag("scan_busy_status")
                )
            }
        }

        if (state.isFrameProbeActive) {
            item {
                FrameProbeBanner(
                    isActive = true,
                    onFinished = onFrameProbeFinished
                )
            }
        }

        if (hw == null || lv == null) {
            item {
                TelemetryCard(
                    title = "স্ক্যান",
                    icon = Icons.Rounded.PhoneAndroid,
                    accentColor = severityColor(Severity.CRITICAL)
                ) {
                    Text(
                        text = if (state.isBusy) "ডিভাইস স্ক্যান চলছে…" else "ডিভাইস স্ক্যান করা যায়নি। 'রিফ্রেশ' চেপে আবার চেষ্টা করো।",
                        style = MaterialTheme.typography.bodyMedium,
                        color = severityColor(if (state.isBusy) Severity.UNKNOWN else Severity.CRITICAL)
                    )
                }
            }
            return@LazyColumn
        }

        // 8. Gaming Readiness (top spotlight)
        state.report?.let { rep ->
            item {
                TelemetryCard(
                    title = "৮. Gaming Readiness",
                    icon = Icons.Rounded.Assessment,
                    accentColor = CyberMint
                ) {
                    listOf(rep.cpu, rep.gpu, rep.ram, rep.display, rep.thermal, rep.overall).forEach { card ->
                        ScoreBarRow(card)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "পরামর্শ:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    rep.advice.forEach { adv ->
                        Text(
                            text = "• ${adv.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = severityColor(adv.severity),
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // 1. Device Overview
        item {
            TelemetryCard(
                title = "১. Device Overview",
                icon = Icons.Rounded.PhoneAndroid,
                accentColor = ElectricCyan
            ) {
                TelemetryRow("ফোন", "${hw.manufacturer} ${hw.model}", Status.AVAILABLE)
                TelemetryRow("Android", "${hw.androidVersion} (API ${hw.sdkInt})", Status.AVAILABLE)
                ReadingRow("Security patch", hw.securityPatch)
                ReadingRow("ফ্রি স্টোরেজ", lv.freeStorageGb) { fmt("%.1f GB", it) }
                lv.games.forEach { g ->
                    TelemetryRow(
                        label = g.profile.label,
                        value = if (g.installed) "ইনস্টল আছে ${g.version ?: ""}".trim() else "ইনস্টল পাওয়া যায়নি",
                        status = Status.AVAILABLE,
                        severity = if (g.installed) Severity.GOOD else Severity.UNKNOWN
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "গেম শনাক্ত হয় শুধু প্যাকেজ নাম দিয়ে (Android package visibility)। গেমের ভেতরের কিছু পড়া হয় না।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. Processor & GPU
        item {
            TelemetryCard(
                title = "২. Processor & GPU",
                icon = Icons.Rounded.DeveloperBoard,
                accentColor = CyberMint
            ) {
                val cs = hw.cpu.chipset
                val csName = cs.marketingName ?: cs.rawCode
                if (csName != null) {
                    TelemetryRow(
                        label = "Chipset",
                        value = csName,
                        status = if (cs.nameFromTable) Status.ESTIMATED else Status.AVAILABLE,
                        note = if (cs.nameFromTable) "SoC কোড থেকে নাম মেলানো হয়েছে (আনুমানিক)" else null
                    )
                } else {
                    TelemetryRow("Chipset", "Not available", Status.NOT_AVAILABLE, Severity.UNKNOWN)
                }
                TelemetryRow(
                    "পরিবার",
                    cs.family.label,
                    if (cs.family == ChipsetFamily.UNKNOWN) Status.NOT_AVAILABLE else Status.AVAILABLE
                )
                ReadingRow("SoC প্রস্তুতকারক", hw.cpu.socManufacturer)
                ReadingRow("SoC মডেল (Build.SOC_MODEL)", hw.cpu.socModel)
                ReadingRow("Hardware নাম", hw.cpu.hardwareName)
                TelemetryRow("ABI", "${hw.cpu.primaryAbi} (${if (hw.cpu.is64Bit) "64-bit" else "32-bit"})", Status.AVAILABLE)
                ReadingRow("মোট কোর", hw.cpu.totalCores)
                TelemetryRow("চালু কোর (availableProcessors)", hw.cpu.availableCores.toString(), Status.AVAILABLE)
                ReadingRow("কোর ক্লাস্টার", hw.cpu.clusters) { list -> list.joinToString("\n") { "${it.count}× ${it.name}" } }
                ReadingRow("CPU মিন ফ্রিকোয়েন্সি", hw.cpu.minFreqMhz) { "$it MHz" }
                ReadingRow("CPU ম্যাক্স ফ্রিকোয়েন্সি", hw.cpu.maxFreqMhz) { "$it MHz" }
                Text(
                    text = "কোর সংখ্যা একা পারফরম্যান্স বোঝায় না — তাই চিপসেট ও (সম্ভব হলে) বেঞ্চমার্ক আলাদা দেখানো হয়।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
                HorizontalDivider(color = OutlineSubtle, modifier = Modifier.padding(vertical = 6.dp))
                val g = hw.gpu
                ReadingRow("GPU vendor", g.vendor)
                ReadingRow("GPU renderer", g.renderer)
                ReadingRow("OpenGL ES (চলমান)", g.glVersion)
                ReadingRow("OpenGL ES (ঘোষিত)", g.glEsDeclared)
                ReadingRow("Vulkan", g.vulkan)
                ReadingRow("সর্বোচ্চ টেক্সচার", g.maxTextureSize) { "${it}px" }
                ReadingRow("GL extensions", g.extensionCount)
                if (g.capabilities.isNotEmpty()) {
                    TelemetryRow("ক্যাপাবিলিটি", g.capabilities.joinToString("\n"), Status.AVAILABLE)
                }
                val ge = g.estimate
                if (ge != null) {
                    TelemetryRow(
                        label = "GPU ক্লাস (নাম দেখে)",
                        value = if (ge.score != null) "${ge.family} ~${ge.score}/100" else ge.family,
                        status = Status.ESTIMATED,
                        note = ge.note
                    )
                }
                Text(
                    text = "GPU মডেল জানা আর গেম চলার সময় GPU কেমন চলছে — দুটো আলাদা। দ্বিতীয়টি Android অ্যাপকে মাপতে দেয় না।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        }

        // 3. RAM Analysis
        item {
            val r = lv.ram
            val ramSev = if (r.usedPercent >= 85) Severity.CRITICAL else if (r.usedPercent >= 70) Severity.WARNING else Severity.GOOD
            TelemetryCard(
                title = "৩. RAM Analysis",
                icon = Icons.Rounded.Memory,
                accentColor = ElectricCyan
            ) {
                TelemetryRow("মোট RAM", "${r.totalMb} MB", Status.AVAILABLE)
                TelemetryRow("ফাঁকা RAM", "${r.availMb} MB", Status.MEASURED)
                TelemetryRow(
                    "ব্যবহৃত RAM",
                    "${r.usedMb} MB (${r.usedPercent}%)",
                    Status.MEASURED,
                    ramSev,
                    "মোট − ফাঁকা; ফাঁকার মধ্যে ছাড়ানো যায় এমন ক্যাশও ধরা"
                )
                TelemetryRow(
                    "Low-memory",
                    if (r.lowMemory) "হ্যাঁ" else "না",
                    Status.AVAILABLE,
                    if (r.lowMemory) Severity.CRITICAL else Severity.GOOD
                )
                ReadingRow(
                    "Memory pressure",
                    r.pressure,
                    r.pressure.value?.let {
                        when (it) {
                            PressureLevel.NORMAL -> Severity.GOOD
                            PressureLevel.ELEVATED -> Severity.WARNING
                            else -> Severity.CRITICAL
                        }
                    }
                ) { it.label }
                TelemetryRow("Low-RAM ডিভাইস (Go)", if (r.isLowRamDevice) "হ্যাঁ" else "না", Status.AVAILABLE)
            }
        }

        // 4. DPI & Display + 4a. DPI Before / After
        item {
            val d = lv.display
            TelemetryCard(
                title = "৪. DPI & Display",
                icon = Icons.Rounded.DisplaySettings,
                accentColor = CyberMint
            ) {
                TelemetryRow("বর্তমান DPI (logical)", d.densityDpi.toString(), Status.AVAILABLE)
                ReadingRow("সিস্টেম ডিফল্ট DPI", d.factoryDensity)
                ReadingRow(
                    "DPI ওভাররাইড",
                    d.densityOverride,
                    when (d.densityState) {
                        DensityState.DIFFERS_FROM_DEFAULT -> Severity.WARNING
                        DensityState.MATCHES_DEFAULT -> Severity.GOOD
                        DensityState.UNKNOWN -> Severity.UNKNOWN
                    }
                )
                Text(
                    text = "Developer Options চালু থাকা মানে DPI বদলানো — এমন নয়, তাই সেটা দেখে কিছু বলা হয় না।",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                TelemetryRow(
                    "ফিজিক্যাল DPI (x/y)",
                    fmt("%.0f / %.0f", d.xdpi, d.ydpi),
                    if (d.xdpi > 50f) Status.AVAILABLE else Status.NOT_AVAILABLE
                )
                TelemetryRow("রেজোলিউশন", "${d.widthPx} x ${d.heightPx}", Status.AVAILABLE)
                ReadingRow("স্ক্রিন সাইজ", d.inches) { fmt("%.1f inch", it) }
                TelemetryRow("রিফ্রেশ রেট (এখন)", fmt("%.0f Hz", d.refreshHz), Status.MEASURED)
                d.currentMode?.let { TelemetryRow("বর্তমান মোড", it, Status.AVAILABLE) }
                if (d.supportedModes.isNotEmpty()) {
                    TelemetryRow("সাপোর্টেড মোড", d.supportedModes.joinToString("\n"), Status.AVAILABLE)
                }
                ReadingRow("রেজোলিউশন স্কেলিং", d.resolutionScale)
                TelemetryRow("Smallest width / Font scale", "${d.smallestWidthDp}dp / ${fmt("%.2f", d.fontScale)}", Status.AVAILABLE)

                Spacer(Modifier.height(10.dp))
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CompareArrows, contentDescription = null, tint = WarnAmber, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "৪ক. DPI Before / After",
                                style = MaterialTheme.typography.titleSmall,
                                color = WarnAmber
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        val before = state.dpiBaseline
                        val cmp = state.dpiComparison
                        if (before == null || cmp == null) {
                            Text(
                                text = "এখনও কোনো 'Before' সেভ করা নেই। এখনকার অবস্থা সেভ করো, তারপর Settings-এ গিয়ে নিজে DPI/Display size বদলাও, ফিরে এলে SensiPro নিজেই আবার পড়ে তুলনা দেখাবে। SensiPro কখনও সিস্টেম DPI নিজে বদলায় না।",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            TelemetryRow("আগের DPI", before.dpi.toString(), Status.AVAILABLE, note = "সেভ করা মান")
                            TelemetryRow("এখনকার DPI", d.densityDpi.toString(), Status.AVAILABLE)
                            TelemetryRow(
                                "পরিবর্তন",
                                if (cmp.dpiChanged) "${if (cmp.dpiDelta > 0) "+" else ""}${cmp.dpiDelta} (${cmp.dpiPercent}%)" else "বদলায়নি",
                                Status.AVAILABLE,
                                if (cmp.dpiChanged) Severity.WARNING else Severity.GOOD
                            )
                            TelemetryRow("আগের রেজোলিউশন / Hz", "${before.widthPx}x${before.heightPx} / ${fmt("%.0f", before.refreshHz)}Hz", Status.AVAILABLE)
                            TelemetryRow("এখনকার রেজোলিউশন / Hz", "${d.widthPx}x${d.heightPx} / ${fmt("%.0f", d.refreshHz)}Hz", Status.AVAILABLE)
                            val deltas = cmp.valueDeltas
                            if (deltas != null) {
                                Scope.values().forEach { sc ->
                                    val dv = deltas.getValue(sc)
                                    TelemetryRow(
                                        sc.label,
                                        "${before.values?.get(sc)} → ${state.recommendation.values[sc]}",
                                        Status.ESTIMATED,
                                        if (dv != 0) Severity.WARNING else null,
                                        if (dv != 0) "${if (dv > 0) "+" else ""}$dv" else null
                                    )
                                }
                                Text(
                                    text = "এগুলো প্রস্তাবিত শুরুর পয়েন্টের পার্থক্য, গেমের আসল ফলাফল নয়।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!cmp.anythingChanged) {
                                Text(
                                    text = "সেভ করার পর থেকে কিছু বদলায়নি।",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onSaveDpiBaseline,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dpi_save_baseline_button")
                        ) {
                            Text("এখনকার অবস্থা 'Before' হিসেবে সেভ করো")
                        }
                        if (before != null) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onClearDpiBaseline,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("dpi_clear_baseline_button")
                            ) {
                                Text("সেভ করা Before মুছে ফেলো")
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { openDisplaySettings() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dpi_open_display_settings_button")
                        ) {
                            Text("Display সেটিংস খোলো")
                        }
                    }
                }
            }
        }

        // 5. Touchscreen Information
        item {
            val t = hw.touch
            TelemetryCard(
                title = "৫. Touchscreen Information",
                icon = Icons.Rounded.TouchApp,
                accentColor = ElectricCyan
            ) {
                TelemetryRow("টাচস্ক্রিন", if (t.hasTouchscreen) "আছে" else "ঘোষিত নেই", Status.AVAILABLE)
                ReadingRow("মাল্টিটাচ", t.multitouch)
                t.devices.forEach { dev ->
                    val detail = buildString {
                        append(dev.name)
                        if (dev.xMax != null && dev.yMax != null) append("\nটাচ রেঞ্জ ${fmt("%.0f", dev.xMax)} x ${fmt("%.0f", dev.yMax)}")
                        append("\nPressure: ${if (dev.hasPressure) "হ্যাঁ" else "না"}, Size: ${if (dev.hasSize) "হ্যাঁ" else "না"}")
                    }
                    TelemetryRow("ইনপুট ডিভাইস", detail, Status.AVAILABLE)
                }
                if (state.touchHz != null) {
                    TelemetryRow("টাচ স্যাম্পলিং রেট", "~${state.touchHz} Hz", Status.ESTIMATED, note = "টেস্ট প্যাড থেকে আনুমানিক")
                } else {
                    ReadingRow("টাচ স্যাম্পলিং রেট", t.samplingRateHz)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "টাচ রেট টেস্ট প্যাড (ঐচ্ছিক):",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                TouchProbePad(
                    statusText = state.touchStatusText,
                    onSamplesCollected = onTouchSamples
                )
            }
        }

        // 6. Live Performance
        item {
            TelemetryCard(
                title = "৬. Live Performance",
                icon = Icons.Rounded.Speed,
                accentColor = CyberMint
            ) {
                ReadingRow("CPU বর্তমান ফ্রিকোয়েন্সি", lv.cpuCurFreqMhz) { "$it MHz" }
                ReadingRow("CPU লোড", lv.cpuLoadPercent) { "$it%" }
                val b = state.bench
                if (b != null) {
                    TelemetryRow("CPU বেঞ্চমার্ক (১ থ্রেড)", fmt("%.0f Miter/s", b.singleMops), Status.MEASURED)
                    TelemetryRow("CPU বেঞ্চমার্ক (${b.threads} থ্রেড)", fmt("%.0f Miter/s", b.multiMops), Status.MEASURED)
                    TelemetryRow(
                        "বেঞ্চমার্ক স্কোর",
                        "${b.score}/100",
                        Status.MEASURED,
                        Scoring.severityOf(b.score),
                        "প্রোভিশনাল স্কেল • মোট ${b.durationMs} ms"
                    )
                } else {
                    TelemetryRow(
                        "CPU বেঞ্চমার্ক",
                        "চালানো হয়নি",
                        Status.NOT_AVAILABLE,
                        Severity.UNKNOWN,
                        state.benchNote ?: "'বিস্তারিত স্ক্যান' চাপলে একবার চলবে"
                    )
                }
                val f = state.frameStats
                if (f != null) {
                    TelemetryRow("ফ্রেম রেট (এই অ্যাপের টেস্ট)", fmt("%.0f fps", f.avgFps), Status.MEASURED)
                    TelemetryRow(
                        "ফ্রেম স্থিরতা",
                        fmt("%.0f%% ধীর ফ্রেম", f.jankPercent),
                        Status.MEASURED,
                        if (f.jankPercent >= 20) Severity.CRITICAL else if (f.jankPercent >= 10) Severity.WARNING else Severity.GOOD,
                        "99% ফ্রেম ≤ ${fmt("%.1f", f.p99FrameMs)} ms"
                    )
                    Text(
                        text = "এটা SensiPro-র নিজের অ্যানিমেশনের রেন্ডারিং; Free Fire-এর আসল FPS নয়।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    TelemetryRow("ফ্রেম স্থিরতা", "টেস্ট চালানো হয়নি", Status.NOT_AVAILABLE, Severity.UNKNOWN)
                }
            }
        }

        // 7. Battery & Thermal
        item {
            val bt = lv.battery
            val th = lv.thermal
            val thermalSev = when {
                th.status < 0 -> Severity.UNKNOWN
                th.status <= 1 -> Severity.GOOD
                th.status == 2 -> Severity.WARNING
                else -> Severity.CRITICAL
            }
            TelemetryCard(
                title = "৭. Battery & Thermal",
                icon = Icons.Rounded.BatteryChargingFull,
                accentColor = WarnAmber
            ) {
                ReadingRow("চার্জ", bt.percent) { "$it%" }
                ReadingRow(
                    "ব্যাটারি তাপমাত্রা",
                    bt.tempC,
                    bt.tempC.value?.let { if (it >= 45f) Severity.CRITICAL else if (it >= 40f) Severity.WARNING else Severity.GOOD }
                ) { fmt("%.1f °C", it) }
                TelemetryRow(
                    "হেলথ",
                    bt.health,
                    if (bt.health == "Unknown") Status.NOT_AVAILABLE else Status.AVAILABLE
                )
                bt.charging?.let { TelemetryRow("চার্জিং", if (it) "হ্যাঁ" else "না", Status.AVAILABLE) }
                ReadingRow("চার্জ সাইকেল", bt.cycles)
                TelemetryRow(
                    "থার্মাল স্ট্যাটাস",
                    th.label,
                    if (th.status >= 0) Status.MEASURED else Status.NOT_SUPPORTED,
                    thermalSev,
                    if (th.status < 0) "Android 10+ দরকার" else if (th.status >= 3) "থ্রটলিং চলছে" else null
                )
                ReadingRow("থার্মাল হেডরুম", th.headroom) { fmt("%.2f", it) }
                ReadingRow(
                    "ব্যাটারি সেভার",
                    lv.power.powerSave,
                    lv.power.powerSave.value?.let { if (it) Severity.WARNING else Severity.GOOD }
                ) { if (it) "চালু" else "বন্ধ" }
                ReadingRow("Sustained performance mode", lv.power.sustainedPerf) { if (it) "সাপোর্টেড" else "না" }
            }
        }
    }
}
