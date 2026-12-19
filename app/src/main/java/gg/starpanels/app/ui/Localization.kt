package gg.starpanels.app.ui

import java.util.Locale

/**
 * Tiny runtime localization layer. English is the source/default language; Italian is selected when
 * the operating system (or this app's system-managed locale) is Italian. The UI source stays in English
 * and every translatable string goes through [t]; the Italian catalogue lives in [ItStrings].
 */
private val isItalian: Boolean
    get() = Locale.getDefault().language.equals("it", ignoreCase = true)

fun t(key: String, vararg args: Any?): String {
    val template = if (isItalian) ItStrings[key] ?: key else key
    return if (args.isEmpty()) template else String.format(Locale.US, template, *args)
}
