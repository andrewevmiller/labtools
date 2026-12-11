package com.example.cellaliquot.shell

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

private const val BOM = "\uFEFF"

/** Authority of the FileProvider declared in the manifest. */
fun fileProviderAuthority(context: Context): String = "${context.packageName}.fileprovider"

/**
 * Writes [content] to a file in the app's cache and opens the share sheet for
 * it. A leading byte-order mark is added for CSV so spreadsheets read µ and –
 * as UTF-8. Returns the file, so tests can read it back.
 */
fun shareFile(context: Context, fileName: String, mime: String, content: String, subject: String? = null): File {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, fileName)
    val bom = if (mime == "text/csv") BOM else ""
    file.writeText(bom + content, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, fileProviderAuthority(context), file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        if (subject != null) putExtra(Intent.EXTRA_SUBJECT, subject)
        clipData = ClipData.newRawUri(fileName, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, "Export log")
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        // Nothing can receive it.
    }
    return file
}

/** Opens the share sheet with [text] as plain text. */
fun shareText(context: Context, text: String, subject: String? = null) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        if (subject != null) putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    val chooser = Intent.createChooser(send, "Export log")
    if (context !is Activity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    try {
        context.startActivity(chooser)
    } catch (_: ActivityNotFoundException) {
        // Nothing can receive it.
    }
}
