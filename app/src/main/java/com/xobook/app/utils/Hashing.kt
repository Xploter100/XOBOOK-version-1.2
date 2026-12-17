package com.xobook.app.utils

import java.security.MessageDigest

object Hashing {
    private fun hex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    fun sha256(text: String): String =
        hex(MessageDigest.getInstance("SHA-256").digest(text.toByteArray()))

    /** Clave corta y segura para usar en nombres de archivo. */
    fun shortKey(text: String): String = sha256(text).take(16)
}
