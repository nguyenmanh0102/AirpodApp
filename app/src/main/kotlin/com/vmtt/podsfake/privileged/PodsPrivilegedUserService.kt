package com.vmtt.podsfake.privileged
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import androidx.annotation.Keep
import com.vmtt.podsfake.utils.AudioCodecQuality
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.exitProcess

/**
 * UserService của Shizuku: Shizuku nạp lớp này vào tiến trình đặc
 * quyền (shell hoặc root) của nó. Chạy lệnh cấp quyền cho Pods và
 * thử đặt ưu tiên codec AAC từ tiến trình đặc quyền theo yêu cầu
 * từ [PrivilegedPermissionManager]; không chạy nền (daemon = false
 * ở phía bind). Shizuku chạy bằng ADB (shell, không root) thường
 * vẫn bị hệ thống chặn ghi ưu tiên codec vì thiếu quyền đặc quyền
 * Bluetooth; Shizuku chạy bằng root thì có cơ hội được chấp nhận.
 * Kết quả thật được báo nguyên văn, không tuyên bố thành công thay
 * cho việc đọc lại codec ở phía app.
 */
@Keep
class PodsPrivilegedUserService : IPodsPrivilegedService.Stub {

    @Volatile
    private var appContext: Context? = null

    @Keep
    constructor() : super()

    @Keep
    constructor(context: Context) : super() {
        appContext = context.applicationContext
    }

    override fun exec(command: String?): String {
        if (command.isNullOrBlank()) return "1\n" + tr(R.string.ui_79491f9a34)
        return try {
            val process = Runtime.getRuntime().exec(arrayOf("sh", "-c", command))
            val output = StringBuilder()
            val reader = Thread {
                BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                    lines.forEach { synchronized(output) { output.appendLine(it) } }
                }
            }
            val errorReader = Thread {
                BufferedReader(InputStreamReader(process.errorStream)).useLines { lines ->
                    lines.forEach { synchronized(output) { output.appendLine(it) } }
                }
            }
            reader.start()
            errorReader.start()
            val exit = process.waitFor()
            reader.join(2_000)
            errorReader.join(2_000)
            "$exit\n${output.toString().trim()}"
        } catch (e: Exception) {
            "1\n${e.javaClass.simpleName}: ${e.message}"
        }
    }

    /**
     * Thử đặt ưu tiên AAC từ tiến trình đặc quyền của Shizuku.
     * Trả "0\n..." khi hệ thống chấp nhận lệnh, "1\nlý do" khi bị
     * chặn; app vẫn đọc lại codec để xác nhận đàm phán thật.
     */
    @SuppressLint("MissingPermission")
    override fun setAacPriority(mac: String?): String {
        val context = appContext
            ?: return "1\n" + tr(R.string.ui_a8dcdf8a72)
        return try {
            val adapter = context.getSystemService(BluetoothManager::class.java)
                ?.adapter
                ?: return "1\n" + tr(R.string.ui_f51387e96a)
            if (!adapter.isEnabled) return "1\n" + tr(R.string.ui_6a0ce7ea64)
            val latch = CountDownLatch(1)
            var outcome: Pair<Boolean, String> =
                false to tr(R.string.ui_d2d9036165)
            val listener = object : BluetoothProfile.ServiceListener {
                override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                    try {
                        val a2dp = proxy as? BluetoothA2dp
                        outcome = if (a2dp == null) {
                            false to tr(R.string.ui_4701b25c11)
                        } else {
                            AudioCodecQuality.setAacPriority(a2dp, mac)
                        }
                    } catch (t: Throwable) {
                        outcome = false to
                            tr(R.string.ui_48aba29983, t.cause?.javaClass?.simpleName ?: t.javaClass.simpleName, t.cause?.message ?: t.message)
                    } finally {
                        try {
                            adapter.closeProfileProxy(BluetoothProfile.A2DP, proxy)
                        } catch (_: Throwable) {
                        }
                        latch.countDown()
                    }
                }

                override fun onServiceDisconnected(profile: Int) {
                    latch.countDown()
                }
            }
            if (!adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP)) {
                return "1\n" + tr(R.string.ui_3b39258636)
            }
            if (!latch.await(6, TimeUnit.SECONDS)) {
                return "1\n" + tr(R.string.ui_f2143da3ed)
            }
            "${if (outcome.first) 0 else 1}\n${outcome.second}"
        } catch (t: Throwable) {
            "1\n" + tr(R.string.ui_36c7c753ba, t.cause?.javaClass?.simpleName ?: t.javaClass.simpleName, t.cause?.message ?: t.message)
        }
    }

    override fun destroy() {
        exitProcess(0)
    }
}
