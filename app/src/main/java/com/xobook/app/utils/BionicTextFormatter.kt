package com.xobook.app.utils

import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.StyleSpan

object BionicTextFormatter {
    fun format(text: String, boldCount: Int = 2): SpannableStringBuilder {
        val builder = SpannableStringBuilder()
        var cursor = 0
        val regex = Regex("\\S+")

        regex.findAll(text).forEach { match ->
            val wordStart = match.range.first
            val wordEnd = match.range.last + 1
            val word = match.value

            if (wordStart > cursor) {
                builder.append(text.substring(cursor, wordStart))
            }

            val boldLen = boldCount.coerceIn(1, 3).coerceAtMost(word.length)
            val startIdx = builder.length
            builder.append(word)
            builder.setSpan(
                StyleSpan(Typeface.BOLD),
                startIdx,
                startIdx + boldLen,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            cursor = wordEnd
        }

        if (cursor < text.length) {
            builder.append(text.substring(cursor))
        }
        return builder
    }
}
