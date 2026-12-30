/*
    Pods - thẻ Tuỳ chọn nâng cao theo mức đặc quyền thật của máy.
    Mức cơ bản chỉ còn Quyền và Nhật ký: mọi hàng, nút, công tắc,
    trạng thái và hướng dẫn ADB/Shizuku/root bị ẩn hoàn toàn, chỉ
    hiện lại khi PrivilegeDetector phát hiện kết nối đặc quyền thật.
    Mọi tuỳ chọn thêm/mở rộng mở popup bottom sheet hiện đại thay
    vì mở rộng inline trong thẻ. Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.settings

import com.vmtt.podsfake.i18n.tr

import android.content.Intent
import com.vmtt.podsfake.utils.AudioCodecQuality
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.PodsCard
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsGroupLabel
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.PodsToggleRow
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.privileged.PrivilegeDetector
import com.vmtt.podsfake.privileged.PrivilegedPermissionManager
import com.vmtt.podsfake.utils.XposedState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class AdvancedSheet {
    PERMISSIONS,
    LOG,
    STATUS,
    GRANT,
    CODEC,
    SYSTEM_UI,
    MODULE
}

@Composable
private fun AdvancedPopup(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    PodsOptionSheet(onDismiss = onDismiss) {
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            content()
        }
    }
}

@Composable
fun PodsAdvancedOptionsGroup() {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var state by remember { mutableStateOf(PrivilegeDetector.detect(context)) }
    var pendingNormalDetections by remember { mutableIntStateOf(0) }
    var autoGrant by remember {
        mutableStateOf(PrivilegedPermissionManager.isAutoGrantEnabled(context))
    }
    var permissionItems by remember {
        mutableStateOf(PrivilegedPermissionManager.permissionItems(context))
    }
    var checking by remember { mutableStateOf(false) }
    var granting by remember { mutableStateOf(false) }
    var grantReportText by remember { mutableStateOf<String?>(null) }
    var restartingSystemUi by remember { mutableStateOf(false) }
    var systemUiReportText by remember { mutableStateOf<String?>(null) }
    var sheet by remember { mutableStateOf<AdvancedSheet?>(null) }

    val level = state.level
    val privileged = level != PrivilegeDetector.Level.NORMAL
    val onLabel = tr(R.string.ui_1994d0fa68)
    val offLabel = tr(R.string.off)

    fun refreshPermissions() {
        permissionItems = PrivilegedPermissionManager.permissionItems(context)
    }

    fun openSheet(target: AdvancedSheet) {
        when (target) {
            AdvancedSheet.PERMISSIONS -> refreshPermissions()
            else -> Unit
        }
        sheet = target
    }

    // Phát hiện lại mỗi 2 giây khi thẻ đang hiện. Hiện ngay khi thấy
    // kết nối đặc quyền thật; khi mất kết nối phải thấy mức cơ bản
    // hai lần liên tiếp mới ẩn, tránh nhấp nháy do tín hiệu chập chờn.
    // Đường tự động chỉ đọc trạng thái, không chạy su.
    LaunchedEffect(Unit) {
        PrivilegedPermissionManager.maybeAutoGrant(context)
        while (true) {
            delay(2_000)
            val detected = PrivilegeDetector.detect(context)
            when {
                detected.level != PrivilegeDetector.Level.NORMAL -> {
                    state = detected
                    pendingNormalDetections = 0
                }
                state.level == PrivilegeDetector.Level.NORMAL -> {
                    state = detected
                    pendingNormalDetections = 0
                }
                else -> {
                    pendingNormalDetections += 1
                    if (pendingNormalDetections >= 2) {
                        state = detected
                        pendingNormalDetections = 0
                    }
                }
            }
            refreshPermissions()
        }
    }

    // Mất mức đặc quyền thì đóng ngay popup đặc quyền đang mở và
    // đưa mức chia sẻ log về mức không cần hệ thống đặc quyền.
    LaunchedEffect(privileged) {
        if (!privileged) {
            if (sheet in setOf(
                    AdvancedSheet.STATUS,
                    AdvancedSheet.GRANT,
                    AdvancedSheet.SYSTEM_UI,
                    AdvancedSheet.MODULE
                )
            ) {
                sheet = null
            }
        }
    }

    Column {
        PodsGroupLabel(tr(R.string.adv_title))
        PodsCard {
            // Hai mục dùng được ở mọi mức. Ở mức cơ bản thẻ chỉ có
            // đúng hai hàng này, không còn dấu vết đặc quyền nào.
            PodsRow(
                title = tr(R.string.adv_permissions),
                subtitle = tr(R.string.adv_permissions_sub),
                icon = PodsIcons.ShieldCheck,
                iconTint = PodsColors.ElectricBlue,
                value = "›",
                onClick = { openSheet(AdvancedSheet.PERMISSIONS) }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.diag_title),
                subtitle = tr(R.string.diag_sub),
                icon = PodsIcons.Bug,
                iconTint = PodsColors.Accent,
                value = "›",
                onClick = { openSheet(AdvancedSheet.LOG) }
            )

            PodsDivider()
            // Codec hiện ở mọi mức: đường trực tiếp không cần đặc quyền.
            PodsRow(
                title = tr(R.string.adv_codec_attempt),
                subtitle = tr(R.string.adv_codec_sub),
                icon = PodsIcons.SoundWave,
                iconTint = PodsColors.Accent,
                value = "›",
                onClick = { openSheet(AdvancedSheet.CODEC) }
            )

            // Chỉ khi đã phát hiện ADB/Shizuku/root thật mới hiện
            // toàn bộ khối này; mức cơ bản ẩn hoàn toàn.
            AnimatedVisibility(
                visible = privileged,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.adv_level),
                        subtitle = tr(R.string.adv_status_sub),
                        icon = PodsIcons.ShieldCheck,
                        iconTint = PodsColors.Success,
                        value = when (level) {
                            PrivilegeDetector.Level.ROOT ->
                                tr(R.string.adv_level_root)
                            PrivilegeDetector.Level.ADB_SHIZUKU ->
                                tr(R.string.adv_level_adb)
                            PrivilegeDetector.Level.NORMAL -> offLabel
                        },
                        onClick = { openSheet(AdvancedSheet.STATUS) }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_2ca1188883),
                        subtitle = tr(R.string.ui_0d4f8236e9),
                        icon = PodsIcons.Key,
                        iconTint = PodsColors.Violet,
                        value = "›",
                        onClick = { openSheet(AdvancedSheet.GRANT) }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.ui_45e467eecc),
                        subtitle = tr(R.string.ui_b1c48f6295),
                        icon = PodsIcons.Island,
                        iconTint = PodsColors.Violet,
                        value = "›",
                        onClick = { openSheet(AdvancedSheet.SYSTEM_UI) }
                    )
                    AnimatedVisibility(
                        visible = level == PrivilegeDetector.Level.ROOT,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column {
                            PodsDivider()
                            PodsRow(
                                title = tr(R.string.adv_module_check),
                                icon = PodsIcons.Chip,
                                iconTint = PodsColors.Success,
                                value = if (
                                    XposedState.isAvailable &&
                                    XposedState.bluetoothScopeEnabled
                                ) {
                                    tr(R.string.adv_module_loaded)
                                } else {
                                    tr(R.string.adv_module_not_loaded)
                                },
                                onClick = { openSheet(AdvancedSheet.MODULE) }
                            )
                        }
                    }
                }
            }
        }
    }

    when (sheet) {
        AdvancedSheet.PERMISSIONS -> AdvancedPopup(
            onDismiss = { sheet = null }
        ) {
            PodsRow(
                title = tr(R.string.adv_permissions),
                subtitle = tr(R.string.adv_permissions_sub),
                icon = PodsIcons.ShieldCheck,
                iconTint = PodsColors.ElectricBlue
            )
            permissionItems.forEach { item ->
                PodsDivider()
                PodsRow(
                    title = item.title,
                    subtitle = item.subtitle,
                    icon = when (item.key) {
                        "overlay" -> PodsIcons.Island
                        "background_popup" -> PodsIcons.Eye
                        "bluetooth" -> PodsIcons.Bluetooth
                        "notifications" -> PodsIcons.Bell
                        "microphone" -> PodsIcons.Mic
                        "battery" -> PodsIcons.Battery
                        else -> PodsIcons.ShieldCheck
                    },
                    iconTint = PodsColors.ElectricBlue,
                    value = when (item.state) {
                        PrivilegedPermissionManager.GrantState.GRANTED ->
                            tr(R.string.ui_c6182a7b86)
                        PrivilegedPermissionManager.GrantState.MISSING ->
                            tr(R.string.ui_daa347c8ad)
                        PrivilegedPermissionManager.GrantState.UNKNOWN ->
                            tr(R.string.ui_d125068929)
                    }
                )
            }
            PodsDivider()
            PodsRow(
                title = tr(R.string.adv_open_app_settings),
                icon = PodsIcons.Sliders,
                iconTint = PodsColors.TextSecondary,
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + context.packageName)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            )
        }

        AdvancedSheet.LOG -> PodsDiagnosticsSheet(
            privileged = privileged,
            onDismiss = { sheet = null }
        )

        AdvancedSheet.STATUS -> if (privileged) AdvancedPopup(
            onDismiss = { sheet = null }
        ) {
            PodsRow(
                title = tr(R.string.adv_level),
                subtitle = tr(R.string.adv_status_sub),
                icon = PodsIcons.ShieldCheck,
                iconTint = PodsColors.Success,
                value = when (level) {
                    PrivilegeDetector.Level.ROOT ->
                        tr(R.string.adv_level_root)
                    PrivilegeDetector.Level.ADB_SHIZUKU ->
                        tr(R.string.adv_level_adb)
                    PrivilegeDetector.Level.NORMAL -> offLabel
                }
            )
            PodsDivider()
            PodsRow(
                title = "Root",
                subtitle = when {
                    state.rootGranted -> tr(R.string.adv_root_granted)
                    state.suPresent ->
                        tr(R.string.adv_root_su_unconfirmed)
                    else -> tr(R.string.adv_root_none)
                },
                icon = PodsIcons.Key,
                iconTint = PodsColors.Violet,
                value = if (state.rootGranted) onLabel else offLabel
            )
            PodsDivider()
            PodsRow(
                title = state.shizukuManagerName ?: "Shizuku",
                subtitle = when {
                    state.shizukuAuthorized ->
                        tr(R.string.adv_shizuku_authorized)
                    state.shizukuRunning ->
                        tr(R.string.adv_shizuku_unauthorized)
                    else -> tr(R.string.adv_shizuku_not_running)
                },
                icon = PodsIcons.ShieldCheck,
                iconTint = PodsColors.ElectricBlue,
                value = if (state.shizukuRunning) {
                    tr(R.string.adv_shizuku_running)
                } else {
                    tr(R.string.adv_shizuku_not_running)
                }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.adv_adb_usb),
                icon = PodsIcons.Bug,
                iconTint = PodsColors.Accent,
                value = if (state.adbUsbEnabled) onLabel else offLabel
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.adv_adb_wireless),
                icon = PodsIcons.Bug,
                iconTint = PodsColors.Accent,
                value = if (state.adbWirelessEnabled) {
                    onLabel
                } else {
                    offLabel
                }
            )
            PodsDivider()
            PodsRow(
                title = tr(R.string.adv_developer),
                icon = PodsIcons.Sliders,
                iconTint = PodsColors.TextSecondary,
                value = if (state.developerOptionsEnabled) {
                    onLabel
                } else {
                    offLabel
                }
            )
            PodsDivider()
            PodsPrimaryButton(
                text = tr(R.string.adv_recheck),
                enabled = !checking,
                onClick = {
                    checking = true
                    coroutineScope.launch {
                        // Người dùng tự bấm mới thăm dò su một lần.
                        state = PrivilegeDetector.probeRoot(context)
                        pendingNormalDetections = 0
                        refreshPermissions()
                        checking = false
                    }
                }
            )
        }

        AdvancedSheet.GRANT -> if (privileged) AdvancedPopup(
            onDismiss = { sheet = null }
        ) {
            PodsToggleRow(
                title = tr(R.string.ui_2ca1188883),
                subtitle = tr(R.string.ui_0d4f8236e9),
                icon = PodsIcons.Key,
                iconTint = PodsColors.Violet,
                checked = autoGrant,
                onCheckedChange = { enabled ->
                    autoGrant = enabled
                    PrivilegedPermissionManager.setAutoGrantEnabled(
                        context,
                        enabled
                    )
                    if (enabled) {
                        PrivilegedPermissionManager.maybeAutoGrant(context)
                    }
                }
            )
            PodsDivider()
            PodsPrimaryButton(
                text = if (granting) {
                    tr(R.string.ui_bb9d6c8814)
                } else {
                    tr(R.string.ui_968e517467)
                },
                enabled = !granting,
                onClick = {
                    granting = true
                    grantReportText = null
                    coroutineScope.launch {
                        val report = PrivilegedPermissionManager.grantAll(
                            context,
                            interactiveShizuku = true
                        )
                        grantReportText = buildString {
                            append(report.note)
                            if (report.failures.isNotEmpty()) {
                                append(tr(R.string.ui_e4368a0e40))
                                report.failures.forEach { failure ->
                                    append("\n• ")
                                    append(failure.label)
                                    if (failure.optional) {
                                        append(tr(R.string.ui_8ef0dc4634))
                                    }
                                    append(": ")
                                    append(
                                        failure.output.ifBlank {
                                            tr(
                                                R.string.ui_13ea4c3d44,
                                                failure.command
                                            )
                                        }
                                    )
                                }
                                append(tr(R.string.ui_ea0b272ce8))
                            }
                        }
                        state = PrivilegeDetector.detect(context)
                        refreshPermissions()
                        granting = false
                    }
                }
            )
            grantReportText?.let { text ->
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_3c41c2f263),
                    subtitle = text,
                    icon = PodsIcons.Warning,
                    iconTint = PodsColors.Danger
                )
            }
        }

        AdvancedSheet.CODEC -> AdvancedPopup(
            onDismiss = { sheet = null }
        ) {
            var codec by remember { mutableStateOf<AudioCodecQuality.CodecInfo?>(null) }
            var message by remember { mutableStateOf<String?>(null) }
            var working by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                codec = AudioCodecQuality.readCodec(context, null)
            }
            PodsRow(
                title = tr(R.string.system_codec),
                subtitle = codec?.failureDetail ?: codec?.source,
                icon = PodsIcons.SoundWave,
                iconTint = PodsColors.Accent,
                value = codec?.takeIf { it.readable }?.codecName ?: "—"
            )
            PodsDivider()
            PodsPrimaryButton(
                text = if (working) "…" else tr(R.string.adv_codec_attempt),
                enabled = !working,
                onClick = {
                    working = true
                    coroutineScope.launch {
                        val result = AudioCodecQuality.requestAacPriority(context, null)
                        codec = result.codec
                        message = result.message
                        working = false
                    }
                }
            )
            message?.let {
                PodsDivider()
                PodsRow(title = tr(R.string.adv_codec_attempt), subtitle = it)
            }
        }

        AdvancedSheet.SYSTEM_UI -> if (privileged) AdvancedPopup(
            onDismiss = { sheet = null }
        ) {
            PodsRow(
                title = tr(R.string.ui_45e467eecc),
                subtitle = tr(R.string.ui_929b0fd816),
                icon = PodsIcons.Island,
                iconTint = PodsColors.Violet
            )
            PodsDivider()
            PodsPrimaryButton(
                text = if (restartingSystemUi) {
                    tr(R.string.ui_1fb266ac29)
                } else {
                    tr(R.string.ui_b1c48f6295)
                },
                enabled = !restartingSystemUi,
                onClick = {
                    restartingSystemUi = true
                    systemUiReportText = null
                    coroutineScope.launch {
                        val report =
                            PrivilegedPermissionManager.restartSystemUi(context)
                        systemUiReportText = buildString {
                            append(report.note)
                            if (report.failures.isNotEmpty()) {
                                append(tr(R.string.ui_e4368a0e40))
                                report.failures.forEach { failure ->
                                    append("\n• ")
                                    append(failure.label)
                                    append(": ")
                                    append(
                                        failure.output.ifBlank {
                                            tr(
                                                R.string.ui_13ea4c3d44,
                                                failure.command
                                            )
                                        }
                                    )
                                }
                            }
                        }
                        state = PrivilegeDetector.detect(context)
                        refreshPermissions()
                        restartingSystemUi = false
                    }
                }
            )
            systemUiReportText?.let { text ->
                PodsDivider()
                PodsRow(
                    title = tr(R.string.ui_c9f95514d6),
                    subtitle = text,
                    icon = PodsIcons.Warning,
                    iconTint = PodsColors.Danger
                )
            }
        }

        AdvancedSheet.MODULE -> if (
            level == PrivilegeDetector.Level.ROOT
        ) AdvancedPopup(
            onDismiss = { sheet = null }
        ) {
            PodsRow(
                title = tr(R.string.adv_module_check),
                icon = PodsIcons.Chip,
                iconTint = PodsColors.Success,
                value = if (
                    XposedState.isAvailable &&
                    XposedState.bluetoothScopeEnabled
                ) {
                    tr(R.string.adv_module_loaded)
                } else {
                    tr(R.string.adv_module_not_loaded)
                }
            )
        }

        null -> Unit
    }
}
