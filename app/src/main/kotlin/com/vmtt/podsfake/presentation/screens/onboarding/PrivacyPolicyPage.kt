/*
    Pods - chính sách quyền riêng tư tiếng Việt trong thẻ Pods.
    Nội dung giữ nguyên ý bản gốc. Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.screens.onboarding
import com.vmtt.podsfake.i18n.tr

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.PodsPalette
import com.vmtt.podsfake.presentation.design.podsPalette

@Composable
fun PrivacyPolicyPage(
    onForward: () -> Unit
) {
    val palette = podsPalette()
    val scrollState = rememberScrollState()

    Column(modifier = Modifier.verticalScroll(scrollState)) {
        PodsSection(title = stringResource(R.string.privacy_policy)) {
            PrivacyBody(palette, tr(R.string.ui_55e6133dc2))
            PrivacyHeading(palette, tr(R.string.ui_286a38e3d5))
            PrivacyBody(palette, tr(R.string.ui_c12d53c472))
            PrivacyBody(palette, tr(R.string.ui_ff422557b5))
            PrivacyBody(palette, tr(R.string.ui_14fd64c163))
        }

        PodsSection(title = tr(R.string.ui_7a95d43499)) {
            PrivacyBody(palette, tr(R.string.ui_e8d3de9ca6))
            PrivacySubHeading(palette, "Email")
            PrivacyBody(palette, tr(R.string.ui_457398c26b))
            PrivacyBody(palette, tr(R.string.ui_d8ada3f35d))
            PrivacySubHeading(palette, "Discord")
            PrivacyBody(palette, tr(R.string.ui_b7289cf6e0))
            PrivacyBody(palette, tr(R.string.ui_56d3eb3695))
            PrivacySubHeading(palette, tr(R.string.ui_cbeed598cb))
            PrivacyBody(palette, tr(R.string.ui_22bb77124f))
            PrivacyBody(palette, tr(R.string.ui_90282b4e9a))
            PrivacyBody(palette, tr(R.string.ui_f057e94546))
            PrivacyBody(palette, tr(R.string.ui_8d2cfcb20d))
            PrivacyBody(palette, tr(R.string.ui_6057ed477d))
            PrivacyBody(palette, tr(R.string.ui_9ecf0a8a54))
        }

        PodsSection(title = tr(R.string.ui_faa4737987)) {
            PrivacyBody(palette, tr(R.string.ui_2ac5b9ba68))
        }

        PodsPrimaryButton(
            text = stringResource(R.string.i_agree),
            onClick = onForward
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
private fun PrivacyHeading(palette: PodsPalette, text: String) {
    Text(
        text = text,
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = palette.textPrimary
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
private fun PrivacySubHeading(palette: PodsPalette, text: String) {
    Spacer(modifier = Modifier.height(10.dp))
    Text(
        text = text,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        color = palette.textPrimary
    )
    Spacer(modifier = Modifier.height(6.dp))
}

@Composable
private fun PrivacyBody(palette: PodsPalette, text: String) {
    Text(
        text = text,
        fontSize = 14.sp,
        color = palette.textSecondary
    )
    Spacer(modifier = Modifier.height(8.dp))
}

