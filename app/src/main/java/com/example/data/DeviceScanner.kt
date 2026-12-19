package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import com.example.engine.ChipsetClassifier
import com.example.engine.CpuInfoParser
import com.example.engine.DensityCheck
import com.example.engine.GameProfiles
import com.example.engine.GpuClassifier
import com.example.engine.MemoryPressure
import com.example.model.BatteryInfo
import com.example.model.CpuCluster
import com.example.model.CpuHardware
import com.example.model.DensityState
import com.example.model.DeviceAccuracyReport
import com.example.model.DisplayInfo
import com.example.model.GameInstall
import com.example.model.GpuHardware
import com.example.model.HardwareInfo
import com.example.model.LiveInfo
import com.example.model.NetworkTelemetry
import com.example.model.PowerInfo
import com.example.model.RamInfo
import com.example.model.Reading
import com.example.model.ThermalInfo
import com.example.model.TouchDevice
import com.example.model.TouchHardware
import com.example.model.fmt
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Read-only hardware and live telemetry scanner using official Android APIs.
 * Never fabricates unsupported OS-blocked telemetry.
 */
object DeviceScanner {
    private const val MB = 1024L * 1024L
    private const val GB = 1024.0 * 1024.0 * 1024.0

    @Volatile
    private var cachedHardware: HardwareInfo? = null

    @Volatile
    private var cachedFactoryDensity: Reading<Int>? = null

    fun scanHardware(context: Context, force: Boolean = false): HardwareInfo {
        val cached = cachedHardware
        if (cached != null && !force) return cached
        val app = context.applicationContext
        val hw = HardwareInfo(
            manufacturer = (Build.MANUFACTURER ?: "Unknown").replaceFirstChar { it.uppercase() },
            model = Build.MODEL ?: "Android",
            androidVersion = Build.VERSION.RELEASE ?: "",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = if (!Build.VERSION.SECURITY_PATCH.isNullOrBlank())
                Reading.available(Build.VERSION.SECURITY_PATCH) else Reading.missing(),
            cpu = scanCpu(),
            gpu = try { scanGpu(app) } catch (e: Exception) { emptyGpu("Scan failed: ${e.javaClass.simpleName}") },
            touch = try { scanTouch(app) } catch (_: Exception) { emptyTouch() }
        )
        cachedHardware = hw
        return hw
    }

    private fun readText(path: String): String? = try {
        File(path).readText()
    } catch (_: Exception) {
        null
    }

    private fun readInt(path: String): Int? = readText(path)?.trim()?.toIntOrNull()

    private fun cleanBuild(s: String?): String? {
        val t = s?.trim()
        return if (t.isNullOrEmpty() || t.equals("unknown", true)) null else t
    }

    private fun scanCpu(): CpuHardware {
        val socMfr = if (Build.VERSION.SDK_INT >= 31) cleanBuild(Build.SOC_MANUFACTURER) else null
        val socModel = if (Build.VERSION.SDK_INT >= 31) cleanBuild(Build.SOC_MODEL) else null
        val parsed = readText("/proc/cpuinfo")?.let { CpuInfoParser.parse(it) }
        val hardwareName = parsed?.hardware ?: cleanBuild(Build.HARDWARE)
        val chipset = ChipsetClassifier.classify(socMfr, socModel, hardwareName)
        val possible = CpuInfoParser.parseCpuRange(readText("/sys/devices/system/cpu/possible"))
        val avail = Runtime.getRuntime().availableProcessors()
        val total: Reading<Int> = if (possible != null) Reading.available(possible)
        else Reading.estimated(avail, "Derived from availableProcessors()")
        val clusters: Reading<List<CpuCluster>> =
            if (parsed != null && parsed.coreParts.isNotEmpty())
                Reading.available(CpuInfoParser.clusters(parsed.coreParts))
            else Reading.restricted("Core topology restricted on this OS build")
        val n = possible ?: avail
        val mins = (0 until n).mapNotNull { readInt("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_min_freq") }
        val maxs = (0 until n).mapNotNull { readInt("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq") }
        val freqNote = "Restricted by SELinux on Android 10+ for standard apps"
        return CpuHardware(
            socManufacturer = socMfr?.let { Reading.available(it) }
                ?: Reading.unsupported("Requires Android 12+ (API 31)"),
            socModel = socModel?.let { Reading.available(it) }
                ?: Reading.unsupported("Requires Android 12+ (API 31)"),
            chipset = chipset,
            hardwareName = hardwareName?.let { Reading.available(it) } ?: Reading.missing(),
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
            availableCores = avail,
            totalCores = total,
            clusters = clusters,
            minFreqMhz = if (mins.isNotEmpty()) Reading.available(mins.minOrNull()!! / 1000) else Reading.restricted(freqNote),
            maxFreqMhz = if (maxs.isNotEmpty()) Reading.available(maxs.maxOrNull()!! / 1000) else Reading.restricted(freqNote)
        )
    }

    private data class GlStrings(
        val vendor: String?,
        val renderer: String?,
        val version: String?,
        val extensions: String?,
        val maxTexture: Int?
    )

    private fun queryGl(): GlStrings? {
        var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
        var context: EGLContext = EGL14.EGL_NO_CONTEXT
        var surface: EGLSurface = EGL14.EGL_NO_SURFACE
        var initialized = false
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (display == EGL14.EGL_NO_DISPLAY) return null
            val ver = IntArray(2)
            if (!EGL14.eglInitialize(display, ver, 0, ver, 1)) return null
            initialized = true
            val cfgAttr = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_NONE
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val num = IntArray(1)
            if (!EGL14.eglChooseConfig(display, cfgAttr, 0, configs, 0, 1, num, 0) || num[0] == 0) return null
            val config = configs[0] ?: return null
            context = EGL14.eglCreateContext(
                display, config, EGL14.EGL_NO_CONTEXT,
                intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0
            )
            surface = EGL14.eglCreatePbufferSurface(
                display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0
            )
            if (context == EGL14.EGL_NO_CONTEXT || surface == EGL14.EGL_NO_SURFACE) return null
            if (!EGL14.eglMakeCurrent(display, surface, surface, context)) return null
            val tex = IntArray(1)
            GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, tex, 0)
            return GlStrings(
                GLES20.glGetString(GLES20.GL_VENDOR),
                GLES20.glGetString(GLES20.GL_RENDERER),
                GLES20.glGetString(GLES20.GL_VERSION),
                GLES20.glGetString(GLES20.GL_EXTENSIONS),
                if (tex[0] > 0) tex[0] else null
            )
        } catch (_: Exception) {
            return null
        } finally {
            try {
                if (display != EGL14.EGL_NO_DISPLAY) {
                    EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
                    if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
                    if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
                    if (initialized) EGL14.eglTerminate(display)
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun scanGpu(ctx: Context): GpuHardware {
        val gl = queryGl()
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val req = am.deviceConfigurationInfo.reqGlEsVersion
        val declared: Reading<String> = if (req > 0) Reading.available("${req ushr 16}.${req and 0xFFFF}")
        else Reading.missing()
        val pm = ctx.packageManager
        val vulkan: Reading<String> = when {
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x403000) -> Reading.available("1.3+")
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x402000) -> Reading.available("1.2")
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x401000) -> Reading.available("1.1")
            pm.hasSystemFeature(PackageManager.FEATURE_VULKAN_HARDWARE_VERSION, 0x400003) -> Reading.available("1.0")
            else -> Reading.unsupported("Vulkan hardware feature not declared")
        }
        val caps = mutableListOf<String>()
        declared.value?.let { caps += "OpenGL ES $it" }
        vulkan.value?.let { caps += "Vulkan $it" }
        val ext = gl?.extensions.orEmpty()
        if (ext.contains("astc", true)) caps += "ASTC texture compression"
        if (ext.contains("s3tc", true) || ext.contains("dxt", true)) caps += "S3TC/DXT texture compression"
        if (ext.contains("framebuffer_fetch", true)) caps += "Framebuffer fetch"
        if (gl == null) {
            return GpuHardware(
                vendor = Reading.missing("EGL context unavailable"),
                renderer = Reading.missing("EGL context unavailable"),
                glVersion = Reading.missing(),
                glEsDeclared = declared,
                vulkan = vulkan,
                maxTextureSize = Reading.missing(),
                extensionCount = Reading.missing(),
                capabilities = caps,
                estimate = null
            )
        }
        val renderer = gl.renderer?.takeIf { it.isNotBlank() }
        return GpuHardware(
            vendor = gl.vendor?.takeIf { it.isNotBlank() }?.let { Reading.available(it) } ?: Reading.missing(),
            renderer = renderer?.let { Reading.available(it) } ?: Reading.missing(),
            glVersion = gl.version?.takeIf { it.isNotBlank() }?.let { Reading.available(it) } ?: Reading.missing(),
            glEsDeclared = declared,
            vulkan = vulkan,
            maxTextureSize = gl.maxTexture?.let { Reading.available(it) } ?: Reading.missing(),
            extensionCount = if (ext.isNotBlank()) Reading.available(ext.trim().split(' ').size) else Reading.missing(),
            capabilities = caps,
            estimate = GpuClassifier.estimate(renderer)
        )
    }

    private fun emptyGpu(note: String) = GpuHardware(
        Reading.missing(note), Reading.missing(note), Reading.missing(), Reading.missing(),
        Reading.missing(), Reading.missing(), Reading.missing(), emptyList(), null
    )

    private fun scanTouch(ctx: Context): TouchHardware {
        val pm = ctx.packageManager
        val has = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        val level: Reading<String> = when {
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_JAZZHAND) ->
                Reading.available("Multitouch (5+ fingers independent)")
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT) ->
                Reading.available("Multitouch (2+ fingers independent)")
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH) ->
                Reading.available("Basic multitouch")
            has -> Reading.available("Single touch")
            else -> Reading.unsupported("Touchscreen feature not declared")
        }
        val devices = mutableListOf<TouchDevice>()
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (!d.supportsSource(InputDevice.SOURCE_TOUCHSCREEN)) continue
            val src = InputDevice.SOURCE_TOUCHSCREEN
            devices += TouchDevice(
                name = d.name ?: "touchscreen",
                xMax = d.getMotionRange(MotionEvent.AXIS_X, src)?.max,
                yMax = d.getMotionRange(MotionEvent.AXIS_Y, src)?.max,
                hasPressure = d.getMotionRange(MotionEvent.AXIS_PRESSURE, src) != null,
                hasSize = d.getMotionRange(MotionEvent.AXIS_SIZE, src) != null
            )
        }
        return TouchHardware(
            hasTouchscreen = has,
            multitouch = level,
            devices = devices,
            samplingRateHz = Reading.missing("Android provides no direct API; use Touch Probe Pad to estimate.")
        )
    }

    private fun emptyTouch() = TouchHardware(false, Reading.missing(), emptyList(), Reading.missing())

    fun scanLive(context: Context): LiveInfo {
        val app = context.applicationContext
        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        val cores = CpuInfoParser.parseCpuRange(readText("/sys/devices/system/cpu/possible"))
            ?: Runtime.getRuntime().availableProcessors()
        val cur = (0 until cores).mapNotNull { readInt("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq") }
        val storagePair = scanStorage()
        return LiveInfo(
            ram = scanRam(app),
            display = scanDisplay(app),
            battery = scanBattery(app),
            thermal = scanThermal(pm),
            power = scanPower(pm),
            network = scanNetwork(app),
            totalStorageGb = storagePair.first,
            freeStorageGb = storagePair.second,
            cpuCurFreqMhz = if (cur.isNotEmpty()) Reading.measured(cur.maxOrNull()!! / 1000, "Fastest active core frequency")
            else Reading.restricted("Restricted on Android 10+"),
            cpuLoadPercent = sampleCpuLoad(),
            games = scanGames(app.packageManager)
        )
    }

    fun scanNetwork(ctx: Context): NetworkTelemetry {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkTelemetry(
                isConnected = false,
                transportLabel = "Unavailable",
                isValidated = false,
                isMetered = false,
                downBandwidthMbps = Reading.missing("ConnectivityManager unavailable"),
                upBandwidthMbps = Reading.missing("ConnectivityManager unavailable"),
                note = "System connectivity service unavailable."
            )
        val active = cm.activeNetwork
        val caps = active?.let { cm.getNetworkCapabilities(it) }
        if (active == null || caps == null) {
            return NetworkTelemetry(
                isConnected = false,
                transportLabel = "Offline",
                isValidated = false,
                isMetered = false,
                downBandwidthMbps = Reading.missing("No active network"),
                upBandwidthMbps = Reading.missing("No active network"),
                note = "Offline — local calibration and Room storage remain fully functional."
            )
        }
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Connected"
        }
        val downKbps = caps.linkDownstreamBandwidthKbps
        val upKbps = caps.linkUpstreamBandwidthKbps
        val downReading = if (downKbps > 0) {
            Reading.estimated((downKbps / 1000).coerceAtLeast(1), "OS link capability estimate (not live speedtest)")
        } else {
            Reading.missing("Downstream link capability unavailable")
        }
        val upReading = if (upKbps > 0) {
            Reading.estimated((upKbps / 1000).coerceAtLeast(1), "OS link capability estimate (not live speedtest)")
        } else {
            Reading.missing("Upstream link capability unavailable")
        }
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val metered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        return NetworkTelemetry(
            isConnected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            transportLabel = transport,
            isValidated = validated,
            isMetered = metered,
            downBandwidthMbps = downReading,
            upBandwidthMbps = upReading,
            note = "In-game Free Fire ping ms requires connecting to Garena game servers and is not fabricated."
        )
    }

    private fun scanStorage(): Pair<Reading<Double>, Reading<Double>> = try {
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = Reading.available(stat.totalBytes / GB)
        val free = Reading.available(stat.availableBytes / GB)
        total to free
    } catch (_: Exception) {
        Reading.missing<Double>() to Reading.missing()
    }

    private fun sampleCpuLoad(): Reading<Int> {
        val a = readText("/proc/stat")?.let { CpuInfoParser.parseStat(it) }
            ?: return Reading.restricted("/proc/stat is blocked for apps on Android 8+")
        try {
            Thread.sleep(200)
        } catch (_: InterruptedException) {
            return Reading.missing()
        }
        val b = readText("/proc/stat")?.let { CpuInfoParser.parseStat(it) } ?: return Reading.missing()
        val p = CpuInfoParser.loadPercent(a, b)
        return if (p != null) Reading.measured(p, "200ms sample") else Reading.missing()
    }

    private fun scanRam(ctx: Context): RamInfo {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val total = mi.totalMem / MB
        val avail = mi.availMem / MB
        val used = (total - avail).coerceAtLeast(0)
        val pct = if (total > 0) (used * 100 / total).toInt() else 0
        val th = mi.threshold / MB
        val level = MemoryPressure.level(avail, th, mi.lowMemory)
        return RamInfo(
            totalMb = total,
            availMb = avail,
            usedMb = used,
            usedPercent = pct,
            lowMemory = mi.lowMemory,
            thresholdMb = th,
            isLowRamDevice = am.isLowRamDevice,
            pressure = if (level != null) Reading.estimated(level, "Available RAM vs OS low-memory threshold") else Reading.missing()
        )
    }

    private fun getProp(key: String): String? = try {
        val proc = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().use { it.readText() }.trim()
        proc.waitFor()
        if (out.isEmpty()) null else out
    } catch (_: Exception) {
        null
    }

    private fun factoryDensity(): Reading<Int> {
        cachedFactoryDensity?.let { return it }
        val v = DensityCheck.parseFactory(getProp("ro.sf.lcd_density"))
            ?: DensityCheck.parseFactory(getProp("ro.product.lcd_density"))
        val r: Reading<Int> = if (v != null) Reading.available(v) else Reading.missing("System default density property hidden")
        cachedFactoryDensity = r
        return r
    }

    @Suppress("DEPRECATION")
    private fun scanDisplay(ctx: Context): DisplayInfo {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        display?.getRealMetrics(metrics) ?: metrics.setTo(ctx.resources.displayMetrics)
        val logicalDpi = ctx.resources.configuration.densityDpi.let { if (it > 0) it else metrics.densityDpi }
        val displayDensity = if (metrics.density > 0f) metrics.density else (logicalDpi / 160f)
        val plausible = metrics.xdpi > 50f && metrics.ydpi > 50f
        val inches: Reading<Double> = if (plausible) {
            val w = metrics.widthPixels / metrics.xdpi.toDouble()
            val h = metrics.heightPixels / metrics.ydpi.toDouble()
            Reading.estimated(sqrt(w * w + h * h), "Estimated from xdpi/ydpi panel metrics")
        } else Reading.missing("xdpi/ydpi values unreliable")
        val factory = factoryDensity()
        val state = DensityCheck.evaluate(logicalDpi, factory.value)
        val override: Reading<String> = when (state) {
            DensityState.UNKNOWN -> Reading.missing("System factory DPI unavailable for comparison")
            DensityState.MATCHES_DEFAULT -> Reading.available("Matches factory default", "Current $logicalDpi = Default ${factory.value}")
            DensityState.DIFFERS_FROM_DEFAULT -> Reading.estimated(
                "Custom DPI / Display Size",
                "Current $logicalDpi vs Factory ${factory.value}"
            )
        }
        var modeStr: String? = null
        var scaleInfo: Reading<String> = Reading.missing()
        val modes = mutableListOf<String>()
        try {
            val m = display?.mode
            if (m != null) {
                modeStr = "${m.physicalWidth}x${m.physicalHeight} @ ${fmt("%.0f", m.refreshRate)}Hz"
                for (s in display.supportedModes) modes += "${s.physicalWidth}x${s.physicalHeight} @ ${fmt("%.0f", s.refreshRate)}Hz"
                val nativeMax = max(m.physicalWidth, m.physicalHeight)
                val nativeMin = min(m.physicalWidth, m.physicalHeight)
                val curMax = max(metrics.widthPixels, metrics.heightPixels)
                val curMin = min(metrics.widthPixels, metrics.heightPixels)
                scaleInfo = if (nativeMax.toLong() * nativeMin > curMax.toLong() * curMin)
                    Reading.available("Scaled: ${nativeMax}x$nativeMin -> ${curMax}x$curMin")
                else Reading.available("Native resolution")
            }
        } catch (_: Exception) {
            scaleInfo = Reading.missing()
        }
        return DisplayInfo(
            densityDpi = logicalDpi,
            density = displayDensity,
            factoryDensity = factory,
            densityOverride = override,
            densityState = state,
            xdpi = metrics.xdpi,
            ydpi = metrics.ydpi,
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels,
            inches = inches,
            refreshHz = display?.refreshRate ?: 60f,
            currentMode = modeStr,
            supportedModes = modes.distinct(),
            resolutionScale = scaleInfo,
            fontScale = ctx.resources.configuration.fontScale,
            smallestWidthDp = ctx.resources.configuration.smallestScreenWidthDp
        )
    }

    private fun scanBattery(ctx: Context): BatteryInfo {
        val b: Intent? = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (b == null) return BatteryInfo(Reading.missing(), Reading.missing(), "Unknown", null, Reading.missing())
        val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val pct: Reading<Int> = if (level >= 0 && scale > 0) Reading.available(level * 100 / scale) else Reading.missing()
        val tempRaw = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val temp: Reading<Float> = if (tempRaw != Int.MIN_VALUE && tempRaw != 0) Reading.available(tempRaw / 10f) else Reading.missing()
        val status = b.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = if (status == -1) null else
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val cycles: Reading<Int> = if (Build.VERSION.SDK_INT >= 34) {
            val c = b.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)
            if (c > 0) Reading.available(c) else Reading.missing("Cycle count not reported by vendor")
        } else Reading.unsupported("Requires Android 14+")
        return BatteryInfo(pct, temp, healthLabel(b.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)), charging, cycles)
    }

    private fun scanThermal(pm: PowerManager): ThermalInfo {
        val status = if (Build.VERSION.SDK_INT >= 29) {
            try { pm.currentThermalStatus } catch (_: Exception) { -1 }
        } else -1
        val headroom: Reading<Float> = if (Build.VERSION.SDK_INT >= 30) {
            try {
                val h = pm.getThermalHeadroom(10)
                if (h.isNaN()) Reading.unsupported("Thermal headroom unsupported")
                else Reading.measured(h, "1.0 = severe throttling threshold")
            } catch (_: Exception) {
                Reading.missing()
            }
        } else Reading.unsupported("Requires Android 11+")
        return ThermalInfo(status, thermalLabel(status), headroom)
    }

    private fun scanPower(pm: PowerManager): PowerInfo = PowerInfo(
        powerSave = try { Reading.available(pm.isPowerSaveMode) } catch (_: Exception) { Reading.missing() },
        sustainedPerf = try { Reading.available(pm.isSustainedPerformanceModeSupported) } catch (_: Exception) { Reading.unsupported() }
    )

    @Suppress("DEPRECATION")
    private fun scanGames(pm: PackageManager): List<GameInstall> = GameProfiles.all.map { gp ->
        try {
            val pi = if (Build.VERSION.SDK_INT >= 33)
                pm.getPackageInfo(gp.packageName, PackageManager.PackageInfoFlags.of(0L))
            else pm.getPackageInfo(gp.packageName, 0)
            GameInstall(gp, true, pi.versionName)
        } catch (_: Exception) {
            GameInstall(gp, false, null)
        }
    }

    fun buildAccuracyReport(
        hw: HardwareInfo?,
        lv: LiveInfo?,
        touchHz: Int?,
        hasFrameStats: Boolean,
        missingPermissions: List<String>
    ): DeviceAccuracyReport {
        val detected = mutableListOf<String>()
        val used = mutableListOf<String>()
        val unavailable = mutableListOf<String>()
        val estimated = mutableListOf<String>()

        if (hw != null && lv != null) {
            detected += "Device: ${hw.manufacturer} ${hw.model} (Android ${hw.androidVersion})"
            detected += "Display: ${lv.display.widthPx}x${lv.display.heightPx}px, ${lv.display.densityDpi} DPI, density=${fmt("%.2f", lv.display.density)}, sw=${lv.display.smallestWidthDp}dp"
            detected += "Refresh Rate: ${fmt("%.0f", lv.display.refreshHz)} Hz"
            detected += "RAM: ${lv.ram.availMb} / ${lv.ram.totalMb} MB free"
            lv.totalStorageGb.value?.let { tot ->
                val free = lv.freeStorageGb.value
                detected += if (free != null) "Storage: ${fmt("%.1f", free)} / ${fmt("%.1f", tot)} GB free" else "Storage: ${fmt("%.1f", tot)} GB total"
            }
            detected += "Network: ${lv.network.transportLabel} (${if (lv.network.isConnected) "Online" else "Offline"})"

            used += "Logical DPI (${lv.display.densityDpi} DPI)"
            used += "Resolution (${lv.display.widthPx}x${lv.display.heightPx}px)"
            used += "Display Density (${fmt("%.2f", lv.display.density)}x)"
            used += "Display Refresh Rate (${fmt("%.0f", lv.display.refreshHz)}Hz)"
            used += "RAM Headroom (${lv.ram.availMb}MB free)"
            if (lv.thermal.status >= 0) used += "Thermal Status (${lv.thermal.label})"
            if (hasFrameStats) used += "Measured App Frame Stability"

            unavailable += "True In-Game Free Fire FPS (blocked by Android sandbox)"
            unavailable += "Real-Time GPU Load / Utilization (no public Android API)"
            unavailable += "In-Game Server Ping ms (requires live game server connection)"
            if (lv.cpuLoadPercent.value == null) unavailable += "Kernel CPU Load (/proc/stat restricted on Android 8+)"
            if (lv.cpuCurFreqMhz.value == null) unavailable += "Per-Core Live CPU Clock (restricted by SELinux)"
            if (touchHz == null) unavailable += "Hardware Touch Sampling Rate (no OS API; use Touch Pad)"

            hw.cpu.chipset.tierScore?.let { estimated += "Chipset Tier Lookup (${hw.cpu.chipset.marketingName ?: hw.cpu.chipset.rawCode})" }
            hw.gpu.estimate?.score?.let { estimated += "GPU Class Estimate (${hw.gpu.estimate.family} ~$it/100)" }
            lv.display.inches.value?.let { estimated += "Screen Diagonal (${fmt("%.1f", it)}\" from xdpi/ydpi)" }
            touchHz?.let { estimated += "Touch Sampling Estimate (~$it Hz from Touch Pad)" }
        }

        return DeviceAccuracyReport(
            detectedDirectly = detected,
            usedInCalculation = used,
            unavailable = unavailable,
            estimated = estimated,
            missingOptionalPermissions = missingPermissions
        )
    }

    private fun healthLabel(code: Int): String = when (code) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
        else -> "Unknown"
    }

    private fun thermalLabel(status: Int): String = when (status) {
        0 -> "Normal"
        1 -> "Light"
        2 -> "Moderate"
        3 -> "Severe (throttling)"
        4 -> "Critical"
        5 -> "Emergency"
        6 -> "Shutdown"
        else -> "Not available"
    }
}
