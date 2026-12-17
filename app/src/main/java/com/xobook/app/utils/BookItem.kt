package com.xobook.app.utils

import android.net.Uri

data class BookItem(
    val uri: Uri,
    val name: String,
    val size: Long,
    val lastModified: Long
) {
    val title: String
        get() = name.removeSuffix(".pdf").removeSuffix(".PDF").replace('_', ' ').trim()
}
