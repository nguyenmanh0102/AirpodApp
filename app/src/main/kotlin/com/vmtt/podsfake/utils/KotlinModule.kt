package com.vmtt.podsfake.utils
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.annotation.SuppressLint
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.ImageView
import androidx.core.net.toUri
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageLoadedParam

private const val TAG = "PodsHook"

@SuppressLint("DiscouragedApi", "PrivateApi")
class KotlinModule: XposedModule() {
    private var codecReceiverRegistered = false
    override fun onModuleLoaded(param: ModuleLoadedParam) {
        log(Log.INFO, TAG, "module initialized at :: ${param.processName}")
        log(Log.INFO, TAG, "framework: $frameworkName($frameworkVersionCode) API $apiVersion")
    }

    @SuppressLint("UnsafeDynamicallyLoadedCode")
    override fun onPackageLoaded(param: PackageLoadedParam) {
        log(Log.INFO, TAG, "onPackageLoaded :: ${param.packageName}")

        if (param.packageName == "com.google.android.bluetooth" || param.packageName == "com.android.bluetooth") {
            log(Log.INFO, TAG, "Bluetooth app detected, hooking l2c_fcr_chk_chan_modes")
            installCodecReceiver()
            try {
                if (param.isFirstPackage) {
                    val abi = android.os.Build.SUPPORTED_ABIS.first()
                    val soName = "libfluoride_hooks.so"

                    val candidates = buildList {
                        add("${moduleApplicationInfo.sourceDir}!/lib/$abi/$soName")

                        moduleApplicationInfo.splitSourceDirs?.forEach { split ->
                            add("$split!/lib/$abi/$soName")
                        }
                    }

                    var loaded = false

                    for (path in candidates) {
                        try {
                            log(Log.INFO, TAG, "Trying to load native lib from $path")
                            System.load(path)
                            log(Log.INFO, TAG, "Loaded native lib from $path")
                            loaded = true
                            break
                        } catch (e: Throwable) {
                            log(Log.WARN, TAG, "Failed to load from $path: ${e.message}")
                        }
                    }

                    if (!loaded) {
                        log(Log.ERROR, TAG, "Could not load $soName from base or splits")
                        return
                    }

                    val remotePrefValue = getRemotePreferences("com.vmtt.podsfake").getBoolean("vendor_id_hook", false)
                    log(Log.INFO, TAG, "sdp hook enabled (remote pref): $remotePrefValue")
                    NativeBridge.setSdpHook(remotePrefValue)
                    log(Log.INFO, TAG, "Native library loaded successfully")
                }
            } catch (e: Exception) {
                log(Log.ERROR, TAG, "Failed to load native library: ${e.message}")
            }
        }

        if (param.packageName == "com.google.android.settings") {
            hookSettingsController(param, "com.google.android.settings.bluetooth.AdvancedBluetoothDetailsHeaderController")
        }

        if (param.packageName == "com.android.settings") {
            hookSettingsController(param, "com.android.settings.bluetooth.AdvancedBluetoothDetailsHeaderController")
        }
    }

    /**
     * Chất lượng âm thanh: app nhờ module trong tiến trình Bluetooth
     * đọc codec A2DP đang phát và đặt ưu tiên AAC (API ẩn, cần quyền
     * hệ thống của tiến trình Bluetooth). AirPods chỉ nhận AAC/SBC
     * nên đây là trần thật; không ép bitrate/tần số vượt đàm phán.
     */
    private fun installCodecReceiver() {
        try {
            val activityThread = Class.forName("android.app.ActivityThread")
            val app = activityThread.getMethod("currentApplication").invoke(null)
            if (app is Context) registerCodecReceiver(app)
        } catch (t: Throwable) {
            log(Log.INFO, AudioCodecQuality.TAG, "currentApplication unavailable yet: ${t.message}")
        }
        try {
            val attach = Application::class.java.getDeclaredMethod(
                "attach", Context::class.java
            )
            hook(attach).intercept { chain ->
                val result = chain.proceed()
                try {
                    (chain.thisObject as? Context)?.let { registerCodecReceiver(it) }
                } catch (t: Throwable) {
                    log(Log.WARN, AudioCodecQuality.TAG, "register in attach failed", t)
                }
                result
            }
            log(Log.INFO, AudioCodecQuality.TAG, "hooked Application.attach for codec relay")
        } catch (t: Throwable) {
            log(Log.WARN, AudioCodecQuality.TAG, "failed to hook Application.attach", t)
        }
    }

    private fun registerCodecReceiver(context: Context) {
        if (codecReceiverRegistered) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val mac = intent.getStringExtra(AudioCodecQuality.EXTRA_MAC)
                when (intent.action) {
                    AudioCodecQuality.ACTION_QUERY_CODEC -> {
                        Log.i(AudioCodecQuality.TAG, "module received QUERY_CODEC mac=$mac")
                        log(Log.INFO, AudioCodecQuality.TAG, "module received QUERY_CODEC mac=$mac")
                        AudioCodecQuality.withA2dpProxy(ctx) { a2dp ->
                            val codec = a2dp?.let {
                                AudioCodecQuality.readCodecFromProxy(it, mac)
                            }
                            log(
                                Log.INFO, AudioCodecQuality.TAG,
                                "query result: ${codec?.codecName ?: "unreadable"}"
                            )
                            AudioCodecQuality.sendResult(
                                ctx, AudioCodecQuality.OP_QUERY, codec,
                                success = codec?.readable == true,
                                message = if (codec?.readable == true) "" else
                                    tr(R.string.ui_3ec9f2af22)
                            )
                        }
                    }
                    AudioCodecQuality.ACTION_SET_AAC_PRIORITY -> {
                        Log.i(AudioCodecQuality.TAG, "module received SET_AAC_PRIORITY mac=$mac")
                        log(Log.INFO, AudioCodecQuality.TAG, "module received SET_AAC_PRIORITY mac=$mac")
                        AudioCodecQuality.withA2dpProxy(ctx) { a2dp ->
                            if (a2dp == null) {
                                AudioCodecQuality.sendResult(
                                    ctx, AudioCodecQuality.OP_SET_AAC, null,
                                    success = false,
                                    message = tr(R.string.ui_213efc6b21)
                                )
                                return@withA2dpProxy
                            }
                            val (ok, message) = AudioCodecQuality.setAacPriority(a2dp, mac)
                            log(Log.INFO, AudioCodecQuality.TAG, "set AAC priority ok=$ok: $message")
                            // Chờ đàm phán lại rồi đọc codec thật để báo về app.
                            AudioCodecQuality.postDelayed(1800) {
                                AudioCodecQuality.withA2dpProxy(ctx) { proxy ->
                                    val codec = proxy?.let {
                                        AudioCodecQuality.readCodecFromProxy(it, mac)
                                    }
                                    log(
                                        Log.INFO, AudioCodecQuality.TAG,
                                        "codec after AAC priority: ${codec?.codecName ?: "unreadable"}"
                                    )
                                    AudioCodecQuality.sendResult(
                                        ctx, AudioCodecQuality.OP_SET_AAC, codec,
                                        success = ok && codec?.isAac == true,
                                        message = when {
                                            !ok -> message
                                            codec?.isAac == true ->
                                                tr(R.string.ui_46579103f7)
                                            codec?.isSbc == true ->
                                                tr(R.string.ui_67805778b5)
                                            else ->
                                                tr(R.string.ui_9a4b4b6de6)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            context.registerReceiver(
                receiver,
                IntentFilter().apply {
                    addAction(AudioCodecQuality.ACTION_QUERY_CODEC)
                    addAction(AudioCodecQuality.ACTION_SET_AAC_PRIORITY)
                },
                Context.RECEIVER_EXPORTED
            )
            codecReceiverRegistered = true
            Log.i(AudioCodecQuality.TAG, "codec relay receiver registered in Bluetooth process")
            log(Log.INFO, AudioCodecQuality.TAG, "codec relay receiver registered in Bluetooth process")
        } catch (t: Throwable) {
            log(Log.WARN, AudioCodecQuality.TAG, "failed to register codec receiver", t)
        }
    }

    private fun hookSettingsController(param: PackageLoadedParam, className: String) {
        log(Log.INFO, TAG, "Settings app detected, hooking Bluetooth icon handling")
        try {
            val headerControllerClass = Class.forName(className, false, param.defaultClassLoader)
            val updateIconMethod = headerControllerClass.getDeclaredMethod(
                "updateIcon",
                ImageView::class.java,
                String::class.java
            )

            hook(updateIconMethod).intercept { chain ->
                try {
                    log(Log.INFO, TAG, "Bluetooth icon hook called with args: ${chain.args.joinToString(", ")}")
                    val imageView = chain.args[0] as? ImageView
                    val iconUri = chain.args[1] as? String

                    if (imageView == null || iconUri == null) {
                        return@intercept chain.proceed()
                    }

                    val uri = iconUri.toUri()
                    if (!uri.toString().startsWith("android.resource://com.vmtt.podsfake")) {
                        return@intercept chain.proceed()
                    }

                    log(Log.INFO, TAG, "Handling AirPods icon URI: $uri")

                    Handler(Looper.getMainLooper()).post {
                        try {
                            val context = imageView.context
                            val packageName = uri.authority ?: return@post
                            val packageContext = context.createPackageContext(
                                packageName,
                                Context.CONTEXT_IGNORE_SECURITY
                            )

                            val resPath = uri.pathSegments
                            if (resPath.size >= 2 && resPath[0] == "drawable") {
                                val resourceName = resPath[1]
                                val resourceId = packageContext.resources.getIdentifier(
                                    resourceName, "drawable", packageName
                                )

                                if (resourceId != 0) {
                                    val drawable = packageContext.resources.getDrawable(
                                        resourceId, packageContext.theme
                                    )
                                    imageView.setImageDrawable(drawable)
                                    imageView.alpha = 1.0f
                                    log(Log.INFO, TAG, "Successfully loaded icon from resource: $resourceName")
                                } else {
                                    log(Log.ERROR, TAG, "Resource not found: $resourceName")
                                }
                            }
                        } catch (e: Exception) {
                            log(Log.ERROR, TAG, "Error loading resource from URI $uri: ${e.message}")
                        }
                    }
                    null
                } catch (e: Exception) {
                    log(Log.ERROR, TAG, "Error in Bluetooth icon hook: ${e.message}")
                    chain.proceed()
                }
            }

            log(Log.INFO, TAG, "Successfully hooked updateIcon method in Bluetooth settings")
        } catch (e: Exception) {
            log(Log.ERROR, TAG, "Failed to hook Bluetooth icon handler: ${e.message}")
        }
    }
}


object NativeBridge {
    external fun setSdpHook(enabled: Boolean)
}
