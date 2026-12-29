/*
    Pods - màn hình đổi tên tai nghe (Miuix / Liquid Glass).
    Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.apple
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.liquidGlassRefraction
import com.vmtt.podsfake.presentation.design.podsCornerDp
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.viewmodel.AppleViewModel

@Composable
fun RenameScreen(
    viewModel: AppleViewModel,
    navigateBack: (() -> Unit)?
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    val uiState by viewModel.uiState.collectAsState()
    val metadata = uiState.metadata
    val palette = podsPalette()

    PodsDeepScaffold(
        title = tr(R.string.ui_f0874db7a2),
        subtitle = tr(R.string.ui_8c8cda8135),
        navigateBack = navigateBack
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            val textFieldState = rememberTextFieldState(initialText = metadata.name)

            LaunchedEffect(textFieldState.text) {
                viewModel.renameDevice(textFieldState.text.toString())
            }

            PodsSection(
                title = tr(R.string.ui_1b48a85ae0),
                description = tr(R.string.ui_56c7a72b38)
            ) {
                val corner = podsCornerDp(scale = 0.62f, miuixDp = 18f)
                val shape = RoundedCornerShape(corner)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (palette.isGlass) {
                                Modifier.liquidGlassRefraction(cornerRadius = corner)
                            } else Modifier
                        )
                        .clip(shape)
                        .background(palette.pillTrack)
                        .then(
                            if (palette.isGlass) {
                                Modifier.border(1.dp, palette.cardBorder, shape)
                            } else Modifier
                        )
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                ) {
                    if (textFieldState.text.isEmpty()) {
                        Text(
                            text = tr(R.string.ui_739ba4d066),
                            fontSize = 16.sp,
                            color = palette.textSecondary
                        )
                    }
                    BasicTextField(
                        state = textFieldState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester),
                        textStyle = TextStyle(fontSize = 16.sp, color = palette.textPrimary),
                        cursorBrush = SolidColor(palette.switchCheckedTrack),
                        lineLimits = TextFieldLineLimits.SingleLine
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
