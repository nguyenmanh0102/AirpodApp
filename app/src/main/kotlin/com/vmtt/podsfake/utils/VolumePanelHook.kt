package com.vmtt.podsfake.utils
import com.vmtt.podsfake.i18n.tr

import com.vmtt.podsfake.R

import android.app.Application
import android.app.Dialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface
import java.lang.reflect.Method

/**
 * Integrated into the Pods app APK (formerly the separate pods-volume-module).
 * Injects an AirPods listening-mode row (Tắt / Xuyên âm / Thích ứng / Chống ồn)
 * into the system volume panel. Tapping a button broadcasts
 * [ACTION_SET_LISTENING_MODE] to the Pods app, which forwards the command to
 * the connected AirPods over AACP.
 *
 * Hook strategy (ColorOS SystemUI internals are not public, so this is
 * layered and defensive):
 *  1. Known AOSP volume dialog class `VolumeDialogImpl` show/init methods.
 *  2. Fallback: `Dialog.show()` — if the dialog's view tree contains a
 *     SeekBar and looks like a volume panel, inject the row there.
 * Every step is wrapped in try/catch and logged under [TAG] so a Vector log
 * shows exactly which path fired on the device.
 */
class VolumePanelHook : XposedModule() {

    companion object {
        private const val TAG = "PodsVolume"
        private const val TARGET = "com.android.systemui"
        private const val PODS_PACKAGE = "com.vmtt.podsfake"
        private const val ACTION_SET_LISTENING_MODE =
            "com.vmtt.podsfake.SET_LISTENING_MODE"
        private const val EXTRA_MODE = "mode"
        private const val ASSIST_TAG = "PodsAssistant"
        private const val ACTION_LAUNCH_ASSISTANT =
            "com.vmtt.podsfake.LAUNCH_ASSISTANT"
        private const val ROW_TAG = "pods_volume_row"

        // Label resource -> mode extra understood by Pods' receiver.
        // Resolved at injection time with the host context so the
        // labels follow the app language chosen at that moment.
        private val MODES = listOf(
            R.string.ui_e149b2f3ed to "off",
            R.string.ui_5041cc9b46 to "transparency",
            R.string.ui_addcd1e61e to "adaptive",
            R.string.ui_2d659eeb2d to "anc",
        )

        private val VOLUME_DIALOG_CLASSES = listOf(
            "com.android.systemui.volume.VolumeDialogImpl",
            // Actual class on ColorOS (Vector log 2026-12-27: VRI[OplusVolumeDialogImpl],
            // com.oplus.systemui.volume.OplusVolumeDialogImpl.dismissH).
            "com.oplus.systemui.volume.OplusVolumeDialogImpl",
            "com.oplus.systemui.volume.VolumeDialogImpl",
            "com.coloros.systemui.volume.VolumeDialogImpl",
            "com.android.systemui.volume.VolumeDialog",
        )
    }

    @Volatile
    private var installed = false

    @Volatile
    private var assistantReceiverRegistered = false

    override fun onPackageLoaded(param: XposedModuleInterface.PackageLoadedParam) {
        if (param.packageName != TARGET) return
        log(Log.INFO, TAG, "onPackageLoaded $TARGET")
        install(param.defaultClassLoader)
    }

    override fun onPackageReady(param: XposedModuleInterface.PackageReadyParam) {
        if (param.packageName != TARGET) return
        log(Log.INFO, TAG, "onPackageReady $TARGET")
        install(param.classLoader)
    }

    private fun install(cl: ClassLoader) {
        if (installed) return
        installed = true

        installAssistantReceiver()

        var hookedDialogClass = false
        for (className in VOLUME_DIALOG_CLASSES) {
            try {
                val cls = Class.forName(className, false, cl)
                var count = 0
                for (method in cls.declaredMethods) {
                    if (method.name in setOf("showH", "initDialogH", "show", "initDialog")) {
                        hook(method).intercept { chain ->
                            val result = chain.proceed()
                            try {
                                injectIntoVolumeDialog(chain.thisObject)
                            } catch (t: Throwable) {
                                log(Log.WARN, TAG, "inject failed in ${method.name}", t)
                            }
                            result
                        }
                        count++
                    }
                }
                if (count > 0) {
                    hookedDialogClass = true
                    log(Log.INFO, TAG, "hooked $count methods in $className")
                }
            } catch (t: Throwable) {
                log(Log.INFO, TAG, "volume dialog class not found: $className")
            }
        }
        if (!hookedDialogClass) {
            log(Log.WARN, TAG, "no known volume dialog class; relying on Dialog.show fallback")
        }

        // Generic fallback: any dialog that contains a SeekBar is very likely
        // the volume panel on ColorOS.
        try {
            val show: Method = Dialog::class.java.getDeclaredMethod("show")
            hook(show).intercept { chain ->
                val result = chain.proceed()
                try {
                    val dialog = chain.thisObject as? Dialog
                    val decor = dialog?.window?.decorView
                    if (dialog != null && decor != null) {
                        decor.post {
                            try {
                                if (containsSeekBar(decor)) {
                                    injectRow(dialog.context, decor)
                                }
                            } catch (t: Throwable) {
                                log(Log.WARN, TAG, "fallback inject failed", t)
                            }
                        }
                    }
                } catch (t: Throwable) {
                    log(Log.WARN, TAG, "Dialog.show hook failed", t)
                }
                result
            }
            log(Log.INFO, TAG, "hooked Dialog.show fallback")
        } catch (t: Throwable) {
            log(Log.WARN, TAG, "failed to hook Dialog.show", t)
        }
    }

    /** Find the dialog held by a VolumeDialogImpl-like object and inject. */
    private fun injectIntoVolumeDialog(owner: Any?) {
        if (owner == null) return
        var dialog: Dialog? = null
        var cls: Class<*>? = owner.javaClass
        while (cls != null && dialog == null) {
            for (field in cls.declaredFields) {
                if (Dialog::class.java.isAssignableFrom(field.type)) {
                    try {
                        field.isAccessible = true
                        dialog = field.get(owner) as? Dialog
                        if (dialog != null) break
                    } catch (_: Throwable) {
                    }
                }
            }
            cls = cls.superclass
        }
        val decor = dialog?.window?.decorView
        if (decor != null && dialog != null) {
            decor.post {
                try {
                    injectRow(dialog.context, decor)
                } catch (t: Throwable) {
                    log(Log.WARN, TAG, "injectRow failed", t)
                }
            }
            return
        }
        // ColorOS OplusVolumeDialogImpl may hold its panel as a plain View
        // instead of a Dialog. Fall back to any View field whose tree
        // contains a SeekBar.
        var viewCls: Class<*>? = owner.javaClass
        while (viewCls != null) {
            for (field in viewCls.declaredFields) {
                if (View::class.java.isAssignableFrom(field.type)) {
                    try {
                        field.isAccessible = true
                        val view = field.get(owner) as? View ?: continue
                        if (containsSeekBar(view)) {
                            view.post {
                                try {
                                    injectRow(view.context, view)
                                } catch (t: Throwable) {
                                    log(Log.WARN, TAG, "injectRow(view) failed", t)
                                }
                            }
                            return
                        }
                    } catch (_: Throwable) {
                    }
                }
            }
            viewCls = viewCls.superclass
        }
        log(Log.WARN, TAG, "volume dialog decor/view not found on ${owner.javaClass.name}")
    }

    private fun containsSeekBar(view: View): Boolean {
        if (view is SeekBar) return true
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                if (containsSeekBar(view.getChildAt(i))) return true
            }
        }
        return false
    }

    private fun findContentRoot(decor: View): ViewGroup? {
        // Prefer android.R.id.content, otherwise the decor itself.
        val content = decor.findViewById<View>(android.R.id.content)
        if (content is ViewGroup) {
            // If content wraps a single LinearLayout, inject into that.
            if (content.childCount == 1 && content.getChildAt(0) is LinearLayout) {
                return content.getChildAt(0) as ViewGroup
            }
            return content
        }
        return decor as? ViewGroup
    }

    private fun injectRow(context: Context, decor: View) {
        if (decor.findViewWithTag<View>(ROW_TAG) != null) return
        val root = findContentRoot(decor) ?: run {
            log(Log.WARN, TAG, "no content root for injection")
            return
        }
        val density = context.resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()

        val row = LinearLayout(context).apply {
            tag = ROW_TAG
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }

        for ((labelRes, mode) in MODES) {
            val button = TextView(context).apply {
                text = tr(context, labelRes)
                textSize = 13f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(dp(6), dp(8), dp(6), dp(8))
                background = GradientDrawable().apply {
                    cornerRadius = dp(16).toFloat()
                    setColor(0xFF2C2C2E.toInt())
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    sendMode(context, mode)
                    // Brief visual feedback.
                    (background as? GradientDrawable)?.setColor(0xFF0A84FF.toInt())
                    postDelayed({
                        (background as? GradientDrawable)?.setColor(0xFF2C2C2E.toInt())
                    }, 600)
                }
            }
            val params = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f,
            ).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            }
            row.addView(button, params)
        }

        root.addView(
            row,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            ),
        )
        log(Log.INFO, TAG, "injected listening-mode row into volume panel")
    }

    /**
     * Assistant launch relay: the Pods app process cannot start the
     * assistant activity from the background on ColorOS (BAL_BLOCK for
     * both direct launches and PendingIntent sender opt-in; the creator
     * opt-in is API 37+). SystemUI is exempt from BAL restrictions, so
     * the app broadcasts [ACTION_LAUNCH_ASSISTANT] and this hook, running
     * inside SystemUI, starts the assistant from here.
     */
    private fun installAssistantReceiver() {
        // Try the already-created Application first, then hook attach() so
        // registration also happens when the module loads early.
        try {
            val activityThread = Class.forName("android.app.ActivityThread")
            val app = activityThread.getMethod("currentApplication").invoke(null)
            if (app is Context) registerAssistantReceiver(app)
        } catch (t: Throwable) {
            log(Log.INFO, TAG, "currentApplication unavailable yet: ${t.message}")
        }
        try {
            val attach = Application::class.java.getDeclaredMethod(
                "attach", Context::class.java
            )
            hook(attach).intercept { chain ->
                val result = chain.proceed()
                try {
                    (chain.thisObject as? Context)?.let { registerAssistantReceiver(it) }
                } catch (t: Throwable) {
                    log(Log.WARN, ASSIST_TAG, "register in attach failed", t)
                }
                result
            }
            log(Log.INFO, ASSIST_TAG, "hooked Application.attach for assistant relay")
        } catch (t: Throwable) {
            log(Log.WARN, ASSIST_TAG, "failed to hook Application.attach", t)
        }
    }

    private fun registerAssistantReceiver(context: Context) {
        if (assistantReceiverRegistered) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                if (intent.action != ACTION_LAUNCH_ASSISTANT) return
                Log.i(ASSIST_TAG, "SystemUI hook received LAUNCH_ASSISTANT")
                log(Log.INFO, ASSIST_TAG, "SystemUI hook received LAUNCH_ASSISTANT")
                for (action in listOf(Intent.ACTION_VOICE_COMMAND, Intent.ACTION_ASSIST)) {
                    try {
                        ctx.startActivity(
                            Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                        Log.i(ASSIST_TAG, "assistant launched from SystemUI via $action")
                        log(Log.INFO, ASSIST_TAG, "assistant launched from SystemUI via $action")
                        return
                    } catch (t: Throwable) {
                        Log.w(ASSIST_TAG, "SystemUI launch failed via $action", t)
                        log(Log.WARN, ASSIST_TAG, "SystemUI launch failed via $action", t)
                    }
                }
            }
        }
        try {
            context.registerReceiver(
                receiver,
                IntentFilter(ACTION_LAUNCH_ASSISTANT),
                Context.RECEIVER_EXPORTED
            )
            assistantReceiverRegistered = true
            Log.i(ASSIST_TAG, "assistant relay receiver registered in SystemUI")
            log(Log.INFO, ASSIST_TAG, "assistant relay receiver registered in SystemUI")
        } catch (t: Throwable) {
            log(Log.WARN, ASSIST_TAG, "failed to register assistant receiver", t)
        }
    }

    private fun sendMode(context: Context, mode: String) {
        try {
            val intent = Intent(ACTION_SET_LISTENING_MODE).apply {
                setPackage(PODS_PACKAGE)
                putExtra(EXTRA_MODE, mode)
            }
            context.sendBroadcast(intent)
            log(Log.INFO, TAG, "sent listening mode: $mode")
        } catch (t: Throwable) {
            log(Log.WARN, TAG, "failed to send listening mode $mode", t)
        }
    }
}
