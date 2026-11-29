package dev.clipy.nutnut

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

fun Context.withTraditionalChinese(): Context {
    val locale = Locale.forLanguageTag("zh-Hant-TW")
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return createConfigurationContext(config)
}
