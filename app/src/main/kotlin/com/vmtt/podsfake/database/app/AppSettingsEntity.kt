package com.vmtt.podsfake.database.app

import android.bluetooth.le.ScanSettings
import androidx.annotation.FloatRange
import androidx.compose.ui.graphics.Color
import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey
import com.materialkolor.PaletteStyle
import com.vmtt.podsfake.data.app.AccessibilitySettings
import com.vmtt.podsfake.data.app.ColorStyle
import com.vmtt.podsfake.data.app.DesignSystem
import com.vmtt.podsfake.data.app.FontSettings
import com.vmtt.podsfake.data.app.IconStyle
import com.vmtt.podsfake.data.app.IslandSettings
import com.vmtt.podsfake.data.app.PodsHazeBlurStyle
import com.vmtt.podsfake.data.app.NightTheme
import com.vmtt.podsfake.data.app.ProximityCardSettings

@Entity
data class AppSettingsEntity(
    @PrimaryKey
    val id: Int = 0,

    @ColumnInfo(defaultValue = "System")
    val nightMode: NightTheme = NightTheme.System,
    @ColumnInfo(defaultValue = "Material")
    val designSystem: DesignSystem = DesignSystem.Material,

    @ColumnInfo(defaultValue = "Default")
    val colorStyle: ColorStyle = ColorStyle.Default,

    @ColumnInfo(defaultValue = "TonalSpot")
    val paletteStyle: PaletteStyle = PaletteStyle.TonalSpot,

    val overrideMaterialColor: Color = Color(0xFF007AFF),

    @ColumnInfo(defaultValue = "X'BFFF'")
    val fontSettings: FontSettings = FontSettings(),

    @ColumnInfo(defaultValue = "Material")
    val iconStyle: IconStyle = IconStyle.Material,

    @ColumnInfo(defaultValue = "1")
    val blurTopBarInMaterial: Boolean = true,

    @ColumnInfo(defaultValue = "0")
    @FloatRange(-1.0, 1.0) val contrastLevel: Double = 0.0,

    @ColumnInfo(defaultValue = "0")
    val amoledMode: Boolean = false,

    @ColumnInfo(defaultValue = "0")
    val progressiveBlurTopBar: Boolean = false,

    @ColumnInfo(defaultValue = "0.5")
    val hazePerformanceMode: Float = 0.5f,

    @ColumnInfo(defaultValue = "Regular")
    val hazeBlurStyle: PodsHazeBlurStyle = PodsHazeBlurStyle.Regular,

    @ColumnInfo(defaultValue = "0")
    val useHighestRefreshRate: Boolean = false,

    @ColumnInfo(defaultValue = "0")
    val debugMode: Boolean = false,

    @ColumnInfo(defaultValue = "1")
    val bleScanMode: Int = ScanSettings.SCAN_MODE_LOW_LATENCY,

    @ColumnInfo(defaultValue = "250")
    val bleReportDelay: Long = 0L,

    @ColumnInfo(defaultValue = "1")
    val swipeAnywhereForBack: Boolean = true,

    @ColumnInfo(defaultValue = "X'BFFF'")
    val accessibilitySettings: AccessibilitySettings = AccessibilitySettings(),

    @ColumnInfo(defaultValue = "X'BFFF'")
    val islandSettings: IslandSettings = IslandSettings(),

    @ColumnInfo(defaultValue = "X'BFFF'")
    val proximityCardSettings: ProximityCardSettings = ProximityCardSettings()
)
