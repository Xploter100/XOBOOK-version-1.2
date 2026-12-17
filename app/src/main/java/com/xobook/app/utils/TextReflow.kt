package com.xobook.app.utils

/** Convierte las líneas duras del PDF en párrafos que se acomodan a la pantalla. */
object TextReflow {
    private val hyphen = Regex("-\\n(?=\\p{Ll})")
    private val softBreak = Regex("(?<![.!?:;\"”»)\\n])\\n(?!\\n)")
    private val spaces = Regex("[ \\t]{2,}")
    private val blankRuns = Regex("\\n{3,}")

    fun reflow(raw: String): String {
        var t = raw.replace("\r", "")
        t = t.replace(hyphen, "")
        t = t.replace(softBreak, " ")
        t = t.replace(spaces, " ")
        t = t.replace(blankRuns, "\n\n")
        return t.trim()
    }
}
