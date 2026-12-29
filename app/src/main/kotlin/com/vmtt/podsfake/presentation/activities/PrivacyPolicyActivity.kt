/*
    Pods - màn hình chính sách quyền riêng tư độc lập.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.activities

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.core.view.WindowCompat
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.R
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.data.app.NightTheme
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.rememberPodsDarkTheme
import com.vmtt.podsfake.presentation.design.rememberPodsUiStyle
import com.vmtt.podsfake.presentation.screens.onboarding.PrivacyPolicyPage

class PrivacyPolicyActivity : ComponentActivity() {
    val appDataRepository by lazy { (application as PodsApplication).appDataRepository }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by appDataRepository.settings.collectAsState()
            val systemDarkTheme = isSystemInDarkTheme()
            val darkTheme = when (settings.nightMode) {
                NightTheme.Dark -> true
                NightTheme.Light -> false
                NightTheme.System -> systemDarkTheme
            }
            val view = LocalView.current
            val window = (view.context as Activity).window
            val podsDarkTheme = rememberPodsDarkTheme()
            val podsUiStyle = rememberPodsUiStyle()
            LaunchedEffect(podsDarkTheme, podsUiStyle) {
                val controller = WindowCompat.getInsetsController(window, view)
                val lightBars = !podsDarkTheme
                controller.isAppearanceLightStatusBars = lightBars
                controller.isAppearanceLightNavigationBars = lightBars
            }
            PodsTheme(
                design = Design(
                    system = settings.designSystem,
                    iconStyle = settings.iconStyle
                ),
                accessibilitySettings = settings.accessibilitySettings,
                fontSettings = settings.fontSettings,
                darkTheme = darkTheme
            ) {
                PodsDeepScaffold(
                    title = stringResource(R.string.privacy_policy),
                    subtitle = "Pods",
                    navigateBack = { finish() }
                ) {
                    PrivacyPolicyPage { finish() }
                }
            }
        }
    }
}
