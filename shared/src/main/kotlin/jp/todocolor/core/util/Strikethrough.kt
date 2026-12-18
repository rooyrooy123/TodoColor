package jp.todocolor.core.util

private const val COMBINING_LONG_STROKE = '̶'

/**
 * Calendar event titles can't be styled, so a combining overlay after each character fakes a
 * strikethrough. Whitespace is left alone so the line doesn't run across gaps.
 */
fun String.strikethrough(): String = buildString(length * 2) {
    var i = 0
    while (i < this@strikethrough.length) {
        val cp = this@strikethrough.codePointAt(i)
        appendCodePoint(cp)
        if (!Character.isWhitespace(cp)) append(COMBINING_LONG_STROKE)
        i += Character.charCount(cp)
    }
}
