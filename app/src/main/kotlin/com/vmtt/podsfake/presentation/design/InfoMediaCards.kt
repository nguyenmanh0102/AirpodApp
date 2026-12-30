/*
    Pods - thẻ Thông tin và thẻ điều khiển nhạc dùng chung cho
    AirPods/thiết bị hãng khác.

    Thời tiết tự lấy vị trí hiện tại và làm mới khi thẻ hiện, có
    internet; mất mạng thì hiện dữ liệu lần cuối, không bịa số.
    Không bày hàng nút chọn vị trí/thành phố/làm mới trong thẻ.

    Pin điện thoại/CPU/RAM/codec đọc thật từ hệ thống theo nhịp khi
    thẻ đang hiện và dừng khi rời màn hình; chỉ số nào không đọc
    được thì ẩn ô đó thay vì hiện dòng không hữu ích.
*/

package com.vmtt.podsfake.presentation.design

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.CancellationSignal
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vmtt.podsfake.R
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.i18n.tr
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.utils.AudioCodecQuality
import com.vmtt.podsfake.utils.MediaController
import com.vmtt.podsfake.utils.NowPlayingHub
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.util.Date
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

private data class WeatherData(
    val place: String,
    val latitude: Double,
    val longitude: Double,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val weatherCode: Int,
    val updatedAtMs: Long,
)

private data class WeatherPlace(
    val name: String,
    val latitude: Double,
    val longitude: Double,
)

private const val WEATHER_PREFS = "pods_weather"

private fun loadCachedWeather(context: Context): WeatherData? {
    val prefs = context.getSharedPreferences(WEATHER_PREFS, Context.MODE_PRIVATE)
    val updated = prefs.getLong("updated_at", 0L)
    if (updated <= 0L) return null
    return WeatherData(
        place = prefs.getString("place", "").orEmpty(),
        latitude = prefs.getFloat("lat", 0f).toDouble(),
        longitude = prefs.getFloat("lon", 0f).toDouble(),
        temperatureC = prefs.getFloat("temp", 0f).toDouble(),
        feelsLikeC = prefs.getFloat("feels", 0f).toDouble(),
        humidityPercent = prefs.getInt("humidity", 0),
        windKmh = prefs.getFloat("wind", 0f).toDouble(),
        weatherCode = prefs.getInt("code", -1),
        updatedAtMs = updated,
    )
}

private fun saveWeather(context: Context, weather: WeatherData) {
    com.vmtt.podsfake.utils.PodsDiagnostics.log(
        "Weather",
        "Weather updated for ${weather.place}: ${weather.temperatureC}°C code=${weather.weatherCode}"
    )
    context.getSharedPreferences(WEATHER_PREFS, Context.MODE_PRIVATE).edit()
        .putString("place", weather.place)
        .putFloat("lat", weather.latitude.toFloat())
        .putFloat("lon", weather.longitude.toFloat())
        .putFloat("temp", weather.temperatureC.toFloat())
        .putFloat("feels", weather.feelsLikeC.toFloat())
        .putInt("humidity", weather.humidityPercent)
        .putFloat("wind", weather.windKmh.toFloat())
        .putInt("code", weather.weatherCode)
        .putLong("updated_at", weather.updatedAtMs)
        .apply()
}

private fun hasInternet(context: Context): Boolean {
    val manager = context.getSystemService(ConnectivityManager::class.java)
        ?: return false
    val network = manager.activeNetwork ?: return false
    val capabilities = manager.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

private fun httpGetJson(url: String): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    connection.connectTimeout = 8000
    connection.readTimeout = 8000
    connection.setRequestProperty("User-Agent", "Pods Android")
    try {
        val code = connection.responseCode
        val stream = if (code in 200..299) connection.inputStream
        else connection.errorStream
        val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code !in 200..299) error("HTTP $code")
        return JSONObject(body)
    } finally {
        connection.disconnect()
    }
}

private suspend fun fetchWeather(place: WeatherPlace): WeatherData =
    withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast" +
            "?latitude=${place.latitude}&longitude=${place.longitude}" +
            "&current=temperature_2m,relative_humidity_2m," +
            "apparent_temperature,weather_code,wind_speed_10m" +
            "&timezone=auto"
        val current = httpGetJson(url).getJSONObject("current")
        WeatherData(
            place = place.name,
            latitude = place.latitude,
            longitude = place.longitude,
            temperatureC = current.optDouble("temperature_2m", Double.NaN),
            feelsLikeC = current.optDouble("apparent_temperature", Double.NaN),
            humidityPercent = current.optInt("relative_humidity_2m", -1),
            windKmh = current.optDouble("wind_speed_10m", Double.NaN),
            weatherCode = current.optInt("weather_code", -1),
            updatedAtMs = System.currentTimeMillis(),
        )
    }

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_COARSE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

private suspend fun currentLocation(context: Context): Location? {
    if (!hasLocationPermission(context)) return null
    val manager = context.getSystemService(LocationManager::class.java) ?: return null
    val providers = listOf(
        LocationManager.NETWORK_PROVIDER,
        LocationManager.GPS_PROVIDER,
        LocationManager.PASSIVE_PROVIDER,
    ).filter { provider ->
        runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
    }
    val lastKnown = providers.mapNotNull { provider ->
        runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
    }.maxByOrNull { it.time }
    val provider = providers.firstOrNull() ?: return lastKnown
    val fresh = withTimeoutOrNull(8000) {
        suspendCancellableCoroutine<Location?> { continuation ->
            val signal = CancellationSignal()
            continuation.invokeOnCancellation { signal.cancel() }
            runCatching {
                manager.getCurrentLocation(
                    provider,
                    signal,
                    context.mainExecutor,
                ) { location ->
                    if (continuation.isActive) continuation.resume(location)
                }
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
    return fresh ?: lastKnown
}

private suspend fun placeNameForLocation(context: Context, location: Location): String {
    val fallback = tr(R.string.weather_current_location)
    if (!Geocoder.isPresent()) return fallback
    val name = withTimeoutOrNull(5000) {
        suspendCancellableCoroutine<String?> { continuation ->
            runCatching {
                Geocoder(context, PodsStrings.locale()).getFromLocation(
                    location.latitude,
                    location.longitude,
                    1,
                ) { addresses ->
                    val address = addresses.firstOrNull()
                    val value = listOfNotNull(
                        address?.locality,
                        address?.subAdminArea,
                        address?.adminArea,
                        address?.countryName,
                    ).filter { it.isNotBlank() }.distinct()
                        .take(2).joinToString(", ")
                    if (continuation.isActive) {
                        continuation.resume(value.takeIf { it.isNotBlank() })
                    }
                }
            }.onFailure {
                if (continuation.isActive) continuation.resume(null)
            }
        }
    }
    return name ?: fallback
}

private fun weatherConditionRes(code: Int): Int = when (code) {
    0, 1 -> R.string.weather_clear
    2, 3 -> R.string.weather_cloudy
    45, 48 -> R.string.weather_fog
    51, 53, 55, 56, 57 -> R.string.weather_drizzle
    61, 63, 65, 66, 67, 80, 81, 82 -> R.string.weather_rain
    71, 73, 75, 77, 85, 86 -> R.string.weather_snow
    95, 96, 99 -> R.string.weather_thunderstorm
    else -> R.string.weather_unknown
}

@Composable
private fun WeatherSection() {
    val context = LocalContext.current
    val palette = podsPalette()
    val scope = rememberCoroutineScope()
    var weather by remember { mutableStateOf(loadCachedWeather(context)) }
    var loading by remember { mutableStateOf(false) }
    var offline by remember { mutableStateOf(false) }
    var locationGranted by remember { mutableStateOf(hasLocationPermission(context)) }

    suspend fun refresh() {
        if (loading) return
        loading = true
        try {
            if (!hasInternet(context)) {
                offline = true
                weather = loadCachedWeather(context)
                return
            }
            offline = false
            if (!hasLocationPermission(context)) {
                weather = loadCachedWeather(context)
                return
            }
            val location = currentLocation(context)
            if (location == null) {
                weather = loadCachedWeather(context)
                return
            }
            val fresh = fetchWeather(
                WeatherPlace(
                    name = placeNameForLocation(context, location),
                    latitude = location.latitude,
                    longitude = location.longitude,
                ),
            )
            if (fresh.temperatureC.isNaN()) error("weather temperature missing")
            weather = fresh
            saveWeather(context, fresh)
        } catch (_: Exception) {
            offline = !hasInternet(context)
            weather = loadCachedWeather(context)
        } finally {
            loading = false
        }
    }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        locationGranted = grants.values.any { it } || hasLocationPermission(context)
        if (locationGranted) scope.launch { refresh() }
    }

    // Mở app/vào Trang chủ là tự lấy vị trí hiện tại và làm mới khi
    // có mạng. Quyền vị trí chỉ tự xin đúng một lần; từ chối thì
    // không hỏi lại và không bày tuỳ chọn thừa trong thẻ, người dùng
    // vẫn cấp lại được trong Cài đặt hệ thống.
    LaunchedEffect(Unit) {
        if (hasLocationPermission(context)) {
            locationGranted = true
            refresh()
        } else {
            weather = loadCachedWeather(context)
            offline = !hasInternet(context)
            val prefs = context.getSharedPreferences(
                WEATHER_PREFS,
                Context.MODE_PRIVATE,
            )
            if (!prefs.getBoolean("location_permission_asked", false)) {
                prefs.edit()
                    .putBoolean("location_permission_asked", true)
                    .apply()
                locationLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION,
                    ),
                )
            }
        }
    }

    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PodsIconChip(icon = PodsIcons.Sun, tint = PodsColors.Accent)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr(R.string.weather_title),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                )
                Text(
                    text = weather?.place?.takeIf { it.isNotBlank() }
                        ?: tr(R.string.weather_current_location),
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            val current = weather
            if (current != null) {
                Text(
                    text = "%.0f°".format(PodsStrings.locale(), current.temperatureC),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                )
            }
        }
        val current = weather
        if (current != null) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = listOf(
                    tr(weatherConditionRes(current.weatherCode)),
                    if (!current.feelsLikeC.isNaN()) {
                        tr(
                            R.string.weather_feels_like,
                            "%.0f°".format(PodsStrings.locale(), current.feelsLikeC),
                        )
                    } else null,
                    if (current.humidityPercent >= 0) {
                        tr(R.string.weather_humidity, current.humidityPercent)
                    } else null,
                    if (!current.windKmh.isNaN()) {
                        tr(
                            R.string.weather_wind,
                            "%.0f".format(PodsStrings.locale(), current.windKmh),
                        )
                    } else null,
                ).filterNotNull().joinToString(" · "),
                fontSize = 13.sp,
                color = palette.textSecondary,
            )
            if (offline) {
                Text(
                    text = tr(R.string.weather_offline_cached) + " · " +
                        DateFormat.getDateTimeInstance(
                            DateFormat.SHORT,
                            DateFormat.SHORT,
                            PodsStrings.locale(),
                        ).format(Date(current.updatedAtMs)),
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                )
            }
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = when {
                    loading -> tr(R.string.weather_loading)
                    offline -> tr(R.string.weather_offline_cached)
                    !locationGranted -> tr(R.string.not_available)
                    else -> tr(R.string.weather_loading)
                },
                fontSize = 13.sp,
                color = palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private data class SystemMetrics(
    val phoneBatteryPercent: Int? = null,
    val phoneCharging: Boolean = false,
    val cpuLabel: String? = null,
    val ramUsedPercent: Int? = null,
    val ramUsedGb: Double? = null,
    val ramTotalGb: Double? = null,
    val codec: AudioCodecQuality.CodecInfo? = null,
)

private fun readCpuTimes(): Pair<Long, Long>? = runCatching {
    val parts = File("/proc/stat").bufferedReader().use { it.readLine() }
        .split(Regex("\\s+")).drop(1).map { it.toLong() }
    if (parts.size < 5) return null
    val idle = parts[3] + parts.getOrElse(4) { 0L }
    val total = parts.sum()
    idle to total
}.getOrNull()

/**
 * Đường dự phòng khi /proc/stat bị hệ thống chặn: đọc tần số CPU
 * hiện tại từ cpufreq. Không đọc được nữa thì trả null để ẩn ô CPU.
 */
private fun readCpuFrequencyGhz(): Double? {
    val frequencies = (0..31).mapNotNull { index ->
        runCatching {
            File(
                "/sys/devices/system/cpu/cpu$index/cpufreq/scaling_cur_freq",
            ).readText().trim().toLong()
        }.getOrNull()?.takeIf { it > 0 }
    }
    if (frequencies.isEmpty()) return null
    return frequencies.average() / 1_000_000.0
}

private fun readSystemMetrics(
    context: Context,
    previousCpu: Pair<Long, Long>?,
    codec: AudioCodecQuality.CodecInfo?,
): Pair<SystemMetrics, Pair<Long, Long>?> {
    val batteryIntent = context.registerReceiver(
        null,
        IntentFilter(Intent.ACTION_BATTERY_CHANGED),
    )
    val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else null

    val cpuTimes = readCpuTimes()
    val cpuPercent = if (previousCpu != null && cpuTimes != null) {
        val idleDelta = cpuTimes.first - previousCpu.first
        val totalDelta = cpuTimes.second - previousCpu.second
        if (totalDelta > 0) {
            ((totalDelta - idleDelta) * 100 / totalDelta).toInt().coerceIn(0, 100)
        } else null
    } else null
    val cpuLabel = cpuPercent?.let { "$it%" }
        ?: readCpuFrequencyGhz()?.let {
            "%.1f GHz".format(PodsStrings.locale(), it)
        }

    val memoryInfo = ActivityManager.MemoryInfo()
    context.getSystemService(ActivityManager::class.java)
        ?.getMemoryInfo(memoryInfo)
    val ramPercent = if (memoryInfo.totalMem > 0) {
        ((memoryInfo.totalMem - memoryInfo.availMem) * 100 /
            memoryInfo.totalMem).toInt().coerceIn(0, 100)
    } else null

    return SystemMetrics(
        phoneBatteryPercent = batteryPercent,
        phoneCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL,
        cpuLabel = cpuLabel,
        ramUsedPercent = ramPercent,
        ramUsedGb = if (memoryInfo.totalMem > 0) {
            (memoryInfo.totalMem - memoryInfo.availMem) / 1_073_741_824.0
        } else null,
        ramTotalGb = if (memoryInfo.totalMem > 0) {
            memoryInfo.totalMem / 1_073_741_824.0
        } else null,
        codec = codec,
    ) to cpuTimes
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val palette = podsPalette()
    Column(modifier = modifier.padding(vertical = 7.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = value,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = palette.textPrimary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SystemMetricsSection(
    macAddress: String?,
    codecOverride: AudioCodecQuality.CodecInfo?,
    codecEnabled: Boolean = true,
) {
    val context = LocalContext.current
    var metrics by remember { mutableStateOf(SystemMetrics(codec = codecOverride)) }
    var codec by remember(macAddress) { mutableStateOf(codecOverride) }

    LaunchedEffect(codecOverride) {
        if (codecOverride != null) codec = codecOverride
    }
    LaunchedEffect(macAddress, codecOverride == null, codecEnabled) {
        if (codecOverride != null || !codecEnabled) {
            if (!codecEnabled && codecOverride == null) codec = null
            return@LaunchedEffect
        }
        while (true) {
            codec = runCatching {
                AudioCodecQuality.readCodec(context, macAddress)
            }.getOrNull()
            delay(5000)
        }
    }
    LaunchedEffect(Unit) {
        var previousCpu: Pair<Long, Long>? = null
        while (true) {
            val (next, cpuTimes) = withContext(Dispatchers.IO) {
                readSystemMetrics(context, previousCpu, codec)
            }
            metrics = next
            previousCpu = cpuTimes
            delay(1000)
        }
    }
    // Codec đổi thì cập nhật ngay, không chờ nhịp 1 giây kế tiếp.
    LaunchedEffect(codec) {
        metrics = metrics.copy(codec = codec)
    }

    val codecInfo = metrics.codec
    // Chỉ hiện ô có số thật; ô không đọc được ẩn hẳn thay vì chiếm
    // chỗ bằng dòng "Không đọc được" không hữu ích.
    val cells = buildList {
        metrics.phoneBatteryPercent?.let { percent ->
            add(
                tr(R.string.system_phone_battery) to
                    "$percent%" + if (metrics.phoneCharging) {
                        " · ${tr(R.string.system_charging)}"
                    } else "",
            )
        }
        metrics.cpuLabel?.let { add("CPU" to it) }
        if (metrics.ramUsedPercent != null &&
            metrics.ramUsedGb != null && metrics.ramTotalGb != null
        ) {
            add(
                "RAM" to "${metrics.ramUsedPercent}% · " +
                    "%.1f/%.1f GB".format(
                        PodsStrings.locale(),
                        metrics.ramUsedGb,
                        metrics.ramTotalGb,
                    ),
            )
        }
        if (codecInfo?.readable == true) {
            add(
                tr(R.string.system_codec) to listOfNotNull(
                    codecInfo.codecName,
                    codecInfo.sampleRateLabel,
                    codecInfo.bitsLabel,
                    codecInfo.channelLabel,
                ).joinToString(" · "),
            )
        }
    }
    Column {
        cells.chunked(2).forEach { rowCells ->
            Row(modifier = Modifier.fillMaxWidth()) {
                rowCells.forEach { (label, value) ->
                    MetricCell(
                        label = label,
                        value = value,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (rowCells.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Thẻ Thông tin: pin thiết bị + thời tiết + chỉ số máy thời gian thực. */
@Composable
fun PodsInfoCard(
    macAddress: String?,
    codecOverride: AudioCodecQuality.CodecInfo? = null,
    codecEnabled: Boolean = true,
    showBattery: Boolean = true,
    deviceBatteryContent: @Composable () -> Unit,
) {
    Column {
        PodsGroupLabel(tr(R.string.info_title))
        PodsCard {
            if (showBattery) {
                deviceBatteryContent()
                Spacer(modifier = Modifier.height(14.dp))
                PodsDivider()
                Spacer(modifier = Modifier.height(12.dp))
            }
            WeatherSection()
            Spacer(modifier = Modifier.height(8.dp))
            PodsDivider()
            Spacer(modifier = Modifier.height(8.dp))
            SystemMetricsSection(
                macAddress = macAddress,
                codecOverride = codecOverride,
                codecEnabled = codecEnabled,
            )
        }
    }
}

private fun formatTrackTime(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
}

@Composable
private fun NowPlayingButton(
    icon: ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp,
    primary: Boolean = false,
    onClick: () -> Unit,
) {
    val palette = podsPalette()
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (primary) PodsColors.AccentGradient
                else Brush.horizontalGradient(
                    listOf(palette.pillTrack, palette.pillTrack),
                ),
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (primary) Color.White else palette.textPrimary,
            modifier = Modifier.size(if (primary) 30.dp else 24.dp),
        )
    }
}

/** Thẻ nhạc đang phát: thông tin thật từ MediaSession + điều khiển. */
@Composable
fun PodsNowPlayingCard() {
    val context = LocalContext.current
    val palette = podsPalette()
    val info by NowPlayingHub.info.collectAsState()
    var accessGranted by remember {
        mutableStateOf(NowPlayingHub.isNotificationAccessGranted(context))
    }
    var tickMs by remember { mutableLongStateOf(0L) }
    var seekPreview by remember { mutableStateOf<Float?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            accessGranted = NowPlayingHub.isNotificationAccessGranted(context)
            tickMs = System.currentTimeMillis()
            delay(500)
        }
    }

    Column {
        PodsGroupLabel(tr(R.string.ui_67e22ca9fc))
        PodsCard {
            val current = info
            Row(verticalAlignment = Alignment.CenterVertically) {
                val artwork = current?.artwork
                if (artwork != null) {
                    Image(
                        bitmap = artwork.asImageBitmap(),
                        contentDescription = current.title,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.pillTrack),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = PodsIcons.MusicNote,
                            contentDescription = null,
                            tint = palette.textSecondary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = current?.title
                            ?: if (accessGranted) {
                                tr(R.string.now_playing_empty)
                            } else {
                                tr(R.string.now_playing_grant)
                            },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (current != null) {
                        Text(
                            text = current.artist
                                ?: tr(R.string.now_playing_unknown_artist),
                            fontSize = 13.sp,
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!accessGranted) {
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.align(Alignment.End),
                ) { Text(tr(R.string.now_playing_grant)) }
            }

            if (current != null && current.durationMs > 0L) {
                // tickMs chỉ để vẽ lại tiến trình theo thời gian thật.
                val livePosition = if (tickMs > 0L) current.livePositionMs()
                else current.positionMs
                val sliderValue = seekPreview
                    ?: (livePosition.toFloat() / current.durationMs)
                        .coerceIn(0f, 1f)
                Spacer(modifier = Modifier.height(8.dp))
                Slider(
                    value = sliderValue,
                    onValueChange = { seekPreview = it },
                    onValueChangeFinished = {
                        val preview = seekPreview
                        if (preview != null && current.canSeek) {
                            NowPlayingHub.seekTo(
                                (preview * current.durationMs).toLong(),
                            )
                        }
                        seekPreview = null
                    },
                    valueRange = 0f..1f,
                    enabled = current.canSeek,
                    colors = SliderDefaults.colors(
                        thumbColor = PodsColors.Accent,
                        activeTrackColor = PodsColors.Accent,
                        inactiveTrackColor = palette.arcTrack,
                    ),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = formatTrackTime(
                            (sliderValue * current.durationMs).toLong(),
                        ),
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                    )
                    Text(
                        text = formatTrackTime(current.durationMs),
                        fontSize = 11.sp,
                        color = palette.textSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NowPlayingButton(
                    icon = PodsIcons.PreviousTrack,
                    description = tr(R.string.ui_1e0c00302b),
                    size = 52.dp,
                    onClick = {
                        if (!NowPlayingHub.previous()) {
                            MediaController.userPreviousTrack()
                        }
                    },
                )
                val playing = current?.isPlaying
                    ?: runCatching { MediaController.getMusicActive() }
                        .getOrDefault(false)
                NowPlayingButton(
                    icon = if (playing) PodsIcons.Pause else PodsIcons.Play,
                    description = if (playing) {
                        tr(R.string.ui_b8d3bf3110)
                    } else {
                        tr(R.string.ui_fea21a8107)
                    },
                    size = 68.dp,
                    primary = true,
                    onClick = {
                        if (!NowPlayingHub.playPause()) {
                            MediaController.userPlayPause()
                        }
                    },
                )
                NowPlayingButton(
                    icon = PodsIcons.NextTrack,
                    description = tr(R.string.ui_04d2886fc7),
                    size = 52.dp,
                    onClick = {
                        if (!NowPlayingHub.next()) {
                            MediaController.userNextTrack()
                        }
                    },
                )
            }

        }
    }
}
