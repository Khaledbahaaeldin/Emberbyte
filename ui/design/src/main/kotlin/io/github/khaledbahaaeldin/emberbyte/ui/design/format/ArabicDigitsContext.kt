package io.github.khaledbahaaeldin.emberbyte.ui.design.format

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * This context with `%d` in string resources written in ٠-٩ when the language is Arabic. Android writes 0-9 for most
 * Arabic regions unless the locale asks otherwise. Apply it wherever strings are loaded: screens, widgets, notifications.
 */
fun Context.withArabicDigits(): Context {
    val locales = resources.configuration.locales
    val first = locales[0]
    if (first.language != "ar" || first.getUnicodeLocaleType("nu") == "arab") return this
    val arabic = Locale.Builder().setLocale(first).setUnicodeLocaleKeyword("nu", "arab").build()
    val all = Array(locales.size()) { if (it == 0) arabic else locales[it] }
    return createConfigurationContext(Configuration().apply { setLocales(LocaleList(*all)) })
}
