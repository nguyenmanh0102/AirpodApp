/*
    Pods - thư viện preset EQ dùng chung cho thiết bị hãng khác
    (10 dải) và AirPods (ánh xạ xuống Trầm/Trung/Cao).

    Mỗi preset là mức dB tại 10 tần số giao diện
    31/62/125/250/500/1k/2k/4k/8k/16k Hz. Preset chỉ là điểm
    khởi đầu hợp lý theo thể loại, không phải chuẩn đo của từng
    tai nghe/loa; kéo tay bất kỳ dải nào sẽ chuyển thành Tuỳ chỉnh.
*/

package com.vmtt.podsfake.audio

import com.vmtt.podsfake.R
import com.vmtt.podsfake.i18n.tr
import kotlin.math.roundToInt

data class EqPresetGroup(
    val id: String,
    private val labelRes: Int,
) {
    val label: String get() = tr(labelRes)
}

data class EqPresetDef(
    val id: String,
    val groupId: String,
    private val labelRes: Int,
    /** Mức dB tại 10 tần số 31..16k Hz. */
    val gainsDb: List<Float>,
) {
    val label: String get() = tr(labelRes)

    /** Ánh xạ xuống 3 dải AirPods (0..100, 50 trung tính). */
    fun airPodsLevels(): Triple<Int, Int, Int> {
        fun avg(range: IntRange): Int {
            val values = range.map { gainsDb[it] }
            val average = values.average().toFloat()
            val peak = values.maxByOrNull { kotlin.math.abs(it) } ?: average
            // Trộn đỉnh để preset không bị trung bình hoá quá mềm
            // khi rút 10 dải xuống Trầm/Trung/Cao; hệ số 6,5 thay
            // 5 cũ giúp nghe khác rõ, vẫn kẹp trong 0..100 an toàn.
            val db = average * 0.55f + peak * 0.45f
            return (50f + db * 6.5f).roundToInt().coerceIn(0, 100)
        }
        return Triple(avg(0..3), avg(4..6), avg(7..9))
    }
}

val EQ_PRESET_GROUPS: List<EqPresetGroup> = listOf(
    EqPresetGroup("recommended", R.string.eq_group_recommended),
    EqPresetGroup("vietnamese", R.string.eq_group_vietnamese),
    EqPresetGroup("pop_dance", R.string.eq_group_pop_dance),
    EqPresetGroup("rock", R.string.eq_group_rock),
    EqPresetGroup("jazz_classical", R.string.eq_group_jazz_classical),
    EqPresetGroup("chill", R.string.eq_group_chill),
    EqPresetGroup("content", R.string.eq_group_content),
    EqPresetGroup("boost", R.string.eq_group_boost),
)

private fun preset(
    id: String,
    group: String,
    labelRes: Int,
    vararg gains: Float,
) = EqPresetDef(id, group, labelRes, gains.toList())

val EQ_PRESET_CATALOG: List<EqPresetDef> = listOf(
    // Đề xuất
    preset("balanced", "recommended", R.string.ui_9fe59d4b64,
        0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f),
    preset("bass_warm", "recommended", R.string.ui_d8de4baf85,
        6f, 6f, 5f, 3f, 1f, 0f, 0f, 0f, 1f, 1f),
    preset("vocal", "recommended", R.string.ui_63840d51b0,
        -3f, -2f, -1f, 1f, 3f, 4f, 5f, 4f, 2f, 1f),
    preset("bright", "recommended", R.string.ui_b7f53ed6c5,
        0f, 0f, -1f, -1f, 0f, 1f, 2f, 4f, 5f, 6f),

    // Nhạc Việt
    preset("viet_ballad", "vietnamese", R.string.eq_preset_viet_ballad,
        2f, 3f, 3f, 2f, 2f, 3f, 4f, 3f, 2f, 1f),
    preset("vpop", "vietnamese", R.string.eq_preset_vpop,
        4f, 5f, 4f, 1f, 0f, 2f, 3f, 4f, 4f, 3f),
    preset("bolero", "vietnamese", R.string.eq_preset_bolero,
        3f, 4f, 4f, 3f, 2f, 3f, 3f, 2f, 1f, 0f),
    preset("viet_remix", "vietnamese", R.string.eq_preset_viet_remix,
        7f, 7f, 5f, 2f, -1f, 0f, 2f, 4f, 5f, 4f),

    // Pop & nhảy
    preset("pop", "pop_dance", R.string.eq_preset_pop,
        4f, 4f, 3f, 1f, 0f, 1f, 2f, 3f, 4f, 3f),
    preset("kpop", "pop_dance", R.string.eq_preset_kpop,
        5f, 5f, 3f, 0f, -1f, 1f, 3f, 5f, 5f, 4f),
    preset("edm", "pop_dance", R.string.eq_preset_edm,
        7f, 7f, 5f, 2f, -2f, -1f, 1f, 4f, 6f, 5f),
    preset("dance", "pop_dance", R.string.eq_preset_dance,
        6f, 6f, 4f, 1f, 0f, 1f, 2f, 4f, 5f, 4f),
    preset("hiphop", "pop_dance", R.string.eq_preset_hiphop,
        7f, 7f, 5f, 2f, 0f, 1f, 2f, 3f, 3f, 2f),
    preset("trap", "pop_dance", R.string.eq_preset_trap,
        8f, 8f, 5f, 1f, -2f, 0f, 2f, 4f, 5f, 4f),
    preset("house", "pop_dance", R.string.eq_preset_house,
        6f, 7f, 5f, 2f, 0f, 0f, 2f, 4f, 5f, 4f),

    // Rock & mộc
    preset("rock", "rock", R.string.eq_preset_rock,
        5f, 4f, 3f, 1f, -1f, 0f, 2f, 4f, 5f, 4f),
    preset("metal", "rock", R.string.eq_preset_metal,
        6f, 5f, 3f, 0f, -2f, 0f, 3f, 5f, 6f, 5f),
    preset("acoustic", "rock", R.string.eq_preset_acoustic,
        2f, 2f, 2f, 2f, 3f, 3f, 3f, 4f, 4f, 3f),
    preset("indie", "rock", R.string.eq_preset_indie,
        3f, 3f, 2f, 1f, 2f, 3f, 3f, 3f, 3f, 2f),

    // Jazz & cổ điển
    preset("jazz", "jazz_classical", R.string.eq_preset_jazz,
        3f, 3f, 3f, 2f, 2f, 2f, 2f, 3f, 3f, 2f),
    preset("classical", "jazz_classical", R.string.eq_preset_classical,
        2f, 2f, 1f, 1f, 1f, 1f, 2f, 3f, 4f, 4f),
    preset("piano", "jazz_classical", R.string.eq_preset_piano,
        2f, 2f, 2f, 2f, 2f, 3f, 3f, 3f, 3f, 2f),
    preset("orchestra", "jazz_classical", R.string.eq_preset_orchestra,
        3f, 3f, 2f, 1f, 1f, 2f, 3f, 4f, 4f, 3f),

    // Thư giãn
    preset("rnb", "chill", R.string.eq_preset_rnb,
        5f, 5f, 4f, 2f, 1f, 2f, 3f, 3f, 3f, 2f),
    preset("country", "chill", R.string.eq_preset_country,
        3f, 3f, 2f, 1f, 2f, 3f, 3f, 4f, 4f, 3f),
    preset("lofi", "chill", R.string.eq_preset_lofi,
        4f, 4f, 3f, 2f, 1f, 0f, -1f, -2f, -3f, -4f),
    preset("chill", "chill", R.string.eq_preset_chill,
        3f, 3f, 2f, 1f, 1f, 1f, 1f, 1f, 1f, 0f),

    // Nội dung
    preset("podcast", "content", R.string.ui_podcast_name,
        -5f, -4f, -2f, 0f, 3f, 5f, 5f, 4f, 2f, 0f),
    preset("speech", "content", R.string.eq_preset_speech,
        -4f, -3f, -1f, 1f, 3f, 4f, 4f, 3f, 1f, 0f),
    preset("movie", "content", R.string.ui_73d845f924,
        6f, 5f, 3f, 1f, -1f, -1f, 1f, 3f, 4f, 4f),
    preset("game", "content", R.string.eq_preset_game,
        5f, 4f, 2f, 0f, 1f, 2f, 4f, 5f, 5f, 4f),
    preset("live", "content", R.string.eq_preset_live,
        4f, 4f, 3f, 2f, 1f, 2f, 3f, 4f, 4f, 3f),

    // Tăng cường
    preset("bass_boost", "boost", R.string.eq_preset_bass_boost,
        9f, 8f, 6f, 3f, 0f, 0f, 0f, 0f, 0f, 0f),
    preset("treble_boost", "boost", R.string.eq_preset_treble_boost,
        0f, 0f, 0f, 0f, 0f, 1f, 3f, 5f, 7f, 8f),
    preset("vshape", "boost", R.string.eq_preset_vshape,
        7f, 6f, 4f, 1f, -3f, -3f, 0f, 4f, 6f, 6f),
)

const val EQ_PRESET_CUSTOM_ID = "custom"

fun eqPresetById(id: String): EqPresetDef? =
    EQ_PRESET_CATALOG.firstOrNull { it.id == id }
