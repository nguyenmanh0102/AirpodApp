package com.vmtt.podsfake.database

import androidx.room3.ColumnTypeConverter
import com.materialkolor.PaletteStyle
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.encodeToByteArray
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.data.apple.AppleCache
import com.vmtt.podsfake.core.devices.AppleMetadata
import com.vmtt.podsfake.core.devices.AppleSettings
import com.vmtt.podsfake.data.app.AccessibilitySettings
import com.vmtt.podsfake.data.app.FontSettings
import com.vmtt.podsfake.data.app.IslandSettings
import com.vmtt.podsfake.data.app.ProximityCardSettings
import kotlin.time.Instant

object Converters {
    val cbor = Cbor {
        ignoreUnknownKeys = true
    }

    @ColumnTypeConverter
    fun macAddressToString(mac: MacAddress): String = mac.value

    @ColumnTypeConverter
    fun stringToMacAddress(value: String): MacAddress = MacAddress(value)

    @ColumnTypeConverter
    fun appleSettingsToBytes(settings: AppleSettings): ByteArray =
        cbor.encodeToByteArray(settings)

    @ColumnTypeConverter
    fun bytesToAppleSettings(bytes: ByteArray): AppleSettings =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun appleMetadataToBytes(metadata: AppleMetadata): ByteArray =
        cbor.encodeToByteArray(metadata)

    @ColumnTypeConverter
    fun bytesToAppleMetadata(bytes: ByteArray): AppleMetadata =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun appleCacheToBytes(cache: AppleCache): ByteArray =
        cbor.encodeToByteArray(cache)

    @ColumnTypeConverter
    fun bytesToAppleCache(bytes: ByteArray): AppleCache =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun kotlinInstantToLong(instant: Instant): Long =
        instant.toEpochMilliseconds()

    @ColumnTypeConverter
    fun longToKotlinInstant(millis: Long): Instant =
        Instant.fromEpochMilliseconds(millis)

    @ColumnTypeConverter
    fun accessibilitySettingsToBytes(settings: AccessibilitySettings): ByteArray =
        cbor.encodeToByteArray(settings)

    @ColumnTypeConverter
    fun bytesToAccessibilitySettings(bytes: ByteArray): AccessibilitySettings =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun fontSettingsToBytes(settings: FontSettings): ByteArray =
        cbor.encodeToByteArray(settings)

    @ColumnTypeConverter
    fun bytesToFontSettings(bytes: ByteArray): FontSettings =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun islandSettingsToByte(settings: IslandSettings): ByteArray =
        cbor.encodeToByteArray(settings)

    @ColumnTypeConverter
    fun bytesToIslandSettings(bytes: ByteArray): IslandSettings =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun proximityCardSettingsToByte(settings: ProximityCardSettings): ByteArray =
        cbor.encodeToByteArray(settings)

    @ColumnTypeConverter
    fun bytesToProximityCardSettings(bytes: ByteArray): ProximityCardSettings =
        cbor.decodeFromByteArray(bytes)

    @ColumnTypeConverter
    fun paletteStyleToString(style: PaletteStyle): String =
        style.name

    @ColumnTypeConverter
    fun stringToPaletteStyle(name: String): PaletteStyle =
        PaletteStyle.parse(name)
}
