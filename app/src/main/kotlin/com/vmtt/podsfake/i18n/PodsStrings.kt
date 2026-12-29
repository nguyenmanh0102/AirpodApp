package com.vmtt.podsfake.i18n

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Điểm truy cập chuỗi tài nguyên dùng chung cho Compose, service,
 * thông báo và cả mã chạy trong tiến trình khác (hook SystemUI/
 * Bluetooth, UserService của Shizuku). Trong tiến trình của app,
 * context là application context; trong tiến trình khác, context
 * của gói Pods được tạo từ host context để đọc đúng tài nguyên và
 * ngôn ngữ riêng của app. Không đọc được thì trả chuỗi rỗng thay
 * vì làm sập hook.
 */
object PodsStrings {
    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var packageContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** Locale hiệu lực của app để định dạng số/ngày/giờ. */
    fun locale(): Locale =
        appContext?.resources?.configuration?.locales?.get(0) ?: Locale.getDefault()

    fun get(context: Context?, @StringRes resId: Int, args: Array<out Any?>): String {
        val ctx = resolveContext(context) ?: return ""
        return try {
            @Suppress("UNCHECKED_CAST")
            ctx.getString(resId, *(args as Array<Any>))
        } catch (_: Throwable) {
            try {
                ctx.getString(resId)
            } catch (_: Throwable) {
                ""
            }
        }
    }

    private fun resolveContext(context: Context?): Context? {
        val base = context ?: appContext ?: currentApplication()
        if (base == null) return null
        if (base.packageName == PODS_PACKAGE) return base
        packageContext?.let { return it }
        return try {
            base.createPackageContext(PODS_PACKAGE, Context.CONTEXT_IGNORE_SECURITY)
                .also { packageContext = it }
        } catch (_: Throwable) {
            null
        }
    }

    private fun currentApplication(): Context? = try {
        val activityThread = Class.forName("android.app.ActivityThread")
        activityThread.getMethod("currentApplication").invoke(null) as? Context
    } catch (_: Throwable) {
        null
    }

    private const val PODS_PACKAGE = "com.vmtt.podsfake"
}

/** Đọc chuỗi tài nguyên theo ngôn ngữ đang chọn của Pods. */
fun tr(@StringRes resId: Int, vararg args: Any?): String =
    PodsStrings.get(null, resId, args)

/** Đọc chuỗi tài nguyên bằng host context (hook trong SystemUI/Bluetooth). */
fun tr(context: Context?, @StringRes resId: Int, vararg args: Any?): String =
    PodsStrings.get(context, resId, args)

/** Một ngôn ngữ giao diện Pods hỗ trợ; tag rỗng nghĩa là theo hệ thống. */
data class PodsLanguage(val tag: String, val nativeName: String)

object PodsLanguageManager {
    /** Theo hệ thống + mọi ngôn ngữ có bộ chuỗi đầy đủ trong app. */
    val languages: List<PodsLanguage> = listOf(
        PodsLanguage("", ""),
        PodsLanguage("en", "English"),
        PodsLanguage("vi", "Tiếng Việt"),
        PodsLanguage("ja", "日本語"),
        PodsLanguage("ko", "한국어"),
        PodsLanguage("zh-CN", "简体中文"),
        PodsLanguage("zh-TW", "繁體中文"),
        PodsLanguage("fr", "Français"),
        PodsLanguage("de", "Deutsch"),
        PodsLanguage("es", "Español"),
        PodsLanguage("pt", "Português"),
        PodsLanguage("it", "Italiano"),
        PodsLanguage("ru", "Русский"),
        PodsLanguage("ar", "العربية"),
        PodsLanguage("hi", "हिन्दी"),
        PodsLanguage("th", "ไทย"),
        PodsLanguage("id", "Bahasa Indonesia"),
        PodsLanguage("ms", "Bahasa Melayu"),
        PodsLanguage("fil", "Filipino"),
        PodsLanguage("nl", "Nederlands"),
        PodsLanguage("pl", "Polski"),
        PodsLanguage("tr", "Türkçe"),
        PodsLanguage("uk", "Українська"),
        PodsLanguage("sv", "Svenska"),
        PodsLanguage("da", "Dansk"),
        PodsLanguage("nb", "Norsk bokmål"),
        PodsLanguage("fi", "Suomi"),
        PodsLanguage("cs", "Čeština"),
        PodsLanguage("el", "Ελληνικά"),
        PodsLanguage("he", "עברית"),
        PodsLanguage("fa", "فارسی"),
        PodsLanguage("ur", "اردو"),
        PodsLanguage("bn", "বাংলা"),
        PodsLanguage("ta", "தமிழ்"),
        PodsLanguage("te", "తెలుగు"),
        PodsLanguage("af", "Afrikaans"),
        PodsLanguage("am", "አማርኛ"),
        PodsLanguage("az", "Azərbaycan dili"),
        PodsLanguage("be", "Беларуская"),
        PodsLanguage("bg", "Български"),
        PodsLanguage("bs", "Bosanski"),
        PodsLanguage("ca", "Català"),
        PodsLanguage("et", "Eesti"),
        PodsLanguage("eu", "Euskara"),
        PodsLanguage("gl", "Galego"),
        PodsLanguage("gu", "ગુજરાતી"),
        PodsLanguage("hr", "Hrvatski"),
        PodsLanguage("hu", "Magyar"),
        PodsLanguage("hy", "Հայերեն"),
        PodsLanguage("is", "Íslenska"),
        PodsLanguage("ka", "ქართული"),
        PodsLanguage("kk", "Қазақша"),
        PodsLanguage("km", "ខ្មែរ"),
        PodsLanguage("kn", "ಕನ್ನಡ"),
        PodsLanguage("lt", "Lietuvių"),
        PodsLanguage("lv", "Latviešu"),
        PodsLanguage("mk", "Македонски"),
        PodsLanguage("ml", "മലയാളം"),
        PodsLanguage("mr", "मराठी"),
        PodsLanguage("my", "မြန်မာ"),
        PodsLanguage("ne", "नेपाली"),
        PodsLanguage("pa", "ਪੰਜਾਬੀ"),
        PodsLanguage("ro", "Română"),
        PodsLanguage("sk", "Slovenčina"),
        PodsLanguage("sl", "Slovenščina"),
        PodsLanguage("sq", "Shqip"),
        PodsLanguage("sr", "Српски"),
        PodsLanguage("sw", "Kiswahili"),
        PodsLanguage("uz", "Oʻzbek"),
        PodsLanguage("zu", "isiZulu"),
    )

    /** Tag ngôn ngữ riêng của app; rỗng = theo hệ thống. */
    fun currentTag(context: Context): String {
        val manager = context.getSystemService(LocaleManager::class.java)
        val locales = manager?.applicationLocales
        return if (locales == null || locales.isEmpty) "" else locales[0].toLanguageTag()
    }

    /**
     * Đặt ngôn ngữ riêng của app qua LocaleManager của Android
     * (minSdk 33): hệ thống lưu lựa chọn, hiện trong Cài đặt hệ
     * thống và tự tạo lại giao diện; RTL được áp dụng theo locale.
     */
    fun setLanguage(context: Context, tag: String) {
        val manager = context.getSystemService(LocaleManager::class.java) ?: return
        manager.applicationLocales = if (tag.isBlank()) {
            LocaleList.getEmptyLocaleList()
        } else {
            LocaleList.forLanguageTags(tag)
        }
    }

    /** Locale hiệu lực hiện tại để định dạng số/ngày/giờ. */
    fun currentLocale(context: Context): Locale {
        val tag = currentTag(context)
        return if (tag.isBlank()) {
            context.resources.configuration.locales[0] ?: Locale.getDefault()
        } else {
            Locale.forLanguageTag(tag)
        }
    }

    fun isRtl(locale: Locale): Boolean =
        TextDirectionHeuristicsCompat.isRtl(locale)

    private object TextDirectionHeuristicsCompat {
        fun isRtl(locale: Locale): Boolean {
            val direction = Character.getDirectionality(locale.displayName.firstOrNull() ?: 'a')
            return direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT ||
                direction == Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC ||
                locale.language in setOf("ar", "he", "fa", "ur", "ps", "ku", "ug", "yi")
        }
    }

    /** Context đã áp locale riêng của app, cho overlay/service. */
    fun localizedContext(context: Context): Context {
        val tag = currentTag(context)
        if (tag.isBlank()) return context
        val config = Configuration(context.resources.configuration)
        config.setLocale(Locale.forLanguageTag(tag))
        config.setLayoutDirection(Locale.forLanguageTag(tag))
        return context.createConfigurationContext(config)
    }
}
