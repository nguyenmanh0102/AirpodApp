/*
    Pods - màn hình nhấn giữ tai nghe (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import android.util.Log
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.aacp.types.ControlCommandIdentifier
import com.vmtt.podsfake.core.data.StemAction
import com.vmtt.podsfake.presentation.design.PodsChoiceRow
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.liquidGlassPressScale
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.design.rememberLiquidGlassPress
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel
import kotlin.experimental.and

@Composable
fun LongPress(
    viewModel: AppleViewModel,
    name: String,
    navigateBack: (() -> Unit)?
) {
    val uiState by viewModel.uiState.collectAsState()
    val state = uiState.state
    val settings = uiState.settings

    val modesByte = state.controlStates[ControlCommandIdentifier.LISTENING_MODE_CONFIGS]?.get(0) ?: 0

    Log.d("PressAndHoldSettingsScreen", "Current modes state: ${modesByte.toString(2)}")
    Log.d("PressAndHoldSettingsScreen", "Off mode: ${(modesByte and 0x01) != 0.toByte()}")
    Log.d("PressAndHoldSettingsScreen", "Transparency mode: ${(modesByte and 0x04) != 0.toByte()}")
    Log.d("PressAndHoldSettingsScreen", "Noise Cancellation mode: ${(modesByte and 0x02) != 0.toByte()}")
    Log.d("PressAndHoldSettingsScreen", "Adaptive mode: ${(modesByte and 0x08) != 0.toByte()}")

    val isLeft = name == stringResource(R.string.left)
    val longPressAction = if (isLeft) settings.leftLongPressAction else settings.rightLongPressAction
    val scrollState = rememberScrollState()

    // ik enum would take like 1 minute to implement, idc
    val side = if (isLeft) "left" else "right"

    PodsDeepScaffold(
        title = if (isLeft) tr(R.string.ui_18f3d59051) else tr(R.string.ui_bc0ff282c6),
        subtitle = tr(R.string.ui_4bc9492732),
        navigateBack = navigateBack
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
        ) {
            PodsSection(title = tr(R.string.ui_636c421feb)) {
                PodsChoiceRow(
                    title = stringResource(R.string.listening_mode),
                    subtitle = tr(R.string.ui_3a2efec9a6),
                    selected = longPressAction == StemAction.CYCLE_listening_mode_MODES,
                    onClick = {
                        viewModel.setLongPressAction(side, StemAction.CYCLE_listening_mode_MODES)
                    }
                )
                PodsChoiceRow(
                    title = stringResource(R.string.digital_assistant),
                    subtitle = tr(R.string.ui_64a1478fe7),
                    selected = longPressAction == StemAction.DIGITAL_ASSISTANT,
                    onClick = {
                        viewModel.setLongPressAction(side, StemAction.DIGITAL_ASSISTANT)
                    }
                )
            }

            if (longPressAction == StemAction.CYCLE_listening_mode_MODES) {
                val currentByte = state.controlStates[ControlCommandIdentifier.LISTENING_MODE_CONFIGS]?.get(0)?.toInt() ?: 0

                PodsSection(
                    title = tr(R.string.ui_83c510b3b4),
                    description = stringResource(R.string.press_and_hold_listening_mode_description)
                ) {
                    if (state.controlStates[ControlCommandIdentifier.ALLOW_OFF_OPTION]?.get(0) == 1.toByte()) {
                        PodsListeningModeRow(
                            title = stringResource(R.string.off),
                            subtitle = stringResource(R.string.listening_mode_off_description),
                            icon = PodsIcons.Power,
                            selected = (currentByte and 0x01) != 0,
                            onClick = { viewModel.toggleListeningMode(0x01) }
                        )
                    }
                    PodsListeningModeRow(
                        title = stringResource(R.string.transparency),
                        subtitle = stringResource(R.string.listening_mode_transparency_description),
                        icon = PodsIcons.EarWaves,
                        selected = (currentByte and 0x04) != 0,
                        onClick = { viewModel.toggleListeningMode(0x04) }
                    )
                    PodsListeningModeRow(
                        title = stringResource(R.string.adaptive),
                        subtitle = stringResource(R.string.listening_mode_adaptive_description),
                        icon = PodsIcons.Adaptive,
                        selected = (currentByte and 0x08) != 0,
                        onClick = { viewModel.toggleListeningMode(0x08) }
                    )
                    PodsListeningModeRow(
                        title = stringResource(R.string.noise_cancellation),
                        subtitle = stringResource(R.string.listening_mode_noise_cancellation_description),
                        icon = PodsIcons.EarShield,
                        selected = (currentByte and 0x02) != 0,
                        onClick = { viewModel.toggleListeningMode(0x02) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

/**
 * Dòng chọn chế độ nghe của Pods: viên nang gradient khi được chọn,
 * kính khúc xạ bẻ cong khi ấn ở Liquid Glass.
 */
@Composable
private fun PodsListeningModeRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = podsPalette()
    val (pressSource, press) = rememberLiquidGlassPress()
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
                indication = if (palette.isGlass) null else LocalIndication.current
            ) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else PodsColors.ElectricBlue,
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) Color.White else palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                fontSize = 13.sp,
                color = if (selected) Color.White.copy(alpha = 0.85f) else palette.textSecondary
            )
        }
        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(imageVector = PodsIcons.Check, contentDescription = tr(R.string.ui_40b56a1698), tint = Color.White, modifier = Modifier.size(20.dp))
        }
    }
}
