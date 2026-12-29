/*
    Pods - màn hình tuỳ chọn sâu Miuix / Liquid Glass.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.screens.settings.island
import com.vmtt.podsfake.i18n.tr

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.R
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.data.app.DesignSystem
import com.vmtt.podsfake.data.app.FontFamilyOption
import com.vmtt.podsfake.data.app.FontSettings
import com.vmtt.podsfake.data.app.IslandSettings
import com.vmtt.podsfake.data.app.OverlayBatteryStyle
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.overlays.IslandState
import com.vmtt.podsfake.presentation.utils.LocalDebugMode
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel

@Composable
fun IslandCompactCustomizeRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?,
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings

    val context = LocalContext.current
    val islandWindow = (context.applicationContext as PodsApplication).islandWindow

    val previousState = islandWindow.islandState

    val currentSettings = settings.islandSettings

    DisposableEffect(Unit) {
        onDispose {
            if (previousState != islandWindow.islandState) {
                islandWindow.changeState(previousState)
            }
        }
    }

    IslandCompactCustomizeScreen(
        navigateBack = navigateBack,
        islandSettings = settings.islandSettings,
        navigateToAndroidAccessibility = {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        },
        accessibilityServiceAvailable = uiState.accessibilityServiceAvailable,
        resetSettings = {
            viewModel.updateSettings {
                it.copy(
                    islandSettings = currentSettings
                )
            }
        },
        showIsland = {
            islandWindow.show(
                forcedState = IslandState.COMPACT,
                keepOpen = true
            )
        },
        hideIsland = {
            islandWindow.changeState(previousState)
        },
        updateIslandSettings = { islandSettings ->
            viewModel.updateSettings {
                it.copy(
                    islandSettings = islandSettings
                )
            }
        },
    )
}

@Composable
fun IslandCompactCustomizeScreen(
    navigateBack: (() -> Unit)? = null,
    islandSettings: IslandSettings,
    navigateToAndroidAccessibility: () -> Unit,
    accessibilityServiceAvailable: Boolean,
    resetSettings: () -> Unit,
    updateIslandSettings: (IslandSettings) -> Unit,
    showIsland: () -> Unit,
    hideIsland: () -> Unit
) {
    val scrollState = rememberScrollState()

    val debugMode = LocalDebugMode.current

    PodsDeepScaffold(
        title = stringResource(R.string.customize),
        subtitle = tr(R.string.ui_81116fbb45),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.opacity) + if (debugMode) " (${islandSettings.compactBackgroundAlpha})" else "",
                        value = islandSettings.compactBackgroundAlpha,
                        valueRange = 0f..1f,
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                compactBackgroundAlpha = it
                            )
                        )
                    }
                    )
                }

                PodsSection(title = stringResource(R.string.icon)) {
                    PodsChoiceRow(
                        title = stringResource(R.string.monochrome),
                        selected = islandSettings.compactUseMonochrome,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactUseMonochrome = true
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.image),
                        selected = !islandSettings.compactUseMonochrome,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactUseMonochrome = false
                                )
                            )
                        }
                    )
                }

                PodsSection(title = stringResource(R.string.press_and_hold), description = if (islandSettings.compactOpenAppOnTap) stringResource(R.string.tap_to_open_something, stringResource(R.string.app_name))
                    else stringResource(R.string.tap_to_expand)) {
                    PodsChoiceRow(
                        title = stringResource(R.string.open_something, stringResource(R.string.app_name)),
                        selected = !islandSettings.compactOpenAppOnTap,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactOpenAppOnTap = false
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.expand),
                        selected = islandSettings.compactOpenAppOnTap,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactOpenAppOnTap = true
                                )
                            )
                        }
                    )
                }

                PodsSection {
                    PodsToggleRow(
                        title = stringResource(R.string.keep_compact_island_visible),
                        subtitle = stringResource(R.string.island_accessibility_service_needed),
                        checked = islandSettings.keepCompactVisible,
                        enabled = accessibilityServiceAvailable,
                        onCheckedChange = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    keepCompactVisible = it
                                )
                            )
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = stringResource(R.string.accessibility_service),
                        subtitle = if (accessibilityServiceAvailable) stringResource(R.string.available) else stringResource(R.string.not_available),
                        onClick = navigateToAndroidAccessibility
                    )
                }

                PodsSection(title = stringResource(R.string.battery_style)) {
                    PodsChoiceRow(
                        title = stringResource(R.string.don_t_show),
                        selected = islandSettings.compactBatteryStyle == OverlayBatteryStyle.NONE,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactBatteryStyle = OverlayBatteryStyle.NONE
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.ring),
                        selected = islandSettings.compactBatteryStyle == OverlayBatteryStyle.CIRCLE,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactBatteryStyle = OverlayBatteryStyle.CIRCLE
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.text),
                        selected = islandSettings.compactBatteryStyle == OverlayBatteryStyle.TEXT,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactBatteryStyle = OverlayBatteryStyle.TEXT
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.both),
                        selected = islandSettings.compactBatteryStyle == OverlayBatteryStyle.CIRCLE_TEXT,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    compactBatteryStyle = OverlayBatteryStyle.CIRCLE_TEXT
                                )
                            )
                        }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.border_width) + if (debugMode) " (${islandSettings.compactBorderWidth})" else "",
                        value = islandSettings.compactBorderWidth,
                        valueRange = 0f..4f,
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                compactBorderWidth = it
                            )
                        )
                    }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.border_radius) + if (debugMode) " (${islandSettings.compactBorderRadius})" else "",
                        value = islandSettings.compactBorderRadius,
                        valueRange = 0f..150f,
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                compactBorderRadius = it
                            )
                        )
                    }
                    )
                }

                PodsPrimaryButton(text = stringResource(R.string.reset), onClick = { resetSettings() })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    PodsPrimaryButton(text = stringResource(R.string.hide_island), onClick = {
                        hideIsland()
                    })
                }

                Box(modifier = Modifier.weight(1f)) {
                    PodsPrimaryButton(text = stringResource(R.string.show_island), onClick = {
                        showIsland()
                    })
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Preview
@Composable
fun IslandCompactCustomizeScreenPreview() {
    PodsTheme(
        design = Design(
            system = DesignSystem.Material
        ),
        fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.RobotoFlexExpressive),
        darkTheme = true
    ) {
        val islandSettings = remember { mutableStateOf(IslandSettings()) }
        IslandCompactCustomizeScreen(
            islandSettings = islandSettings.value,
            navigateToAndroidAccessibility = {},
            accessibilityServiceAvailable = false,
            resetSettings = {},
            updateIslandSettings = { islandSettings.value = it },
            showIsland = {},
            hideIsland = {}
        )
    }
}
