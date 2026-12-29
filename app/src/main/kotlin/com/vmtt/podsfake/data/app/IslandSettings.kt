package com.vmtt.podsfake.data.app

import kotlinx.serialization.Serializable

@Serializable
data class IslandSettings(
    val enableExpanded: Boolean = true,
    val keepCompactVisible: Boolean = false,

    val showListeningModeControl: Boolean = false,

    val expandedHeight: Float = 430f,
    val expandedWidth: Float = 900f,
    val expandedBorderRadius: Float = 92f,
    val expandedBorderWidth: Float = 0f,
    val expandedBackgroundColor: OverlayBackgroundColor = OverlayBackgroundColor.Default(OverlayType.Island),
    val expandedBackgroundAlpha: Float = 0.95f,
    val expandedUseMonochrome: Boolean = false,
    val expandedOpenAppOnTap: Boolean = false,
    val expandedBatteryStyle: OverlayBatteryStyle = OverlayBatteryStyle.CIRCLE_TEXT,

    val fontSize: Float = 17f,

    val compactHeight: Float = 118f,
    val compactWidth: Float = 470f,
    val compactBorderRadius: Float = 100f,
    val compactBorderWidth: Float = 1f,
    val compactBackgroundColor: OverlayBackgroundColor = OverlayBackgroundColor.Default(OverlayType.Island),
    val compactBackgroundAlpha: Float = 1f,
    val compactUseMonochrome: Boolean = false,
    val compactOpenAppOnTap: Boolean = true,
    val compactBatteryStyle: OverlayBatteryStyle = OverlayBatteryStyle.CIRCLE,

    val offsetY: Float = 28f,
    val offsetX: Float = 0f
)
