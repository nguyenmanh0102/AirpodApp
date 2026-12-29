/*
    LibrePods - AirPods liberated from Apple’s ecosystem
    Copyright (C) 2025 LibrePods contributors

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.
*/

package com.vmtt.podsfake.presentation.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.materialkolor.material3.rememberDynamicColorScheme
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.LocalHazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurDefaults
import dev.chrisbanes.haze.blur.LocalHazeBlurStyle
import dev.chrisbanes.haze.blur.materials.HazeMaterials
import dev.chrisbanes.haze.glass.GlassAccessibilitySettings
import dev.chrisbanes.haze.glass.LocalGlassAccessibilitySettings
import com.vmtt.podsfake.data.app.AccessibilitySettings
import com.vmtt.podsfake.data.app.ColorStyle
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.data.app.FontFamilyOption
import com.vmtt.podsfake.data.app.FontSettings
import com.vmtt.podsfake.data.app.IconStyle
import com.vmtt.podsfake.data.app.PodsHazeBlurStyle
import com.vmtt.podsfake.presentation.design.typography.InterTypography
import com.vmtt.podsfake.presentation.design.typography.RobotoFlexExpressiveTypography
import com.vmtt.podsfake.presentation.design.typography.RobotoFlexTypography
import com.vmtt.podsfake.presentation.icons.AppleIcons
import com.vmtt.podsfake.presentation.icons.LocalIcons
import com.vmtt.podsfake.presentation.icons.MaterialIcons

val ColorScheme.sectionHeader: Color
    get() = onBackground.copy(alpha = 0.6f)

private val DefaultDarkColorScheme = darkColorScheme(
    background = Color(0xFF0E0E12),
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF1C1C22),
    surfaceVariant = Color(0xFF2A2A32),
    onSurfaceVariant = Color(0xFF9A9AA3),
    outlineVariant = Color(0xFF33333C),
    surfaceContainer = Color(0xFF1C1C22),
    onSurface = Color(0xFFFFFFFF),
    surfaceDim = Color(0x40888888),
    primary = Color(0xFF3482FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF003258),
    onPrimaryContainer = Color(0xFFB3D9FF),
    secondaryContainer = Color(0xFF366AA8),
    onSecondaryContainer = Color(0xFFF2F0E8),
    tertiary = Color(0xFFEA7B00),
    scrim = Color(0x8C000000),
    surfaceContainerLow = Color(0xFF2C2C2E),
    surfaceContainerHigh = Color(0xFF1C1C1E),
    surfaceContainerHighest = Color(0xFF545454)
)

private val DefaultLightColorScheme = lightColorScheme(
    background = Color(0xFFF2F2F5),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0F0F5),
    onSurfaceVariant = Color(0xFF8A8A93),
    outlineVariant = Color(0xFFE4E4EA),
    surfaceContainer = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceDim = Color(0x40D9D9D9),
    primary = Color(0xFF3482FF),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB3D9FF),
    onPrimaryContainer = Color(0xFF003258),
    secondaryContainer = Color(0xFF6BC0FF),
    onSecondaryContainer = Color(0xFF183B56),
    tertiary = Color(0xFFEA7B00),
    scrim = Color(0xD9F2F2F7),
    surfaceContainerLow = Color(0xFFF2F2F5),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFF8D8D8D)
)

@Composable
fun PodsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    design: Design = Design(),
    accessibilitySettings: AccessibilitySettings = AccessibilitySettings(),
    fontSettings: FontSettings = FontSettings(),
    content: @Composable () -> Unit
) {
    val typography = when(fontSettings.fontFamilyOption) {
        FontFamilyOption.SystemDefault -> Typography()
        FontFamilyOption.RobotoFlex -> RobotoFlexTypography
        FontFamilyOption.RobotoFlexExpressive -> RobotoFlexExpressiveTypography
        FontFamilyOption.Inter -> InterTypography
    }

    val podsUiStyle = rememberPodsUiStyle()
    // Chế độ Sáng/Tối/Hệ thống của Pods là nguồn sự thật duy nhất
    // cho toàn app (thay nightMode cũ trong Room), áp dụng ngay.
    val effectiveDarkTheme = rememberPodsDarkTheme()

    CompositionLocalProvider(
        LocalPodsUiStyle provides podsUiStyle,
        LocalPodsDarkTheme provides effectiveDarkTheme,
        LocalDesign provides design,
        LocalAccessibilitySettings provides accessibilitySettings,
        LocalIcons provides when (design.iconStyle) {
            IconStyle.Material -> MaterialIcons
            IconStyle.Apple -> AppleIcons
        },
        LocalGlassAccessibilitySettings provides GlassAccessibilitySettings(
            reduceTransparency = accessibilitySettings.reduceTransparency,
            increaseContrast = accessibilitySettings.increaseContrast,
            showBorders = accessibilitySettings.showBorders,
        ),
        LocalHazePerformanceMode provides HazePerformanceMode.Fixed(design.hazePerformanceMode),
    ) {
        val context = LocalContext.current
        // Liquid Glass kiểu iOS: sáng là nền trung tính sáng chữ
        // tối, tối là xám sâu chữ sáng; màu nhấn lấy từ tông nền.
        val glassColorScheme = if (effectiveDarkTheme) {
            darkColorScheme(
                background = PodsUiStyleStore.glassPreset.backgroundDark.first(),
                onBackground = Color.White,
                surface = Color(0xFF1B1F27),
                onSurface = Color.White,
                surfaceContainer = Color(0xFF20242E),
                onSurfaceVariant = Color.White.copy(alpha = 0.68f),
                surfaceContainerLow = Color(0xFF171B22),
                surfaceContainerHigh = Color(0xFF262B36),
                surfaceContainerHighest = Color(0xFF303642),
                primary = PodsColors.Accent,
                onPrimary = Color.White,
                secondary = PodsColors.ElectricBlue,
                tertiary = PodsColors.Violet
            )
        } else {
            lightColorScheme(
                background = PodsUiStyleStore.glassPreset.backgroundLight.first(),
                onBackground = Color(0xFF15171C),
                surface = Color(0xFFF7F8FA),
                onSurface = Color(0xFF15171C),
                surfaceContainer = Color.White,
                onSurfaceVariant = Color(0xFF6B7280),
                surfaceContainerLow = Color(0xFFEFF2F6),
                surfaceContainerHigh = Color.White,
                surfaceContainerHighest = Color(0xFFE2E8F0),
                primary = PodsColors.Accent,
                onPrimary = Color.White,
                secondary = PodsColors.ElectricBlue,
                tertiary = PodsColors.Violet
            )
        }
        val colorScheme = if (podsUiStyle == PodsUiStyle.LIQUID_GLASS) {
            glassColorScheme
        } else when (design.colorStyle) {
            ColorStyle.Custom -> {
                rememberDynamicColorScheme(
                    seedColor = design.overrideMaterialColor,
                    isDark = effectiveDarkTheme,
                    contrastLevel = design.contrastLevel,
                    isAmoled = design.amoledMode,
                    style = design.paletteStyle,
                )
            }
            ColorStyle.Default -> if (effectiveDarkTheme) {
                DefaultDarkColorScheme.copy(primary = PodsColors.Accent)
            } else {
                DefaultLightColorScheme.copy(primary = PodsColors.Accent)
            }
            ColorStyle.Wallpaper -> if (effectiveDarkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        // Nội suy bảng màu Material khi sáng/tối đổi theo hệ thống
        // hoặc người dùng chọn thủ công, đồng bộ với palette Pods.
        val colorSpec = tween<Color>(durationMillis = 450)
        val animatedColorScheme = colorScheme.copy(
            background = animateColorAsState(colorScheme.background, colorSpec, label = "schemeBackground").value,
            onBackground = animateColorAsState(colorScheme.onBackground, colorSpec, label = "schemeOnBackground").value,
            surface = animateColorAsState(colorScheme.surface, colorSpec, label = "schemeSurface").value,
            onSurface = animateColorAsState(colorScheme.onSurface, colorSpec, label = "schemeOnSurface").value,
            surfaceVariant = animateColorAsState(colorScheme.surfaceVariant, colorSpec, label = "schemeSurfaceVariant").value,
            onSurfaceVariant = animateColorAsState(colorScheme.onSurfaceVariant, colorSpec, label = "schemeOnSurfaceVariant").value,
            surfaceContainer = animateColorAsState(colorScheme.surfaceContainer, colorSpec, label = "schemeSurfaceContainer").value,
            surfaceContainerLow = animateColorAsState(colorScheme.surfaceContainerLow, colorSpec, label = "schemeSurfaceContainerLow").value,
            surfaceContainerHigh = animateColorAsState(colorScheme.surfaceContainerHigh, colorSpec, label = "schemeSurfaceContainerHigh").value,
            surfaceContainerHighest = animateColorAsState(colorScheme.surfaceContainerHighest, colorSpec, label = "schemeSurfaceContainerHighest").value,
            primary = animateColorAsState(colorScheme.primary, colorSpec, label = "schemePrimary").value,
            onPrimary = animateColorAsState(colorScheme.onPrimary, colorSpec, label = "schemeOnPrimary").value,
            outlineVariant = animateColorAsState(colorScheme.outlineVariant, colorSpec, label = "schemeOutlineVariant").value,
            scrim = animateColorAsState(colorScheme.scrim, colorSpec, label = "schemeScrim").value
        )
        MaterialExpressiveTheme(
            colorScheme = animatedColorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = typography
        ) {
            val containerColor = if (design.colorStyle == ColorStyle.Custom) MaterialTheme.colorScheme.surface.copy(0.3f) else MaterialTheme.colorScheme.surfaceContainer.copy(0.3f)

            val hazeBlurStyle = when(design.hazeBlurStyle) {
                PodsHazeBlurStyle.UltraThin -> HazeMaterials.ultraThin(containerColor).then {
                    progressive(if (design.progressiveBlurEnabled) HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f) else null)
                }
                PodsHazeBlurStyle.Thin -> HazeMaterials.thin(containerColor).then {
                    progressive(if (design.progressiveBlurEnabled) HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f) else null)
                }
                PodsHazeBlurStyle.Regular -> HazeMaterials.regular(containerColor).then {
                    progressive(if (design.progressiveBlurEnabled) HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f) else null)
                }
                PodsHazeBlurStyle.Thick -> HazeMaterials.thick(containerColor).then {
                    progressive(if (design.progressiveBlurEnabled) HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f) else null)
                }
                PodsHazeBlurStyle.UltraThick -> HazeMaterials.ultraThick(containerColor).then {
                    progressive(if (design.progressiveBlurEnabled) HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f) else null)
                }
                PodsHazeBlurStyle.Custom -> HazeBlurDefaults.style.then {
                    backgroundColor(containerColor)
                    blurRadius(design.hazeBlurRadius)
                    noiseFactor(design.hazeNoiseFactor)
                    alpha(design.alpha)
                    progressive(if (design.progressiveBlurEnabled) HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f) else null)
                }
            }

            CompositionLocalProvider(
                LocalHazeBlurStyle provides hazeBlurStyle,
            ) {
                content()
            }
        }
    }
}
