package com.vmtt.podsfake

import android.app.Application
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.room3.Room
import io.github.libxposed.service.XposedService
import io.github.libxposed.service.XposedServiceHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import com.vmtt.podsfake.audio.GenericEqEngine
import com.vmtt.podsfake.core.utils.GestureFeedback
import com.vmtt.podsfake.data.LauncherIconSwitcher
import com.vmtt.podsfake.i18n.PodsStrings
import com.vmtt.podsfake.database.PodsDatabase
import com.vmtt.podsfake.presentation.overlays.IslandWindow
import com.vmtt.podsfake.presentation.overlays.ProximityCardWindow
import com.vmtt.podsfake.repository.AppDataRepository
import com.vmtt.podsfake.repository.AppleRepository
import com.vmtt.podsfake.repository.HeartRateRepository
import com.vmtt.podsfake.repository.RecordingRepository
import com.vmtt.podsfake.repository.WidgetConfigRepository
import com.vmtt.podsfake.privileged.PrivilegedPermissionManager
import com.vmtt.podsfake.services.PodsAccessibilityService
import com.vmtt.podsfake.utils.XposedServiceHolder
import com.vmtt.podsfake.utils.PodsDiagnostics
import com.vmtt.podsfake.utils.XposedState

class PodsApplication: Application(), XposedServiceHelper.OnServiceListener, DefaultLifecycleObserver {
    lateinit var database: PodsDatabase
        private set

    val appleRepository by lazy { AppleRepository(database.appleDao()) }
    val appDataRepository by lazy { AppDataRepository(database.appSettingsDao(), database.appStateDao()) }
    val widgetConfigRepository by lazy { WidgetConfigRepository(database.widgetConfigDao()) }

    val recordingRepository by lazy { RecordingRepository(applicationContext) }
    val heartRateRepository by lazy { HeartRateRepository(database.heartRateDao()) }

    val healthConnectClient: HealthConnectClient? by lazy {
        val status = HealthConnectClient.getSdkStatus(this)
        if (status == HealthConnectClient.SDK_AVAILABLE) {
            HealthConnectClient.getOrCreate(this)
        } else {
            null
        }
    }

    lateinit var islandWindow: IslandWindow
        private set

    lateinit var proximityCardWindow: ProximityCardWindow
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        PodsDiagnostics.init(this)
        // Đăng ký nhận phiên hiệu ứng của app nhạc ngay từ đầu để
        // không bỏ lỡ broadcast mở phiên trước khi người dùng mở EQ.
        GenericEqEngine.initialize(this)
        LauncherIconSwitcher.init(this)
        PodsStrings.init(this)
        System.loadLibrary("hiddenapi")

        database = Room.databaseBuilder(
            applicationContext,
            PodsDatabase::class.java,
            "pods.db"
        ).build()

        XposedServiceHelper.registerListener(this)

        runBlocking(Dispatchers.IO) {
            appDataRepository.awaitInitialized()
        }

        islandWindow = IslandWindow(applicationContext, appDataRepository.settings.value)
        proximityCardWindow = ProximityCardWindow(applicationContext, appDataRepository.settings.value)

        scope.launch {
            PodsAccessibilityService.instance.collect {
                Log.d("PodsApplication", "PodsAccessibilityService instance: $it")
                islandWindow.updateContext(it?: applicationContext)
                proximityCardWindow.updateContext(it?: applicationContext)
            }
        }

        scope.launch {
            appDataRepository.settings.collect {
                islandWindow.updateSettings(it)
                proximityCardWindow.updateSettings(it)
            }
        }

        ProcessLifecycleOwner.get().lifecycle.addObserver(this)

        GestureFeedback.init(this)

        super<Application>.onCreate()

    }

    override fun onResume(owner: LifecycleOwner) {
        // Mỗi lần app lên tiền cảnh: nếu còn thiếu quyền hiển thị và
        // công tắc tự cấp đang bật, thử cấp lại bằng root/Shizuku
        // (đã chống lặp: tối đa một lần mỗi 6 giờ, root bị từ chối
        // thì chờ 24 giờ mới thử tự động lại).
        PrivilegedPermissionManager.maybeAutoGrant(applicationContext)
        XposedState.isAvailable = XposedServiceHolder.service != null
        XposedState.bluetoothScopeEnabled = XposedServiceHolder.service?.scope?.contains("com.google.android.bluetooth") == true || XposedServiceHolder.service?.scope?.contains("com.android.bluetooth") == true
    }

    override fun onServiceBind(service: XposedService) {
        XposedServiceHolder.service = service
        XposedState.isAvailable = true
        PodsDiagnostics.log("Module", "Vector service bound")
        XposedState.bluetoothScopeEnabled = XposedServiceHolder.service?.scope?.contains("com.google.android.bluetooth") == true || XposedServiceHolder.service?.scope?.contains("com.android.bluetooth") == true
    }

    override fun onServiceDied(p0: XposedService) {
        XposedServiceHolder.service = null
        XposedState.isAvailable = false
        PodsDiagnostics.log("Module", "Vector service died")
    }
}
