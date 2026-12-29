/*
    Pods - màn hình tuỳ chọn sâu Miuix / Liquid Glass.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.screens.settings.island
import com.vmtt.podsfake.i18n.tr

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
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.overlays.IslandState
import com.vmtt.podsfake.presentation.utils.LocalDebugMode
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel

@Composable
fun IslandExpandedCustomizeRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?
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

    IslandExpandedSettingsScreen(
        navigateBack = navigateBack,
        islandSettings = settings.islandSettings,
        updateIslandSettings = { islandSettings ->
            viewModel.updateSettings {
                it.copy(
                    islandSettings = islandSettings
                )
            }
        },
        resetSettings = {
            viewModel.updateSettings {
                it.copy(
                    islandSettings = currentSettings
                )
            }
        },
        showIsland = {
            islandWindow.show(
                forcedState = IslandState.EXPANDED,
                keepOpen = true
            )
        },
        hideIsland = {
            islandWindow.changeState(previousState)
        }
    )
}

@Composable
fun IslandExpandedSettingsScreen(
    navigateBack: (() -> Unit)? = null,
    islandSettings: IslandSettings,
    updateIslandSettings: (IslandSettings) -> Unit,
    resetSettings: () -> Unit,
    showIsland: () -> Unit,
    hideIsland: () -> Unit
) {
    val scrollState = rememberScrollState()

    val debugMode = LocalDebugMode.current

    PodsDeepScaffold(
        title = stringResource(R.string.customize),
        subtitle = tr(R.string.ui_7d4fede706),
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
                        title = stringResource(R.string.opacity) + if (debugMode) " (${islandSettings.expandedBackgroundAlpha})" else "",
                        value = islandSettings.expandedBackgroundAlpha,
                        valueRange = 0f..1f,
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                expandedBackgroundAlpha = it
                            )
                        )
                    }
                    )
                }

                PodsSection(title = stringResource(R.string.icon)) {
                    PodsChoiceRow(
                        title = stringResource(R.string.monochrome),
                        selected = islandSettings.expandedUseMonochrome,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedUseMonochrome = true
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.image),
                        selected = !islandSettings.expandedUseMonochrome,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedUseMonochrome = false
                                )
                            )
                        }
                    )
                }

                PodsSection {
                    PodsToggleRow(
                        title = stringResource(R.string.listening_mode_controls),
                        checked = islandSettings.showListeningModeControl,
                        onCheckedChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                showListeningModeControl = it
                            )
                        )
                    }
                    )
                }

                PodsSection {
                    PodsChoiceRow(
                        title = stringResource(R.string.long_press_to_open_something, stringResource(R.string.app_name)),
                        selected = !islandSettings.expandedOpenAppOnTap,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedOpenAppOnTap = false
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.tap_to_open_something, stringResource(R.string.app_name)),
                        selected = islandSettings.expandedOpenAppOnTap,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedOpenAppOnTap = true
                                )
                            )
                        }
                    )
                }

                PodsSection(title = stringResource(R.string.battery_style)) {
                    PodsChoiceRow(
                        title = stringResource(R.string.don_t_show),
                        selected = islandSettings.expandedBatteryStyle == OverlayBatteryStyle.NONE,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedBatteryStyle = OverlayBatteryStyle.NONE
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.ring),
                        selected = islandSettings.expandedBatteryStyle == OverlayBatteryStyle.CIRCLE,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedBatteryStyle = OverlayBatteryStyle.CIRCLE
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.text),
                        selected = islandSettings.expandedBatteryStyle == OverlayBatteryStyle.TEXT,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedBatteryStyle = OverlayBatteryStyle.TEXT
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.both),
                        selected = islandSettings.expandedBatteryStyle == OverlayBatteryStyle.CIRCLE_TEXT,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    expandedBatteryStyle = OverlayBatteryStyle.CIRCLE_TEXT
                                )
                            )
                        }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.font_size) + if (debugMode) " (${islandSettings.fontSize})" else "",
                        value = islandSettings.fontSize,
                        valueRange = 12f..28f,
                        onValueChange = { raw ->
                            val snapPoints = listOf(12f, 16f, 20f, 24f, 28f)
                            val snapped = snapPoints.minByOrNull { kotlin.math.abs(it - raw) }
                                ?.takeIf { kotlin.math.abs(it - raw) <= 0.05f * ((12f..28f).endInclusive - (12f..28f).start) }
                            updateIslandSettings(
                            islandSettings.copy(
                                fontSize = snapped ?: raw
                            )
                        )
                        }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.border_width) + if (debugMode) " (${islandSettings.expandedBorderWidth})" else "",
                        value = islandSettings.expandedBorderWidth,
                        valueRange = 0f..4f,
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                expandedBorderWidth = it
                            )
                        )
                    }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.border_radius) + if (debugMode) " (${islandSettings.expandedBorderRadius})" else "",
                        value = islandSettings.expandedBorderRadius,
                        valueRange = 0f..150f,
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                expandedBorderRadius = it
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
fun IslandExpandedSettingsScreenPreview() {
    PodsTheme(
        design = Design(
            system = DesignSystem.Material
        ),
        fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.RobotoFlexExpressive),
        darkTheme = true
    ) {
        val islandSettings = remember { mutableStateOf(IslandSettings()) }
        IslandExpandedSettingsScreen(
            islandSettings = islandSettings.value,
            updateIslandSettings = { islandSettings.value = it },
            resetSettings = {},
            showIsland = {},
            hideIsland = {}
        )
    }
}
