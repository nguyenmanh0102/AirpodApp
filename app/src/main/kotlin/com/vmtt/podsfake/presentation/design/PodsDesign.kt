/*
    Pods - AirPods companion app for Android
    Hai phong cách giao diện độc lập, chọn trong tab Cài đặt:
    - Miuix (mặc định): nền xám nhạt, thẻ trắng bo góc lớn, nhóm danh
      sách thẻ, tiêu đề lớn, công tắc kiểu HyperOS; màu nhấn tiết chế
      và có thêm tuỳ chọn bo góc, mật độ, thanh tab, cỡ tiêu đề.
    - Liquid Glass: kính trong sáng kiểu iOS trên nền trung tính mờ,
      viền mảnh bắt sáng, blur thật bằng thư viện Haze sẵn có trong
      project, thanh tab viên kính; tông màu chỉ là sắc thái nhẹ.
    Component tự dựng bằng Compose/Material3 sẵn có, không thêm thư
    viện ngoài để giữ build ổn định. Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.design
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.presentation.icons.PodsIcons
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.HazeBlurDefaults
import dev.chrisbanes.haze.blur.LocalHazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Phong cách giao diện của Pods, chọn trong tab Cài đặt. */
enum class PodsUiStyle {
    MIUIX,
    LIQUID_GLASS
}

/** Chế độ sáng/tối, chọn cạnh Phong cách giao diện trong Cài đặt. */
enum class PodsDarkMode(private val labelRes: Int) {
    // Theo hệ thống là mặc định và đứng đầu; Sáng/Tối là chọn thủ công.
    SYSTEM(R.string.ui_d90f70ae5c),
    LIGHT(R.string.ui_55942c051e),
    DARK(R.string.ui_ca1dd55d70);
    val label: String get() = tr(labelRes)
}

/**
 * Lưu lựa chọn phong cách giao diện bằng SharedPreferences (tránh
 * migration Room), áp dụng ngay qua Compose state, không cần khởi
 * động lại app.
 */
/** Tông nền Liquid Glass: chỉ là sắc thái nhẹ trên nền trung tính. */
enum class PodsGlassPreset(
    private val labelRes: Int,
    val backgroundLight: List<Color>,
    val backgroundDark: List<Color>,
    val orbs: List<Color>,
    val accent: List<Color>
) {
    LOGO(
        R.string.ui_308793c3e8,
        listOf(Color(0xFFF2F2F7), Color(0xFFF2F2F7), Color(0xFFEAF0F9)),
        listOf(Color(0xFF101216), Color(0xFF171B22), Color(0xFF1D232E)),
        listOf(Color(0xFF8EC5FF), Color(0xFFC7B8FF), Color(0xFFBFE9FF)),
        listOf(Color(0xFF007AFF), Color(0xFF2E9BFF))
    ),
    SUNSET(
        R.string.ui_28420d02c8,
        listOf(Color(0xFFF8F4EF), Color(0xFFEEE5DA), Color(0xFFE4D8CB)),
        listOf(Color(0xFF171310), Color(0xFF211A16), Color(0xFF2A211B)),
        listOf(Color(0xFFC8A98C), Color(0xFFD8BFA8), Color(0xFFB9A28F)),
        listOf(Color(0xFFA97A52), Color(0xFFBE9673))
    ),
    OCEAN(
        R.string.ui_66de0c632e,
        listOf(Color(0xFFF2F7F7), Color(0xFFE2EEEE), Color(0xFFD5E4E6)),
        listOf(Color(0xFF0E1517), Color(0xFF142024), Color(0xFF1A2A30)),
        listOf(Color(0xFF8FB8B5), Color(0xFFA8C8C5), Color(0xFF87AFC0)),
        listOf(Color(0xFF4E8587), Color(0xFF6B9C9E))
    ),
    DARK(
        R.string.ui_49a7cd7534,
        listOf(Color(0xFFF4F4F6), Color(0xFFE7E7EB), Color(0xFFDBDBE2)),
        listOf(Color(0xFF0B0B0D), Color(0xFF141418), Color(0xFF1D1D22)),
        listOf(Color(0xFFA8A8B3), Color(0xFF8E8E99), Color(0xFFC2C2CA)),
        listOf(Color(0xFF62626E), Color(0xFF7A7A86))
    );

    val label: String get() = tr(labelRes)
}

/** Sắc kính Liquid Glass, độc lập với sáng/tối của app. */
enum class PodsGlassTint(private val labelRes: Int) {
    CLEAR(R.string.ui_59288e3b69),
    FROSTED(R.string.ui_389debd87d),
    DARK(R.string.ui_401b459ac9);
    val label: String get() = tr(labelRes)
}

/** Màu nhấn Miuix, dùng tiết chế cho công tắc/nút/viên đang chọn. */
enum class PodsMiuixAccent(private val labelRes: Int, val color: Color) {
    BLUE(R.string.ui_4827370b0e, Color(0xFF007AFF)),
    TEAL(R.string.ui_b8cbaa2e3b, Color(0xFF2F8F83)),
    VIOLET(R.string.ui_b65f6a401a, Color(0xFF7B7FA6)),
    ROSE(R.string.ui_c47b2eda04, Color(0xFFC46A86)),
    AMBER(R.string.ui_147623ea2d, Color(0xFFC47A3A)),
    GRAPHITE(R.string.ui_1bcd6f4ca7, Color(0xFF55565E));
    val label: String get() = tr(labelRes)
}

enum class PodsMiuixDensity(private val labelRes: Int, val factor: Float) {
    COMPACT(R.string.ui_6b692c870d, 0.78f),
    STANDARD(R.string.ui_86972c99b9, 1f),
    SPACIOUS(R.string.ui_6b971f87c5, 1.22f);
    val label: String get() = tr(labelRes)
}

enum class PodsMiuixTabStyle(private val labelRes: Int) {
    FLOATING(R.string.ui_d77da8decd),
    DOCKED(R.string.ui_911822e4e9),
    COMPACT(R.string.ui_b123316808);
    val label: String get() = tr(labelRes)
}

enum class PodsMiuixCardStyle(private val labelRes: Int) {
    WHITE(R.string.ui_1afb95bfaa),
    FLAT(R.string.ui_637aaa6df7),
    OUTLINED(R.string.ui_df1a2d2598);
    val label: String get() = tr(labelRes)
}

object PodsUiStyleStore {
    private const val PREFS = "pods_ui"
    private const val KEY_STYLE = "ui_style"
    private const val KEY_PRESET = "glass_preset"
    private const val KEY_CORNER = "glass_corner_dp"
    private const val KEY_EDGE = "glass_edge_brightness"
    private const val KEY_DARK_MODE = "dark_mode"
    private const val KEY_GLASS_TINT = "glass_tint"
    private const val KEY_GLASS_TRANSPARENCY = "glass_transparency"
    private const val KEY_GLASS_BLUR = "glass_blur_dp"
    private const val KEY_APP_BLUR_ENABLED = "app_blur_enabled"
    private const val KEY_GLASS_REFRACTION = "glass_refraction"
    private const val KEY_GLASS_PRESS_BEND = "glass_press_bend"
    private const val KEY_MIUIX_ACCENT = "miuix_accent"
    private const val KEY_MIUIX_CORNER = "miuix_corner_dp"
    private const val KEY_MIUIX_DENSITY = "miuix_density"
    private const val KEY_MIUIX_TAB = "miuix_tab_style"
    private const val KEY_MIUIX_TITLE = "miuix_title_sp"
    private const val KEY_MIUIX_CARD = "miuix_card_style"
    private const val KEY_HAPTICS = "haptics_enabled"
    private const val KEY_IOS_LOOK = "ios_look_v1"

    const val DEFAULT_CORNER_DP = 28f
    const val MIN_CORNER_DP = 8f
    const val MAX_CORNER_DP = 40f
    const val DEFAULT_EDGE = 1f
    const val MAX_EDGE = 2f
    const val DEFAULT_GLASS_TRANSPARENCY = 0.70f
    const val DEFAULT_GLASS_BLUR_DP = 24f
    const val DEFAULT_GLASS_REFRACTION = 0.80f
    const val DEFAULT_MIUIX_CORNER_DP = 24f
    const val DEFAULT_MIUIX_TITLE_SP = 30f

    var style by mutableStateOf(PodsUiStyle.LIQUID_GLASS)
        private set

    /** Mặc định Sáng; lựa chọn đã lưu của người dùng vẫn giữ nguyên. */
    var darkMode by mutableStateOf(PodsDarkMode.LIGHT)
        private set

    var glassPreset by mutableStateOf(PodsGlassPreset.LOGO)
        private set
    var glassCornerDp by mutableStateOf(DEFAULT_CORNER_DP)
        private set
    var glassEdgeBrightness by mutableStateOf(DEFAULT_EDGE)
        private set
    var glassTint by mutableStateOf(PodsGlassTint.CLEAR)
        private set
    var glassTransparency by mutableStateOf(DEFAULT_GLASS_TRANSPARENCY)
        private set
    /** Mức làm mờ toàn app (dp), dùng chung Miuix và Liquid Glass.
     *  Khóa lưu giữ nguyên glass_blur_dp để nâng cấp không mất mức cũ. */
    var appBlurDp by mutableStateOf(DEFAULT_GLASS_BLUR_DP)
        private set
    var appBlurEnabled by mutableStateOf(true)
        private set
    var glassRefraction by mutableStateOf(DEFAULT_GLASS_REFRACTION)
        private set
    var glassPressBend by mutableStateOf(true)
        private set

    var miuixAccent by mutableStateOf(PodsMiuixAccent.BLUE)
        private set
    var miuixCornerDp by mutableStateOf(DEFAULT_MIUIX_CORNER_DP)
        private set
    var miuixDensity by mutableStateOf(PodsMiuixDensity.STANDARD)
        private set
    var miuixTabStyle by mutableStateOf(PodsMiuixTabStyle.FLOATING)
        private set
    var miuixTitleSp by mutableStateOf(DEFAULT_MIUIX_TITLE_SP)
        private set
    var miuixCardStyle by mutableStateOf(PodsMiuixCardStyle.WHITE)
        private set

    /** Rung phản hồi khi chạm tab/công tắc/nút; mặc định bật. */
    var hapticsEnabled by mutableStateOf(true)
        private set

    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Chuyển một lần sang giao diện sáng kiểu iOS; sau đó người
        // dùng vẫn đổi lại được trong Cài đặt.
        if (!prefs.getBoolean(KEY_IOS_LOOK, false)) {
            prefs.edit()
                .putString(KEY_STYLE, PodsUiStyle.LIQUID_GLASS.name)
                .putString(KEY_DARK_MODE, PodsDarkMode.LIGHT.name)
                .putString(KEY_PRESET, PodsGlassPreset.LOGO.name)
                .putString(KEY_GLASS_TINT, PodsGlassTint.CLEAR.name)
                .putBoolean(KEY_IOS_LOOK, true)
                .apply()
        }
        style = PodsUiStyle.entries.firstOrNull {
            it.name == prefs.getString(KEY_STYLE, null)
        } ?: PodsUiStyle.LIQUID_GLASS
        glassPreset = PodsGlassPreset.entries.firstOrNull {
            it.name == prefs.getString(KEY_PRESET, null)
        } ?: PodsGlassPreset.LOGO
        glassCornerDp = prefs.getFloat(KEY_CORNER, DEFAULT_CORNER_DP)
            .coerceIn(MIN_CORNER_DP, MAX_CORNER_DP)
        glassEdgeBrightness = prefs.getFloat(KEY_EDGE, DEFAULT_EDGE)
            .coerceIn(0f, MAX_EDGE)
        darkMode = PodsDarkMode.entries.firstOrNull {
            it.name == prefs.getString(KEY_DARK_MODE, null)
        } ?: PodsDarkMode.LIGHT
        glassTint = PodsGlassTint.entries.firstOrNull {
            it.name == prefs.getString(KEY_GLASS_TINT, null)
        } ?: PodsGlassTint.CLEAR
        glassTransparency = prefs.getFloat(
            KEY_GLASS_TRANSPARENCY, DEFAULT_GLASS_TRANSPARENCY
        ).coerceIn(0.20f, 0.90f)
        appBlurDp = prefs.getFloat(KEY_GLASS_BLUR, DEFAULT_GLASS_BLUR_DP)
            .coerceIn(0f, 40f)
        appBlurEnabled = if (prefs.contains(KEY_APP_BLUR_ENABLED)) {
            prefs.getBoolean(KEY_APP_BLUR_ENABLED, true)
        } else {
            appBlurDp > 0f
        }
        glassRefraction = prefs.getFloat(
            KEY_GLASS_REFRACTION, DEFAULT_GLASS_REFRACTION
        ).coerceIn(0f, 1.10f)
        glassPressBend = prefs.getBoolean(KEY_GLASS_PRESS_BEND, true)
        miuixAccent = PodsMiuixAccent.entries.firstOrNull {
            it.name == prefs.getString(KEY_MIUIX_ACCENT, null)
        } ?: PodsMiuixAccent.BLUE
        miuixCornerDp = prefs.getFloat(KEY_MIUIX_CORNER, DEFAULT_MIUIX_CORNER_DP)
            .coerceIn(12f, 36f)
        miuixDensity = PodsMiuixDensity.entries.firstOrNull {
            it.name == prefs.getString(KEY_MIUIX_DENSITY, null)
        } ?: PodsMiuixDensity.STANDARD
        miuixTabStyle = PodsMiuixTabStyle.entries.firstOrNull {
            it.name == prefs.getString(KEY_MIUIX_TAB, null)
        } ?: PodsMiuixTabStyle.FLOATING
        miuixTitleSp = prefs.getFloat(KEY_MIUIX_TITLE, DEFAULT_MIUIX_TITLE_SP)
            .coerceIn(24f, 36f)
        miuixCardStyle = PodsMiuixCardStyle.entries.firstOrNull {
            it.name == prefs.getString(KEY_MIUIX_CARD, null)
        } ?: PodsMiuixCardStyle.WHITE
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true)
    }

    private fun save(context: Context, block: android.content.SharedPreferences.Editor.() -> Unit) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply(block).apply()
    }

    fun set(context: Context, newStyle: PodsUiStyle) {
        style = newStyle
        save(context) { putString(KEY_STYLE, newStyle.name) }
    }

    fun setDarkMode(context: Context, mode: PodsDarkMode) {
        darkMode = mode
        save(context) { putString(KEY_DARK_MODE, mode.name) }
    }

    fun setGlassPreset(context: Context, preset: PodsGlassPreset) {
        glassPreset = preset
        save(context) { putString(KEY_PRESET, preset.name) }
    }

    fun setGlassCornerDp(context: Context, value: Float) {
        glassCornerDp = value.coerceIn(MIN_CORNER_DP, MAX_CORNER_DP)
        save(context) { putFloat(KEY_CORNER, glassCornerDp) }
    }

    fun setGlassEdgeBrightness(context: Context, value: Float) {
        glassEdgeBrightness = value.coerceIn(0f, MAX_EDGE)
        save(context) { putFloat(KEY_EDGE, glassEdgeBrightness) }
    }

    fun setGlassTint(context: Context, tint: PodsGlassTint) {
        glassTint = tint
        save(context) { putString(KEY_GLASS_TINT, tint.name) }
    }

    fun setGlassTransparency(context: Context, value: Float) {
        glassTransparency = value.coerceIn(0.20f, 0.90f)
        save(context) { putFloat(KEY_GLASS_TRANSPARENCY, glassTransparency) }
    }

    fun setAppBlurDp(context: Context, value: Float) {
        appBlurDp = value.coerceIn(0f, 40f)
        save(context) { putFloat(KEY_GLASS_BLUR, appBlurDp) }
    }

    fun setAppBlurEnabled(context: Context, enabled: Boolean) {
        appBlurEnabled = enabled
        save(context) { putBoolean(KEY_APP_BLUR_ENABLED, enabled) }
    }

    fun setGlassRefraction(context: Context, value: Float) {
        glassRefraction = value.coerceIn(0f, 1.10f)
        save(context) { putFloat(KEY_GLASS_REFRACTION, glassRefraction) }
    }

    fun setGlassPressBend(context: Context, enabled: Boolean) {
        glassPressBend = enabled
        save(context) { putBoolean(KEY_GLASS_PRESS_BEND, enabled) }
    }

    fun setMiuixAccent(context: Context, accent: PodsMiuixAccent) {
        miuixAccent = accent
        save(context) { putString(KEY_MIUIX_ACCENT, accent.name) }
    }

    fun setMiuixCornerDp(context: Context, value: Float) {
        miuixCornerDp = value.coerceIn(12f, 36f)
        save(context) { putFloat(KEY_MIUIX_CORNER, miuixCornerDp) }
    }

    fun setMiuixDensity(context: Context, density: PodsMiuixDensity) {
        miuixDensity = density
        save(context) { putString(KEY_MIUIX_DENSITY, density.name) }
    }

    fun setMiuixTabStyle(context: Context, tabStyle: PodsMiuixTabStyle) {
        miuixTabStyle = tabStyle
        save(context) { putString(KEY_MIUIX_TAB, tabStyle.name) }
    }

    fun setMiuixTitleSp(context: Context, value: Float) {
        miuixTitleSp = value.coerceIn(24f, 36f)
        save(context) { putFloat(KEY_MIUIX_TITLE, miuixTitleSp) }
    }

    fun setMiuixCardStyle(context: Context, cardStyle: PodsMiuixCardStyle) {
        miuixCardStyle = cardStyle
        save(context) { putString(KEY_MIUIX_CARD, cardStyle.name) }
    }

    fun setHapticsEnabled(context: Context, enabled: Boolean) {
        hapticsEnabled = enabled
        save(context) { putBoolean(KEY_HAPTICS, enabled) }
    }

    fun resetGlass(context: Context) {
        setGlassPreset(context, PodsGlassPreset.LOGO)
        setGlassCornerDp(context, DEFAULT_CORNER_DP)
        setGlassEdgeBrightness(context, DEFAULT_EDGE)
        setGlassTint(context, PodsGlassTint.CLEAR)
        setGlassTransparency(context, DEFAULT_GLASS_TRANSPARENCY)
        setGlassRefraction(context, DEFAULT_GLASS_REFRACTION)
        setGlassPressBend(context, true)
    }

    fun resetMiuix(context: Context) {
        setMiuixAccent(context, PodsMiuixAccent.BLUE)
        setMiuixCornerDp(context, DEFAULT_MIUIX_CORNER_DP)
        setMiuixDensity(context, PodsMiuixDensity.STANDARD)
        setMiuixTabStyle(context, PodsMiuixTabStyle.FLOATING)
        setMiuixTitleSp(context, DEFAULT_MIUIX_TITLE_SP)
        setMiuixCardStyle(context, PodsMiuixCardStyle.WHITE)
    }
}

/**
 * Bo góc bề mặt kính theo thanh trượt tuỳ chỉnh (chỉ Liquid Glass;
 * Miuix giữ bo góc mặc định truyền vào).
 */
@Composable
fun podsCornerDp(scale: Float = 1f, miuixDp: Float = 28f): androidx.compose.ui.unit.Dp =
    if (LocalPodsUiStyle.current == PodsUiStyle.LIQUID_GLASS) {
        (PodsUiStyleStore.glassCornerDp * scale).dp
    } else {
        // Bo góc Miuix tuỳ chỉnh tỉ lệ theo mốc thẻ 24dp mặc định.
        (miuixDp * PodsUiStyleStore.miuixCornerDp / 24f).coerceIn(6f, 40f).dp
    }

/** Đọc phong cách hiện tại; tự nạp lựa chọn đã lưu ở lần gọi đầu. */
@Composable
fun rememberPodsUiStyle(): PodsUiStyle {
    val context = LocalContext.current
    remember { PodsUiStyleStore.init(context) }
    return PodsUiStyleStore.style
}

val LocalPodsUiStyle = compositionLocalOf { PodsUiStyle.MIUIX }

/** Giao diện tối đang áp dụng thật (đã giải quyết Theo hệ thống). */
val LocalPodsDarkTheme = compositionLocalOf { false }

/** Đọc chế độ sáng/tối hiện tại; tự nạp lựa chọn đã lưu. */
@Composable
fun rememberPodsDarkTheme(): Boolean {
    val context = LocalContext.current
    remember { PodsUiStyleStore.init(context) }
    return when (PodsUiStyleStore.darkMode) {
        PodsDarkMode.LIGHT -> false
        PodsDarkMode.DARK -> true
        PodsDarkMode.SYSTEM -> isSystemInDarkTheme()
    }
}

/** Nguồn blur cho thẻ kính Liquid Glass; null khi ở phong cách Miuix. */
val LocalPodsHazeInput = compositionLocalOf<HazeInput?> { null }

object PodsColors {
    // Bảng màu Miuix/HyperOS
    val Background = Color(0xFFF2F2F7)
    val CardWhite = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF000000)
    val TextSecondary = Color(0xFF8A8A8E)
    val Divider = Color(0x2E3C3C43)
    val MiuixBlue = Color(0xFF007AFF)
    val SwitchOffTrack = Color(0xFFE9E9EA)

    // Màu chức năng đã hạ độ rực để toàn app trung tính, tinh tế.
    val ElectricBlue = Color(0xFF007AFF)
    val Violet = Color(0xFF5856D6)
    val PulsePink = Color(0xFFFF2D55)
    val Success = Color(0xFF34C759)
    val Danger = Color(0xFFFF3B30)
    val HeroDark = Color(0xFF171A20)

    /** Màu nhấn duy nhất của phong cách đang chọn. */
    val Accent: Color
        get() = if (PodsUiStyleStore.style == PodsUiStyle.LIQUID_GLASS) {
            PodsUiStyleStore.glassPreset.accent.first()
        } else {
            PodsUiStyleStore.miuixAccent.color
        }

    /**
     * Bề mặt đang chọn: chuyển sắc rất nhẹ trong cùng một họ màu,
     * không còn gradient xanh-tím-hồng rực như trước.
     */
    val AccentGradient: Brush
        get() = if (PodsUiStyleStore.style == PodsUiStyle.LIQUID_GLASS) {
            Brush.horizontalGradient(PodsUiStyleStore.glassPreset.accent)
        } else {
            Brush.horizontalGradient(
                listOf(Accent, lerp(Accent, Color(0xFF8FA6B8), 0.22f))
            )
        }

    fun glassBackground(dark: Boolean): Brush =
        Brush.linearGradient(
            if (dark) PodsUiStyleStore.glassPreset.backgroundDark
            else PodsUiStyleStore.glassPreset.backgroundLight
        )
}

/** Màu sắc theo phong cách giao diện đang chọn. */
data class PodsPalette(
    val isGlass: Boolean,
    val isDark: Boolean,
    val backgroundColor: Color,
    val sheetColor: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val cardColor: Color,
    val cardBorder: Color,
    val pillTrack: Color,
    val tabBarColor: Color,
    val arcTrack: Color,
    val switchCheckedTrack: Color,
    val switchOffTrack: Color
)

@Composable
fun podsPalette(): PodsPalette {
    val dark = LocalPodsDarkTheme.current
    val target = if (LocalPodsUiStyle.current == PodsUiStyle.LIQUID_GLASS) {
        // Kính iOS: sáng thì trong sáng chữ tối, tối thì kính xám
        // sâu chữ sáng. Sắc kính chỉ đổi độ phủ của lớp kính.
        val tint = PodsUiStyleStore.glassTint
        val darkGlass = dark || tint == PodsGlassTint.DARK
        val baseAlpha = 0.035f +
            (1f - PodsUiStyleStore.glassTransparency) * 0.30f
        val cardAlpha = when (tint) {
            PodsGlassTint.CLEAR -> baseAlpha
            PodsGlassTint.FROSTED -> baseAlpha + 0.13f
            PodsGlassTint.DARK -> baseAlpha + 0.20f
        }.coerceIn(0.03f, 0.48f).let {
            // Nền sáng cần lớp trắng dày, nếu không thẻ chìm vào nền.
            if (darkGlass) it else (it + 0.56f).coerceAtMost(0.92f)
        }
        val tintColor = if (tint == PodsGlassTint.DARK) {
            Color(0xFF111318)
        } else {
            Color.White
        }
        val foreground = if (darkGlass) Color.White else Color(0xFF15171C)
        PodsPalette(
            isGlass = true,
            isDark = dark,
            backgroundColor = if (dark) {
                PodsUiStyleStore.glassPreset.backgroundDark.first()
            } else {
                PodsUiStyleStore.glassPreset.backgroundLight.first()
            },
            sheetColor = when {
                tint == PodsGlassTint.DARK -> Color(0xFF15171C)
                dark -> Color(0xFF1B1F27)
                else -> Color(0xFFF7F8FA)
            },
            textPrimary = foreground,
            textSecondary = foreground.copy(alpha = if (darkGlass) 0.68f else 0.58f),
            divider = foreground.copy(alpha = if (darkGlass) 0.14f else 0.10f),
            cardColor = tintColor.copy(alpha = cardAlpha),
            cardBorder = Color.White.copy(
                alpha = ((if (darkGlass) 0.30f else 0.62f) *
                    PodsUiStyleStore.glassEdgeBrightness).coerceIn(0f, 0.92f)
            ),
            pillTrack = if (darkGlass) {
                tintColor.copy(alpha = (cardAlpha + 0.05f).coerceAtMost(0.52f))
            } else {
                Color(0x1F767680)
            },
            tabBarColor = tintColor.copy(alpha = (cardAlpha + 0.04f).coerceAtMost(if (darkGlass) 0.50f else 0.82f)),
            arcTrack = foreground.copy(alpha = if (darkGlass) 0.16f else 0.12f),
            switchCheckedTrack = PodsColors.Success,
            switchOffTrack = foreground.copy(alpha = if (darkGlass) 0.22f else 0.16f)
        )
    } else if (dark) {
        val card = when (PodsUiStyleStore.miuixCardStyle) {
            PodsMiuixCardStyle.WHITE -> Color(0xFF1C1C22)
            PodsMiuixCardStyle.FLAT -> Color(0xFF17171D)
            PodsMiuixCardStyle.OUTLINED -> Color(0xFF0E0E12)
        }
        PodsPalette(
            isGlass = false,
            isDark = true,
            backgroundColor = Color(0xFF0E0E12),
            sheetColor = Color(0xFF1C1C22),
            textPrimary = Color(0xFFF5F5F7),
            textSecondary = Color(0xFF9A9AA3),
            divider = Color.White.copy(alpha = 0.10f),
            cardColor = card,
            cardBorder = Color.White.copy(
                alpha = if (PodsUiStyleStore.miuixCardStyle ==
                    PodsMiuixCardStyle.OUTLINED
                ) 0.16f else 0.06f
            ),
            pillTrack = Color(0xFF2A2A32),
            tabBarColor = Color(0xFF1C1C22),
            arcTrack = Color(0xFF33333C),
            switchCheckedTrack = PodsColors.Success,
            switchOffTrack = Color(0xFF3A3A44)
        )
    } else {
        val card = when (PodsUiStyleStore.miuixCardStyle) {
            PodsMiuixCardStyle.WHITE -> PodsColors.CardWhite
            PodsMiuixCardStyle.FLAT -> Color(0xFFECECF1)
            PodsMiuixCardStyle.OUTLINED -> PodsColors.Background
        }
        PodsPalette(
            isGlass = false,
            isDark = false,
            backgroundColor = PodsColors.Background,
            sheetColor = Color.White,
            textPrimary = PodsColors.TextPrimary,
            textSecondary = PodsColors.TextSecondary,
            divider = PodsColors.Divider,
            cardColor = card,
            cardBorder = if (PodsUiStyleStore.miuixCardStyle ==
                PodsMiuixCardStyle.OUTLINED
            ) Color(0xFFD8D8E0) else Color.Transparent,
            pillTrack = Color(0xFFEFEFF0),
            tabBarColor = PodsColors.CardWhite,
            arcTrack = Color(0xFFE9E9F0),
            switchCheckedTrack = PodsColors.Success,
            switchOffTrack = PodsColors.SwitchOffTrack
        )
    }
    // Chuyển sáng/tối mượt toàn app: mọi màu palette nội suy 450ms
    // thay vì nhảy cứng, kể cả khi hệ thống tự đổi theo thời gian thực.
    val spec = tween<Color>(durationMillis = 450)
    return target.copy(
        backgroundColor = animateColorAsState(target.backgroundColor, spec, label = "paletteBackground").value,
        sheetColor = animateColorAsState(target.sheetColor, spec, label = "paletteSheet").value,
        textPrimary = animateColorAsState(target.textPrimary, spec, label = "paletteText").value,
        textSecondary = animateColorAsState(target.textSecondary, spec, label = "paletteTextSecondary").value,
        divider = animateColorAsState(target.divider, spec, label = "paletteDivider").value,
        cardColor = animateColorAsState(target.cardColor, spec, label = "paletteCard").value,
        cardBorder = animateColorAsState(target.cardBorder, spec, label = "paletteCardBorder").value,
        pillTrack = animateColorAsState(target.pillTrack, spec, label = "palettePill").value,
        tabBarColor = animateColorAsState(target.tabBarColor, spec, label = "paletteTabBar").value,
        arcTrack = animateColorAsState(target.arcTrack, spec, label = "paletteArc").value,
        switchCheckedTrack = animateColorAsState(target.switchCheckedTrack, spec, label = "paletteSwitchOn").value,
        switchOffTrack = animateColorAsState(target.switchOffTrack, spec, label = "paletteSwitchOff").value
    )
}

/**
 * Mờ nền cửa sổ thật (real window blur): khi ở Liquid Glass, cửa
 * sổ Activity được gắn FLAG_BLUR_BEHIND với bán kính theo tuỳ chọn
 * độ mờ kính, để hệ thống (SurfaceFlinger) làm mờ thật nội dung
 * phía sau cửa sổ. Máy/ColorOS tắt cross-window blur thì bỏ qua
 * lặng lẽ và kính mờ Haze trong app vẫn là lớp dự phòng, không vỡ
 * hình. Rời Liquid Glass là gỡ cờ ngay.
 */
@Composable
private fun PodsRealWindowBlur(enabled: Boolean, blurDp: Float) {
    val context = LocalContext.current
    DisposableEffect(context, enabled, blurDp) {
        val activity = generateSequence(context) {
            (it as? ContextWrapper)?.baseContext
        }.filterIsInstance<Activity>().firstOrNull()
        val window = activity?.window
        if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val wm = context.getSystemService(Context.WINDOW_SERVICE)
                    as? WindowManager
                if (enabled && wm?.isCrossWindowBlurEnabled == true) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    val attrs = window.attributes
                    attrs.blurBehindRadius =
                        (blurDp * context.resources.displayMetrics.density)
                            .toInt().coerceIn(0, 120)
                    window.attributes = attrs
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                }
            }
        }
        onDispose {
            if (window != null &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            ) {
                runCatching {
                    window.clearFlags(
                        WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    )
                }
            }
        }
    }
}

/**
 * Mức mờ áp dụng thật: tắt thì 0; tiết kiệm pin giới hạn 12dp,
 * giảm chuyển động của hệ thống giới hạn 16dp để nhẹ máy. Chỉ lớp
 * nền/thẻ kính bị mờ, chữ và icon luôn ở lớp trên sắc nét.
 */
@Composable
fun rememberEffectiveAppBlurDp(): Float {
    val context = LocalContext.current
    val enabled = PodsUiStyleStore.appBlurEnabled
    val level = PodsUiStyleStore.appBlurDp
    return remember(context, enabled, level) {
        if (!enabled) {
            0f
        } else {
            val powerSave = runCatching {
                context.getSystemService(PowerManager::class.java)
                    ?.isPowerSaveMode == true
            }.getOrDefault(false)
            val reduceMotion = runCatching {
                Settings.Global.getFloat(
                    context.contentResolver,
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1f
                ) == 0f
            }.getOrDefault(false)
            when {
                powerSave -> level.coerceAtMost(12f)
                reduceMotion -> level.coerceAtMost(16f)
                else -> level
            }
        }
    }
}

@Composable
fun PodsBackground(content: @Composable () -> Unit) {
    val style = rememberPodsUiStyle()
    val dark = rememberPodsDarkTheme()
    val effectiveBlurDp = rememberEffectiveAppBlurDp()
    PodsRealWindowBlur(
        enabled = PodsUiStyleStore.appBlurEnabled,
        blurDp = effectiveBlurDp
    )
    if (style == PodsUiStyle.LIQUID_GLASS) {
        val hazeState = rememberHazeState()
        val targetBackground = if (dark) {
            PodsUiStyleStore.glassPreset.backgroundDark
        } else {
            PodsUiStyleStore.glassPreset.backgroundLight
        }
        val backgroundSpec = tween<Color>(durationMillis = 450)
        val animatedBackground = listOf(
            animateColorAsState(targetBackground[0], backgroundSpec, label = "glassBackground0").value,
            animateColorAsState(targetBackground[1], backgroundSpec, label = "glassBackground1").value,
            animateColorAsState(targetBackground[2], backgroundSpec, label = "glassBackground2").value
        )
        val orbAlpha0 by animateFloatAsState(if (dark) 0.20f else 0.34f, tween(450), label = "glassOrb0")
        val orbAlpha1 by animateFloatAsState(if (dark) 0.16f else 0.28f, tween(450), label = "glassOrb1")
        val orbAlpha2 by animateFloatAsState(if (dark) 0.18f else 0.30f, tween(450), label = "glassOrb2")
        // Làm mờ toàn app là tuỳ chọn duy nhất trong thẻ Ứng dụng,
        // dùng chung cho cả Miuix và Liquid Glass.
        val glassBlurStyle = HazeBlurDefaults.style.then {
            backgroundColor(
                if (dark) Color(0xFF171B22).copy(alpha = 0.22f)
                else Color(0xFFF7F8FA).copy(alpha = 0.16f)
            )
            blurRadius(effectiveBlurDp.dp)
            noiseFactor(0.012f)
            alpha(0.94f)
        }
        CompositionLocalProvider(
            LocalPodsUiStyle provides style,
            LocalPodsDarkTheme provides dark,
            LocalPodsHazeInput provides HazeInput.Sources(hazeState),
            LocalHazeBlurStyle provides glassBlurStyle
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Nền trung tính + sắc thái rất nhẹ là nguồn blur cho thẻ kính
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .background(Brush.linearGradient(animatedBackground))
                ) {
                    Box(
                        modifier = Modifier
                            .size(340.dp)
                            .offset(x = (-110).dp, y = (-90).dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        PodsUiStyleStore.glassPreset.orbs[0].copy(alpha = orbAlpha0),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(360.dp)
                            .offset(x = 190.dp, y = 300.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        PodsUiStyleStore.glassPreset.orbs[1].copy(alpha = orbAlpha1),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(300.dp)
                            .offset(x = (-80).dp, y = 620.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        PodsUiStyleStore.glassPreset.orbs[2].copy(alpha = orbAlpha2),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    // Visualization nằm trong nguồn blur, dưới thẻ
                    // kính và mọi nội dung nên không che chữ/icon.
                    PodsVisualizationBackground(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                content()
            }
        }
    } else {
        val hazeState = rememberHazeState()
        val miuixBlurStyle = HazeBlurDefaults.style.then {
            backgroundColor(
                if (dark) Color(0xFF17171D).copy(alpha = 0.20f)
                else Color.White.copy(alpha = 0.14f)
            )
            blurRadius(effectiveBlurDp.dp)
            noiseFactor(0.010f)
            alpha(0.94f)
        }
        CompositionLocalProvider(
            LocalPodsUiStyle provides style,
            LocalPodsDarkTheme provides dark,
            LocalPodsHazeInput provides HazeInput.Sources(hazeState),
            LocalHazeBlurStyle provides miuixBlurStyle
        ) {
            val animatedBackground by animateColorAsState(
                if (dark) Color(0xFF0E0E12) else PodsColors.Background,
                tween(durationMillis = 450),
                label = "miuixBackground"
            )
            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .background(animatedBackground)
                ) {
                    PodsVisualizationBackground(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                content()
            }
        }
    }
}

/** Tiêu đề lớn ở đầu mỗi màn hình. */
@Composable
fun PodsLargeTitle(title: String, subtitle: String? = null) {
    val palette = podsPalette()
    val density = if (palette.isGlass) 1f else PodsUiStyleStore.miuixDensity.factor
    Column(
        modifier = Modifier.padding(
            start = 4.dp,
            top = (18f * density).dp,
            bottom = (6f * density).dp
        )
    ) {
        Text(
            text = title,
            fontSize = if (palette.isGlass) 30.sp
                else PodsUiStyleStore.miuixTitleSp.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }
    }
}

/**
 * Thẻ nhóm: trắng bo góc lớn ở Miuix; kính mờ trong suốt, viền sáng
 * và blur nền thật (Haze) ở Liquid Glass.
 */
@Composable
fun PodsCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val palette = podsPalette()
    val hazeInput = LocalPodsHazeInput.current
    val corner = podsCornerDp(miuixDp = 24f)
    val shape = RoundedCornerShape(corner)
    Box(modifier = modifier.fillMaxWidth()) {
        // Lớp nền kính rỗng: khúc xạ + blur nền thật chỉ ở đây.
        // Nội dung (icon/chữ) ở lớp trên không bị shader bẻ cong
        // hay cắt ngang khi ấn, đây là cách sửa lỗi icon bị cắt.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (palette.isGlass) {
                        Modifier.liquidGlassRefraction(cornerRadius = corner)
                    } else Modifier
                )
                .clip(shape)
                .then(
                    if (PodsUiStyleStore.appBlurEnabled && hazeInput != null) {
                        Modifier.hazeBlur(input = hazeInput)
                    } else Modifier
                )
                .background(
                    if (palette.isGlass) {
                        Brush.linearGradient(
                            listOf(
                                palette.cardColor.copy(
                                    alpha = (palette.cardColor.alpha + 0.05f)
                                        .coerceAtMost(0.55f)
                                ),
                                palette.cardColor.copy(
                                    alpha = palette.cardColor.alpha * 0.55f
                                )
                            )
                        )
                    } else {
                        val miuixCard = if (PodsUiStyleStore.appBlurEnabled) {
                            palette.cardColor.copy(alpha = 0.76f)
                        } else {
                            palette.cardColor
                        }
                        Brush.linearGradient(listOf(miuixCard, miuixCard))
                    }
                )
                .then(
                    if (palette.cardBorder != Color.Transparent) {
                        Modifier.border(
                            if (palette.isGlass) 0.7.dp else 1.dp,
                            palette.cardBorder,
                            shape
                        )
                    } else Modifier
                )
        )
        val density = if (palette.isGlass) 1f
            else PodsUiStyleStore.miuixDensity.factor
        Column(
            modifier = Modifier.padding(
                horizontal = (18f * density).dp,
                vertical = (16f * density).dp
            )
        ) { content() }
    }
}

/** Nhãn nhóm nhỏ phía trên thẻ. */
@Composable
fun PodsGroupLabel(text: String) {
    val palette = podsPalette()
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textSecondary,
        modifier = Modifier.padding(
            start = 16.dp,
            bottom = if (palette.isGlass) 8.dp
                else (8f * PodsUiStyleStore.miuixDensity.factor).dp
        )
    )
}

@Composable
fun PodsDivider() {
    val palette = podsPalette()
    HorizontalDivider(
        modifier = Modifier.padding(start = 54.dp),
        thickness = 0.6.dp,
        color = palette.divider
    )
}

/**
 * Ô biểu tượng đầu dòng: nền màu chức năng rất nhạt, hình nét mảnh
 * cùng màu. Liquid Glass giữ nền kính trung tính để không màu mè.
 */
@Composable
fun PodsIconChip(icon: ImageVector, tint: Color = PodsColors.Accent) {
    val palette = podsPalette()
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                (if (palette.isGlass) palette.textPrimary else tint)
                    .copy(
                        alpha = if (palette.isGlass) 0.08f
                            else if (palette.isDark) 0.24f else 0.13f
                    )
            )
            .then(
                if (palette.isGlass) {
                    Modifier.border(0.7.dp, palette.cardBorder, RoundedCornerShape(11.dp))
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (palette.isGlass) palette.textPrimary else tint,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Dòng danh sách trong thẻ nhóm. */
@Composable
fun PodsRow(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null,
    iconTint: Color = PodsColors.MiuixBlue,
    value: String? = null,
    onClick: (() -> Unit)? = null
) {
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()
    val (pressSource, press) = rememberLiquidGlassPress()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (palette.isGlass && onClick != null) {
                    // Hàng trong thẻ không có nền kính riêng: chỉ
                    // co đàn hồi khi ấn, khúc xạ do thẻ ngoài đảm
                    // nhiệm (khúc xạ lồng nhau kéo giãn icon/chữ).
                    Modifier.liquidGlassPressScale(press)
                } else Modifier
            )
            .clip(RoundedCornerShape(14.dp))
            .liquidRipple(pressSource, palette.textPrimary)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = pressSource,
                        indication = if (palette.isGlass) null else LocalIndication.current
                    ) { haptics(PodsHaptic.TICK); onClick() }
                } else Modifier
            )
            .padding(
                vertical = if (palette.isGlass) 13.dp
                    else (13f * PodsUiStyleStore.miuixDensity.factor).dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            PodsIconChip(icon = icon, tint = iconTint)
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
            }
        }
        if (!value.isNullOrBlank()) {
            // Giá trị dài phải tự xuống dòng trong cột hẹp riêng,
            // không tràn/chồng lên phụ đề ở cột trái.
            Text(
                text = value,
                fontSize = 14.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 104.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        if (onClick != null) {
            Icon(
                imageVector = PodsIcons.ChevronRight,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

/** Công tắc: track xanh Miuix, hoặc hồng phát sáng ở Liquid Glass. */
@Composable
fun PodsToggleRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    iconTint: Color = PodsColors.Accent,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()
    val (switchPressSource, switchPress) = rememberLiquidGlassPress()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                vertical = if (palette.isGlass) 11.dp
                    else (11f * PodsUiStyleStore.miuixDensity.factor).dp
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            PodsIconChip(icon = icon, tint = iconTint)
            Spacer(modifier = Modifier.width(14.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = palette.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onCheckedChange(it); haptics(PodsHaptic.CLICK) },
            enabled = enabled,
            interactionSource = switchPressSource,
            modifier = if (palette.isGlass) {
                Modifier.liquidGlassPressScale(switchPress)
            } else Modifier,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.switchCheckedTrack,
                checkedBorderColor = palette.switchCheckedTrack,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = palette.switchOffTrack,
                uncheckedBorderColor = palette.switchOffTrack
            )
        )
    }
}

/** Chọn phong cách giao diện Miuix / Liquid Glass, áp dụng ngay. */
@Composable
fun PodsUiStyleSelector(includeHaptics: Boolean = true) {
    val context = LocalContext.current
    val style = rememberPodsUiStyle()
    val palette = podsPalette()
    Column {
        Text(
            text = tr(R.string.ui_b8de731d8c),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tr(R.string.ui_97fbe39a47),
            fontSize = 13.sp,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.pillTrack)
                .padding(5.dp)
        ) {
            listOf(
                PodsUiStyle.MIUIX to "Miuix",
                PodsUiStyle.LIQUID_GLASS to "Liquid Glass"
            ).forEach { (value, label) ->
                val selected = style == value
                val (pillPressSource, pillPress) = rememberLiquidGlassPress()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (palette.isGlass) {
                                Modifier
                                    .liquidGlassPressScale(pillPress)
                                    .then(
                                        // Viên chưa chọn nền trong suốt: chỉ co
                                        // đàn hồi; viên đang chọn mới khúc xạ.
                                        if (selected) {
                                            Modifier.liquidGlassRefraction(
                                                cornerRadius = 17.dp,
                                                strength = 15f,
                                                dispersion = 4.5f,
                                                press = pillPress
                                            )
                                        } else Modifier
                                    )
                            } else Modifier
                        )
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            if (selected) PodsColors.AccentGradient
                            else Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        )
                        .clickable(
                            interactionSource = pillPressSource,
                            indication = if (palette.isGlass) null else LocalIndication.current
                        ) { PodsUiStyleStore.set(context, value) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (value == PodsUiStyle.LIQUID_GLASS) {
                                PodsIcons.Droplet
                            } else {
                                PodsIcons.Layers
                            },
                            contentDescription = null,
                            tint = if (selected) Color.White else palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else palette.textSecondary
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = tr(R.string.ui_57794e7fb9),
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = tr(R.string.ui_a89dbc453f),
            fontSize = 13.sp,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(palette.pillTrack)
                .padding(5.dp)
        ) {
            PodsDarkMode.entries.forEach { mode ->
                val selected = PodsUiStyleStore.darkMode == mode
                val (modePressSource, modePress) = rememberLiquidGlassPress()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .then(
                            if (palette.isGlass) {
                                Modifier
                                    .liquidGlassPressScale(modePress)
                                    .then(
                                        if (selected) {
                                            Modifier.liquidGlassRefraction(
                                                cornerRadius = 17.dp,
                                                strength = 15f,
                                                dispersion = 4.5f,
                                                press = modePress
                                            )
                                        } else Modifier
                                    )
                            } else Modifier
                        )
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            if (selected) PodsColors.AccentGradient
                            else Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.Transparent)
                            )
                        )
                        .clickable(
                            interactionSource = modePressSource,
                            indication = if (palette.isGlass) null else LocalIndication.current
                        ) { PodsUiStyleStore.setDarkMode(context, mode) }
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when (mode) {
                                PodsDarkMode.LIGHT -> PodsIcons.Sun
                                PodsDarkMode.DARK -> PodsIcons.Moon
                                PodsDarkMode.SYSTEM -> PodsIcons.Phone
                            },
                            contentDescription = null,
                            tint = if (selected) Color.White else palette.textSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = mode.label,
                            fontSize = 14.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) Color.White else palette.textSecondary
                        )
                    }
                }
            }
        }
        // Rung phản hồi thuộc nhóm Tương tác trong thẻ Ứng dụng;
        // bộ chọn phong cách chỉ hiện khi được yêu cầu để tránh
        // trùng lặp tuỳ chọn ở hai nơi.
        if (includeHaptics) {
        Spacer(modifier = Modifier.height(10.dp))
        PodsToggleRow(
            title = tr(R.string.ui_701ea478f2),
            subtitle = tr(R.string.ui_fd19dc257e),
            checked = PodsUiStyleStore.hapticsEnabled,
            icon = PodsIcons.Bell,
            onCheckedChange = {
                PodsUiStyleStore.setHapticsEnabled(context, it)
            }
        )
        }
        if (style == PodsUiStyle.LIQUID_GLASS) {
            PodsGlassCustomizer()
        } else {
            PodsMiuixCustomizer()
        }
    }
}

/** Nhãn một tuỳ chọn trong bộ tuỳ chỉnh giao diện. */
@Composable
private fun PodsOptionLabel(
    title: String,
    subtitle: String? = null,
    icon: ImageVector? = null
) {
    val palette = podsPalette()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = palette.textPrimary
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, fontSize = 12.sp, color = palette.textSecondary)
            }
        }
    }
}

/** Hàng viên nang lựa chọn dùng chung cho hai bộ tuỳ chỉnh. */
@Composable
private fun <T> PodsOptionPills(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val palette = podsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(palette.pillTrack)
            .padding(4.dp),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            val (pressSource, press) = rememberLiquidGlassPress()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .then(
                        if (palette.isGlass) {
                            Modifier.liquidGlassPressScale(press).then(
                                if (isSelected) {
                                    Modifier.liquidGlassRefraction(
                                        cornerRadius = 16.dp,
                                        strength = 13f,
                                        dispersion = 3.5f,
                                        press = press
                                    )
                                } else Modifier
                            )
                        } else Modifier
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (isSelected) PodsColors.AccentGradient
                        else Brush.horizontalGradient(
                            listOf(Color.Transparent, Color.Transparent)
                        )
                    )
                    .clickable(
                        interactionSource = pressSource,
                        indication = if (palette.isGlass) null
                            else LocalIndication.current
                    ) { onSelect(value) }
                    .padding(horizontal = 4.dp, vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold
                        else FontWeight.Medium,
                    color = if (isSelected) Color.White else palette.textSecondary,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
        }
    }
}

/** Thanh trượt tuỳ chỉnh giao diện, áp dụng ngay khi kéo. */
@Composable
private fun PodsOptionSlider(
    title: String,
    icon: ImageVector? = null,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    val palette = podsPalette()
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = palette.textPrimary,
            modifier = Modifier.weight(1f)
        )
        Text(text = valueLabel, fontSize = 13.sp, color = palette.textSecondary)
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = PodsColors.Accent,
            inactiveTrackColor = palette.switchOffTrack
        )
    )
}

@Composable
private fun PodsResetButton(onClick: () -> Unit) {
    val palette = podsPalette()
    Spacer(modifier = Modifier.height(6.dp))
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.pillTrack)
            .clickable { onClick() }
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = PodsIcons.Reset,
                contentDescription = null,
                tint = palette.textPrimary,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
            text = tr(R.string.ui_447701d64f),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary
            )
        }
    }
}

/**
 * Tuỳ chỉnh Liquid Glass trực tiếp: tông nền trung tính, sắc kính,
 * độ trong suốt, độ mờ, khúc xạ, bẻ cong khi ấn, bo góc và viền.
 * Kéo/chọn tới đâu áp dụng ngay tới đó, lưu bền vững.
 */
@Composable
private fun PodsGlassCustomizer() {
    val context = LocalContext.current
    val palette = podsPalette()
    val preset = PodsUiStyleStore.glassPreset

    Spacer(modifier = Modifier.height(18.dp))
    Text(
        text = tr(R.string.ui_f3479a4764),
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = palette.textPrimary
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = tr(R.string.ui_899efe386c),
        fontSize = 13.sp,
        color = palette.textSecondary
    )

    Spacer(modifier = Modifier.height(14.dp))
    PodsOptionLabel(tr(R.string.ui_f8cb755d89), icon = PodsIcons.Palette)
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        PodsGlassPreset.entries.forEach { item ->
            val selected = preset == item
            val (swatchPressSource, swatchPress) = rememberLiquidGlassPress()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .liquidGlassPressScale(swatchPress)
                    .liquidGlassRefraction(
                        cornerRadius = 16.dp,
                        strength = if (selected) 13f else 10f,
                        dispersion = if (selected) 3.5f else 2.5f,
                        press = swatchPress
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            if (palette.isDark) item.backgroundDark
                            else item.backgroundLight
                        )
                    )
                    .border(
                        width = if (selected) 2.dp else 0.7.dp,
                        color = if (selected) PodsColors.Accent
                            else palette.cardBorder,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable(
                        interactionSource = swatchPressSource,
                        indication = null
                    ) { PodsUiStyleStore.setGlassPreset(context, item) }
                    .padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(item.accent))
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold
                        else FontWeight.Medium,
                    color = palette.textPrimary
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    PodsOptionLabel(tr(R.string.ui_a18d80499b), icon = PodsIcons.Droplet)
    Spacer(modifier = Modifier.height(8.dp))
    PodsOptionPills(
        options = PodsGlassTint.entries.map { it to it.label },
        selected = PodsUiStyleStore.glassTint,
        onSelect = { PodsUiStyleStore.setGlassTint(context, it) }
    )

    Spacer(modifier = Modifier.height(14.dp))
    PodsOptionSlider(
        title = tr(R.string.ui_04eecdd5da),
        icon = PodsIcons.Droplet,
        value = PodsUiStyleStore.glassTransparency,
        valueRange = 0.20f..0.90f,
        valueLabel = "${(PodsUiStyleStore.glassTransparency * 100).toInt()}%",
        onValueChange = { PodsUiStyleStore.setGlassTransparency(context, it) }
    )
    PodsOptionSlider(
        title = tr(R.string.ui_43ecd46067),
        icon = PodsIcons.Refraction,
        value = PodsUiStyleStore.glassRefraction,
        valueRange = 0f..1.10f,
        valueLabel = "${(PodsUiStyleStore.glassRefraction * 100).toInt()}%",
        onValueChange = { PodsUiStyleStore.setGlassRefraction(context, it) }
    )
    PodsToggleRow(
        icon = PodsIcons.PressHold,
        title = tr(R.string.ui_29fa8c2282),
        subtitle = tr(R.string.ui_1452e4a28f),
        checked = PodsUiStyleStore.glassPressBend,
        onCheckedChange = { PodsUiStyleStore.setGlassPressBend(context, it) }
    )
    PodsOptionSlider(
        title = tr(R.string.ui_9f8f777b4f),
        icon = PodsIcons.Corner,
        value = PodsUiStyleStore.glassCornerDp,
        valueRange = PodsUiStyleStore.MIN_CORNER_DP..PodsUiStyleStore.MAX_CORNER_DP,
        valueLabel = "${PodsUiStyleStore.glassCornerDp.toInt()}dp",
        onValueChange = { PodsUiStyleStore.setGlassCornerDp(context, it) }
    )
    PodsOptionSlider(
        title = tr(R.string.ui_bd11c469dc),
        icon = PodsIcons.EdgeGlow,
        value = PodsUiStyleStore.glassEdgeBrightness,
        valueRange = 0f..PodsUiStyleStore.MAX_EDGE,
        valueLabel = "${(PodsUiStyleStore.glassEdgeBrightness * 100).toInt()}%",
        onValueChange = { PodsUiStyleStore.setGlassEdgeBrightness(context, it) }
    )
    PodsResetButton { PodsUiStyleStore.resetGlass(context) }
}

/**
 * Tuỳ chỉnh Miuix bổ sung, mặc định giữ nguyên diện mạo hiện tại:
 * màu nhấn, bo góc thẻ, mật độ, kiểu thanh tab, cỡ tiêu đề và
 * kiểu thẻ. Áp dụng ngay, lưu bền vững.
 */
@Composable
private fun PodsMiuixCustomizer() {
    val context = LocalContext.current
    val palette = podsPalette()

    Spacer(modifier = Modifier.height(18.dp))
    Text(
        text = tr(R.string.ui_e28fc9c5a0),
        fontSize = 16.sp,
        fontWeight = FontWeight.Medium,
        color = palette.textPrimary
    )
    Spacer(modifier = Modifier.height(2.dp))
    Text(
        text = tr(R.string.ui_6a8a9931e0),
        fontSize = 13.sp,
        color = palette.textSecondary
    )

    Spacer(modifier = Modifier.height(14.dp))
    PodsOptionLabel(
        tr(R.string.ui_0a12f828f6),
        tr(R.string.ui_3e48bd0194, PodsUiStyleStore.miuixAccent.label),
        icon = PodsIcons.Palette
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        PodsMiuixAccent.entries.forEach { item ->
            val selected = PodsUiStyleStore.miuixAccent == item
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.pillTrack)
                    .border(
                        width = if (selected) 2.dp else 0.7.dp,
                        color = if (selected) item.color else palette.divider,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable {
                        PodsUiStyleStore.setMiuixAccent(context, item)
                    }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(item.color)
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))
    PodsOptionLabel(tr(R.string.ui_ebb7073242), icon = PodsIcons.Density)
    Spacer(modifier = Modifier.height(8.dp))
    PodsOptionPills(
        options = PodsMiuixDensity.entries.map { it to it.label },
        selected = PodsUiStyleStore.miuixDensity,
        onSelect = { PodsUiStyleStore.setMiuixDensity(context, it) }
    )

    Spacer(modifier = Modifier.height(14.dp))
    PodsOptionLabel(tr(R.string.ui_34d026430f), icon = PodsIcons.TabBar)
    Spacer(modifier = Modifier.height(8.dp))
    PodsOptionPills(
        options = PodsMiuixTabStyle.entries.map { it to it.label },
        selected = PodsUiStyleStore.miuixTabStyle,
        onSelect = { PodsUiStyleStore.setMiuixTabStyle(context, it) }
    )

    Spacer(modifier = Modifier.height(14.dp))
    PodsOptionLabel(tr(R.string.ui_62e273a772), icon = PodsIcons.Layers)
    Spacer(modifier = Modifier.height(8.dp))
    PodsOptionPills(
        options = PodsMiuixCardStyle.entries.map { it to it.label },
        selected = PodsUiStyleStore.miuixCardStyle,
        onSelect = { PodsUiStyleStore.setMiuixCardStyle(context, it) }
    )

    Spacer(modifier = Modifier.height(14.dp))
    PodsOptionSlider(
        title = tr(R.string.ui_862e81e886),
        icon = PodsIcons.Corner,
        value = PodsUiStyleStore.miuixCornerDp,
        valueRange = 12f..36f,
        valueLabel = "${PodsUiStyleStore.miuixCornerDp.toInt()}dp",
        onValueChange = { PodsUiStyleStore.setMiuixCornerDp(context, it) }
    )
    PodsOptionSlider(
        title = tr(R.string.ui_77c2896fba),
        icon = PodsIcons.TextSize,
        value = PodsUiStyleStore.miuixTitleSp,
        valueRange = 24f..36f,
        valueLabel = "${PodsUiStyleStore.miuixTitleSp.toInt()}sp",
        onValueChange = { PodsUiStyleStore.setMiuixTitleSp(context, it) }
    )
    PodsResetButton { PodsUiStyleStore.resetMiuix(context) }
}

/** Đang ở trong popup tuỳ chọn chồng trên màn tab hiện tại. */
val LocalPodsInOptionPopup = compositionLocalOf { false }

/**
 * Popup tuỳ chọn dùng chung toàn app: chuyển tab vẫn giữ nguyên màn
 * tab; chỉ tuỳ chọn con sau tab khi chạm mới mở popup này chồng trên
 * màn tab hiện tại, thay vì chuyển hẳn sang màn hình riêng. Popup
 * chừa viền quanh và không cao gần toàn màn hình để vẫn thấy nền tab
 * phía sau. Vuốt xuống, chạm ngoài hoặc nút quay lại đều đóng một
 * lớp và quay lại đúng tab/trạng thái cuộn cũ; nội dung dài tự cuộn
 * trong popup. Màu/bo góc theo Miuix hoặc Liquid Glass sáng/tối hiện
 * tại, bố cục tự theo hướng RTL của hệ thống.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodsOptionSheet(
    onDismiss: () -> Unit,
    title: String? = null,
    subtitle: String? = null,
    fullHeight: Boolean = false,
    scrollable: Boolean = true,
    allowSwipeDismiss: Boolean = true,
    content: @Composable () -> Unit
) {
    val palette = podsPalette()
    val corner = podsCornerDp(miuixDp = 28f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        sheetState = rememberModalBottomSheetState(
            skipPartiallyExpanded = true,
            confirmValueChange = { value ->
                allowSwipeDismiss || value != SheetValue.Hidden
            }
        ),
        shape = RoundedCornerShape(corner),
        containerColor = palette.sheetColor,
        contentColor = palette.textPrimary,
        scrimColor = Color.Black.copy(alpha = 0.32f)
    ) {
        CompositionLocalProvider(LocalPodsInOptionPopup provides true) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    // Tuỳ chọn con dài vẫn chỉ chiếm tối đa 84% chiều
                    // cao: phần tab phía trên và viền quanh còn thấy
                    // rõ, không trông như đã chuyển sang màn mới.
                    if (fullHeight) Modifier.fillMaxHeight(0.84f)
                    else Modifier.heightIn(max = 640.dp)
                )
                .then(
                    if (scrollable) Modifier.verticalScroll(rememberScrollState())
                    else Modifier
                )
                .padding(horizontal = if (fullHeight) 0.dp else 18.dp)
                .navigationBarsPadding()
                .padding(bottom = if (fullHeight) 0.dp else 24.dp)
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        fontSize = 13.sp,
                        color = palette.textSecondary
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }
            content()
        }
        }
    }
}

/**
 * Khung tuỳ chọn con của Pods: nút quay lại dạng viên và tiêu đề.
 * Khi nằm trong popup chồng trên tab, khung không vẽ nền màn hình
 * riêng, không chừa khoảng trạng thái và dùng tiêu đề vừa popup;
 * chỉ các activity độc lập mới dùng nền Miuix/Liquid Glass đầy đủ.
 */
@Composable
fun PodsDeepScaffold(
    title: String,
    navigateBack: (() -> Unit)?,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val palette = podsPalette()
    val inOptionPopup = LocalPodsInOptionPopup.current
    val body: @Composable () -> Unit = {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(if (inOptionPopup) 2.dp else 44.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (navigateBack != null) {
                    val (backSource, backPress) = rememberLiquidGlassPress()
                    Box(
                        modifier = Modifier
                            .then(
                                if (palette.isGlass) {
                                    Modifier
                                        .liquidGlassPressScale(backPress)
                                        .liquidGlassRefraction(
                                            cornerRadius = 20.dp,
                                            strength = 15f,
                                            dispersion = 4.5f,
                                            press = backPress
                                        )
                                } else Modifier
                            )
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(palette.cardColor)
                            .then(
                                if (palette.isGlass) {
                                    Modifier.border(1.dp, palette.cardBorder, CircleShape)
                                } else Modifier
                            )
                            .clickable(
                                interactionSource = backSource,
                                indication = if (palette.isGlass) null else LocalIndication.current
                            ) { navigateBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = PodsIcons.ArrowBack,
                            contentDescription = tr(R.string.ui_8a09e03d20),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = if (inOptionPopup) 22.sp
                            else if (palette.isGlass) 26.sp
                            else (PodsUiStyleStore.miuixTitleSp * 0.87f).sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 13.sp,
                            color = palette.textSecondary
                        )
                    }
                }
                actions()
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(modifier = Modifier.weight(1f)) { content() }
        }
    }
    if (inOptionPopup) {
        body()
    } else {
        PodsBackground { body() }
    }
}

/** Nhóm tuỳ chọn con: nhãn nhóm + thẻ Pods. */
@Composable
fun PodsSection(
    title: String? = null,
    description: String? = null,
    content: @Composable () -> Unit
) {
    val palette = podsPalette()
    Column(modifier = Modifier.fillMaxWidth()) {
        if (!title.isNullOrBlank()) {
            PodsGroupLabel(title)
        }
        PodsCard { content() }
        if (!description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = description,
                fontSize = 13.sp,
                color = palette.textSecondary,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}

/** Dòng lựa chọn dạng viên nang, bẻ cong khi ấn ở Liquid Glass. */
@Composable
fun PodsChoiceRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = podsPalette()
    val (pressSource, press) = rememberLiquidGlassPress()
    val haptics = rememberPodsHaptics()
    val corner = podsCornerDp(scale = 0.62f, miuixDp = 18f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .then(
                if (palette.isGlass) {
                    Modifier
                        .liquidGlassPressScale(press)
                        .liquidGlassRefraction(
                            cornerRadius = corner,
                            strength = if (selected) 18f else 13f,
                            dispersion = if (selected) 5.5f else 3.5f,
                            press = press
                        )
                } else Modifier
            )
            .clip(RoundedCornerShape(corner))
            .background(
                if (selected) PodsColors.AccentGradient
                else Brush.horizontalGradient(listOf(palette.pillTrack, palette.pillTrack))
            )
            .then(
                if (palette.isGlass) {
                    Modifier.border(1.dp, palette.cardBorder, RoundedCornerShape(corner))
                } else Modifier
            )
            .clickable(
                interactionSource = pressSource,
                indication = if (palette.isGlass) null else LocalIndication.current,
                enabled = enabled
            ) { haptics(PodsHaptic.DROP); onClick() }
            .liquidRipple(pressSource, if (selected) Color.White else palette.textPrimary)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    !enabled -> palette.textSecondary
                    selected -> Color.White
                    else -> palette.textPrimary
                }
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = if (selected) Color.White.copy(alpha = 0.85f) else palette.textSecondary
                )
            }
        }
        if (selected) {
            Icon(imageVector = PodsIcons.Check, contentDescription = tr(R.string.ui_1ebb48f4eb), tint = Color.White, modifier = Modifier.size(17.dp))
        }
    }
}

/** Thanh trượt trong thẻ Pods, nhãn + giá trị. */
@Composable
fun PodsSliderRow(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueLabel: String? = null,
    enabled: Boolean = true,
    onValueChange: (Float) -> Unit
) {
    val palette = podsPalette()
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = if (enabled) palette.textPrimary else palette.textSecondary,
                modifier = Modifier.weight(1f)
            )
            if (!valueLabel.isNullOrBlank()) {
                Text(text = valueLabel, fontSize = 13.sp, color = palette.textSecondary)
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = PodsColors.Accent,
                inactiveTrackColor = palette.switchOffTrack
            )
        )
    }
}

/** Nút chính gradient Pods, bẻ cong khi ấn ở Liquid Glass. */
@Composable
fun PodsPrimaryButton(
    text: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()
    val (pressSource, press) = rememberLiquidGlassPress()
    val corner = podsCornerDp(scale = 0.7f, miuixDp = 20f)
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (palette.isGlass) Modifier.liquidGlassPressScale(press)
                else Modifier
            )
            .clickable(
                interactionSource = pressSource,
                indication = if (palette.isGlass) null else LocalIndication.current,
                enabled = enabled
            ) {
                haptics(PodsHaptic.DROP)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        // Khúc xạ chỉ ở lớp nền rỗng; chữ ở trên luôn rõ, không cắt.
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(
                    if (palette.isGlass) {
                        Modifier.liquidGlassRefraction(
                            cornerRadius = corner,
                            strength = 18f,
                            dispersion = 5.5f,
                            press = press
                        )
                    } else Modifier
                )
                .clip(shape)
                .background(
                    if (enabled) PodsColors.AccentGradient
                    else Brush.horizontalGradient(
                        listOf(palette.pillTrack, palette.pillTrack)
                    )
                )
                .liquidRipple(pressSource, Color.White)
        )
        Text(
            text = text,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = if (enabled) Color.White else palette.textSecondary,
            modifier = Modifier.padding(vertical = 15.dp)
        )
    }
}
