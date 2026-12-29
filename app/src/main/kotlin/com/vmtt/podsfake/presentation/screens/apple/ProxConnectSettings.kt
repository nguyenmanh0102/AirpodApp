/*
    Pods - AirPods companion app for Android
    Màn hình kết nối tự động theo hệ giao diện Pods (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun ProxConnectSettingsRoute(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?,
) {
    val uiState by viewModel.uiState.collectAsState()

    ProxConnectSettingsScreen(
        navigateBack = navigateBack,

        alwaysConnectWhenAccessoryDisconnected = uiState.settings.alwaysConnectWhenAccessoryDisconnected,
        onAlwaysConnectWhenAccessoryDisconnectedChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    alwaysConnectWhenAccessoryDisconnected = enabled
                )
            }
        },
        connectOnPhoneWhenAccessoryDisconnected = uiState.settings.connectOnPhoneWhenAccessoryDisconnected,
        onConnectOnPhoneWhenAccessoryDisconnectedChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    connectOnPhoneWhenAccessoryDisconnected = enabled
                )
            }
        },
        connectOnPhoneWhenAccessoryIdle  = uiState.settings.connectOnPhoneWhenAccessoryIdle,
        onConnectOnPhoneWhenAccessoryIdleChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    connectOnPhoneWhenAccessoryIdle = enabled
                )
            }
        },
        connectOnPhoneWhenAccessoryMusic  = uiState.settings.connectOnPhoneWhenAccessoryMusic,
        onConnectOnPhoneWhenAccessoryMusicChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    connectOnPhoneWhenAccessoryMusic = enabled
                )
            }
        },

        connectOnMediaWhenAccessoryDisconnected = uiState.settings.connectOnMediaWhenAccessoryDisconnected,
        onConnectOnMediaWhenAccessoryDisconnectedChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    connectOnMediaWhenAccessoryDisconnected = enabled
                )
            }
        },
        connectOnMediaWhenAccessoryIdle  = uiState.settings.connectOnMediaWhenAccessoryIdle,
        onConnectOnMediaWhenAccessoryIdleChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    connectOnMediaWhenAccessoryIdle = enabled
                )
            }
        },
        connectOnMediaWhenAccessoryMusic  = uiState.settings.connectOnMediaWhenAccessoryMusic,
        onConnectOnMediaWhenAccessoryMusicChanged = { enabled ->
            viewModel.updateSettings {
                it.copy(
                    connectOnMediaWhenAccessoryMusic = enabled
                )
            }
        },
    )
}

@Composable
fun ProxConnectSettingsScreen(
    navigateBack: (() -> Unit)?,

    alwaysConnectWhenAccessoryDisconnected: Boolean,
    onAlwaysConnectWhenAccessoryDisconnectedChanged: (Boolean) -> Unit,

    connectOnPhoneWhenAccessoryDisconnected: Boolean,
    onConnectOnPhoneWhenAccessoryDisconnectedChanged: (Boolean) -> Unit,
    connectOnPhoneWhenAccessoryIdle: Boolean,
    onConnectOnPhoneWhenAccessoryIdleChanged: (Boolean) -> Unit,
    connectOnPhoneWhenAccessoryMusic: Boolean,
    onConnectOnPhoneWhenAccessoryMusicChanged: (Boolean) -> Unit,

    connectOnMediaWhenAccessoryDisconnected: Boolean,
    onConnectOnMediaWhenAccessoryDisconnectedChanged: (Boolean) -> Unit,
    connectOnMediaWhenAccessoryIdle: Boolean,
    onConnectOnMediaWhenAccessoryIdleChanged: (Boolean) -> Unit,
    connectOnMediaWhenAccessoryMusic: Boolean,
    onConnectOnMediaWhenAccessoryMusicChanged: (Boolean) -> Unit,
) {
    val scrollState = rememberScrollState()

    PodsDeepScaffold(
        title = tr(R.string.ui_da8de8cb39),
        navigateBack = navigateBack,
        subtitle = tr(R.string.ui_362b843fad)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            PodsSection(
                title = tr(R.string.ui_9f706326ed),
                description = tr(R.string.ui_6d25c382f8)
            ) {
                PodsToggleRow(
                    title = tr(R.string.ui_cd22d0b6cd),
                    checked = alwaysConnectWhenAccessoryDisconnected,
                    onCheckedChange = onAlwaysConnectWhenAccessoryDisconnectedChanged
                )
            }

            PodsSection(
                title = tr(R.string.ui_43dfafcb35),
                description = tr(R.string.ui_326edba01f)
            ) {
                PodsChoiceRow(
                    title = tr(R.string.ui_84bd252a90),
                    selected = connectOnPhoneWhenAccessoryDisconnected,
                    onClick = {
                        onConnectOnPhoneWhenAccessoryDisconnectedChanged(!connectOnPhoneWhenAccessoryDisconnected)
                    }
                )
                PodsChoiceRow(
                    title = tr(R.string.ui_7b261331cc),
                    selected = connectOnPhoneWhenAccessoryIdle,
                    onClick = {
                        onConnectOnPhoneWhenAccessoryIdleChanged(!connectOnPhoneWhenAccessoryIdle)
                    }
                )
                PodsChoiceRow(
                    title = tr(R.string.ui_49c2b2a9ce),
                    selected = connectOnPhoneWhenAccessoryMusic,
                    onClick = {
                        onConnectOnPhoneWhenAccessoryMusicChanged(!connectOnPhoneWhenAccessoryMusic)
                    }
                )
            }

            PodsSection(
                title = tr(R.string.ui_269f1343b8),
                description = tr(R.string.ui_dbb4e48106)
            ) {
                PodsChoiceRow(
                    title = tr(R.string.ui_84bd252a90),
                    selected = connectOnMediaWhenAccessoryDisconnected,
                    onClick = {
                        onConnectOnMediaWhenAccessoryDisconnectedChanged(!connectOnMediaWhenAccessoryDisconnected)
                    }
                )
                PodsChoiceRow(
                    title = tr(R.string.ui_7b261331cc),
                    selected = connectOnMediaWhenAccessoryIdle,
                    onClick = {
                        onConnectOnMediaWhenAccessoryIdleChanged(!connectOnMediaWhenAccessoryIdle)
                    }
                )
                PodsChoiceRow(
                    title = tr(R.string.ui_49c2b2a9ce),
                    selected = connectOnMediaWhenAccessoryMusic,
                    onClick = {
                        onConnectOnMediaWhenAccessoryMusicChanged(!connectOnMediaWhenAccessoryMusic)
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
