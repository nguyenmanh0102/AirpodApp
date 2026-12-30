/*
    Pods - phân tích `dumpsys audio` để tìm phiên âm thanh thật của
    app nhạc đang phát.

    Android 14+ ẩn danh mã phiên trong
    AudioManager.getActivePlaybackConfigurations() với app thường
    (sessionId:0, u/pid:-1/-1) và nhiều app nhạc không gửi broadcast
    OPEN_AUDIO_EFFECT_CONTROL_SESSION. Log thật 2026-12-30 cho thấy
    sessions=1 musicSessions=0: hiệu ứng chỉ gắn luồng toàn cục
    session 0, app nhạc bỏ qua nên lọc âm nghe ít khác. Đường đặc
    quyền sẵn có (root/Shizuku) đọc được dòng player trong
    `dumpsys audio`, ví dụ:
    "... u/pid:10303/1234 state:started attr:... sessionId:585".
    Chỉ lấy player đang started, bỏ phiên 0 và phiên của chính
    Pods. Hàm thuần, kiểm chứng được bằng dữ liệu mẫu.
*/

package com.vmtt.podsfake.audio

object AudioSessionDumpParser {

    private val sessionRegex = Regex("""sessionId[:=]\s*(\d+)""")
    private val uidRegex = Regex("""u/pid:(\d+)/""")

    /**
     * Trả các mã phiên của player đang phát (state:started).
     * [ownUid] là UID của Pods để không gắn hiệu ứng vào chính mình.
     */
    fun parseStartedSessions(dump: String, ownUid: Int): List<Int> {
        val sessions = linkedSetOf<Int>()
        dump.lineSequence().forEach { line ->
            if (!line.contains("sessionId")) return@forEach
            val started = line.contains("state:started") ||
                line.contains("state: started") ||
                line.contains("PLAYER_STATE_STARTED")
            if (!started) return@forEach
            val uid = uidRegex.find(line)?.groupValues?.get(1)?.toIntOrNull()
            if (uid != null && uid == ownUid) return@forEach
            val sessionId = sessionRegex.find(line)
                ?.groupValues?.get(1)?.toIntOrNull() ?: return@forEach
            if (sessionId > 0) sessions += sessionId
        }
        return sessions.toList()
    }
}
