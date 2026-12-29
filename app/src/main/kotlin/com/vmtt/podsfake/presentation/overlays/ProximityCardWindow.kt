package com.vmtt.podsfake.presentation.overlays

import android.content.Context
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.vmtt.podsfake.core.devices.AirPodsModel
import com.vmtt.podsfake.core.devices.AirPodsSpec
import com.vmtt.podsfake.core.devices.AirPodsSpecs
import com.vmtt.podsfake.core.devices.Battery
import com.vmtt.podsfake.data.app.Design
import com.vmtt.podsfake.data.app.NightTheme
import com.vmtt.podsfake.database.app.AppSettingsEntity
import com.vmtt.podsfake.presentation.design.PodsTheme
import com.vmtt.podsfake.services.PodsAccessibilityService

enum class ProximityCardState {
    VISIBLE,
    CLOSED
}

@Suppress("unused")
class ProximityCardWindow(
    private var context: Context,
    private var appSettings: AppSettingsEntity
) {
    private var windowManager: WindowManager = context.getSystemService(WindowManager::class.java)
    private var composeView: ComposeView? = null
    private var lifecycleOwner: ProxCardLifecycleOwner? = null

    private var autoCloseHandler: Handler? = null
    private var autoCloseRunnable: Runnable? = null
    private var keepOpen by mutableStateOf(false)
    // Chỉ thẻ của thiết bị ĐÃ kết nối mới tự ẩn sau 3 giây. Thẻ
    // thiết bị chưa kết nối ở gần để autoCloseAfterMs = null: chỉ
    // ẩn khi người dùng đóng/kết nối hoặc thiết bị đã kết nối.
    private var autoCloseAfterMs: Long? = null

    private var currentAppSettings by mutableStateOf(
        appSettings.copy(
            proximityCardSettings = appSettings.proximityCardSettings
                .normalized(context.resources.displayMetrics.density)
        )
    )

    private var name by mutableStateOf("AirPods Pro2")
    private var batteries by mutableStateOf(emptySet<Battery>())
    private var spec by mutableStateOf(AirPodsSpecs.getSpec(AirPodsModel.AIRPODS_PRO_3))
    private var onConnect: () -> Unit = {}
    private var onDismissed: () -> Unit = {}
    private var airPodsConnected by mutableStateOf(false)

    var usingAccessibilityService by mutableStateOf(false)
        private set

    init {
        usingAccessibilityService = context is PodsAccessibilityService
    }

    var cardState by mutableStateOf(ProximityCardState.CLOSED)
        private set

    val isVisible: Boolean
        get() = composeView?.parent != null && composeView?.visibility == View.VISIBLE

    fun updateContext(context: Context) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { updateContext(context) }
            return
        }

        this.context = context
        this.usingAccessibilityService = context is PodsAccessibilityService
        this.windowManager = context.getSystemService(WindowManager::class.java)

        updateWindowParams()

        composeView?.let { view ->
            if (view.parent != null) {
                windowManager.removeView(view)
            }
        }

        setupComposeView()

        if (cardState == ProximityCardState.VISIBLE) {
            if (composeView?.parent == null) {
                val params = createLayoutParams()
                try {
                    lifecycleOwner?.start()
                    windowManager.addView(composeView, params)
                    composeView?.visibility = View.VISIBLE
                } catch (e: Exception) {
                    Log.e("ProximityCardWindow", "Error adding overlay view: $e")
                }
            }
        }
    }

    fun updateSettings(appSettings: AppSettingsEntity) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { updateSettings(appSettings) }
            return
        }

        val normalizedSettings = appSettings.copy(
            proximityCardSettings = appSettings.proximityCardSettings
                .normalized(context.resources.displayMetrics.density)
        )
        this.appSettings = normalizedSettings
        this.currentAppSettings = normalizedSettings

        updateWindowParams()
    }

    fun updateBatteries(batteries: Set<Battery>) {
        this.batteries = batteries
    }

    fun updateConnectionState(airPodsConnected: Boolean) {
        this.airPodsConnected = airPodsConnected
        if (!airPodsConnected) {
            // Chuyển về chưa kết nối: huỷ mọi hẹn giờ tự ẩn, thẻ ở
            // lại tới khi người dùng tương tác hoặc kết nối lại.
            autoCloseAfterMs = null
            cancelAutoClose()
        }
    }

    fun show(
        name: String = this.name,
        batteries: Set<Battery> = this.batteries,
        spec: AirPodsSpec = AirPodsSpecs.getSpec(AirPodsModel.AIRPODS_PRO_3),
        onConnect: () -> Unit = this.onConnect,
        onDismissed: () -> Unit = {},
        airPodsConnected: Boolean = this.airPodsConnected,
        keepOpen: Boolean = false,
        autoCloseAfterMs: Long? = null
    ) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post {
                show(
                    name, batteries, spec, onConnect, onDismissed,
                    airPodsConnected, keepOpen, autoCloseAfterMs
                )
            }
            return
        }

        this.name = name
        this.batteries = batteries
        this.spec = spec
        this.onConnect = onConnect
        this.onDismissed = onDismissed
        this.keepOpen = keepOpen
        this.autoCloseAfterMs = if (keepOpen) null else autoCloseAfterMs
        this.cardState = ProximityCardState.VISIBLE
        this.airPodsConnected = airPodsConnected

        if (composeView == null) {
            setupComposeView()
        }

        if (composeView?.parent == null) {
            val params = createLayoutParams()
            try {
                lifecycleOwner?.start()
                windowManager.addView(composeView, params)
                composeView?.visibility = View.VISIBLE
            } catch (e: Exception) {
                Log.e("ProximityCardWindow", "Error adding overlay view: $e")
            }
        } else {
            updateWindowParams()
        }

        // Đã kết nối: tự ẩn sau 3 giây. Chưa kết nối: không hẹn
        // giờ, thẻ chỉ ẩn khi người dùng đóng/kết nối hoặc thiết
        // bị đã kết nối. Xem thử trong Cài đặt truyền keepOpen.
        scheduleAutoClose(this.autoCloseAfterMs)
    }

    private fun scheduleAutoClose(delayMs: Long?) {
        cancelAutoClose()
        if (keepOpen || delayMs == null) return
        autoCloseHandler = Handler(Looper.getMainLooper())
        // Tự ẩn không tính là người dùng đóng: không gọi
        // onDismissed để không kích hoạt chống hiện lặp 60 giây.
        autoCloseRunnable = Runnable { close() }
        autoCloseHandler?.postDelayed(autoCloseRunnable!!, delayMs)
    }

    private fun cancelAutoClose() {
        autoCloseRunnable?.let { autoCloseHandler?.removeCallbacks(it) }
        autoCloseRunnable = null
    }

    private fun updateWindowParams() {
        if (composeView?.parent != null) {
            val params = createLayoutParams()
            windowManager.updateViewLayout(composeView, params)
        }
    }

    private fun createLayoutParams(): WindowManager.LayoutParams {
        val windowType = if (context is android.accessibilityservice.AccessibilityService) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        // Cửa sổ phủ toàn màn hình để có nền mờ và chạm ngoài để
        // đóng; kích thước/vị trí thẻ vẫn theo tuỳ chỉnh trong nội dung.
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                // Xem thử trong Cài đặt phải chạm xuyên qua để
                // vẫn kéo được thanh trượt/gạt công tắc phía
                // dưới; thẻ thật vẫn nhận chạm/vuốt bình thường.
                (if (keepOpen) {
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                } else 0) or
                WindowManager.LayoutParams.FLAG_SPLIT_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                // Mờ nền cửa sổ thật: hệ thống làm mờ nội dung
                // phía sau thẻ. Máy tắt cross-window blur thì cờ
                // bị bỏ qua, nền mờ vẽ trong thẻ vẫn là dự phòng.
                WindowManager.LayoutParams.FLAG_BLUR_BEHIND,
            PixelFormat.TRANSPARENT
        ).apply {
            gravity = Gravity.CENTER
            if (android.os.Build.VERSION.SDK_INT >=
                android.os.Build.VERSION_CODES.S
            ) {
                blurBehindRadius =
                    (28 * context.resources.displayMetrics.density).toInt()
            }

            x = 0
            y = 0

            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun setupComposeView() {
        lifecycleOwner = ProxCardLifecycleOwner()

        composeView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setViewTreeLifecycleOwner(lifecycleOwner)
            setViewTreeSavedStateRegistryOwner(lifecycleOwner)
            setViewTreeViewModelStoreOwner(lifecycleOwner)

            setContent {
                val darkTheme = when (currentAppSettings.nightMode) {
                    NightTheme.Dark -> true
                    NightTheme.Light -> false
                    NightTheme.System -> isSystemInDarkTheme()
                }

                PodsTheme(
                    design = Design(
                        system = currentAppSettings.designSystem,
                        colorStyle = currentAppSettings.colorStyle,
                        overrideMaterialColor = currentAppSettings.overrideMaterialColor,
                        contrastLevel = currentAppSettings.contrastLevel,
                        iconStyle = currentAppSettings.iconStyle
                    ),
                    accessibilitySettings = currentAppSettings.accessibilitySettings,
                    fontSettings = currentAppSettings.fontSettings,
                    darkTheme = darkTheme
                ) {
                    ProximityCardContent(
                        name = name,
                        batteries = batteries,
                        settings = currentAppSettings.proximityCardSettings,

                        primaryImageRes = spec.primaryImageRes,
                        caseImageRes = spec.caseImageRes,
                        videoResId = spec.videoResId,

                        cardState = cardState,
                        onConnect = {
                            // Bấm Kết nối là tương tác của người
                            // dùng: huỷ hẹn giờ, thẻ ở lại tới khi
                            // kết nối xong (chuyển thành thẻ đã kết
                            // nối tự ẩn 3 giây) hoặc người dùng đóng.
                            cancelAutoClose()
                            onConnect()
                        },
                        onInteractionStart = {
                            // Đang vuốt/giữ thẻ thì tạm dừng hẹn
                            // giờ, không ẩn giữa thao tác.
                            cancelAutoClose()
                        },
                        onInteractionEnd = {
                            // Thả tay: chỉ thẻ đã kết nối mới đếm
                            // lại 3 giây; thẻ chưa kết nối ở lại.
                            scheduleAutoClose(autoCloseAfterMs)
                        },
                        onDismissed = {
                            cancelAutoClose()
                            onDismissed()
                        },
                        onClosed = {
                            cleanupAndRemoveView()
                        },
                        airPodsConnected = airPodsConnected,
                        previewMode = keepOpen
                    )
                }
            }
        }
    }

    fun close() {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { close() }
            return
        }

        cancelAutoClose()
        cardState = ProximityCardState.CLOSED


    }

    private fun cleanupAndRemoveView() {
        try {
            composeView?.let { view ->
                if (view.parent != null) {
                    windowManager.removeView(view)
                }
            }
            lifecycleOwner?.stop()
        } catch (e: Exception) {
            Log.e("ProximityCardWindow", "Error removing view: $e")
        } finally {
            composeView = null
            lifecycleOwner = null
            cardState = ProximityCardState.CLOSED
        }
    }

}

private class ProxCardLifecycleOwner: LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle
        field = LifecycleRegistry(this)

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    override val viewModelStore: ViewModelStore
        get() = store

    fun start() {
        savedStateRegistryController.performRestore(null)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun stop() {
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}
