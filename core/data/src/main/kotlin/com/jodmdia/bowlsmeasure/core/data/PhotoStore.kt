package com.jodmdia.bowlsmeasure.core.data

import android.content.Context
import com.jodmdia.bowlsmeasure.engine.camera.CameraIntrinsics
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsSource
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What the camera knew at the moment of the photo. It is kept beside the photo, so a restart loses nothing. */
@Serializable
data class PhotoInfo(
    /** Camera of the upright photo at full size. */
    val camera: CameraIntrinsics,
    val source: IntrinsicsSource,
    val gravityX: Double,
    val gravityY: Double,
    val gravityZ: Double,
    /** Clockwise turn that makes the stored pixels upright. */
    val rotationDegrees: Int,
)

/**
 * Photos for measuring. They live only in the app's private cache: no gallery, no shared storage. At most
 * one exists at a time, and it is deleted when the result closes.
 */
@Singleton
class PhotoStore @Inject constructor(
    @ApplicationContext context: Context,
    @WorkDispatcher private val work: CoroutineDispatcher,
) {
    private val dir = File(context.cacheDir, "measure")

    /** A fresh file for the next photo. Older photos go first. */
    suspend fun newPhoto(): Pair<String, File> = withContext(work) {
        deleteAll()
        dir.mkdirs()
        val id = java.util.UUID.randomUUID().toString()
        id to file(id)
    }

    fun file(id: String) = File(dir, "$id.jpg")

    suspend fun saveInfo(id: String, info: PhotoInfo) = withContext(work) {
        infoFile(id).writeText(Json.encodeToString(PhotoInfo.serializer(), info))
    }

    /** Null when the photo is gone, for example because Android cleared the cache. */
    suspend fun info(id: String): PhotoInfo? = withContext(work) {
        try {
            if (!file(id).exists()) null else Json.decodeFromString(PhotoInfo.serializer(), infoFile(id).readText())
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        }
    }

    fun delete(id: String) {
        file(id).delete()
        infoFile(id).delete()
    }

    fun deleteAll() {
        dir.listFiles()?.forEach { it.delete() }
    }

    private fun infoFile(id: String) = File(dir, "$id.json")
}
