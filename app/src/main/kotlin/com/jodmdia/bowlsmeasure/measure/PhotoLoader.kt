package com.jodmdia.bowlsmeasure.measure

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import com.jodmdia.bowlsmeasure.core.data.PhotoInfo
import com.jodmdia.bowlsmeasure.core.data.PhotoStore
import com.jodmdia.bowlsmeasure.core.data.WorkDispatcher
import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.image.PixelPlanes
import javax.inject.Inject
import kotlin.math.max
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class LoadedPhoto(val bitmap: Bitmap, val planes: PixelPlanes, val camera: CameraIntrinsics, val info: PhotoInfo)

/** Decodes the photo upright at the working size, which is the size that the accuracy tests use. */
class PhotoLoader @Inject constructor(private val photos: PhotoStore, @WorkDispatcher private val work: CoroutineDispatcher) {

    suspend fun load(id: String): LoadedPhoto? = withContext(work) {
        val info = photos.info(id) ?: return@withContext null
        val path = photos.file(id).path
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val long = max(bounds.outWidth, bounds.outHeight)
        if (long <= 0) return@withContext null
        var sample = 1
        while (long / (sample * 2) >= WORKING_SIDE) sample *= 2
        val raw = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
        val k = (WORKING_SIDE.toFloat() / max(raw.width, raw.height)).coerceAtMost(1f)
        val turn = Matrix().apply {
            postScale(k, k)
            postRotate(info.rotationDegrees.toFloat())
        }
        val upright = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, turn, true)
        if (upright !== raw) raw.recycle()
        val full = info.camera
        val scale = upright.width.toDouble() / full.width
        val camera = full.scaled(scale, upright.width, upright.height)
        val pixels = IntArray(upright.width * upright.height)
        upright.getPixels(pixels, 0, upright.width, 0, 0, upright.width, upright.height)
        LoadedPhoto(upright, PixelPlanes.fromArgb(pixels, upright.width, upright.height), camera, info)
    }

    companion object {
        const val WORKING_SIDE = 2048

        /** For tests that start from a picture in memory. */
        fun fromBitmap(bitmap: Bitmap, camera: CameraIntrinsics, info: PhotoInfo): LoadedPhoto {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            return LoadedPhoto(bitmap, PixelPlanes.fromArgb(pixels, bitmap.width, bitmap.height), camera, info)
        }
    }
}
