/*
    Pods - cấu hình widget chế độ nghe, thẻ Miuix / kính Liquid Glass.
    Based on LibrePods (GPL-3.0).
*/
package com.vmtt.podsfake.presentation.activities
import com.vmtt.podsfake.i18n.tr

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vmtt.podsfake.PodsApplication
import com.vmtt.podsfake.R
import com.vmtt.podsfake.core.bluetooth.MacAddress
import com.vmtt.podsfake.core.devices.Device
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.data.app.NightTheme
import com.vmtt.podsfake.database.widget.WidgetConfigEntity
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDeepScaffold
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsSection
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.icons.LocalIcons
import com.vmtt.podsfake.services.PodsService

class NoiseControlWidgetConfigurationActivity: ComponentActivity() {
    private var service by mutableStateOf<PodsService?>(null)
    private var bound = false

    private val serviceConnection = object: ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            service = (binder as PodsService.LocalBinder).getService()
            bound = true
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            service = null
            bound = false
        }
    }

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    val appDataRepository by lazy { (application as PodsApplication).appDataRepository }
    val widgetConfigRepository by lazy { (application as PodsApplication).widgetConfigRepository }

    override fun onStart() {
        Intent(this, PodsService::class.java).also { intent ->
            bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        }
        super.onStart()
    }

    override fun onStop() {
        if (bound) {
            unbindService(serviceConnection)
            bound = false
        }
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        setContent {
            val settings by appDataRepository.settings.collectAsState()
            val darkTheme = when (settings.nightMode) {
                NightTheme.Dark -> true
                NightTheme.Light -> false
                NightTheme.System -> isSystemInDarkTheme()
            }
            PodsTheme(
                design = Design(
                    system = settings.designSystem,
                    iconStyle = settings.iconStyle
                ),
                darkTheme = darkTheme
            ) {
                service?.let {
                    val devices by it.devices.collectAsState()
                    val widgetConfigs by widgetConfigRepository.widgetConfigs.collectAsState()
                    val widgetConfig = widgetConfigs.find { config -> config.appWidgetId == appWidgetId }
                    WidgetDevicePickerContent(
                        devices = devices,
                        pickedDevice = widgetConfig?.macAddress,
                        onDevicePicked = { macAddress ->
                            val config = widgetConfig?.copy(macAddress = macAddress) ?: WidgetConfigEntity(
                                appWidgetId = appWidgetId,
                                macAddress = macAddress
                            )
                            widgetConfigRepository.setWidgetConfig(config)
                        },
                        onDoneClicked = {
                            val resultValue = Intent().apply {
                                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            }
                            setResult(RESULT_OK, resultValue)
                            finish()
                        },
                        onCancelClicked = { finish() }
                    )
                } ?: run {
                    val palette = podsPalette()
                    PodsDeepScaffold(
                        title = stringResource(R.string.configure_widget),
                        subtitle = "Widget Pods",
                        navigateBack = null
                    ) {
                        PodsSection(title = tr(R.string.ui_6d068e53e8)) {
                            Text(
                                text = tr(R.string.ui_4cb1713c29),
                                fontSize = 14.sp,
                                color = palette.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetDevicePickerContent(
    devices: Map<MacAddress, Device<*, *, *>>,
    pickedDevice: MacAddress?,
    onDevicePicked: (MacAddress) -> Unit,
    onDoneClicked: () -> Unit,
    onCancelClicked: () -> Unit
) {
    val palette = podsPalette()
    PodsDeepScaffold(
        title = stringResource(R.string.configure_widget),
        subtitle = tr(R.string.ui_36fe5460ee),
        navigateBack = null
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (devices.isEmpty()) {
                PodsSection(title = stringResource(R.string.devices)) {
                    Text(
                        text = tr(R.string.ui_4a8ffab07d),
                        fontSize = 14.sp,
                        color = palette.textPrimary
                    )
                }
                PodsPrimaryButton(
                    text = stringResource(R.string.cancel),
                    onClick = onCancelClicked
                )
            } else {
                PodsSection(title = stringResource(R.string.devices)) {
                    devices.entries.forEachIndexed { index, device ->
                        val metadata by device.value.metadata.collectAsState()
                        if (index > 0) PodsDivider()
                        // Dòng thiết bị dạng viên nang Pods, biểu tượng tròn.
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
                                .background(
                                    if (pickedDevice == device.key) PodsColors.AccentGradient
                                    else androidx.compose.ui.graphics.Brush.horizontalGradient(
                                        listOf(palette.pillTrack, palette.pillTrack)
                                    )
                                )
                                .clickable { onDevicePicked(device.key) }
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (pickedDevice == device.key) Color.White.copy(alpha = 0.25f)
                                        else PodsColors.ElectricBlue.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LocalIcons.current.fromName(metadata.iconName) ?: LocalIcons.current.Headphones,
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp),
                                    tint = if (pickedDevice == device.key) Color.White else palette.textPrimary
                                )
                            }
                            Spacer(modifier = Modifier.size(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = metadata.name,
                                    fontSize = 16.sp,
                                    color = if (pickedDevice == device.key) Color.White else palette.textPrimary
                                )
                                Text(
                                    text = device.key.value,
                                    fontSize = 13.sp,
                                    color = if (pickedDevice == device.key) Color.White.copy(alpha = 0.85f) else palette.textSecondary
                                )
                            }
                            if (pickedDevice == device.key) {
                                Text(text = "✓", fontSize = 18.sp, color = Color.White)
                            }
                        }
                    }
                }
                PodsPrimaryButton(
                    text = tr(R.string.ui_c20f449266),
                    enabled = pickedDevice != null,
                    onClick = onDoneClicked
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
