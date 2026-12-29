/*
    Pods - Tìm thiết bị.

    AirPods không hỗ trợ Google Find Hub trên Android (Find Hub chỉ
    nhận thiết bị có chứng chỉ Fast Pair/Find My Device của Google,
    AirPods thuộc mạng Find My của Apple). Thẻ này bù bằng cách quét
    BLE tín hiệu quảng bá của AirPods/thiết bị hãng khác ở gần, hiện
    cường độ tín hiệu dạng radar để đi theo hướng tín hiệu mạnh dần,
    và lưu vị trí + thời gian thấy lần cuối ngay trên máy.

    Giới hạn thật: một gói quảng bá AirPods chỉ cho biết tai chính
    hoặc hộp đang phát, không tách riêng được tai trái/phải; phát
    âm thanh tìm tai nghe qua AACP không có lệnh an toàn đã kiểm
    chứng nên không làm nút giả. AirPods từng ghép iPhone/iPad thì
    dùng Find My của Apple qua iCloud.
*/

package com.vmtt.podsfake.presentation.design

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vmtt.podsfake.R
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.i18n.tr
import com.vmtt.podsfake.presentation.icons.PodsIcons
import java.text.DateFormat
import java.util.Date
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

private const val FIND_PREFS = "pods_find_device"

private data class LastSeenPlace(
    val latitude: Double,
    val longitude: Double,
    val atMs: Long,
)

private fun loadLastSeen(context: Context, key: String): LastSeenPlace? {
    val prefs = context.getSharedPreferences(FIND_PREFS, Context.MODE_PRIVATE)
    val at = prefs.getLong("${key}_at", 0L)
    if (at <= 0L) return null
    val lat = prefs.getString("${key}_lat", null)?.toDoubleOrNull() ?: return null
    val lon = prefs.getString("${key}_lon", null)?.toDoubleOrNull() ?: return null
    return LastSeenPlace(lat, lon, at)
}

@SuppressLint("MissingPermission")
private fun saveLastSeenHere(context: Context, key: String) {
    val granted = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    if (!granted) return
    val manager = context.getSystemService(LocationManager::class.java) ?: return
    val location = listOf(
        LocationManager.GPS_PROVIDER,
        LocationManager.NETWORK_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    ).mapNotNull { provider ->
        try {
            manager.getLastKnownLocation(provider)
        } catch (_: Exception) {
            null
        }
    }.maxByOrNull { it.time } ?: return
    context.getSharedPreferences(FIND_PREFS, Context.MODE_PRIVATE).edit()
        .putString("${key}_lat", location.latitude.toString())
        .putString("${key}_lon", location.longitude.toString())
        .putLong("${key}_at", System.currentTimeMillis())
        .apply()
}

private enum class FindComponent { BUDS, CASE, DEVICE }

/** Mẫu thiết bị để chú thích cách dùng ngắn gọn, đúng từng loại. */
enum class FindDeviceGuide { AIRPODS, AIRPODS_PRO, AIRPODS_MAX, SPEAKER, HEADPHONES }

@Composable
private fun findGuideText(guide: FindDeviceGuide): String = tr(
    when (guide) {
        FindDeviceGuide.AIRPODS -> R.string.find_guide_airpods
        FindDeviceGuide.AIRPODS_PRO -> R.string.find_guide_airpods_pro
        FindDeviceGuide.AIRPODS_MAX -> R.string.find_guide_airpods_max
        FindDeviceGuide.SPEAKER -> R.string.find_guide_speaker
        FindDeviceGuide.HEADPHONES -> R.string.find_guide_headphones
    }
)

/** Khớp một gói quảng bá BLE với thiết bị đang tìm. */
@SuppressLint("MissingPermission")
private fun matchesFindDevice(
    result: ScanResult,
    deviceName: String?,
    macAddress: String?,
    isApple: Boolean,
): Boolean {
    val data = result.scanRecord?.getManufacturerSpecificData(0x004C)
    val advertisedName = result.scanRecord?.deviceName
        ?: try {
            result.device.name
        } catch (_: Exception) {
            null
        }
    return when {
        macAddress != null &&
            result.device.address.equals(macAddress, ignoreCase = true) -> true
        !isApple && !deviceName.isNullOrBlank() &&
            advertisedName != null &&
            (advertisedName.equals(deviceName, ignoreCase = true) ||
                advertisedName.contains(deviceName, ignoreCase = true) ||
                deviceName.contains(advertisedName, ignoreCase = true)) -> true
        isApple && data != null && data.size >= 3 &&
            data[0] == 0x07.toByte() &&
            (data[2] == 0x01.toByte() || data[2] == 0x06.toByte()) -> true
        else -> false
    }
}

private fun findScanFilters(isApple: Boolean, macAddress: String?): List<ScanFilter> =
    buildList {
        if (isApple) {
            add(
                ScanFilter.Builder()
                    .setManufacturerData(
                        0x004C,
                        byteArrayOf(0x07, 0x00),
                        byteArrayOf(0xFF.toByte(), 0x00),
                    )
                    .build()
            )
        }
        if (macAddress != null) {
            try {
                add(ScanFilter.Builder().setDeviceAddress(macAddress).build())
            } catch (_: Exception) {
                // Địa chỉ không hợp lệ thì chỉ quét theo hãng.
            }
        }
    }

/**
 * Thẻ Tìm thiết bị, một nơi duy nhất trong tab Cài đặt của từng
 * trạng thái thiết bị. Chạm mở bảng radar quét BLE.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PodsFindDeviceCard(
    deviceName: String?,
    macAddress: String?,
    isApple: Boolean,
    connected: Boolean,
    guide: FindDeviceGuide = if (isApple) FindDeviceGuide.AIRPODS
        else FindDeviceGuide.HEADPHONES,
    outerSpacing: Dp = 0.dp,
) {
    val context = LocalContext.current
    val palette = podsPalette()
    val key = (macAddress ?: if (isApple) "airpods" else "generic")
        .lowercase().replace(":", "")
    var lastSeen by remember(key) { mutableStateOf(loadLastSeen(context, key)) }
    var sheetOpen by remember { mutableStateOf(false) }

    // Đang kết nối thì ghi lại vị trí lần cuối mỗi phút, để khi mất
    // kết nối vẫn xem được nơi thấy gần nhất. Chỉ lưu trên máy.
    LaunchedEffect(connected, key) {
        while (connected) {
            saveLastSeenHere(context, key)
            lastSeen = loadLastSeen(context, key)
            delay(60_000)
        }
    }

    // Tự hiện/ẩn theo khả dụng thật: đang kết nối thì hiện ngay;
    // chưa kết nối thì quét BLE nhẹ ở nền, thấy tín hiệu quảng bá
    // của thiết bị mới hiện. Giữ trạng thái 20 giây sau lần thấy
    // cuối để tín hiệu chập chờn không làm thẻ nhấp nháy; quá hạn
    // không thấy nữa thì ẩn hẳn, không để thẻ chết. Quét nền chỉ
    // chạy khi thẻ còn trong cây giao diện và chưa kết nối.
    var lastProbeAt by remember(key) { mutableLongStateOf(0L) }
    var probeTick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    DisposableEffect(key, isApple, macAddress, deviceName, connected) {
        if (connected) return@DisposableEffect onDispose { }
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_SCAN
        ) == PackageManager.PERMISSION_GRANTED
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val scanner = adapter?.bluetoothLeScanner
        if (!granted || adapter == null || !adapter.isEnabled || scanner == null) {
            return@DisposableEffect onDispose { }
        }
        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (matchesFindDevice(result, deviceName, macAddress, isApple)) {
                    lastProbeAt = SystemClock.elapsedRealtime()
                }
            }
        }
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_BALANCED)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()
        val filters = findScanFilters(isApple, macAddress)
        try {
            if (filters.isEmpty()) {
                scanner.startScan(null, settings, callback)
            } else {
                scanner.startScan(filters, settings, callback)
            }
        } catch (_: Exception) {
            // Không quét được thì thẻ ở trạng thái ẩn, không báo lỗi thừa.
        }
        onDispose {
            try {
                scanner.stopScan(callback)
            } catch (_: Exception) {
            }
        }
    }
    LaunchedEffect(connected, lastProbeAt) {
        while (!connected && lastProbeAt > 0L) {
            delay(1_000)
            probeTick = SystemClock.elapsedRealtime()
            if (probeTick - lastProbeAt >= 20_000) break
        }
    }
    val available = connected || sheetOpen ||
        (lastProbeAt > 0L && probeTick - lastProbeAt < 20_000)

    AnimatedVisibility(
        visible = available,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
    Column {
        if (outerSpacing > 0.dp) Spacer(Modifier.height(outerSpacing))
        PodsGroupLabel(tr(R.string.find_title))
        PodsCard {
            PodsRow(
                title = deviceName?.ifBlank { null } ?: tr(R.string.find_title),
                subtitle = findGuideText(guide),
                icon = PodsIcons.Search,
                iconTint = PodsColors.ElectricBlue,
                onClick = { sheetOpen = true },
            )
        }
        if (outerSpacing > 0.dp) Spacer(Modifier.height(outerSpacing))
    }
    }

    if (sheetOpen) {
        PodsOptionSheet(onDismiss = { sheetOpen = false }) {
            FindDeviceSheet(
                deviceName = deviceName,
                macAddress = macAddress,
                isApple = isApple,
                storageKey = key,
                guide = guide,
                onLastSeenChanged = { lastSeen = loadLastSeen(context, key) },
            )
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun FindDeviceSheet(
    deviceName: String?,
    macAddress: String?,
    isApple: Boolean,
    storageKey: String,
    guide: FindDeviceGuide,
    onLastSeenChanged: () -> Unit,
) {
    val context = LocalContext.current
    val palette = podsPalette()
    val haptics = rememberPodsHaptics()

    var scanning by remember { mutableStateOf(false) }
    var rssi by remember { mutableFloatStateOf(Float.NaN) }
    var previousRssi by remember { mutableFloatStateOf(Float.NaN) }
    var component by remember { mutableStateOf(FindComponent.DEVICE) }
    var lastSignalAt by remember { mutableLongStateOf(0L) }
    var bluetoothOff by remember { mutableStateOf(false) }
    var permissionMissing by remember { mutableStateOf(false) }
    var lastSeen by remember(storageKey) {
        mutableStateOf(loadLastSeen(context, storageKey))
    }

    fun hasScanPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context, Manifest.permission.BLUETOOTH_SCAN
        ) == PackageManager.PERMISSION_GRANTED

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        permissionMissing = result[Manifest.permission.BLUETOOTH_SCAN] != true &&
            !hasScanPermission()
        if (!permissionMissing) scanning = true
    }

    val scanCallback = remember {
        object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val data = result.scanRecord
                    ?.getManufacturerSpecificData(0x004C)
                if (!matchesFindDevice(result, deviceName, macAddress, isApple)) return
                component = when {
                    isApple && data != null && data.size >= 3 &&
                        data[2] == 0x06.toByte() -> FindComponent.CASE
                    isApple -> FindComponent.BUDS
                    else -> FindComponent.DEVICE
                }
                val raw = result.rssi.toFloat()
                previousRssi = rssi
                rssi = if (rssi.isNaN()) raw else rssi * 0.65f + raw * 0.35f
                lastSignalAt = SystemClock.elapsedRealtime()
            }
        }
    }

    DisposableEffect(scanning) {
        if (!scanning) return@DisposableEffect onDispose { }
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
        val scanner = adapter?.bluetoothLeScanner
        if (adapter == null || !adapter.isEnabled || scanner == null) {
            bluetoothOff = true
            scanning = false
            return@DisposableEffect onDispose { }
        }
        bluetoothOff = false
        com.vmtt.podsfake.utils.PodsDiagnostics.log("FindDevice", "Radar scan started apple=$isApple")
        val filters = findScanFilters(isApple, macAddress)
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .setCallbackType(ScanSettings.CALLBACK_TYPE_ALL_MATCHES)
            .build()
        try {
            if (filters.isEmpty()) {
                scanner.startScan(null, settings, scanCallback)
            } else {
                scanner.startScan(filters, settings, scanCallback)
            }
        } catch (e: Exception) {
            com.vmtt.podsfake.utils.PodsDiagnostics.error("FindDevice", "Radar scan failed", e)
            bluetoothOff = true
            scanning = false
        }
        onDispose {
            try {
                scanner.stopScan(scanCallback)
            } catch (_: Exception) {
            }
        }
    }

    // Thấy tín hiệu thì cập nhật vị trí lần cuối, tối đa mỗi 30 giây.
    LaunchedEffect(lastSignalAt) {
        if (lastSignalAt > 0L) {
            saveLastSeenHere(context, storageKey)
            lastSeen = loadLastSeen(context, storageKey)
            onLastSeenChanged()
        }
    }

    // Tín hiệu cũ hơn 8 giây coi như đã đi khỏi vùng quét.
    var nowTick by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(scanning) {
        while (scanning) {
            delay(1_000)
            nowTick = SystemClock.elapsedRealtime()
        }
    }
    val signalFresh = lastSignalAt > 0L && nowTick - lastSignalAt < 8_000
    val strength = if (signalFresh && !rssi.isNaN()) {
        ((rssi + 100f) / 55f).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = deviceName?.ifBlank { null } ?: tr(R.string.find_title),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = findGuideText(guide),
            fontSize = 12.sp,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
        )
        var guideOpen by remember { mutableStateOf(false) }
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr(R.string.find_guide_more) + "  ›",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = PodsColors.ElectricBlue,
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { guideOpen = true }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
        if (guideOpen) {
            PodsOptionSheet(
                onDismiss = { guideOpen = false },
                title = tr(R.string.find_guide_more),
                subtitle = findGuideText(guide)
            ) {
                Text(
                    text = tr(R.string.find_guide_detail),
                    fontSize = 14.sp,
                    color = palette.textSecondary,
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        FindRadar(strength = strength, active = scanning)

        Spacer(Modifier.height(14.dp))
        Text(
            text = when {
                bluetoothOff -> tr(R.string.find_bt_off)
                permissionMissing -> tr(R.string.find_permission_needed)
                !scanning -> tr(R.string.find_sub_hint)
                !signalFresh -> tr(R.string.find_signal_none)
                strength >= 0.72f -> tr(R.string.find_signal_near)
                strength >= 0.45f -> tr(R.string.find_signal_mid)
                else -> tr(R.string.find_signal_far)
            },
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            textAlign = TextAlign.Center,
        )
        if (signalFresh && !rssi.isNaN()) {
            Spacer(Modifier.height(4.dp))
            val trend = when {
                previousRssi.isNaN() -> ""
                rssi > previousRssi + 1.5f -> " · " + tr(R.string.find_stronger)
                rssi < previousRssi - 1.5f -> " · " + tr(R.string.find_weaker)
                else -> ""
            }
            val part = when (component) {
                FindComponent.BUDS -> tr(R.string.find_buds)
                FindComponent.CASE -> tr(R.string.find_case)
                FindComponent.DEVICE -> deviceName?.ifBlank { null }
                    ?: tr(R.string.find_title)
            }
            Text(
                text = part + " · " + tr(R.string.find_rssi, rssi.toInt()) + trend,
                fontSize = 12.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(18.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .background(PodsColors.ElectricBlue)
                .clickable {
                    haptics(PodsHaptic.TICK)
                    if (scanning) {
                        scanning = false
                    } else if (hasScanPermission()) {
                        permissionMissing = false
                        scanning = true
                    } else {
                        permissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.BLUETOOTH_SCAN,
                                Manifest.permission.ACCESS_FINE_LOCATION,
                            )
                        )
                    }
                }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = if (scanning) tr(R.string.find_stop)
                else tr(R.string.find_start),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            )
        }

        lastSeen?.let { place ->
            Spacer(Modifier.height(16.dp))
            Text(
                text = tr(
                    R.string.find_last_seen,
                    DateFormat.getDateTimeInstance(
                        DateFormat.SHORT, DateFormat.SHORT, PodsStrings.locale()
                    ).format(Date(place.atMs))
                ) + " · " +
                    String.format(
                        PodsStrings.locale(), "%.5f, %.5f",
                        place.latitude, place.longitude
                    ),
                fontSize = 12.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            FindLinkRow(text = tr(R.string.find_open_map)) {
                val uri = Uri.parse(
                    "geo:${place.latitude},${place.longitude}" +
                        "?q=${place.latitude},${place.longitude}"
                )
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                } catch (_: Exception) {
                }
            }
        }

        if (isApple) {
            Spacer(Modifier.height(10.dp))
            FindLinkRow(text = tr(R.string.find_open_icloud)) {
                try {
                    context.startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://www.icloud.com/find")
                        )
                    )
                } catch (_: Exception) {
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = tr(R.string.find_icloud_sub),
                fontSize = 11.sp,
                color = palette.textSecondary,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = tr(R.string.find_sound_limit),
            fontSize = 11.sp,
            color = palette.textSecondary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun FindLinkRow(text: String, onClick: () -> Unit) {
    val palette = podsPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.pillTrack)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
        )
        Icon(
            imageVector = PodsIcons.Search,
            contentDescription = null,
            tint = PodsColors.ElectricBlue,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun FindRadar(strength: Float, active: Boolean) {
    val palette = podsPalette()
    val transition = rememberInfiniteTransition(label = "findRadar")
    val sweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2_600),
            repeatMode = RepeatMode.Restart,
        ),
        label = "findSweep",
    )
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_800),
            repeatMode = RepeatMode.Restart,
        ),
        label = "findPulse",
    )
    Canvas(modifier = Modifier.size(230.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f - 6f
        for (ring in 1..3) {
            drawCircle(
                color = palette.divider,
                radius = maxRadius * ring / 3f,
                center = center,
                style = Stroke(width = 2f),
            )
        }
        if (active) {
            val angle = Math.toRadians(sweep.toDouble())
            drawLine(
                color = PodsColors.ElectricBlue.copy(alpha = 0.55f),
                start = center,
                end = Offset(
                    center.x + (maxRadius * cos(angle)).toFloat(),
                    center.y + (maxRadius * sin(angle)).toFloat(),
                ),
                strokeWidth = 3f,
            )
            drawCircle(
                color = PodsColors.ElectricBlue.copy(alpha = 0.28f * (1f - pulse)),
                radius = maxRadius * pulse,
                center = center,
                style = Stroke(width = 3f),
            )
        }
        // Chấm thiết bị: càng gần tâm khi tín hiệu càng mạnh.
        if (strength > 0f) {
            val distance = maxRadius * (1f - strength) * 0.92f
            val angle = Math.toRadians(-50.0)
            val dot = Offset(
                center.x + (distance * cos(angle)).toFloat(),
                center.y + (distance * sin(angle)).toFloat(),
            )
            drawCircle(
                color = PodsColors.Success.copy(alpha = 0.3f),
                radius = 20f,
                center = dot,
            )
            drawCircle(color = PodsColors.Success, radius = 10f, center = dot)
        }
        drawCircle(color = PodsColors.ElectricBlue, radius = 9f, center = center)
        drawCircle(
            color = Color.White,
            radius = 9f,
            center = center,
            style = Stroke(width = 3f),
        )
    }
}
