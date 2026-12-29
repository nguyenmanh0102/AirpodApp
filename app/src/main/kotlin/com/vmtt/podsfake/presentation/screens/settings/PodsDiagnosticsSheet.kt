/*
    Pods - popup Nhật ký dùng chung cho hàng Nhật ký trong Tuỳ
    chọn nâng cao và lối chạm 3 lần vào phiên bản ứng dụng.
    Một giao diện duy nhất: xem/sao chép/xoá log, chọn mức chia
    sẻ, xuất qua ứng dụng khác hoặc mở thẳng Telegram để chọn
    cuộc trò chuyện. Dữ liệu nhạy cảm do PodsDiagnostics che
    trước khi ghi/xuất. Based on LibrePods (GPL-3.0).
*/

package com.vmtt.podsfake.presentation.screens.settings

import com.vmtt.podsfake.i18n.tr

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.ContentValues
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.vmtt.podsfake.R
import com.vmtt.podsfake.presentation.design.PodsColors
import com.vmtt.podsfake.presentation.design.PodsDivider
import com.vmtt.podsfake.presentation.design.PodsOptionSheet
import com.vmtt.podsfake.presentation.design.PodsPrimaryButton
import com.vmtt.podsfake.presentation.design.PodsRow
import com.vmtt.podsfake.presentation.design.podsPalette
import com.vmtt.podsfake.presentation.icons.PodsIcons
import com.vmtt.podsfake.utils.PodsDiagnostics
import kotlinx.coroutines.launch

private enum class DiagnosticsPage {
    LOG,
    SHARE
}

private enum class DiagnosticsShareTarget {
    TELEGRAM,
    OTHER_APP,
    SAVE
}

/**
 * Các gói Telegram phổ biến: bản chính, bản web và Telegram X.
 * AndroidManifest khai báo <queries> cho các gói này để kiểm tra
 * cài đặt không bị che bởi package visibility.
 */
private val TELEGRAM_PACKAGES = listOf(
    "org.telegram.messenger",
    "org.telegram.messenger.web",
    "org.thunderdog.challegram"
)

/** Đích Telegram Nguyễn chốt để nhận log. */
private const val TELEGRAM_LOG_URL = "https://t.me/noname252513"

/**
 * Lưu bản sao tệp log vào Download/Pods để người dùng đính kèm
 * trong đúng cuộc trò chuyện Telegram. Android/Telegram không
 * cho ACTION_SEND đính kèm thẳng tới một username, nên đây là
 * đường chắc chắn nhất: mở đúng link, tệp đã nằm sẵn trong
 * Downloads để chọn. Trả về tên tệp đã lưu, null nếu không lưu
 * được.
 */
private fun saveLogToDownloads(context: Context, source: java.io.File): String? =
    runCatching {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, source.name)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(
                MediaStore.Downloads.RELATIVE_PATH,
                Environment.DIRECTORY_DOWNLOADS + "/Pods"
            )
        }
        val uri = context.contentResolver.insert(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            values
        ) ?: return null
        context.contentResolver.openOutputStream(uri)?.use { output ->
            source.inputStream().use { input -> input.copyTo(output) }
        } ?: return null
        source.name
    }.getOrNull()

private fun installedTelegramPackage(context: Context): String? =
    TELEGRAM_PACKAGES.firstOrNull { packageName ->
        runCatching {
            context.packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        }.isSuccess
    }

@Composable
fun PodsDiagnosticsSheet(
    privileged: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var page by remember { mutableStateOf(DiagnosticsPage.LOG) }
    var shareTarget by remember {
        mutableStateOf(DiagnosticsShareTarget.TELEGRAM)
    }
    var shareLevel by remember {
        mutableStateOf(PodsDiagnostics.ShareLevel.FULL)
    }
    var logText by remember {
        mutableStateOf(PodsDiagnostics.recentText(context))
    }
    var lastCrash by remember {
        mutableStateOf(PodsDiagnostics.lastCrashText(context))
    }
    var exportingLog by remember { mutableStateOf(false) }
    var logStatusText by remember { mutableStateOf<String?>(null) }

    // Mất mức đặc quyền trong lúc popup đang mở thì không giữ
    // mức chia sẻ kèm hệ thống nữa.
    LaunchedEffect(privileged) {
        if (!privileged &&
            shareLevel == PodsDiagnostics.ShareLevel.FULL_SYSTEM
        ) {
            shareLevel = PodsDiagnostics.ShareLevel.FULL
        }
    }

    fun exportLog(
        selected: PodsDiagnostics.ShareLevel,
        target: DiagnosticsShareTarget
    ) {
        exportingLog = true
        logStatusText = null
        coroutineScope.launch {
            runCatching {
                val file = PodsDiagnostics.buildExportFile(context, selected)
                val uri = FileProvider.getUriForFile(
                    context,
                    context.packageName + ".provider",
                    file
                )
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, tr(R.string.diag_title))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                when (target) {
                    DiagnosticsShareTarget.TELEGRAM -> {
                        // Android/Telegram không cho đính kèm tệp
                        // thẳng tới một username bằng ACTION_SEND
                        // (chỉ mở bảng chọn cuộc trò chuyện). Để
                        // hướng đúng t.me/noname252513, app lưu
                        // tệp log vào Download/Pods rồi mở đúng
                        // link; người dùng bấm đính kèm và chọn
                        // tệp đó trong cuộc trò chuyện.
                        val savedName = saveLogToDownloads(context, file)
                        val telegramPackage =
                            installedTelegramPackage(context)
                        val openLink = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse(TELEGRAM_LOG_URL)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        if (telegramPackage != null) {
                            openLink.setPackage(telegramPackage)
                        }
                        page = DiagnosticsPage.LOG
                        logStatusText = if (savedName != null) {
                            tr(
                                R.string.diag_telegram_saved_guide,
                                savedName
                            )
                        } else {
                            tr(R.string.diag_telegram_missing)
                        }
                        context.startActivity(openLink)
                    }
                    DiagnosticsShareTarget.OTHER_APP -> {
                        context.startActivity(
                            Intent.createChooser(
                                send,
                                tr(R.string.diag_export)
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    DiagnosticsShareTarget.SAVE -> {
                        val savedName = saveLogToDownloads(context, file)
                        page = DiagnosticsPage.LOG
                        logStatusText = if (savedName != null) {
                            tr(R.string.diag_saved, savedName)
                        } else {
                            tr(R.string.diag_save_failed)
                        }
                    }
                }
            }.onFailure {
                PodsDiagnostics.error("Diagnostics", "Export failed", it)
                page = DiagnosticsPage.LOG
                logStatusText = if (
                    target == DiagnosticsShareTarget.TELEGRAM &&
                    it is ActivityNotFoundException
                ) {
                    tr(R.string.diag_telegram_missing)
                } else {
                    tr(R.string.diag_export_failed)
                }
            }
            exportingLog = false
        }
    }

    PodsOptionSheet(
        onDismiss = {
            // Đang ở trang chọn mức chia sẻ thì đóng quay lại
            // Nhật ký; đang ở Nhật ký thì đóng hẳn popup.
            if (page == DiagnosticsPage.SHARE) {
                page = DiagnosticsPage.LOG
            } else {
                onDismiss()
            }
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp)) {
            when (page) {
                DiagnosticsPage.LOG -> {
                    PodsRow(
                        title = tr(R.string.diag_title),
                        subtitle = tr(R.string.diag_sub),
                        icon = PodsIcons.Bug,
                        iconTint = PodsColors.Accent
                    )
                    // Hai đường chia sẻ nằm ngay dưới tiêu đề ở
                    // mọi mức cơ bản/ADB/Shizuku/root: Telegram
                    // mở thẳng để chọn cuộc trò chuyện, nút còn
                    // lại giữ bảng chọn ứng dụng như cũ.
                    PodsDivider()
                    PodsPrimaryButton(
                        text = if (exportingLog) {
                            tr(R.string.diag_exporting)
                        } else {
                            tr(R.string.diag_share_telegram)
                        },
                        enabled = !exportingLog,
                        onClick = {
                            shareTarget =
                                DiagnosticsShareTarget.TELEGRAM
                            page = DiagnosticsPage.SHARE
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.diag_export),
                        subtitle = tr(R.string.diag_share_other_sub),
                        icon = PodsIcons.Bug,
                        iconTint = PodsColors.ElectricBlue,
                        value = "›",
                        onClick = {
                            if (!exportingLog) {
                                shareTarget =
                                    DiagnosticsShareTarget.OTHER_APP
                                page = DiagnosticsPage.SHARE
                            }
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.diag_save),
                        subtitle = tr(R.string.diag_save_sub),
                        icon = PodsIcons.ShieldCheck,
                        iconTint = PodsColors.Success,
                        value = "›",
                        onClick = {
                            if (!exportingLog) {
                                shareTarget =
                                    DiagnosticsShareTarget.SAVE
                                page = DiagnosticsPage.SHARE
                            }
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.diag_copy),
                        icon = PodsIcons.Bug,
                        iconTint = PodsColors.ElectricBlue,
                        onClick = {
                            val clipboard = context.getSystemService(
                                Context.CLIPBOARD_SERVICE
                            ) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText(
                                    tr(R.string.diag_title),
                                    PodsDiagnostics.recentText(context)
                                )
                            )
                            logStatusText = tr(R.string.diag_copied)
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.diag_clear),
                        icon = PodsIcons.Reset,
                        iconTint = PodsColors.Danger,
                        onClick = {
                            PodsDiagnostics.clear(context)
                            logText = PodsDiagnostics.recentText(context)
                            lastCrash = null
                            logStatusText = tr(R.string.diag_cleared)
                        }
                    )
                    logStatusText?.let { text ->
                        PodsDivider()
                        PodsRow(
                            title = text,
                            icon = PodsIcons.ShieldCheck,
                            iconTint = PodsColors.Success
                        )
                    }
                    if (lastCrash != null) {
                        PodsDivider()
                        PodsRow(
                            title = tr(R.string.diag_last_crash),
                            subtitle = lastCrash!!.lineSequence().take(3)
                                .joinToString("\n"),
                            icon = PodsIcons.Warning,
                            iconTint = PodsColors.Danger
                        )
                    }
                    PodsDivider()
                    Text(
                        text = logText.ifBlank { tr(R.string.diag_empty) },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = podsPalette().textPrimary,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }

                DiagnosticsPage.SHARE -> {
                    PodsRow(
                        title = if (
                            shareTarget == DiagnosticsShareTarget.SAVE
                        ) {
                            tr(R.string.diag_save)
                        } else {
                            tr(R.string.diag_share_title)
                        },
                        subtitle = when (shareTarget) {
                            DiagnosticsShareTarget.TELEGRAM ->
                                tr(R.string.diag_share_telegram_sub)
                            DiagnosticsShareTarget.SAVE ->
                                tr(R.string.diag_save_sub)
                            DiagnosticsShareTarget.OTHER_APP ->
                                tr(R.string.diag_share_sub)
                        },
                        icon = PodsIcons.Bug,
                        iconTint = PodsColors.Accent
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.diag_share_recent),
                        subtitle = tr(R.string.diag_share_recent_sub),
                        icon = PodsIcons.Bug,
                        iconTint = PodsColors.ElectricBlue,
                        value = if (
                            shareLevel ==
                            PodsDiagnostics.ShareLevel.RECENT
                        ) "✓" else null,
                        onClick = {
                            shareLevel =
                                PodsDiagnostics.ShareLevel.RECENT
                        }
                    )
                    PodsDivider()
                    PodsRow(
                        title = tr(R.string.diag_share_full),
                        subtitle = tr(R.string.diag_share_full_sub),
                        icon = PodsIcons.Bug,
                        iconTint = PodsColors.ElectricBlue,
                        value = if (
                            shareLevel == PodsDiagnostics.ShareLevel.FULL
                        ) "✓" else null,
                        onClick = {
                            shareLevel = PodsDiagnostics.ShareLevel.FULL
                        }
                    )
                    if (privileged) {
                        PodsDivider()
                        PodsRow(
                            title = tr(R.string.diag_share_system),
                            subtitle = tr(R.string.diag_share_system_sub),
                            icon = PodsIcons.ShieldCheck,
                            iconTint = PodsColors.Violet,
                            value = if (
                                shareLevel ==
                                PodsDiagnostics.ShareLevel.FULL_SYSTEM
                            ) "✓" else null,
                            onClick = {
                                shareLevel =
                                    PodsDiagnostics.ShareLevel.FULL_SYSTEM
                            }
                        )
                    }
                    if (shareTarget ==
                        DiagnosticsShareTarget.TELEGRAM
                    ) {
                        PodsDivider()
                        PodsRow(
                            title = tr(
                                R.string.diag_telegram_direct_note
                            ),
                            icon = PodsIcons.Bug,
                            iconTint = PodsColors.ElectricBlue
                        )
                    }
                    PodsDivider()
                    PodsPrimaryButton(
                        text = when {
                            exportingLog -> tr(R.string.diag_exporting)
                            shareTarget ==
                                DiagnosticsShareTarget.TELEGRAM ->
                                tr(R.string.diag_share_telegram)
                            shareTarget ==
                                DiagnosticsShareTarget.SAVE ->
                                tr(R.string.diag_save)
                            else -> tr(R.string.diag_export)
                        },
                        enabled = !exportingLog,
                        onClick = {
                            exportLog(shareLevel, shareTarget)
                        }
                    )
                }
            }
        }
    }
}
