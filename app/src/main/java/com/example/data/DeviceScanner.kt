package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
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
import com.example.model.DisplayInfo
import com.example.model.GameInstall
import com.example.model.GpuHardware
import com.example.model.HardwareInfo
import com.example.model.LiveInfo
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
 * Read-only scanner, zero permissions. Two layers:
 *  - scanHardware(): static facts (SoC, GPU, touch). Cached; only re-run on force.
 *  - scanLive(): values that change (RAM, display, battery, thermal ...). Cheap.
 * Both do file/process/EGL work, so call them off the main thread.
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
            manufacturer = (Build.MANUFACTURER ?: "").replaceFirstChar { it.uppercase() },
            model = Build.MODEL ?: "",
            androidVersion = Build.VERSION.RELEASE ?: "",
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= 23 && !Build.VERSION.SECURITY_PATCH.isNullOrBlank())
                Reading.available(Build.VERSION.SECURITY_PATCH) else Reading.missing(),
            cpu = scanCpu(),
            gpu = try { scanGpu(app) } catch (e: Exception) { emptyGpu("স্ক্যান ব্যর্থ: ${e.javaClass.simpleName}") },
            touch = try { scanTouch(app) } catch (e: Exception) { emptyTouch() }
        )
        cachedHardware = hw
        return hw
    }

    private fun readText(path: String): String? = try {
        File(path).readText()
    } catch (e: Exception) {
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
        else Reading.estimated(avail, "সিস্টেম ফাইল পড়া যায়নি; availableProcessors() থেকে")
        val clusters: Reading<List<CpuCluster>> =
            if (parsed != null && parsed.coreParts.isNotEmpty())
                Reading.available(CpuInfoParser.clusters(parsed.coreParts))
            else Reading.restricted("/proc/cpuinfo থেকে কোর টাইপ পড়া যায়নি")
        val n = possible ?: avail
        val mins = (0 until n).mapNotNull { readInt("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_min_freq") }
        val maxs = (0 until n).mapNotNull { readInt("/sys/devices/system/cpu/cpu$it/cpufreq/cpuinfo_max_freq") }
        val note = "Android ১০+ এ অনেক ফোনে এই ফাইল অ্যাপকে পড়তে দেওয়া হয় না"
        return CpuHardware(
            socManufacturer = socMfr?.let { Reading.available(it) }
                ?: Reading.unsupported("Android 12 (API 31) এর আগে Build.SOC_MANUFACTURER নেই"),
            socModel = socModel?.let { Reading.available(it) }
                ?: Reading.unsupported("Android 12 (API 31) এর আগে Build.SOC_MODEL নেই"),
            chipset = chipset,
            hardwareName = hardwareName?.let { Reading.available(it) } ?: Reading.missing(),
            primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty(),
            availableCores = avail,
            totalCores = total,
            clusters = clusters,
            minFreqMhz = if (mins.isNotEmpty()) Reading.available(mins.minOrNull()!! / 1000) else Reading.restricted(note),
            maxFreqMhz = if (maxs.isNotEmpty()) Reading.available(maxs.maxOrNull()!! / 1000) else Reading.restricted(note)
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
        } catch (e: Exception) {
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
            else -> Reading.unsupported("Vulkan hardware feature ঘোষণা করা নেই")
        }
        val caps = mutableListOf<String>()
        declared.value?.let { caps += "OpenGL ES $it" }
        vulkan.value?.let { caps += "Vulkan $it" }
        val ext = gl?.extensions.orEmpty()
        if (ext.contains("astc", true)) caps += "ASTC টেক্সচার কম্প্রেশন"
        if (ext.contains("s3tc", true) || ext.contains("dxt", true)) caps += "S3TC/DXT টেক্সচার"
        if (ext.contains("framebuffer_fetch", true)) caps += "Framebuffer fetch"
        if (gl == null) {
            return GpuHardware(
                vendor = Reading.missing("EGL context তৈরি করা যায়নি"),
                renderer = Reading.missing("EGL context তৈরি করা যায়নি"),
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
                Reading.available("Multitouch (৫+ আঙুল আলাদা ট্র্যাক)")
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH_DISTINCT) ->
                Reading.available("Multitouch (২+ আঙুল আলাদা ট্র্যাক)")
            pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN_MULTITOUCH) ->
                Reading.available("Basic multitouch")
            has -> Reading.available("Single touch")
            else -> Reading.unsupported("টাচস্ক্রিন ফিচার ঘোষণা করা নেই")
        }
        val devices = mutableListOf<TouchDevice>()
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (!d.supportsSource(InputDevice.SOURCE_TOUCHSCREEN)) continue
            val src = InputDevice.SOURCE_TOUCHSCREEN
            devices += TouchDevice(
                name = d.name ?: "touch",
                xMax = d.getMotionRange(MotionEvent.AXIS_X, src)?.max,
                yMax = d.getMotionRange(MotionEvent.AXIS_Y, src)?.max,
                hasPressure = d.getMotionRange(MotionEvent.AXIS_PRESSURE, src) != null,
                hasSize = d.getMotionRange(MotionEvent.AXIS_SIZE, src) != null
            )
        }
        return TouchHardware(
            has, level, devices,
            Reading.missing("Android কোনো সরাসরি API দেয় না। নিচের টাচ টেস্ট প্যাডে আনুমানিক মাপা যায়।")
        )
    }

    private fun emptyTouch() = TouchHardware(false, Reading.missing(), emptyList(), Reading.missing())

    // ------------------------------------------------------------------ live
    fun scanLive(context: Context): LiveInfo {
        val app = context.applicationContext
        val pm = app.getSystemService(Context.POWER_SERVICE) as PowerManager
        val cores = CpuInfoParser.parseCpuRange(readText("/sys/devices/system/cpu/possible"))
            ?: Runtime.getRuntime().availableProcessors()
        val cur = (0 until cores).mapNotNull { readInt("/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq") }
        return LiveInfo(
            ram = scanRam(app),
            display = scanDisplay(app),
            battery = scanBattery(app),
            thermal = scanThermal(pm),
            power = scanPower(pm),
            freeStorageGb = try {
                Reading.available(StatFs(Environment.getDataDirectory().path).availableBytes / GB)
            } catch (e: Exception) {
                Reading.missing()
            },
            cpuCurFreqMhz = if (cur.isNotEmpty()) Reading.measured(cur.maxOrNull()!! / 1000, "সবচেয়ে দ্রুত কোরের বর্তমান ফ্রিকোয়েন্সি")
            else Reading.restricted("Android ১০+ এ অনেক ফোনে এই ফাইল পড়া যায় না"),
            cpuLoadPercent = sampleCpuLoad(),
            games = scanGames(app.packageManager)
        )
    }

    private fun sampleCpuLoad(): Reading<Int> {
        val a = readText("/proc/stat")?.let { CpuInfoParser.parseStat(it) }
            ?: return Reading.restricted("Android ৮+ এ /proc/stat সাধারণ অ্যাপকে পড়তে দেওয়া হয় না")
        try {
            Thread.sleep(250)
        } catch (e: InterruptedException) {
            return Reading.missing()
        }
        val b = readText("/proc/stat")?.let { CpuInfoParser.parseStat(it) } ?: return Reading.missing()
        val p = CpuInfoParser.loadPercent(a, b)
        return if (p != null) Reading.measured(p, "২৫০ ms নমুনা") else Reading.missing()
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
            total, avail, used, pct, mi.lowMemory, th, am.isLowRamDevice,
            if (level != null) Reading.estimated(level, "ফাঁকা RAM বনাম সিস্টেমের লো-মেমরি থ্রেশহোল্ড থেকে হিসাব") else Reading.missing()
        )
    }

    private fun getProp(key: String): String? = try {
        val proc = ProcessBuilder("getprop", key).redirectErrorStream(true).start()
        val out = proc.inputStream.bufferedReader().use { it.readText() }.trim()
        proc.waitFor()
        if (out.isEmpty()) null else out
    } catch (e: Exception) {
        null
    }

    private fun factoryDensity(): Reading<Int> {
        cachedFactoryDensity?.let { return it }
        val v = DensityCheck.parseFactory(getProp("ro.sf.lcd_density"))
            ?: DensityCheck.parseFactory(getProp("ro.product.lcd_density"))
        val r: Reading<Int> = if (v != null) Reading.available(v) else Reading.missing("সিস্টেম ডিফল্ট ডেনসিটি পড়া যায়নি")
        cachedFactoryDensity = r
        return r
    }

    @Suppress("DEPRECATION")
    private fun scanDisplay(ctx: Context): DisplayInfo {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        display.getRealMetrics(metrics)
        val logical = ctx.resources.configuration.densityDpi.let { if (it > 0) it else metrics.densityDpi }
        val plausible = metrics.xdpi > 50f && metrics.ydpi > 50f
        val inches: Reading<Double> = if (plausible) {
            val w = metrics.widthPixels / metrics.xdpi.toDouble()
            val h = metrics.heightPixels / metrics.ydpi.toDouble()
            Reading.estimated(sqrt(w * w + h * h), "xdpi/ydpi থেকে হিসাব; ফোনের ঘোষিত মান ভুল হলে এটাও ভুল হবে")
        } else Reading.missing("xdpi/ydpi বিশ্বাসযোগ্য নয়")
        val factory = factoryDensity()
        val state = DensityCheck.evaluate(logical, factory.value)
        val override: Reading<String> = when (state) {
            DensityState.UNKNOWN -> Reading.missing("তুলনা করার মতো সিস্টেম ডিফল্ট পাওয়া যায়নি")
            DensityState.MATCHES_DEFAULT -> Reading.available("ওভাররাইড পাওয়া যায়নি", "বর্তমান $logical = সিস্টেম ডিফল্ট ${factory.value}")
            DensityState.DIFFERS_FROM_DEFAULT -> Reading.estimated(
                "সম্ভাব্য ওভাররাইড",
                "বর্তমান $logical, সিস্টেম ডিফল্ট ${factory.value}। এটা OEM-এর ডিফল্ট স্কেল বা Display size সেটিংও হতে পারে — নিশ্চিত নয়।"
            )
        }
        var modeStr: String? = null
        var scaleInfo: Reading<String> = Reading.missing()
        val modes = mutableListOf<String>()
        try {
            val m = display.mode
            modeStr = "${m.physicalWidth}x${m.physicalHeight} @ ${fmt("%.0f", m.refreshRate)}Hz"
            for (s in display.supportedModes) modes += "${s.physicalWidth}x${s.physicalHeight} @ ${fmt("%.0f", s.refreshRate)}Hz"
            val nativeMax = max(m.physicalWidth, m.physicalHeight)
            val nativeMin = min(m.physicalWidth, m.physicalHeight)
            val curMax = max(metrics.widthPixels, metrics.heightPixels)
            val curMin = min(metrics.widthPixels, metrics.heightPixels)
            scaleInfo = if (nativeMax.toLong() * nativeMin > curMax.toLong() * curMin)
                Reading.available("স্কেল করা: ${nativeMax}x$nativeMin → ${curMax}x$curMin")
            else Reading.available("নেটিভ রেজোলিউশন")
        } catch (_: Exception) {
            scaleInfo = Reading.missing()
        }
        return DisplayInfo(
            densityDpi = logical,
            factoryDensity = factory,
            densityOverride = override,
            densityState = state,
            xdpi = metrics.xdpi,
            ydpi = metrics.ydpi,
            widthPx = metrics.widthPixels,
            heightPx = metrics.heightPixels,
            inches = inches,
            refreshHz = display.refreshRate,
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
            if (c > 0) Reading.available(c) else Reading.missing("ফোন এই তথ্য দেয়নি")
        } else Reading.unsupported("Android 14+ দরকার")
        return BatteryInfo(pct, temp, healthLabel(b.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)), charging, cycles)
    }

    private fun scanThermal(pm: PowerManager): ThermalInfo {
        val status = if (Build.VERSION.SDK_INT >= 29) {
            try { pm.currentThermalStatus } catch (e: Exception) { -1 }
        } else -1
        val headroom: Reading<Float> = if (Build.VERSION.SDK_INT >= 30) {
            try {
                val h = pm.getThermalHeadroom(10)
                if (h.isNaN()) Reading.unsupported("এই ফোন থার্মাল হেডরুম দেয় না") else Reading.measured(h, "১.০ ≈ সিভিয়ার থ্রটলিং সীমা")
            } catch (e: Exception) {
                Reading.missing()
            }
        } else Reading.unsupported("Android 11+ দরকার")
        return ThermalInfo(status, thermalLabel(status), headroom)
    }

    private fun scanPower(pm: PowerManager): PowerInfo = PowerInfo(
        powerSave = try { Reading.available(pm.isPowerSaveMode) } catch (e: Exception) { Reading.missing() },
        sustainedPerf = try { Reading.available(pm.isSustainedPerformanceModeSupported) } catch (e: Exception) { Reading.unsupported() }
    )

    @Suppress("DEPRECATION")
    private fun scanGames(pm: PackageManager): List<GameInstall> = GameProfiles.all.map { gp ->
        try {
            val pi = if (Build.VERSION.SDK_INT >= 33)
                pm.getPackageInfo(gp.packageName, PackageManager.PackageInfoFlags.of(0L))
            else pm.getPackageInfo(gp.packageName, 0)
            GameInstall(gp, true, pi.versionName)
        } catch (_: PackageManager.NameNotFoundException) {
            GameInstall(gp, false, null)
        } catch (_: Exception) {
            GameInstall(gp, false, null)
        }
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
