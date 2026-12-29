/*
    Pods - toàn bộ cài đặt ứng dụng nằm ngay trong tab Cài đặt:
    giao diện, ngôn ngữ, tương tác và trợ năng gom đúng loại,
    nhóm nhiều tuỳ chọn mở popup thay vì mở rộng inline,
    không còn màn hình cài đặt riêng trùng lặp hay thẻ nâng cao.
    Based on LibrePods (GPL-3.0). See LICENSE.
*/

package com.vmtt.podsfake.presentation.screens.settings
import com.vmtt.podsfake.i18n.tr

import android.os.Process
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.materialkolor.PaletteStyle
import com.vmtt.podsfake.BuildConfig
import com.vmtt.podsfake.R
import com.vmtt.podsfake.data.app.ColorStyle
import com.vmtt.podsfake.data.app.DesignSystem
import com.vmtt.podsfake.data.app.FontFamilyOption
import com.vmtt.podsfake.data.app.IconStyle
import com.vmtt.podsfake.data.app.PodsHazeBlurStyle
import com.vmtt.podsfake.presentation.components.primitives.StyledConfirmationDialog
import com.vmtt.podsfake.presentation.design.LocalDesign
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsGroupLabel
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.design.PodsUiStyle
import com.vmtt.podsfake.presentation.design.PodsUiStyleSelector
import com.vmtt.podsfake.presentation.design.PodsUiStyleStore
import com.vmtt.podsfake.presentation.design.rememberPodsUiStyle
import com.vmtt.podsfake.presentation.design.PodsVisualizationSettings
import com.vmtt.podsfake.presentation.design.PodsVisualizationStore
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.i18n.PodsLanguageManager
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel
import com.vmtt.podsfake.privileged.PrivilegeDetector
import com.vmtt.podsfake.utils.XposedState
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.debounce

/** Các popup tuỳ chọn của thẻ Ứng dụng, gom đúng loại. */
private enum class ApplicationSheet {
    INTERFACE_STYLE,
    DESIGN_SYSTEM,
    COLOR,
    BLUR_GLASS,
    LANGUAGE,
    INTERACTION,
    VISUALIZATION,
    APP_BLUR,
    ACCESSIBILITY
}

/** Nhãn loại nhỏ trong thẻ Ứng dụng để không trộn tuỳ chọn. */
@Composable
private fun ApplicationGroupLabel(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        color = PodsColors.TextSecondary,
        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp)
    )
}

private fun paletteStyleLabel(style: PaletteStyle): String = when (style) {
    PaletteStyle.TonalSpot -> tr(R.string.ui_6ca68e9532)
    PaletteStyle.Neutral -> tr(R.string.ui_308793c3e8)
    PaletteStyle.Vibrant -> tr(R.string.ui_04ca4f6fc1)
    PaletteStyle.Expressive -> tr(R.string.ui_353e1cef92)
    PaletteStyle.Rainbow -> tr(R.string.ui_5f775ed5f3)
    PaletteStyle.FruitSalad -> tr(R.string.ui_40210225e5)
    PaletteStyle.Monochrome -> tr(R.string.ui_92e36f1941)
    PaletteStyle.Fidelity -> tr(R.string.ui_1ae083447f)
    PaletteStyle.Content -> tr(R.string.ui_29cfed7246)
    else -> style.name
}

/**
 * Thẻ Ứng dụng duy nhất trong tab Cài đặt, sắp xếp đúng loại:
 * Giao diện (phong cách/sáng-tối/tuỳ chỉnh kính hoặc Miuix, hệ
 * thiết kế/biểu tượng/phông, màu sắc, làm mờ/kính), Ngôn ngữ, rồi
 * Tương tác & trợ năng (rung/vuốt/tần suất quét, Visualization,
 * làm mờ toàn app, trợ năng ứng dụng). Thẻ chính chỉ còn hàng gọn theo loại; mọi nhóm nhiều
 * tuỳ chọn liên quan mở popup bottom sheet hiện đại, không mở
 * rộng inline làm thẻ dài và không trộn loại lung tung.
 */
@Composable
fun PodsApplicationSettingsGroup(viewModel: AppSettingsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val settings = state.settings
    val accessibility = settings.accessibilitySettings
    val languageContext = LocalContext.current
    PodsVisualizationStore.init(languageContext)
    var currentLanguageTag by remember {
        mutableStateOf(PodsLanguageManager.currentTag(languageContext))
    }
    var sheet by remember { mutableStateOf<ApplicationSheet?>(null) }
    val isLiquidGlass = rememberPodsUiStyle() == PodsUiStyle.LIQUID_GLASS
    val styleLabel = if (isLiquidGlass) "Liquid Glass" else "Miuix"
    val currentLanguageLabel = PodsLanguageManager.languages
        .firstOrNull { it.tag == currentLanguageTag }
        ?.nativeName
        ?.ifBlank { tr(R.string.language_system) }
        ?: tr(R.string.language_system)

    Column {
        PodsGroupLabel(tr(R.string.ui_25a0fb86ba))
        PodsCard {
            ApplicationGroupLabel(tr(R.string.app_group_interface))
            PodsRow(
                title = tr(R.string.ui_b8de731d8c),
                subtitle = styleLabel + " · " + PodsUiStyleStore.darkMode.label,
                icon = PodsIcons.Layers,
                iconTint = PodsColors.Accent,
                onClick = { sheet = ApplicationSheet.INTERFACE_STYLE }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.ui_397a006c91),
                subtitle = tr(R.string.ui_fb846566b9),
                icon = PodsIcons.TextSize,
                iconTint = PodsColors.Violet,
                onClick = { sheet = ApplicationSheet.DESIGN_SYSTEM }
            )
            PodsDivider()
            PodsRow(
                title = stringResource(R.string.color),
                subtitle = tr(R.string.ui_86211d2241),
                icon = PodsIcons.Palette,
                iconTint = PodsColors.PulsePink,
                onClick = { sheet = ApplicationSheet.COLOR }
            )
            PodsDivider()
            PodsRow(
                title = stringResource(R.string.blur_and_glass_effects),
                subtitle = if (isLiquidGlass) {
                    tr(R.string.ui_1b5a2f01ee)
                } else {
                    tr(R.string.ui_1ce12e75f5)
                },
                icon = PodsIcons.Droplet,
                iconTint = PodsColors.ElectricBlue,
                onClick = { sheet = ApplicationSheet.BLUR_GLASS }
            )

            ApplicationGroupLabel(tr(R.string.language))
            PodsRow(
                title = tr(R.string.language),
                subtitle = currentLanguageLabel,
                icon = PodsIcons.TextSize,
                iconTint = PodsColors.Accent,
                onClick = { sheet = ApplicationSheet.LANGUAGE }
            )

            ApplicationGroupLabel(tr(R.string.app_group_experience))
            PodsRow(
                title = stringResource(R.string.interaction),
                subtitle = tr(R.string.ui_ed8c069fa6),
                icon = PodsIcons.Swipe,
                iconTint = PodsColors.Success,
                onClick = { sheet = ApplicationSheet.INTERACTION }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.eq_visualization),
                subtitle = if (PodsVisualizationStore.enabled) {
                    PodsVisualizationStore.preset.label
                } else {
                    tr(R.string.app_visualization_subtitle)
                },
                icon = PodsIcons.SoundWave,
                iconTint = PodsColors.Violet,
                onClick = { sheet = ApplicationSheet.VISUALIZATION }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.app_blur),
                subtitle = if (PodsUiStyleStore.appBlurEnabled) {
                    PodsUiStyleStore.appBlurDp.toInt().toString() + "dp"
                } else {
                    tr(R.string.app_blur_off)
                },
                icon = PodsIcons.Droplet,
                iconTint = PodsColors.ElectricBlue,
                onClick = { sheet = ApplicationSheet.APP_BLUR }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.ui_9e9eaac06a),
                subtitle = tr(R.string.ui_cfbcbf2cdb),
                icon = PodsIcons.Eye,
                iconTint = PodsColors.ElectricBlue,
                onClick = { sheet = ApplicationSheet.ACCESSIBILITY }
            )
        }
    }

    when (sheet) {
        ApplicationSheet.INTERFACE_STYLE -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = tr(R.string.ui_b8de731d8c),
            subtitle = styleLabel + " · " + PodsUiStyleStore.darkMode.label
        ) {
            PodsUiStyleSelector(includeHaptics = false)
        }
        ApplicationSheet.DESIGN_SYSTEM -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = tr(R.string.ui_397a006c91),
            subtitle = tr(R.string.ui_fb846566b9)
        ) {
                PodsChoiceRow(
                    title = tr(R.string.ui_3679655b5f),
                    subtitle = tr(R.string.ui_836f6f08f2),
                    selected = settings.designSystem == DesignSystem.Apple,
                    onClick = {
                        viewModel.updateSettings {
                            it.copy(
                                designSystem = DesignSystem.Apple,
                                iconStyle = IconStyle.Apple,
                                fontSettings = it.fontSettings.copy(
                                    fontFamilyOption = FontFamilyOption.Inter
                                )
                            )
                        }
                    }
                )
                PodsChoiceRow(
                    title = stringResource(R.string.material3e),
                    subtitle = tr(R.string.ui_9c8ad91508),
                    selected = settings.designSystem == DesignSystem.Material,
                    onClick = {
                        viewModel.updateSettings {
                            it.copy(
                                designSystem = DesignSystem.Material,
                                iconStyle = IconStyle.Material,
                                fontSettings = it.fontSettings.copy(
                                    fontFamilyOption = FontFamilyOption.RobotoFlexExpressive
                                )
                            )
                        }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.icons),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                PodsChoiceRow(
                    title = stringResource(R.string.material_symbols),
                    selected = settings.iconStyle == IconStyle.Material,
                    onClick = {
                        viewModel.updateSettings { it.copy(iconStyle = IconStyle.Material) }
                    }
                )
                PodsChoiceRow(
                    title = tr(R.string.ui_3679655b5f),
                    selected = settings.iconStyle == IconStyle.Apple,
                    onClick = {
                        viewModel.updateSettings { it.copy(iconStyle = IconStyle.Apple) }
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.font),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                listOf(
                    FontFamilyOption.SystemDefault to stringResource(R.string.system),
                    FontFamilyOption.RobotoFlex to stringResource(R.string.roboto_flex),
                    FontFamilyOption.RobotoFlexExpressive to
                        stringResource(R.string.roboto_flex_expressive),
                    FontFamilyOption.Inter to stringResource(R.string.inter)
                ).forEach { (option, label) ->
                    PodsChoiceRow(
                        title = label,
                        selected = settings.fontSettings.fontFamilyOption == option,
                        onClick = {
                            viewModel.updateSettings {
                                it.copy(
                                    fontSettings = it.fontSettings.copy(
                                        fontFamilyOption = option
                                    )
                                )
                            }
                        }
                    )
                }
        }
        ApplicationSheet.COLOR -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = stringResource(R.string.color),
            subtitle = tr(R.string.ui_86211d2241)
        ) {
                PodsChoiceRow(
                    title = stringResource(R.string.default_option),
                    selected = settings.colorStyle == ColorStyle.Default,
                    onClick = {
                        viewModel.updateSettings { it.copy(colorStyle = ColorStyle.Default) }
                    }
                )
                PodsChoiceRow(
                    title = stringResource(R.string.wallpaper),
                    selected = settings.colorStyle == ColorStyle.Wallpaper,
                    onClick = {
                        viewModel.updateSettings { it.copy(colorStyle = ColorStyle.Wallpaper) }
                    }
                )
                PodsChoiceRow(
                    title = stringResource(R.string.custom),
                    selected = settings.colorStyle == ColorStyle.Custom,
                    onClick = {
                        viewModel.updateSettings { it.copy(colorStyle = ColorStyle.Custom) }
                    }
                )
                AnimatedVisibility(visible = settings.colorStyle == ColorStyle.Custom) {
                    Column {
                        PodsToggleRow(
                            title = stringResource(R.string.black_background),
                            checked = settings.amoledMode,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings { it.copy(amoledMode = enabled) }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.palette_style),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Column {
                                listOf(
                                    PaletteStyle.TonalSpot,
                                    PaletteStyle.Neutral,
                                    PaletteStyle.Vibrant,
                                    PaletteStyle.Expressive,
                                    PaletteStyle.Rainbow,
                                    PaletteStyle.FruitSalad,
                                    PaletteStyle.Monochrome,
                                    PaletteStyle.Fidelity,
                                    PaletteStyle.Content
                                ).forEach { style ->
                                    PodsChoiceRow(
                                        title = paletteStyleLabel(style),
                                        selected = settings.paletteStyle == style,
                                        onClick = {
                                            viewModel.updateSettings {
                                                it.copy(paletteStyle = style)
                                            }
                                        }
                                    )
                                }
                        }
                        PodsCustomColorSliders(viewModel)
                    }
                }
        }
        ApplicationSheet.BLUR_GLASS -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = stringResource(R.string.blur_and_glass_effects),
            subtitle = if (isLiquidGlass) {
                tr(R.string.ui_1b5a2f01ee)
            } else {
                tr(R.string.ui_1ce12e75f5)
            }
        ) {
                AnimatedVisibility(
                    visible = LocalDesign.current.system == DesignSystem.Material
                ) {
                    Column {
                        PodsToggleRow(
                            title = stringResource(R.string.blur_content_behind_top_bar),
                            checked = settings.blurTopBarInMaterial,
                            onCheckedChange = { enabled ->
                                viewModel.updateSettings {
                                    it.copy(blurTopBarInMaterial = enabled)
                                }
                            }
                        )
                        PodsDivider()
                    }
                }
                PodsToggleRow(
                    title = stringResource(R.string.use_progressive_blur_for_top_bar),
                    checked = settings.progressiveBlurTopBar,
                    onCheckedChange = { enabled ->
                        viewModel.updateSettings { it.copy(progressiveBlurTopBar = enabled) }
                    }
                )
                if (!isLiquidGlass) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.blur_style),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    listOf(
                        PodsHazeBlurStyle.UltraThin to R.string.blur_style_ultra_thin,
                        PodsHazeBlurStyle.Thin to R.string.blur_style_thin,
                        PodsHazeBlurStyle.Regular to R.string.blur_style_regular,
                        PodsHazeBlurStyle.Thick to R.string.blur_style_thick,
                        PodsHazeBlurStyle.UltraThick to R.string.blur_style_ultra_thick
                    ).forEach { (style, labelRes) ->
                        PodsChoiceRow(
                            title = stringResource(labelRes),
                            selected = settings.hazeBlurStyle == style,
                            onClick = {
                                viewModel.updateSettings { it.copy(hazeBlurStyle = style) }
                            }
                        )
                    }
                }
        }
        ApplicationSheet.LANGUAGE -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = tr(R.string.language),
            subtitle = currentLanguageLabel
        ) {
                PodsChoiceRow(
                    title = tr(R.string.language_system),
                    subtitle = tr(R.string.language_system_subtitle),
                    selected = currentLanguageTag.isBlank(),
                    onClick = {
                        currentLanguageTag = ""
                        PodsLanguageManager.setLanguage(languageContext, "")
                    }
                )
                PodsLanguageManager.languages.drop(1).forEach { language ->
                    PodsChoiceRow(
                        title = language.nativeName,
                        selected = currentLanguageTag == language.tag,
                        onClick = {
                            currentLanguageTag = language.tag
                            PodsLanguageManager.setLanguage(languageContext, language.tag)
                        }
                    )
                }
        }
        ApplicationSheet.INTERACTION -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = stringResource(R.string.interaction),
            subtitle = tr(R.string.ui_ed8c069fa6)
        ) {
                val interactionContext = LocalContext.current
                PodsToggleRow(
                    title = tr(R.string.ui_701ea478f2),
                    subtitle = tr(R.string.ui_fd19dc257e),
                    checked = PodsUiStyleStore.hapticsEnabled,
                    icon = PodsIcons.Bell,
                    onCheckedChange = {
                        PodsUiStyleStore.setHapticsEnabled(interactionContext, it)
                    }
                )
                PodsDivider()
                PodsToggleRow(
                    title = stringResource(R.string.swipe_anywhere_to_go_back),
                    checked = settings.swipeAnywhereForBack,
                    onCheckedChange = { checked ->
                        viewModel.updateSettings { it.copy(swipeAnywhereForBack = checked) }
                    }
                )
                PodsDivider()
                PodsToggleRow(
                    title = stringResource(R.string.use_highest_refresh_rate),
                    checked = settings.useHighestRefreshRate,
                    onCheckedChange = { checked ->
                        viewModel.updateSettings { it.copy(useHighestRefreshRate = checked) }
                    }
                )
        }
        ApplicationSheet.VISUALIZATION -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = tr(R.string.eq_visualization),
            subtitle = tr(R.string.app_visualization_subtitle)
        ) {
            PodsVisualizationSettings()
        }
        ApplicationSheet.APP_BLUR -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = tr(R.string.app_blur),
            subtitle = tr(R.string.app_blur_subtitle)
        ) {
                val blurContext = LocalContext.current
                PodsToggleRow(
                    title = tr(R.string.app_blur),
                    subtitle = tr(R.string.app_blur_subtitle),
                    checked = PodsUiStyleStore.appBlurEnabled,
                    icon = PodsIcons.Droplet,
                    onCheckedChange = {
                        PodsUiStyleStore.setAppBlurEnabled(blurContext, it)
                    }
                )
                PodsSliderRow(
                    title = tr(R.string.app_blur_level),
                    value = PodsUiStyleStore.appBlurDp,
                    valueRange = 0f..40f,
                    valueLabel = PodsUiStyleStore.appBlurDp.toInt().toString() + "dp",
                    enabled = PodsUiStyleStore.appBlurEnabled,
                    onValueChange = {
                        PodsUiStyleStore.setAppBlurDp(blurContext, it)
                    }
                )
                // Xem trước trực tiếp: chỉ lớp nền màu bị mờ,
                // chữ phía trên luôn sắc nét như trong app thật.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(92.dp)
                        .clip(RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .blur(
                                if (PodsUiStyleStore.appBlurEnabled) {
                                    PodsUiStyleStore.appBlurDp.dp
                                } else {
                                    0.dp
                                }
                            )
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        PodsColors.ElectricBlue,
                                        PodsColors.Violet,
                                        PodsColors.PulsePink
                                    )
                                )
                            )
                    )
                    Text(
                        text = tr(R.string.app_blur_preview),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = tr(R.string.app_blur_power_note),
                    fontSize = 12.sp,
                    color = PodsColors.TextSecondary
                )
        }
        ApplicationSheet.ACCESSIBILITY -> PodsOptionSheet(
            onDismiss = { sheet = null },
            title = tr(R.string.ui_9e9eaac06a),
            subtitle = tr(R.string.ui_cfbcbf2cdb)
        ) {
                PodsToggleRow(
                    title = stringResource(R.string.differentiate_without_color),
                    subtitle = tr(R.string.ui_6563b1f516),
                    checked = accessibility.differentiateWithoutColor,
                    onCheckedChange = { enabled ->
                        viewModel.updateSettings {
                            it.copy(
                                accessibilitySettings = accessibility.copy(
                                    differentiateWithoutColor = enabled
                                )
                            )
                        }
                    }
                )
                PodsDivider()
                PodsToggleRow(
                    title = tr(R.string.ui_fcc7c0d687),
                    checked = accessibility.reduceTransparency,
                    onCheckedChange = { enabled ->
                        viewModel.updateSettings {
                            it.copy(
                                accessibilitySettings = accessibility.copy(
                                    reduceTransparency = enabled
                                )
                            )
                        }
                    }
                )
                PodsDivider()
                PodsToggleRow(
                    title = tr(R.string.ui_828ff9289e),
                    checked = accessibility.increaseContrast,
                    onCheckedChange = { enabled ->
                        viewModel.updateSettings {
                            it.copy(
                                accessibilitySettings = accessibility.copy(
                                    increaseContrast = enabled
                                )
                            )
                        }
                    }
                )
                PodsDivider()
                PodsToggleRow(
                    title = tr(R.string.ui_54186fbd9e),
                    checked = accessibility.showBorders,
                    onCheckedChange = { enabled ->
                        viewModel.updateSettings {
                            it.copy(
                                accessibilitySettings = accessibility.copy(
                                    showBorders = enabled
                                )
                            )
                        }
                    }
                )
        }
        null -> Unit
    }
}

@Composable
private fun PodsCustomColorSliders(viewModel: AppSettingsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val settings = state.settings

    val initialHsl = remember {
        FloatArray(3).apply {
            ColorUtils.colorToHSL(settings.overrideMaterialColor.toArgb(), this)
        }
    }
    var hue by remember { mutableFloatStateOf(initialHsl[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsl[1]) }
    var lightness by remember { mutableFloatStateOf(initialHsl[2]) }

    LaunchedEffect(hue, saturation, lightness) {
        snapshotFlow { Triple(hue, saturation, lightness) }
            .debounce(150.milliseconds)
            .collect { (h, s, l) ->
                viewModel.updateSettings {
                    it.copy(
                        overrideMaterialColor = Color.hsl(
                            hue = h.coerceIn(0f, 360f),
                            saturation = s.coerceIn(0f, 1f),
                            lightness = l.coerceIn(0f, 1f)
                        )
                    )
                }
            }
    }

    val contrastSliderValue = remember {
        mutableFloatStateOf(settings.contrastLevel.toFloat())
    }
    LaunchedEffect(contrastSliderValue.floatValue) {
        snapshotFlow { contrastSliderValue.floatValue }
            .debounce(150.milliseconds)
            .collect { value ->
                viewModel.updateSettings { it.copy(contrastLevel = value.toDouble()) }
            }
    }

    PodsSliderRow(
        title = stringResource(R.string.hue),
        value = hue,
        valueRange = 0f..360f,
        valueLabel = "${hue.toInt()}°",
        onValueChange = { hue = it }
    )
    PodsSliderRow(
        title = stringResource(R.string.saturation),
        value = saturation,
        valueRange = 0f..1f,
        valueLabel = "${(saturation * 100).toInt()}%",
        onValueChange = { saturation = it }
    )
    PodsSliderRow(
        title = stringResource(R.string.lightness),
        value = lightness,
        valueRange = 0f..1f,
        valueLabel = "${(lightness * 100).toInt()}%",
        onValueChange = { lightness = it }
    )
    PodsDivider()
    PodsSliderRow(
        title = stringResource(R.string.contrast),
        value = contrastSliderValue.floatValue,
        valueRange = -1f..1f,
        valueLabel = "${(contrastSliderValue.floatValue * 100).toInt()}%",
        onValueChange = { contrastSliderValue.floatValue = it }
    )
}

/**
 * Dòng "Hoạt động như thiết bị Apple" trong thẻ Thiết bị: tuỳ chọn
 * duy nhất còn lại của thẻ Tùy chọn nâng cao đã xoá (chế độ gỡ lỗi,
 * màn hình Gỡ lỗi và cài đặt BLE đã bỏ khỏi giao diện; logic quét
 * BLE nền giữ mặc định nhanh). Chỉ hiện khi module Vector đã nạp
 * vào Bluetooth như trước.
 */
@Composable
fun PodsAppleDeviceToggleRow(viewModel: AppSettingsViewModel) {
    if (!XposedState.isAvailable || !XposedState.bluetoothScopeEnabled) return
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val restartBluetoothText =
        stringResource(R.string.found_offset_restart_bluetooth)
    PodsDivider()
    PodsToggleRow(
        icon = PodsIcons.Phone,
        iconTint = PodsColors.TextSecondary,
        title = stringResource(R.string.act_as_an_apple_device) +
            " (${stringResource(R.string.requires_xposed)})",
        subtitle = stringResource(R.string.act_as_an_apple_device_description),
        checked = state.vendorIdHook,
        onCheckedChange = { checked ->
            Toast.makeText(context, restartBluetoothText, Toast.LENGTH_SHORT).show()
            viewModel.setVendorIdHook(checked)
        }
    )
}

/**
 * Thẻ Đặt lại cài đặt ứng dụng ở cuối tab Cài đặt, ngay trên nút
 * Ngắt kết nối. Giữ nguyên hộp xác nhận và hành vi đặt lại cũ.
 */
@Composable
fun PodsResetAppSettingsGroup(viewModel: AppSettingsViewModel) {
    val state by viewModel.uiState.collectAsState()
    val backdrop = rememberLayerBackdrop()

    PodsCard {
        PodsRow(
            icon = PodsIcons.Reset,
            iconTint = PodsColors.Danger,
            title = stringResource(R.string.reset_app_settings),
            onClick = viewModel::showResetDialog
        )
    }

    val showResetDialog = remember(state.showResetDialog) {
        mutableStateOf(state.showResetDialog)
    }
    StyledConfirmationDialog(
        showDialog = showResetDialog,
        title = stringResource(R.string.reset_app_settings),
        message = stringResource(R.string.reset_app_settings_description),
        confirmText = stringResource(R.string.reset),
        dismissText = stringResource(R.string.cancel),
        onConfirm = {
            viewModel.resetAppSettings {
                Process.killProcess(Process.myPid())
                exitProcess(0)
            }
        },
        onDismiss = viewModel::resetDialogDismissed,
        backdrop = backdrop
    )
}

/**
 * Thẻ Thông tin thiết bị ở tab Cài đặt: tên thiết bị, mẫu máy,
 * firmware và tên phiên bản Pods. Phần giới thiệu, liên hệ, giấy
 * phép phụ và ghi chú phát hành không đưa lại; ghi công GPL-3.0
 * giữ trong README và tệp LICENSE của mã nguồn. Khi chưa có dữ
 * liệu thiết bị (trang chờ kết nối), thẻ chỉ hiện phiên bản Pods.
 */
@Composable
fun PodsDeviceInfoVersionGroup(
    deviceName: String? = null,
    modelName: String? = null,
    firmwareVersion: String? = null,
    onFirmwareClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var versionTapCount by remember { mutableIntStateOf(0) }
    var lastVersionTapAt by remember { mutableLongStateOf(0L) }
    var showDiagnostics by remember { mutableStateOf(false) }

    Column {
        PodsGroupLabel(stringResource(R.string.device_info))
        PodsCard {
            var first = true
            if (!deviceName.isNullOrBlank()) {
                PodsRow(
                    icon = PodsIcons.Earbuds,
                    iconTint = PodsColors.ElectricBlue,
                    title = tr(R.string.ui_95724464f7),
                    subtitle = deviceName
                )
                first = false
            }
            if (!modelName.isNullOrBlank()) {
                if (!first) PodsDivider()
                PodsRow(
                    icon = PodsIcons.Case,
                    iconTint = PodsColors.TextSecondary,
                    title = tr(R.string.ui_30f0fbfc69),
                    subtitle = modelName
                )
                first = false
            }
            if (!firmwareVersion.isNullOrBlank()) {
                if (!first) PodsDivider()
                PodsRow(
                    icon = PodsIcons.Chip,
                    iconTint = PodsColors.Success,
                    title = tr(R.string.ui_1b19ad87be),
                    subtitle = firmwareVersion,
                    onClick = onFirmwareClick
                )
                first = false
            }
            if (!first) PodsDivider()
            PodsRow(
                icon = PodsIcons.Tag,
                iconTint = PodsColors.Violet,
                title = tr(R.string.ui_cae1fe7a3c),
                subtitle = tr(
                    R.string.diag_version_hint,
                    BuildConfig.VERSION_NAME
                ),
                onClick = {
                    // Chạm 3 lần liên tiếp trong 1,2 giây vào
                    // phiên bản để mở đúng popup Nhật ký dùng
                    // chung; chạm chậm hơn thì đếm lại từ đầu.
                    val now = SystemClock.elapsedRealtime()
                    versionTapCount = if (
                        now - lastVersionTapAt <= 1_200L
                    ) {
                        versionTapCount + 1
                    } else {
                        1
                    }
                    lastVersionTapAt = now
                    if (versionTapCount >= 3) {
                        versionTapCount = 0
                        lastVersionTapAt = 0L
                        showDiagnostics = true
                    }
                }
            )
        }
    }

    if (showDiagnostics) {
        PodsDiagnosticsSheet(
            privileged = PrivilegeDetector.detect(context).level !=
                PrivilegeDetector.Level.NORMAL,
            onDismiss = { showDiagnostics = false }
        )
    }
}
