/*
    Pods - nhật ký trong app.
    Ghi sự kiện quan trọng theo thời gian vào tệp riêng trên máy,
    tự xoay vòng theo dung lượng, để người dùng xuất/chia sẻ khi
    gặp lỗi. Không ghi mật khẩu, token hay vị trí chính xác: mọi
    dòng đều qua bộ lọc che địa chỉ MAC, toạ độ và khoá nhạy cảm.
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.utils

import android.content.Context
import android.os.Build
import android.util.Log
import com.vmtt.podsfake.BuildConfig
import com.vmtt.podsfake.privileged.PrivilegeDetector
import com.vmtt.podsfake.privileged.PrivilegedPermissionManager
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PodsDiagnostics {

    /** Mức độ chia sẻ log người dùng chọn trong popup xuất log. */
    enum class ShareLevel {
        /** Chỉ log gần nhất, gửi nhanh. */
        RECENT,

        /** Toàn bộ nhật ký trong app + crash gần nhất. */
        FULL,

        /** Đầy đủ kèm thông tin máy/hệ thống và log hệ thống. */
        FULL_SYSTEM
    }

    private const val TAG = "PodsDiagnostics"
    private const val DIR_NAME = "logs"
    private const val FILE_NAME = "pods-diagnostics.log"
    private const val CRASH_FILE_NAME = "pods-last-crash.log"
    private const val MAX_BYTES = 512L * 1024L
    private const val KEEP_BYTES = 384L * 1024L

    @Volatile
    private var appContext: Context? = null

    private val lock = Any()
    private val timeFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    private val macRegex = Regex("""(?i)\b(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}\b""")
    private val coordRegex = Regex("""-?\d{1,3}\.\d{4,}""")
    private val secretRegex = Regex(
        """(?i)(password|passwd|token|secret|api[_-]?key|authorization)\s*[:=]\s*\S+"""
    )

    /** Gọi một lần khi app khởi tạo: gắn bộ bắt crash và ghi mốc mở app. */
    fun init(context: Context) {
        appContext = context.applicationContext
        installCrashHandler()
        log("App", "Pods ${BuildConfig.VERSION_NAME} started")
    }

    fun log(area: String, message: String) {
        val context = appContext ?: return
        val line = buildString {
            append(timeFormat.format(Date()))
            append(" [")
            append(area)
            append("] ")
            append(sanitize(message))
            append('\n')
        }
        synchronized(lock) {
            runCatching {
                val file = logFile(context)
                file.parentFile?.mkdirs()
                file.appendText(line)
                rotateIfNeeded(file)
            }.onFailure { Log.w(TAG, "write diagnostics failed", it) }
        }
    }

    fun error(area: String, message: String, throwable: Throwable? = null) {
        val detail = throwable?.let {
            ": ${it.javaClass.simpleName}: ${it.message ?: ""}"
        } ?: ""
        log(area, "ERROR $message$detail")
    }

    /** Log gần nhất để xem ngay trong app (tối đa [maxChars] ký tự cuối). */
    fun recentText(context: Context, maxChars: Int = 12_000): String {
        val text = readAll(context)
        return if (text.length <= maxChars) text else text.takeLast(maxChars)
    }

    fun lastCrashText(context: Context): String? = runCatching {
        val file = File(File(context.filesDir, DIR_NAME), CRASH_FILE_NAME)
        if (file.exists() && file.length() > 0) file.readText() else null
    }.getOrNull()

    fun clear(context: Context) {
        synchronized(lock) {
            runCatching { logFile(context).delete() }
            runCatching {
                File(File(context.filesDir, DIR_NAME), CRASH_FILE_NAME).delete()
            }
        }
        log("Diagnostics", "Log cleared by user")
    }

    /**
     * Dựng tệp xuất theo [level] người dùng chọn trong popup chia
     * sẻ. Mọi mức đều qua bộ lọc che dữ liệu nhạy cảm; chỉ mức
     * FULL_SYSTEM mới kèm thông tin máy/hệ thống và log hệ thống
     * (khi có root/Shizuku).
     */
    suspend fun buildExportFile(
        context: Context,
        level: ShareLevel = ShareLevel.FULL
    ): File {
        val appContext = context.applicationContext
        val state = PrivilegeDetector.detect(appContext)
        val header = buildString {
            appendLine("Pods diagnostics")
            appendLine("Exported: ${timeFormat.format(Date())}")
            appendLine("App: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("Android: ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            appendLine("Privilege level: ${state.level}")
            appendLine("Root granted: ${state.rootGranted} (su present: ${state.suPresent})")
            appendLine(
                "Shizuku: running=${state.shizukuRunning} " +
                    "authorized=${state.shizukuAuthorized} " +
                    "manager=${state.shizukuManagerName ?: "none"}"
            )
            appendLine(
                "ADB connected: ${state.adbConnected}, USB: ${state.adbUsbEnabled}, " +
                    "wireless: ${state.adbWirelessEnabled}, " +
                    "developer options: ${state.developerOptionsEnabled}"
            )
            appendLine(
                "Vector module: available=${XposedState.isAvailable} " +
                    "bluetoothScope=${XposedState.bluetoothScopeEnabled}"
            )
        }

        val systemLog = if (level == ShareLevel.FULL_SYSTEM) {
            collectSystemLog(appContext)
        } else {
            null
        }
        val body = when (level) {
            ShareLevel.RECENT -> sanitize(
                recentText(appContext).ifBlank { "(empty)\n" }
            )
            ShareLevel.FULL -> buildString {
                appendLine("===== Last crash =====")
                appendLine(lastCrashText(appContext) ?: "(none)")
                appendLine()
                appendLine("===== In-app log =====")
                append(sanitize(readAll(appContext)).ifBlank { "(empty)\n" })
            }
            ShareLevel.FULL_SYSTEM -> buildString {
                append(header)
                appendLine()
                appendLine("===== Last crash =====")
                appendLine(lastCrashText(appContext) ?: "(none)")
                appendLine()
                appendLine("===== In-app log =====")
                append(sanitize(readAll(appContext)).ifBlank { "(empty)\n" })
                if (systemLog != null) {
                    appendLine()
                    appendLine("===== System log (root/Shizuku) =====")
                    appendLine(sanitize(systemLog))
                }
            }
        }

        val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val file = File(dir, "pods-log-$stamp.txt")
        file.writeText(body)
        log("Diagnostics", "Log exported level=$level (${body.length} chars, systemLog=${systemLog != null})")
        return file
    }

    private suspend fun collectSystemLog(context: Context): String? {
        // Chỉ các thẻ liên quan Pods/Bluetooth/SystemUI, giới hạn
        // 400 dòng cuối để tệp xuất gọn và không lộ log app khác.
        val command =
            "logcat -d -t 400 -s PodsAssistant PodsVolume PodsAudioQuality " +
                "PodsPrivileged PodsDiagnostics BluetoothManagerService " +
                "com.android.bluetooth com.google.android.bluetooth " +
                "com.android.systemui 2>/dev/null | tail -n 400"
        val report = runCatching {
            PrivilegedPermissionManager.runCommand(context, "logcat", command)
        }.getOrNull() ?: return null
        val output = report.results.firstOrNull()?.output?.trim().orEmpty()
        return output.ifBlank { null }
    }

    private fun readAll(context: Context): String = runCatching {
        val file = logFile(context)
        if (file.exists()) file.readText() else ""
    }.getOrDefault("")

    private fun logFile(context: Context): File =
        File(File(context.filesDir, DIR_NAME), FILE_NAME)

    private fun rotateIfNeeded(file: File) {
        if (file.length() <= MAX_BYTES) return
        val text = file.readText()
        val keep = text.takeLast(KEEP_BYTES.toInt())
        // Cắt tại đầu dòng để không để lại dòng cụt.
        val start = keep.indexOf('\n')
        file.writeText(if (start >= 0) keep.substring(start + 1) else keep)
    }

    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val context = appContext
                if (context != null) {
                    val dir = File(context.filesDir, DIR_NAME).apply { mkdirs() }
                    val text = buildString {
                        appendLine(timeFormat.format(Date()))
                        appendLine("Thread: ${thread.name}")
                        appendLine(sanitize(Log.getStackTraceString(throwable)))
                    }
                    File(dir, CRASH_FILE_NAME).writeText(text)
                    log(
                        "Crash",
                        "Uncaught ${throwable.javaClass.simpleName}: ${throwable.message}"
                    )
                }
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    /** Che MAC, toạ độ chính xác và khoá nhạy cảm trước khi ghi/xuất. */
    fun sanitize(raw: String): String = raw
        .replace(macRegex, "XX:XX:XX:XX:XX:XX")
        .replace(secretRegex) { match -> "${match.groupValues[1]}=<redacted>" }
        .replace(coordRegex) { match ->
            // Giữ 2 số thập phân (~1km) thay vì vị trí chính xác.
            val value = match.value.toDoubleOrNull()
            if (value != null && kotlin.math.abs(value) <= 180.0) {
                String.format(Locale.US, "%.2f", value)
            } else {
                match.value
            }
        }
}
