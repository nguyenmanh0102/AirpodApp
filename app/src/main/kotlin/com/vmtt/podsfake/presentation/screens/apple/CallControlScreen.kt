/*
    Pods - màn hình điều khiển cuộc gọi (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun CallControlScreen(
    viewModel: AppleViewModel,
    action: String,
    navigateBack: (() -> Unit)?,
    onCallControlValueChanged: (Boolean) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val scrollState = rememberScrollState()

    val bytes = state.controlStates[ControlCommandIdentifier.CALL_MANAGEMENT_CONFIG]?.take(2)?.toByteArray() ?: byteArrayOf(0x00, 0x00)
    val flipped = try {
        bytes[1] == 0x02.toByte()
    } catch (e: Exception) {
        false
    }

    val pressOnceText = stringResource(R.string.press_once)
    val pressTwiceText = stringResource(R.string.press_twice)
    val muteUnmuteText = stringResource(R.string.mute_unmute)
    val hangUpText = stringResource(R.string.hang_up)

    var singlePressAction by remember { mutableStateOf(if ((action == muteUnmuteText) == !flipped) pressOnceText else pressTwiceText) }
    val pressOnceIsAction by remember { derivedStateOf { singlePressAction == pressOnceText } }
    val flippedValue = action != muteUnmuteText

    // Tiêu đề tiếng Việt rõ ràng, không phụ thuộc chuỗi route truyền vào.
    val actionTitle = when (action) {
        muteUnmuteText -> tr(R.string.ui_5e61f2d449)
        hangUpText -> tr(R.string.ui_96c2dadc52)
        else -> action
    }

    PodsDeepScaffold(
        title = actionTitle,
        subtitle = tr(R.string.ui_4eb605b095),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            PodsSection(
                title = tr(R.string.ui_a3b2dec2ce),
                description = if (action == muteUnmuteText) {
                    tr(R.string.ui_74fbfce24f)
                } else null
            ) {
                PodsChoiceRow(
                    title = pressOnceText,
                    subtitle = tr(R.string.ui_651a9806ef, actionTitle),
                    selected = pressOnceIsAction,
                    onClick = {
                        singlePressAction = pressOnceText
                        onCallControlValueChanged(flippedValue)
                    }
                )
                PodsChoiceRow(
                    title = pressTwiceText,
                    subtitle = tr(R.string.ui_fdd29bc0cd, actionTitle),
                    selected = !pressOnceIsAction,
                    onClick = {
                        singlePressAction = pressTwiceText
                        onCallControlValueChanged(!flippedValue)
                    }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
