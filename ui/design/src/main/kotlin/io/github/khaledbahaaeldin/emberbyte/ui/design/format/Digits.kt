package io.github.khaledbahaaeldin.emberbyte.ui.design.format

import java.util.Locale

private const val ARABIC_ZERO = '٠'

/**
 * [text] as an Arabic phone writes it: ٠-٩ with the Arabic decimal, thousands and percent signs. Every number the app
 * builds itself goes through this; string resources get the same digits from the locale (see `withArabicDigits`).
 * Other languages get [text] back unchanged. Never use it on exported files or on anything read back as data.
 */
fun localDigits(text: String, locale: Locale = Locale.getDefault()): String {
    if (locale.language != "ar") return text
    return buildString(text.length) {
        text.forEachIndexed { i, c ->
            val afterDigit = i > 0 && text[i - 1] in '0'..'9'
            val betweenDigits = afterDigit && i + 1 < text.length && text[i + 1] in '0'..'9'
            append(
                when {
                    c in '0'..'9' -> ARABIC_ZERO + (c - '0')
                    c == '.' && betweenDigits -> '٫'
                    c == ',' && betweenDigits -> '٬'
                    c == '%' && afterDigit -> '٪'
                    else -> c
                },
            )
        }
    }
}

/** Typed or displayed text as plain digits, so it can be parsed. A comma stays a comma: callers already allow for it. */
fun westernDigits(text: String): String = buildString(text.length) {
    text.forEach { c ->
        append(
            when {
                c == '٫' -> '.'
                c == '٬' -> ','
                c.isDigit() -> '0' + Character.digit(c, 10)
                else -> c
            },
        )
    }
}
