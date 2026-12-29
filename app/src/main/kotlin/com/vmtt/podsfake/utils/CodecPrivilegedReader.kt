/*
    Pods - đọc codec A2DP qua root/Shizuku, không cần module Vector.

    Chạy `dumpsys bluetooth_manager` (lọc sẵn dòng codec/MAC cho nhẹ)
    qua đường đặc quyền sẵn có rồi phân tích bằng CodecDumpParser.
    Chỉ đọc trạng thái: đặt ưu tiên AAC vẫn cần module trong tiến
    trình Bluetooth hoặc chọn tay trong Tùy chọn nhà phát triển, vì
    không có lệnh shell an toàn tương đương setCodecConfigPreference.
*/

package com.vmtt.podsfake.utils
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.content.Context
import android.util.Log
import com.vmtt.podsfake.privileged.PrivilegedPermissionManager

object CodecPrivilegedReader {

    // Lọc ngay trong shell: dump đầy đủ rất lớn, chỉ cần dòng codec
    // và dòng địa chỉ MAC để gắn cấu hình với đúng thiết bị.
    private const val DUMP_COMMAND =
        "dumpsys bluetooth_manager 2>/dev/null | " +
            "grep -iE 'codec|sample.?rate|bits.?per.?sample|channel.?mode|" +
            "([0-9a-f]{2}:){5}[0-9a-f]{2}' || true"

    // dumpsys qua su/Shizuku nặng hơn đọc trực tiếp; thẻ giao diện hỏi
    // lại mỗi 5 giây nên giữ kết quả 20 giây để không gọi su liên tục
    // (và không bật hộp xin quyền root lặp lại khi bị từ chối).
    private const val CACHE_MS = 20_000L

    @Volatile
    private var cachedAtMs: Long = 0L

    @Volatile
    private var cachedMac: String? = null

    @Volatile
    private var cachedResult: Pair<AudioCodecQuality.CodecInfo?, String>? = null

    /**
     * Đọc codec qua root (trước) hoặc Shizuku (sau), không tương tác.
     * Trả codec kèm nguồn đọc, hoặc null kèm lý do cụ thể.
     */
    suspend fun read(
        context: Context,
        mac: String?
    ): Pair<AudioCodecQuality.CodecInfo?, String> {
        val now = System.currentTimeMillis()
        cachedResult?.let { cached ->
            if (cachedMac == mac && now - cachedAtMs < CACHE_MS) return cached
        }
        val result = readUncached(context, mac)
        cachedAtMs = now
        cachedMac = mac
        cachedResult = result
        return result
    }

    private suspend fun readUncached(
        context: Context,
        mac: String?
    ): Pair<AudioCodecQuality.CodecInfo?, String> {
        val report = PrivilegedPermissionManager.runCommand(
            context,
            label = tr(R.string.ui_6bb15d206b),
            command = DUMP_COMMAND
        ) ?: return null to
            tr(R.string.ui_8aa9bc2f72)
        val commandResult = report.results.firstOrNull()
            ?: return null to tr(R.string.ui_fb64ba6a67)
        if (!commandResult.success) {
            val detail = commandResult.output.lineSequence()
                .firstOrNull { it.isNotBlank() }?.take(120)
            return null to tr(R.string.ui_49fd8a3c56) +
                (detail?.let { " ($it)" } ?: "")
        }
        val parsed = CodecDumpParser.parse(commandResult.output, mac)
            ?: return null to
                tr(R.string.ui_925612d19b)
        val sourceLabel = when (report.source) {
            PrivilegedPermissionManager.Source.ROOT -> tr(R.string.ui_ebd4b24301)
            PrivilegedPermissionManager.Source.SHIZUKU -> tr(R.string.ui_54afef5092)
            else -> tr(R.string.ui_50a19f377f)
        }
        val info = AudioCodecQuality.CodecInfo(
            readable = true,
            codecType = parsed.codecType,
            sampleRateFlag = parsed.sampleRateFlag,
            bitsFlag = parsed.bitsFlag,
            channelFlag = parsed.channelFlag,
            source = sourceLabel
        )
        Log.i(
            AudioCodecQuality.TAG,
            "codec read via $sourceLabel: ${info.codecName} " +
                "rate=${info.sampleRateFlag} bits=${info.bitsFlag} " +
                "channel=${info.channelFlag}"
        )
        return info to sourceLabel
    }
}
