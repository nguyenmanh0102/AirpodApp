package com.vmtt.podsfake.data.app

import kotlinx.serialization.Serializable

@Serializable
data class ProximityCardSettings(
    val width: Float = 920f,
    val height: Float = 600f,

    val borderRadius: Float = 88f,
    val borderWidth: Float = 0f,

    val backgroundColor: OverlayBackgroundColor = OverlayBackgroundColor.Default(OverlayType.ProximityCard),
    val backgroundAlpha: Float = 0.95f,

    val showConnectButton: Boolean = true,

    val batteryStyle: OverlayBatteryStyle = OverlayBatteryStyle.CIRCLE_TEXT,

    val offsetY: Float = 0f,

    val centerOnTablet: Boolean = true,

    val useVideo: Boolean = false,

    val requireBothBudsInCase: Boolean = false,

    val showCloseButton: Boolean = true
) {
    /**
     * Giá trị kích thước/vị trí được lưu bằng pixel để tương thích
     * dữ liệu cũ, nhưng mọi dải tuỳ chỉnh và mặc định đều tính
     * theo dp. Bản cũ cho kéo Height/Opacity/Offset tới cực trị
     * ngoài dải thẻ thấp mới; chuẩn hoá các giá trị đó về mặc
     * định cân xứng thay vì để thanh trượt kẹt ở đầu/cuối.
     */
    fun normalized(density: Float): ProximityCardSettings {
        if (!density.isFinite() || density <= 0f) return this

        fun px(dp: Float): Float = dp * density
        fun dp(px: Float): Float = px / density
        fun inRange(value: Float, minDp: Float, maxDp: Float): Boolean =
            value.isFinite() && dp(value) in minDp..maxDp

        return copy(
            width = if (inRange(width, MIN_WIDTH_DP, MAX_WIDTH_DP)) {
                width
            } else px(DEFAULT_WIDTH_DP),
            height = if (inRange(height, MIN_HEIGHT_DP, MAX_HEIGHT_DP)) {
                height
            } else px(DEFAULT_HEIGHT_DP),
            borderRadius = if (
                inRange(borderRadius, MIN_BORDER_RADIUS_DP, MAX_BORDER_RADIUS_DP)
            ) borderRadius else px(DEFAULT_BORDER_RADIUS_DP),
            borderWidth = if (inRange(borderWidth, 0f, MAX_BORDER_WIDTH_DP)) {
                borderWidth
            } else 0f,
            backgroundAlpha = if (
                backgroundAlpha.isFinite() &&
                backgroundAlpha in MIN_OPACITY..1f
            ) backgroundAlpha else DEFAULT_OPACITY,
            offsetY = if (inRange(offsetY, 0f, MAX_OFFSET_DP)) {
                offsetY
            } else 0f
        )
    }

    fun withSizeDefaults(density: Float): ProximityCardSettings = copy(
        width = DEFAULT_WIDTH_DP * density,
        height = DEFAULT_HEIGHT_DP * density,
        offsetY = 0f
    )

    fun withCustomizeDefaults(density: Float): ProximityCardSettings = copy(
        backgroundAlpha = DEFAULT_OPACITY,
        showCloseButton = true,
        showConnectButton = true,
        useVideo = false,
        requireBothBudsInCase = false,
        borderWidth = 0f,
        borderRadius = DEFAULT_BORDER_RADIUS_DP * density
    )

    companion object {
        const val DEFAULT_WIDTH_DP = 334f
        const val DEFAULT_HEIGHT_DP = 218f
        const val DEFAULT_BORDER_RADIUS_DP = 32f
        const val DEFAULT_OPACITY = 0.95f

        const val MIN_WIDTH_DP = 292f
        const val MAX_WIDTH_DP = 356f
        const val MIN_HEIGHT_DP = 196f
        const val MAX_HEIGHT_DP = 248f
        const val MAX_OFFSET_DP = 120f
        const val MIN_OPACITY = 0.35f
        const val MAX_BORDER_WIDTH_DP = 3f
        const val MIN_BORDER_RADIUS_DP = 18f
        const val MAX_BORDER_RADIUS_DP = 40f
    }
}
