/*
    Pods - màn hình tuỳ chọn sâu Miuix / Liquid Glass.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.screens.settings.island
import com.vmtt.podsfake.i18n.tr

import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.LaunchedEffect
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
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.overlays.IslandState
import com.vmtt.podsfake.presentation.viewmodel.AppSettingsViewModel

@Composable
fun IslandSettingsRoute(
    viewModel: AppSettingsViewModel,
    navigateBack: (() -> Unit)?,
    navigateToExpandedSizeAndPosition: () -> Unit,
    navigateToCompactSizeAndPosition: () -> Unit,
    navigateToExpandedCustomize: () -> Unit,
    navigateToCompactCustomize: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val settings = uiState.settings

    val context = LocalContext.current
    val islandWindow = (context.applicationContext as PodsApplication).islandWindow

    val previousState = islandWindow.islandState

    DisposableEffect(Unit) {
        onDispose {
            if (previousState != islandWindow.islandState) {
                islandWindow.changeState(previousState)
            }
        }
    }

    LaunchedEffect(settings.islandSettings.enableExpanded) {
        islandWindow.show(
            forcedState = if (settings.islandSettings.enableExpanded) IslandState.EXPANDED else IslandState.COMPACT,
            keepOpen = true
        )
    }

    IslandSettingsScreen(
        navigateBack = navigateBack,
        islandSettings = settings.islandSettings,
        navigateToExpandedSizeAndPosition = navigateToExpandedSizeAndPosition,
        navigateToCompactSizeAndPosition = navigateToCompactSizeAndPosition,
        navigateToExpandedCustomize = navigateToExpandedCustomize,
        navigateToCompactCustomize = navigateToCompactCustomize,
        navigateToAndroidAccessibility = {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        },
        accessibilityServiceAvailable = uiState.accessibilityServiceAvailable,
        updateIslandSettings = { islandSettings ->
            viewModel.updateSettings {
                it.copy(
                    islandSettings = islandSettings
                )
            }
        },
        resetAllIslandSettings = {
            viewModel.updateSettings {
                it.copy(
                    islandSettings = IslandSettings()
                )
            }
        },
        showIsland = {
            islandWindow.show(
                forcedState = if (settings.islandSettings.enableExpanded) IslandState.EXPANDED else IslandState.COMPACT,
                keepOpen = true
            )
        },
        hideIsland = {
            islandWindow.changeState(previousState)
        }
    )
}

@Composable
fun IslandSettingsScreen(
    navigateBack: (() -> Unit)? = null,
    navigateToExpandedSizeAndPosition: () -> Unit,
    navigateToCompactSizeAndPosition: () -> Unit,
    navigateToExpandedCustomize: () -> Unit,
    navigateToCompactCustomize: () -> Unit,
    islandSettings: IslandSettings,
    navigateToAndroidAccessibility: () -> Unit,
    accessibilityServiceAvailable: Boolean,
    updateIslandSettings: (IslandSettings) -> Unit,
    resetAllIslandSettings: () -> Unit,
    showIsland: () -> Unit,
    hideIsland: () -> Unit
) {
    val scrollState = rememberScrollState()

    PodsDeepScaffold(
        title = stringResource(R.string.island_settings),
        subtitle = tr(R.string.ui_98810915e9),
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
                PodsSection(title = stringResource(R.string.default_style)) {
                    PodsChoiceRow(
                        title = stringResource(R.string.expanded),
                        selected = islandSettings.enableExpanded,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    enableExpanded = true
                                )
                            )
                        }
                    )
                    PodsChoiceRow(
                        title = stringResource(R.string.compact),
                        selected = !islandSettings.enableExpanded,
                        onClick = {
                            updateIslandSettings(
                                islandSettings.copy(
                                    enableExpanded = false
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

                AnimatedVisibility(
                    visible = islandSettings.enableExpanded
                ) {
                    PodsSection(title = stringResource(R.string.expanded)) {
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
                        PodsDivider()
                        PodsRow(
                            title = stringResource(R.string.size_and_position),
                            onClick = navigateToExpandedSizeAndPosition
                        )
                        PodsDivider()
                        PodsRow(
                            title = stringResource(R.string.customize),
                            onClick = navigateToExpandedCustomize
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !islandSettings.enableExpanded || islandSettings.keepCompactVisible
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        PodsSection(title = stringResource(R.string.compact)) {
                            PodsRow(
                                title = stringResource(R.string.size_and_position),
                                onClick = navigateToCompactSizeAndPosition
                            )
                            PodsDivider()
                            PodsRow(
                                title = stringResource(R.string.customize),
                                onClick = navigateToCompactCustomize
                            )
                        }
                    }
                }

                PodsPrimaryButton(text = stringResource(R.string.reset_island_settings), onClick = { resetAllIslandSettings() })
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
fun IslandSettingsScreenPreview(){
    PodsTheme(
//        designSystem = DesignSystem.Apple,
//        fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.Inter),
        design = Design(
            system = DesignSystem.Material,
        ),
        fontSettings = FontSettings(fontFamilyOption = FontFamilyOption.RobotoFlexExpressive),
        darkTheme = true
    ) {
        val islandSettings = remember { mutableStateOf(IslandSettings()) }

        IslandSettingsScreen(
            navigateToExpandedSizeAndPosition = {},
            navigateToCompactSizeAndPosition = {},
            navigateToExpandedCustomize = {},
            navigateToCompactCustomize = {},
            islandSettings = islandSettings.value,
            navigateToAndroidAccessibility = {},
            accessibilityServiceAvailable = false,
            updateIslandSettings = { islandSettings.value = it },
            resetAllIslandSettings = {},
            showIsland = {},
            hideIsland = {}
        )
    }
}
