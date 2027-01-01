package com.jodmdia.bowlsmeasure.camera

import android.content.Context
import android.graphics.BitmapFactory
import android.hardware.camera2.CameraCharacteristics
import android.view.Surface
import androidx.camera.camera2.interop.cameraCharacteristics
import androidx.camera.core.AspectRatio
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.SurfaceRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.lifecycle.awaitInstance
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jodmdia.bowlsmeasure.core.data.PhotoInfo
import com.jodmdia.bowlsmeasure.core.data.PhotoStore
import com.jodmdia.bowlsmeasure.core.data.WorkDispatcher
import com.jodmdia.bowlsmeasure.engine.camera.IntrinsicsResolver
import com.jodmdia.bowlsmeasure.engine.camera.SensorDescription
import com.jodmdia.bowlsmeasure.engine.camera.SensorRect
import com.jodmdia.bowlsmeasure.engine.camera.Tilt
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

enum class CameraProblem { NO_CAMERA, NO_LEVEL_SENSOR, MOVED, FAILED }

data class CameraUi(
    /** Direction of gravity in the picture. Null until the first reading. */
    val gravity: Vec3? = null,
    val busy: Boolean = false,
    /** False until the camera is bound. A press before that would do nothing, so the shutter waits for it. */
    val ready: Boolean = false,
    val problem: CameraProblem? = null,
) {
    val tilt: Double? get() = gravity?.let(Tilt::degrees)
    val level: Boolean get() = gravity?.let(Tilt::isAcceptable) == true
}

@HiltViewModel
class CameraViewModel @Inject constructor(
    private val sensor: LevelSensor,
    private val photos: PhotoStore,
    @ApplicationContext private val context: Context,
    @WorkDispatcher private val work: CoroutineDispatcher,
) : ViewModel() {

    private val _ui = MutableStateFlow(CameraUi(problem = if (sensor.exists) null else CameraProblem.NO_LEVEL_SENSOR))
    val ui = _ui.asStateFlow()

    /** The latest reading, exact. [ui] holds a calmer copy for drawing. */
    private var gravity: Vec3? = null

    private val _surface = MutableStateFlow<SurfaceRequest?>(null)
    val surface = _surface.asStateFlow()

    private val _done = Channel<String>(Channel.BUFFERED)
    val done = _done.receiveAsFlow()

    private val shape = ResolutionSelector.Builder()
        .setAspectRatioStrategy(AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)).build()
    private val preview = Preview.Builder().setResolutionSelector(shape).build().apply {
        setSurfaceProvider { _surface.value = it }
    }
    private val capture = ImageCapture.Builder()
        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
        .setResolutionSelector(shape)
        .setFlashMode(ImageCapture.FLASH_MODE_OFF)
        .build()
    private var camera: androidx.camera.core.Camera? = null

    /** Runs the camera until the caller is cancelled. */
    suspend fun run(owner: LifecycleOwner) {
        try {
            val provider = ProcessCameraProvider.awaitInstance(context)
            provider.unbindAll()
            try {
                camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, capture)
                _ui.update { it.copy(ready = true) }
                awaitCancellation()
            } finally {
                provider.unbindAll()
                camera = null
                _surface.value = null
                _ui.update { it.copy(ready = false) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No back camera, or another app holds it. The screen says so and the rest of the app works.
            _ui.update { it.copy(problem = CameraProblem.NO_CAMERA) }
        }
    }

    /** @param rotation the display rotation, one of `Surface.ROTATION_*` */
    suspend fun watchLevel(rotation: () -> Int) = sensor.readings().collect { r ->
        val g = Tilt.gravityInImage(r.x, r.y, r.z, degreesOf(rotation()))
        gravity = g
        // The page draws again only when the bubble would visibly move. A phone at rest then costs nothing.
        _ui.update { old ->
            val shown = old.gravity
            val still = shown != null && (shown.normalized() - g.normalized()).length() < SMALL_MOVE && old.level == Tilt.isAcceptable(g)
            if (still) old else old.copy(gravity = g)
        }
    }

    fun clearProblem() = _ui.update { if (it.problem == CameraProblem.MOVED || it.problem == CameraProblem.FAILED) it.copy(problem = null) else it }

    fun takePhoto(rotation: Int) {
        val cam = camera ?: return
        val before = gravity ?: return
        if (_ui.value.busy || !Tilt.isAcceptable(before)) return
        _ui.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            try {
                capture.targetRotation = rotation
                val (id, file) = photos.newPhoto()
                shoot(file)
                val after = gravity ?: before
                // The sensor reading at the shutter and the one after it bracket the real moment.
                val mean = (before + after).normalized()
                if (!Tilt.isAcceptable(mean) || !Tilt.isAcceptable(after)) {
                    photos.delete(id)
                    _ui.update { it.copy(busy = false, problem = CameraProblem.MOVED) }
                    return@launch
                }
                val info = withContext(work) { describe(file, cam.cameraInfo.cameraCharacteristics, cam.cameraInfo.getSensorRotationDegrees(rotation), mean) }
                photos.saveInfo(id, info)
                _done.send(id)
                _ui.update { it.copy(busy = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _ui.update { it.copy(busy = false, problem = CameraProblem.FAILED) }
            }
        }
    }

    private suspend fun shoot(file: File) = suspendCancellableCoroutine { waiting ->
        capture.takePicture(
            ImageCapture.OutputFileOptions.Builder(file).build(),
            ContextCompat.getMainExecutor(context),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) = waiting.resume(Unit)
                override fun onError(e: ImageCaptureException) = waiting.resumeWithException(e)
            },
        )
    }

    /**
     * Intrinsics of the saved photo. Some phones turn the pixels themselves and write no EXIF turn, others
     * leave the pixels as the sensor saw them. Both end in the same upright picture, and the turn from the
     * sensor to that picture is known, so the sensor's view is worked out from there.
     */
    private fun describe(file: File, c: CameraCharacteristics, sensorTurn: Int, gravity: Vec3): PhotoInfo {
        val exifTurn = ExifInterface(file).rotationDegrees
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val upright = if (exifTurn % 180 == 0) bounds.outWidth to bounds.outHeight else bounds.outHeight to bounds.outWidth
        val sensorView = if (sensorTurn % 180 == 0) upright else upright.second to upright.first
        val active = checkNotNull(c[CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE])
        val size = checkNotNull(c[CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE])
        val pixels = checkNotNull(c[CameraCharacteristics.SENSOR_INFO_PIXEL_ARRAY_SIZE])
        val focal = checkNotNull(c[CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS]).first()
        val resolved = IntrinsicsResolver.resolve(
            SensorDescription(
                calibration = c[CameraCharacteristics.LENS_INTRINSIC_CALIBRATION]?.let { a -> DoubleArray(a.size) { a[it].toDouble() } },
                focalLengthMm = focal.toDouble(),
                sensorWidthMm = size.width.toDouble(),
                sensorHeightMm = size.height.toDouble(),
                pixelArrayWidth = pixels.width,
                pixelArrayHeight = pixels.height,
                activeArray = SensorRect(active.left.toDouble(), active.top.toDouble(), active.width().toDouble(), active.height().toDouble()),
            ),
            sensorView.first,
            sensorView.second,
            sensorTurn,
        )
        return PhotoInfo(resolved.intrinsics, resolved.source, gravity.x, gravity.y, gravity.z, exifTurn)
    }

    private fun degreesOf(rotation: Int) = when (rotation) {
        Surface.ROTATION_90 -> 90
        Surface.ROTATION_180 -> 180
        Surface.ROTATION_270 -> 270
        else -> 0
    }

    private companion object {
        /** About a tenth of a degree. */
        const val SMALL_MOVE = 0.0017
    }
}
