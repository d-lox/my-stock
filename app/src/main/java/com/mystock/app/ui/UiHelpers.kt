package com.mystock.app.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object UiHelpers {
    fun shareText(context: Context, subject: String, text: String): Boolean {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    return runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(com.mystock.app.R.string.share_via)))
        true
    }.getOrDefault(false)
}

    fun shareFile(context: Context, file: File, mimeType: String): Boolean {
    val uri = FileProvider.getUriForFile(context, "com.mystock.app.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(com.mystock.app.R.string.share_via)))
        true
    }.getOrDefault(false)
}
}
