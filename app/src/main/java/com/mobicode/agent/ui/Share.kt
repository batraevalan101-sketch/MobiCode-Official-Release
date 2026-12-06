package com.mobicode.agent.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

/** Writes [content] to cache/exports and opens the system share sheet (works for large chats, unlike EXTRA_TEXT). */
fun shareFile(ctx: Context, fileName: String, mime: String, content: String) {
    val safe = fileName.replace(Regex("[^\\p{L}\\p{N}._-]+"), "_").take(60).ifEmpty { "export" }
    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
    val f = File(dir, safe).also { it.writeText(content) }
    val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(send, null))
}
