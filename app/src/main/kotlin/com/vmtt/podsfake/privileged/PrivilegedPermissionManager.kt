package com.vmtt.podsfake.privileged
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import com.vmtt.podsfake.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Tự cấp quyền hiển thị cho đảo nổi/thẻ kết nối bằng root hoặc Shizuku.
 *
 * Thứ tự ưu tiên: root (`su`) trước, Shizuku sau, không có cả hai thì
 * giao diện giữ hướng dẫn bật tay như cũ. Chỉ cấp quyền cho chính Pods
 * (hiển thị nổi, Bluetooth/thông báo/micro, miễn tối ưu pin và các
 * appop nền của ColorOS nếu lệnh hệ thống chấp nhận). Việc này KHÔNG
 * thay được module Vector trong SystemUI cho bảng âm lượng.
 * Nhấn giữ trợ lý có đường không root riêng; root chỉ bổ sung.
 */
object PrivilegedPermissionManager {

    private const val TAG = "PodsPrivileged"
    private const val PREFS = "pods_privileged"
    private const val KEY_AUTO_GRANT = "auto_grant"
    private const val KEY_LAST_SOURCE = "last_source"
    private const val KEY_ROOT_COOLDOWN_UNTIL = "root_cooldown_until"
    private const val KEY_LAST_AUTO_ATTEMPT = "last_auto_attempt"
    private const val KEY_ROOT_GRANTED_AT = "root_granted_at"
    // Dấu vết cấp root còn tin được trong 30 ngày; quá hạn thì thẻ
    // Tuỳ chọn nâng cao hiện "có su, chưa xác nhận" thay vì khẳng
    // định mức Root, tránh báo sai khi root đã bị thu hồi/gỡ.
    private const val ROOT_GRANTED_TTL_MS = 30L * 24 * 60 * 60 * 1000
    private const val SHIZUKU_REQUEST_CODE = 0x5044 // "PD"
    // Shizuku gốc và Shizuku Next dùng chung tên gói này.
    private const val SHIZUKU_MANAGER_PACKAGE = "moe.shizuku.privileged.api"
    private const val ROOT_COOLDOWN_MS = 24L * 60 * 60 * 1000
    private const val AUTO_ATTEMPT_INTERVAL_MS = 6L * 60 * 60 * 1000

    enum class Source(private val labelRes: Int) {
        ROOT(0),
        SHIZUKU(0),
        MANUAL(R.string.ui_5791036f2c),
        NONE(R.string.ui_a6fbefb9ca);
        val label: String get() = if (labelRes == 0) {
            if (this == ROOT) "Root" else "Shizuku"
        } else tr(labelRes)
    }

    enum class GrantState { GRANTED, MISSING, UNKNOWN }

    data class PermissionItem(
        val key: String,
        val title: String,
        val subtitle: String,
        val state: GrantState
    )

    data class CommandResult(
        val label: String,
        val command: String,
        val success: Boolean,
        val output: String,
        val optional: Boolean
    )

    data class GrantReport(
        val source: Source,
        val results: List<CommandResult>,
        val note: String
    ) {
        val failures: List<CommandResult> get() = results.filter { !it.success }
        val requiredFailures: List<CommandResult> get() = failures.filter { !it.optional }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var shizukuService: IPodsPrivilegedService? = null

    @Volatile
    private var shizukuPermissionContinuation: ((Boolean) -> Unit)? = null

    @Volatile
    private var listenerRegistered = false

    private val shizukuConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            shizukuService = binder?.let { IPodsPrivilegedService.Stub.asInterface(it) }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            shizukuService = null
        }
    }

    // ---------- Tuỳ chọn ----------

    fun isAutoGrantEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_AUTO_GRANT, true)

    fun setAutoGrantEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_AUTO_GRANT, enabled).apply()
    }

    fun lastSource(context: Context): Source =
        runCatching {
            Source.valueOf(prefs(context).getString(KEY_LAST_SOURCE, Source.NONE.name)!!)
        }.getOrDefault(Source.NONE)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---------- Trạng thái quyền (không cần đặc quyền) ----------

    fun permissionItems(context: Context): List<PermissionItem> {
        val pm = context.getSystemService(PowerManager::class.java)
        fun runtimeState(permission: String) =
            if (ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
            ) GrantState.GRANTED else GrantState.MISSING

        val bluetoothGranted = listOf(
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.BLUETOOTH_SCAN
        ).all { runtimeState(it) == GrantState.GRANTED }

        return listOf(
            PermissionItem(
                key = "overlay",
                title = tr(R.string.ui_1e1848005e),
                subtitle = tr(R.string.ui_e7d7d1787e),
                state = if (Settings.canDrawOverlays(context)) {
                    GrantState.GRANTED
                } else {
                    GrantState.MISSING
                }
            ),
            PermissionItem(
                key = "background_popup",
                title = tr(R.string.ui_d49b95092f),
                subtitle = tr(R.string.ui_b8742e4669),
                state = GrantState.UNKNOWN
            ),
            PermissionItem(
                key = "bluetooth",
                title = "Bluetooth",
                subtitle = tr(R.string.ui_b28e9bc097),
                state = if (bluetoothGranted) GrantState.GRANTED else GrantState.MISSING
            ),
            PermissionItem(
                key = "notifications",
                title = tr(R.string.ui_5d6af377c2),
                subtitle = tr(R.string.ui_7da24a7288),
                state = runtimeState(Manifest.permission.POST_NOTIFICATIONS)
            ),
            PermissionItem(
                key = "microphone",
                title = tr(R.string.ui_056ba157b3),
                subtitle = tr(R.string.ui_0c5cc29bdd),
                state = runtimeState(Manifest.permission.RECORD_AUDIO)
            ),
            PermissionItem(
                key = "battery",
                title = tr(R.string.ui_eed0c9ff73),
                subtitle = tr(R.string.ui_fac5e3c6f8),
                state = if (pm?.isIgnoringBatteryOptimizations(context.packageName) == true) {
                    GrantState.GRANTED
                } else {
                    GrantState.MISSING
                }
            )
        )
    }

    fun needsGrant(context: Context): Boolean =
        permissionItems(context).any { it.state == GrantState.MISSING }

    /**
     * Tên trình quản lý Shizuku đang cài, nếu nhận diện được.
     *
     * Shizuku Next (fork của thedjchi/RikkaApps) giữ nguyên tên gói
     * `moe.shizuku.privileged.api` và giao thức API chuẩn (binder qua
     * ShizukuProvider, cấp phép API_V23), chỉ khác khoá ký và hậu tố
     * phiên bản dạng `14.0.47-next`. Vì vậy Pods dùng được cả hai qua
     * cùng một đường API; hàm này chỉ để hiển thị đúng tên trình quản
     * lý cho người dùng. Trả về null khi chưa cài trình quản lý nào.
     */
    fun shizukuManagerName(context: Context): String? = runCatching {
        val pm = context.packageManager
        val info = pm.getPackageInfo(SHIZUKU_MANAGER_PACKAGE, 0)
        val label = pm.getApplicationLabel(info.applicationInfo!!).toString()
        val version = info.versionName.orEmpty()
        when {
            label.contains("next", ignoreCase = true) ||
                version.contains("next", ignoreCase = true) -> "Shizuku Next"
            label.isNotBlank() -> label
            else -> "Shizuku"
        }
    }.getOrNull()

    fun isShizukuRunning(): Boolean = runCatching { Shizuku.pingBinder() }.getOrDefault(false)

    fun isShizukuAuthorized(): Boolean = isShizukuRunning() && runCatching {
        Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    // ---------- Tự cấp khi mở app ----------

    /**
     * Gọi khi app lên tiền cảnh / vào Cửa sổ nổi. Chỉ chạy khi còn
     * quyền thiếu, tối đa một lần mỗi 6 giờ, và không xin phép
     * Shizuku tương tác ở đường tự động này để tránh làm phiền.
     */
    fun maybeAutoGrant(context: Context) {
        val appContext = context.applicationContext
        if (!isAutoGrantEnabled(appContext)) return
        if (!needsGrant(appContext)) return
        val now = System.currentTimeMillis()
        val last = prefs(appContext).getLong(KEY_LAST_AUTO_ATTEMPT, 0L)
        if (now - last < AUTO_ATTEMPT_INTERVAL_MS) return
        prefs(appContext).edit().putLong(KEY_LAST_AUTO_ATTEMPT, now).apply()
        scope.launch {
            val report = grantAll(appContext, interactiveShizuku = false)
            Log.i(TAG, "Tự cấp quyền: nguồn=${report.source}, " +
                "thất bại bắt buộc=${report.requiredFailures.size}, ghi chú=${report.note}")
        }
    }

    // ---------- Cấp quyền ----------

    /**
     * Thử root trước; root không dùng được thì thử Shizuku (xin phép
     * một lần nếu [interactiveShizuku]); cả hai đều không được thì trả
     * báo cáo nguồn NONE kèm lý do để giao diện hướng dẫn bật tay.
     */
    suspend fun grantAll(context: Context, interactiveShizuku: Boolean): GrantReport {
        com.vmtt.podsfake.utils.PodsDiagnostics.log("Permission", "Grant-all requested")
        val appContext = context.applicationContext
        val commands = grantCommands(appContext.packageName)

        val rootReport = tryRoot(appContext, commands, interactiveShizuku)
        if (rootReport != null) {
            rememberSource(appContext, Source.ROOT)
            return rootReport
        }

        val shizukuReport = tryShizuku(appContext, commands, interactiveShizuku)
        if (shizukuReport != null) {
            rememberSource(appContext, Source.SHIZUKU)
            return shizukuReport
        }

        return GrantReport(
            source = Source.NONE,
            results = emptyList(),
            note = tr(R.string.ui_7379f12019)
        )
    }

    /**
     * Khởi động lại SystemUI bằng root/Shizuku.
     *
     * Log Vector 28/12 (19:53 và 22:38) cho thấy ở giai đoạn khởi
     * động sớm, SystemUI chỉ nạp module kiểu cũ; module hiện đại
     * (Pods, ColorOS Enhance) đều vắng mặt dù phạm vi đúng, trong
     * khi Settings/Bluetooth nạp bình thường khi tiến trình khởi
     * động muộn hơn. Khởi động lại SystemUI sau khi máy đã ổn định
     * cho module hiện đại cơ hội nạp lại để bảng âm lượng chạy
     * được. Màn hình sẽ chớp/tối vài giây.
     */
    suspend fun restartSystemUi(context: Context): GrantReport {
        com.vmtt.podsfake.utils.PodsDiagnostics.log("Permission", "Restart SystemUI requested")
        val appContext = context.applicationContext
        val commands = listOf(
            GrantCommand(
                tr(R.string.ui_b1c48f6295),
                "killall com.android.systemui || pkill -f com.android.systemui"
            )
        )
        val rootReport = tryRoot(appContext, commands, interactive = true)
        if (rootReport != null) {
            rememberSource(appContext, Source.ROOT)
            return rootReport.copy(
                note = tr(R.string.ui_64c0f1e433)
            )
        }
        val shizukuReport = tryShizuku(appContext, commands, interactive = true)
        if (shizukuReport != null) {
            rememberSource(appContext, Source.SHIZUKU)
            return shizukuReport.copy(
                note = tr(R.string.ui_6952641dfe)
            )
        }
        return GrantReport(
            source = Source.NONE,
            results = emptyList(),
            note = tr(R.string.ui_db4ae0c0a7)
        )
    }

    /**
     * Chạy một lệnh hệ thống qua root/Shizuku ở chế độ không tương
     * tác (không xin phép Shizuku, root bị từ chối thì vào thời gian
     * chờ như đường tự động) — dùng cho việc đọc trạng thái hệ thống
     * như codec A2DP qua dumpsys khi không có module Vector. Trả
     * null khi cả root lẫn Shizuku đều không dùng được.
     */
    suspend fun runCommand(
        context: Context,
        label: String,
        command: String
    ): GrantReport? {
        val appContext = context.applicationContext
        val commands = listOf(GrantCommand(label, command))
        tryRoot(appContext, commands, interactive = false)?.let { return it }
        return tryShizuku(appContext, commands, interactive = false)
    }

    /**
     * Thử ghi ưu tiên codec AAC từ tiến trình đặc quyền của Shizuku.
     * Người dùng vừa bấm nút nên được xin phép Shizuku một lần nếu
     * chưa cấp. Shizuku ADB (shell, không root) thường bị hệ thống
     * chặn vì thiếu quyền đặc quyền Bluetooth; lý do thật được trả
     * nguyên văn. Chấp nhận lệnh chưa phải đã ép được AAC — phía
     * app đọc lại codec để xác nhận.
     */
    suspend fun setAacPriorityViaShizuku(
        context: Context,
        mac: String?
    ): Pair<Boolean, String> {
        if (!isShizukuRunning()) {
            return false to tr(R.string.ui_90d487efc5)
        }
        if (!isShizukuAuthorized() && !requestShizukuPermission()) {
            return false to tr(R.string.ui_b9e9c886b7)
        }
        val service = bindShizukuService(context.applicationContext)
            ?: return false to tr(R.string.ui_3fe73c0c3a)
        return withContext(Dispatchers.IO) {
            val raw = runCatching { service.setAacPriority(mac) }
                .getOrElse { "1\n${it.javaClass.simpleName}: ${it.message}" }
            val exit = raw.substringBefore('\n').trim().toIntOrNull() ?: 1
            val message = raw.substringAfter('\n', "").trim()
                .ifBlank { tr(R.string.ui_f44e963528) }
            (exit == 0) to message
        }
    }

    private fun rememberSource(context: Context, source: Source) {
        val editor = prefs(context).edit().putString(KEY_LAST_SOURCE, source.name)
        if (source == Source.ROOT) {
            editor.putLong(KEY_ROOT_GRANTED_AT, System.currentTimeMillis())
        }
        editor.apply()
    }

    /**
     * Pods đã được cấp root trong thời gian gần đây hay chưa, đọc từ
     * dấu vết lần cấp quyền/khởi động lại SystemUI thành công bằng
     * root. Không chạy `su` nên không bật hộp xin quyền.
     */
    fun isRootGrantedCached(context: Context): Boolean {
        val grantedAt = prefs(context).getLong(KEY_ROOT_GRANTED_AT, 0L)
        return grantedAt > 0L &&
            System.currentTimeMillis() - grantedAt < ROOT_GRANTED_TTL_MS
    }

    /**
     * Thăm dò root thật bằng `su id` khi người dùng tự bấm kiểm tra
     * lại trong thẻ Tuỳ chọn nâng cao. Được cấp thì ghi nhớ dấu vết;
     * bị từ chối thì xoá dấu vết cũ và vào thời gian chờ như đường
     * tự động để không hỏi lặp lại.
     */
    suspend fun probeRootGranted(context: Context): Boolean =
        withContext(Dispatchers.IO) {
            val probe = runRootCommand("id")
            val granted = probe != null && probe.second.contains("uid=0")
            if (granted) {
                rememberSource(context, Source.ROOT)
            } else {
                prefs(context).edit()
                    .remove(KEY_ROOT_GRANTED_AT)
                    .putLong(
                        KEY_ROOT_COOLDOWN_UNTIL,
                        System.currentTimeMillis() + ROOT_COOLDOWN_MS
                    )
                    .apply()
            }
            granted
        }

    private data class GrantCommand(
        val label: String,
        val command: String,
        val optional: Boolean = false
    )

    private fun grantCommands(pkg: String): List<GrantCommand> = listOf(
        GrantCommand(
            tr(R.string.ui_1e1848005e),
            "appops set --uid $pkg SYSTEM_ALERT_WINDOW allow; " +
                "appops set $pkg SYSTEM_ALERT_WINDOW allow"
        ),
        GrantCommand(
            tr(R.string.ui_19e2897977),
            "pm grant $pkg android.permission.BLUETOOTH_CONNECT"
        ),
        GrantCommand(
            tr(R.string.ui_af74e06b17),
            "pm grant $pkg android.permission.BLUETOOTH_SCAN"
        ),
        GrantCommand(
            tr(R.string.ui_7611b94ecb),
            "pm grant $pkg android.permission.BLUETOOTH_ADVERTISE",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_5d6af377c2),
            "pm grant $pkg android.permission.POST_NOTIFICATIONS; " +
                "appops set $pkg POST_NOTIFICATION allow"
        ),
        GrantCommand(
            tr(R.string.ui_056ba157b3),
            "pm grant $pkg android.permission.RECORD_AUDIO"
        ),
        // Phiên nhạc thật cho EQ/lọc âm: DUMP/MODIFY_AUDIO_ROUTING
        // giúp Android không ẩn danh mã phiên app nhạc. Optional vì
        // ColorOS có thể từ chối; đường dumpsys audio vẫn còn.
        GrantCommand(
            "DUMP",
            "pm grant $pkg android.permission.DUMP",
            optional = true
        ),
        GrantCommand(
            "MODIFY_AUDIO_ROUTING",
            "pm grant $pkg android.permission.MODIFY_AUDIO_ROUTING",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_eed0c9ff73),
            "dumpsys deviceidle whitelist +$pkg"
        ),
        // Các appop nền: tên chuẩn AOSP + tên ColorOS có thể nhận.
        // Không đọc được trạng thái thật nên để optional và báo rõ
        // lệnh nào bị hệ thống từ chối.
        GrantCommand(
            tr(R.string.ui_8d9979cc3d),
            "appops set $pkg RUN_IN_BACKGROUND allow",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_3ec74d5071),
            "appops set $pkg RUN_ANY_IN_BACKGROUND allow",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_b253936cb3),
            "appops set $pkg START_FOREGROUND allow",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_7831de9cd0),
            "appops set $pkg android:background_activity_start allow",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_89eafee67a),
            "appops set $pkg android:show_when_locked allow",
            optional = true
        ),
        GrantCommand(
            tr(R.string.ui_726b5febc8),
            "appops set $pkg AUTO_START allow",
            optional = true
        )
    )

    // ---------- Root ----------

    private suspend fun tryRoot(
        context: Context,
        commands: List<GrantCommand>,
        interactive: Boolean
    ): GrantReport? = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cooldownUntil = prefs(context).getLong(KEY_ROOT_COOLDOWN_UNTIL, 0L)
        if (!interactive && now < cooldownUntil) {
            Log.i(TAG, "Bỏ qua root tự động: đang trong thời gian chờ sau lần bị từ chối")
            return@withContext null
        }
        val probe = runRootCommand("id")
        if (probe == null || !probe.second.contains("uid=0")) {
            // Bị từ chối hoặc máy không có su: không hỏi lại liên tục
            // ở đường tự động trong 24 giờ; nút bấm tay vẫn thử lại.
            prefs(context).edit()
                .putLong(KEY_ROOT_COOLDOWN_UNTIL, now + ROOT_COOLDOWN_MS)
                .apply()
            Log.i(TAG, "Root không dùng được: ${probe?.second ?: "không chạy được su"}")
            return@withContext null
        }
        prefs(context).edit().remove(KEY_ROOT_COOLDOWN_UNTIL).apply()
        val results = commands.map { cmd ->
            val result = runRootCommand(cmd.command)
            CommandResult(
                label = cmd.label,
                command = cmd.command,
                success = result != null && result.first == 0,
                output = result?.second?.trim().orEmpty(),
                optional = cmd.optional
            )
        }
        GrantReport(
            source = Source.ROOT,
            results = results,
            note = tr(R.string.ui_7ed574145f)
        )
    }

    /** Chạy một lệnh qua `su -c`; null nếu không khởi chạy được su. */
    private fun runRootCommand(command: String): Pair<Int, String>? {
        return try {
            val process = ProcessBuilder("su", "-c", command)
                .redirectErrorStream(true)
                .start()
            val output = StringBuilder()
            val reader = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { synchronized(output) { output.appendLine(it) } }
                }
            }
            reader.start()
            val finished = process.waitFor(30, TimeUnit.SECONDS)
            if (!finished) {
                process.destroyForcibly()
                return 124 to tr(R.string.ui_7b2587b05a, command)
            }
            reader.join(2_000)
            process.exitValue() to output.toString()
        } catch (e: Exception) {
            Log.i(TAG, "Không chạy được su: ${e.message}")
            null
        }
    }

    // ---------- Shizuku ----------

    private suspend fun tryShizuku(
        context: Context,
        commands: List<GrantCommand>,
        interactive: Boolean
    ): GrantReport? {
        if (!isShizukuRunning()) {
            Log.i(TAG, "Shizuku chưa chạy")
            return null
        }
        if (!isShizukuAuthorized()) {
            if (!interactive) {
                Log.i(TAG, "Shizuku chưa cấp phép cho Pods; đường tự động không xin phép")
                return null
            }
            val granted = requestShizukuPermission()
            if (!granted) {
                return GrantReport(
                    source = Source.NONE,
                    results = emptyList(),
                    note = tr(R.string.ui_e90a1efd85)
                )
            }
        }
        val service = bindShizukuService(context) ?: return GrantReport(
            source = Source.NONE,
            results = emptyList(),
            note = tr(R.string.ui_54554a3398)
        )
        return withContext(Dispatchers.IO) {
            val results = commands.map { cmd ->
                val raw = runCatching { service.exec(cmd.command) }
                    .getOrElse { "1\n${it.javaClass.simpleName}: ${it.message}" }
                val exit = raw.substringBefore('\n').trim().toIntOrNull() ?: 1
                CommandResult(
                    label = cmd.label,
                    command = cmd.command,
                    success = exit == 0,
                    output = raw.substringAfter('\n', "").trim(),
                    optional = cmd.optional
                )
            }
            GrantReport(
                source = Source.SHIZUKU,
                results = results,
                note = tr(R.string.ui_95c98ca480)
            )
        }
    }

    private suspend fun requestShizukuPermission(): Boolean {
        ensurePermissionListener()
        return withTimeoutOrNull(60_000) {
            suspendCancellableCoroutine { continuation ->
                shizukuPermissionContinuation = { granted ->
                    if (continuation.isActive) continuation.resume(granted)
                }
                runCatching { Shizuku.requestPermission(SHIZUKU_REQUEST_CODE) }
                    .onFailure {
                        shizukuPermissionContinuation = null
                        if (continuation.isActive) continuation.resume(false)
                    }
            }
        } ?: false
    }

    private fun ensurePermissionListener() {
        if (listenerRegistered) return
        listenerRegistered = true
        runCatching {
            Shizuku.addRequestPermissionResultListener { requestCode, grantResult ->
                if (requestCode == SHIZUKU_REQUEST_CODE) {
                    val granted = grantResult == PackageManager.PERMISSION_GRANTED
                    shizukuPermissionContinuation?.invoke(granted)
                    shizukuPermissionContinuation = null
                }
            }
        }
    }

    private suspend fun bindShizukuService(context: Context): IPodsPrivilegedService? {
        shizukuService?.let { service ->
            val alive = runCatching { service.asBinder().pingBinder() }.getOrDefault(false)
            if (alive) return service
            shizukuService = null
        }
        val args = Shizuku.UserServiceArgs(
            ComponentName(context.packageName, PodsPrivilegedUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("privileged")
            .debuggable(BuildConfig.DEBUG)
            .version(1)
        val bound = withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { continuation ->
                val connection = object : ServiceConnection {
                    override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
                        shizukuConnection.onServiceConnected(name, binder)
                        if (continuation.isActive) continuation.resume(binder != null)
                    }

                    override fun onServiceDisconnected(name: ComponentName?) {
                        shizukuConnection.onServiceDisconnected(name)
                    }
                }
                runCatching { Shizuku.bindUserService(args, connection) }
                    .onFailure {
                        Log.i(TAG, "bindUserService lỗi: ${it.message}")
                        if (continuation.isActive) continuation.resume(false)
                    }
            }
        } ?: false
        return if (bound) shizukuService else null
    }
}
