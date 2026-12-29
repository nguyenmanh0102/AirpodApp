package com.vmtt.podsfake.presentation.design

import androidx.compose.runtime.compositionLocalOf
import com.vmtt.podsfake.data.app.AccessibilitySettings

val LocalAccessibilitySettings = compositionLocalOf {
    AccessibilitySettings()
}
