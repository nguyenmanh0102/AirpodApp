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
import androidx.compose.ui.platform.LocalWindowInfo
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
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsSliderRow
import com.vmtt.podsfake.presentation.overlays.IslandState
import com.vmtt.podsfake.presentation.utils.LocalDebugMode
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel

@Composable
fun IslandCompactSizeAndPositionRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings

    val context = LocalContext.current
    val islandWindow = (context.applicationContext as PodsApplication).islandWindow // I know, not a good way. TODO

    val previousState = islandWindow.islandState

    val currentSettings = settings.islandSettings

    DisposableEffect(Unit) {
        onDispose {
            if (previousState != islandWindow.islandState) {
                islandWindow.changeState(previousState)
            }
        }
    }

    IslandCompactSizeAndPositionScreen(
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
                forcedState = IslandState.COMPACT,
                keepOpen = true
            )
        },
        hideIsland = {
            islandWindow.changeState(previousState)
        }
    )
}

@Composable
fun IslandCompactSizeAndPositionScreen(
    navigateBack: (() -> Unit)? = null,
    islandSettings: IslandSettings,
    updateIslandSettings: (IslandSettings) -> Unit,
    resetSettings: () -> Unit,
    showIsland: () -> Unit,
    hideIsland: () -> Unit
) {
    val scrollState = rememberScrollState()

    val debugMode = LocalDebugMode.current

    val containerSize = LocalWindowInfo.current.containerSize
    val screenWidth = containerSize.width
    val screenHeight = containerSize.height

    PodsDeepScaffold(
        title = stringResource(R.string.size_and_position),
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
                        title = stringResource(R.string.horizontal_offset) + if (debugMode) " (${islandSettings.offsetX})" else "",
                        value = islandSettings.offsetX,
                        valueRange = -(screenWidth / 2f)..(screenWidth / 2f),
                        onValueChange = { raw ->
                            val snapPoints = listOf(0f)
                            val snapped = snapPoints.minByOrNull { kotlin.math.abs(it - raw) }
                                ?.takeIf { kotlin.math.abs(it - raw) <= 0.05f * ((-(screenWidth / 2f)..(screenWidth / 2f)).endInclusive - (-(screenWidth / 2f)..(screenWidth / 2f)).start) }
                            updateIslandSettings(
                            islandSettings.copy(
                                offsetX = snapped ?: raw
                            )
                        )
                        }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.vertical_offset) + if (debugMode) " (${islandSettings.offsetY})" else "",
                        value = islandSettings.offsetY,
                        valueRange = 0f..(screenHeight / 4f),
                        onValueChange = { raw ->
                            val snapPoints = listOf(40f)
                            val snapped = snapPoints.minByOrNull { kotlin.math.abs(it - raw) }
                                ?.takeIf { kotlin.math.abs(it - raw) <= 0.05f * ((0f..(screenHeight / 4f)).endInclusive - (0f..(screenHeight / 4f)).start) }
                            updateIslandSettings(
                            islandSettings.copy(
                                offsetY = snapped ?: raw
                            )
                        )
                        }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.height) + if (debugMode) " (${islandSettings.compactHeight})" else "",
                        value = islandSettings.compactHeight,
                        valueRange = 0f..(screenHeight / 4f),
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                compactHeight = it
                            )
                        )
                    }
                    )
                }

                PodsSection {
                    PodsSliderRow(
                        title = stringResource(R.string.width) + if (debugMode) " (${islandSettings.compactWidth})" else "",
                        value = islandSettings.compactWidth,
                        valueRange = 0f..screenWidth.toFloat(),
                        onValueChange = {
                        updateIslandSettings(
                            islandSettings.copy(
                                compactWidth = it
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
fun IslandCompactSizeAndPositionScreenPreview() {
    PodsTheme(
//        designSystem = DesignSystem.Apple,
//        fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.Inter),
        design = Design(
            system = DesignSystem.Material
        ),
        fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.RobotoFlexExpressive),
        darkTheme = true
    ) {
        val islandSettings = remember { mutableStateOf(IslandSettings()) }
        IslandCompactSizeAndPositionScreen(
            islandSettings = islandSettings.value,
            updateIslandSettings = { islandSettings.value = it },
            resetSettings = {},
            showIsland = {},
            hideIsland = {}
        )
    }
}
