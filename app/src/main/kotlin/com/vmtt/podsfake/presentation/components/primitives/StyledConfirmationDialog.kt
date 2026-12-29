/*
    Pods - popup xác nhận bottom sheet Miuix/kính dùng chung toàn app.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.components.primitives
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.podsPalette

@Composable
fun StyledConfirmationDialog(
    showDialog: MutableState<Boolean>,
    title: String,
    message: String,
    confirmText: String = tr(R.string.ui_1994d0fa68),
    dismissText: String = tr(R.string.ui_33639e921b),
    onConfirm: () -> Unit,
    onDismiss: () -> Unit = { showDialog.value = false },
    backdrop: LayerBackdrop
) {
    if (!showDialog.value) return
    val palette = podsPalette()
    // backdrop giữ trong API để các nơi gọi cũ không đổi; popup
    // bottom sheet tự có lớp mờ phía sau của hệ thống.
    PodsOptionSheet(
        onDismiss = onDismiss,
        title = title,
        subtitle = message
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.pillTrack)
                    .clickable { onDismiss() }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(dismissText, fontWeight = FontWeight.SemiBold, color = palette.textPrimary)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(PodsColors.AccentGradient)
                    .clickable {
                        onConfirm()
                        showDialog.value = false
                    }
                    .padding(vertical = 13.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
    }
}
