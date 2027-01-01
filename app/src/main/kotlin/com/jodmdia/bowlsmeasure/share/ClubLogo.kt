package com.jodmdia.bowlsmeasure.share

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.graphics.scale
import java.io.File
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The club's logo, copied small into the app's own folder. The photo picker gives access to that one picture only. */
object ClubLogo {
    private const val SIDE = 512

    private fun file(context: Context) = File(File(context.filesDir, "club"), "logo.png")

    suspend fun load(context: Context): Bitmap? = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file(context).path) }

    /** @return false when the picture cannot be read */
    suspend fun import(context: Context, from: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val raw = decode(context, from) ?: return@withContext false
            val k = SIDE.toFloat() / max(raw.width, raw.height)
            val small = if (k < 1f) raw.scale((raw.width * k).toInt().coerceAtLeast(1), (raw.height * k).toInt().coerceAtLeast(1)) else raw
            file(context).apply { parentFile?.mkdirs() }.outputStream().use { small.compress(Bitmap.CompressFormat.PNG, 100, it) }
        } catch (_: IOException) {
            false
        }
    }

    suspend fun remove(context: Context) = withContext(Dispatchers.IO) { file(context).delete() }

    private fun decode(context: Context, uri: Uri): Bitmap? = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { d, info, _ ->
            d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            var n = 1
            while (max(info.size.width, info.size.height) / (n * 2) >= SIDE) n *= 2
            d.setTargetSampleSize(n)
        }
    } else {
        val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
        var n = 1
        while (max(b.outWidth, b.outHeight) / (n * 2) >= SIDE) n *= 2
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = n }) }
    }
}
