package com.jodmdia.bowlsmeasure.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Hands files to other apps through the system share sheet. Shared copies live in the cache only. */
object Sharing {

    private fun fresh(context: Context, name: String): File {
        val dir = File(context.cacheDir, "shared")
        // The last shared file may still be read by another app, so only older ones go.
        dir.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 60 * 60 * 1000 }?.forEach { it.delete() }
        dir.mkdirs()
        return File(dir, name)
    }

    suspend fun shareImage(context: Context, image: Bitmap, name: String, title: String) {
        val jpeg = name.endsWith(".jpg")
        val file = withContext(Dispatchers.IO) {
            fresh(context, name).apply { outputStream().use { image.compress(if (jpeg) Bitmap.CompressFormat.JPEG else Bitmap.CompressFormat.PNG, 92, it) } }
        }
        send(context, file, if (jpeg) "image/jpeg" else "image/png", title)
    }

    suspend fun sharePdf(context: Context, name: String, title: String, write: (java.io.OutputStream) -> Unit) {
        val file = withContext(Dispatchers.IO) { fresh(context, name).apply { outputStream().use(write) } }
        send(context, file, "application/pdf", title)
    }

    /** @return false when the place that the user chose could not be written */
    suspend fun writeJpeg(context: Context, to: Uri, image: Bitmap): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openOutputStream(to)?.use { image.compress(Bitmap.CompressFormat.JPEG, 94, it) } ?: false
        } catch (_: IOException) {
            false
        }
    }

    private fun send(context: Context, file: File, type: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            this.type = type
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(title, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(intent, title))
        } catch (_: ActivityNotFoundException) {
            // A device without any app that takes files. The chooser itself says so on most versions.
        }
    }
}
