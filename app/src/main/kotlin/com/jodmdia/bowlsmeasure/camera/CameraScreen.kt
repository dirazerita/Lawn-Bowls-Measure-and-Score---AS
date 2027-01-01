package com.jodmdia.bowlsmeasure.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.compose.CameraXViewfinder
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.jodmdia.bowlsmeasure.R
import com.jodmdia.bowlsmeasure.core.ui.BoardButton
import com.jodmdia.bowlsmeasure.core.ui.BoardTopBar
import com.jodmdia.bowlsmeasure.core.ui.BowlsTheme
import com.jodmdia.bowlsmeasure.core.ui.ButtonRole
import com.jodmdia.bowlsmeasure.engine.camera.Tilt
import com.jodmdia.bowlsmeasure.engine.camera.Vec3
import com.jodmdia.bowlsmeasure.nav.RunningTask
import kotlin.math.sin
import com.jodmdia.bowlsmeasure.core.ui.R as UiR

private fun hasCamera(c: android.content.Context) =
    ContextCompat.checkSelfPermission(c, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

@Composable
fun CameraRouteScreen(onBack: () -> Unit, onPhoto: (String) -> Unit, onGuide: () -> Unit, vm: CameraViewModel = hiltViewModel()) {
    RunningTask()
    val context = LocalContext.current
    val activity = LocalActivity.current
    var allowed by remember { mutableStateOf(hasCamera(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it; asked = true }
    // The user may come back from the system settings with a new answer.
    LifecycleResumeEffect(Unit) {
        allowed = hasCamera(context)
        onPauseOrDispose { }
    }

    if (!allowed) {
        val blocked = asked && activity != null && !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        PermissionScreen(
            blocked = blocked,
            onAllow = {
                if (blocked) {
                    context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
                } else {
                    ask.launch(Manifest.permission.CAMERA)
                }
            },
            onBack = onBack,
        )
        return
    }

    val ui by vm.ui.collectAsStateWithLifecycle()
    val surface by vm.surface.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    val rotation = { ContextCompat.getDisplayOrDefault(activity ?: context).rotation }
    LaunchedEffect(owner) { vm.run(owner) }
    LaunchedEffect(owner) { owner.repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.watchLevel(rotation) } }
    LaunchedEffect(Unit) { vm.done.collect(onPhoto) }

    CameraScreen(
        ui = ui,
        onShoot = { vm.clearProblem(); vm.takePhoto(rotation()) },
        onBack = onBack,
        onGuide = onGuide,
        viewfinder = { m -> surface?.let { CameraXViewfinder(it, m) } },
    )
}

/** Says why before Android asks. */
@Composable
fun PermissionScreen(blocked: Boolean, onAllow: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        BoardTopBar(stringResource(R.string.camera_title), stringResource(R.string.back), onBack)
        Column(Modifier.padding(horizontal = 20.dp).widthIn(max = 600.dp)) {
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.camera_why_title), style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.camera_why), style = MaterialTheme.typography.bodyLarge)
            if (blocked) {
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.camera_blocked), style = MaterialTheme.typography.bodyLarge)
            }
            Spacer(Modifier.height(24.dp))
            BoardButton(stringResource(if (blocked) R.string.camera_open_settings else R.string.camera_allow), onAllow, Modifier.fillMaxWidth(), ButtonRole.MAIN, UiR.drawable.ic_camera)
            Spacer(Modifier.height(12.dp))
            BoardButton(stringResource(R.string.camera_without), onBack, Modifier.fillMaxWidth(), ButtonRole.PLAIN)
        }
    }
}

/** Black around the picture: the eye belongs on the head and on the level. */
@Composable
fun CameraScreen(ui: CameraUi, onShoot: () -> Unit, onBack: () -> Unit, onGuide: () -> Unit, viewfinder: @Composable (Modifier) -> Unit) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(ui.level) { if (ui.level) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        viewfinder(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().safeDrawingPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OverlayIcon(UiR.drawable.ic_close, stringResource(R.string.back), onBack)
                Text(
                    stringResource(R.string.camera_hint), Modifier.weight(1f).padding(horizontal = 10.dp)
                        .background(Color.Black.copy(alpha = 0.72f), MaterialTheme.shapes.small).padding(10.dp),
                    color = Color.White, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                )
                OverlayIcon(UiR.drawable.ic_guide, stringResource(R.string.guide), onGuide)
            }
            Spacer(Modifier.weight(1f))
            LevelBubble(ui.gravity, ui.level, Modifier.size(150.dp))
            Spacer(Modifier.weight(1f))
            val status = when (ui.problem) {
                CameraProblem.NO_CAMERA -> stringResource(R.string.camera_none)
                CameraProblem.NO_LEVEL_SENSOR -> stringResource(R.string.camera_no_level)
                CameraProblem.MOVED -> stringResource(R.string.camera_moved)
                CameraProblem.FAILED -> stringResource(R.string.camera_failed)
                null -> stringResource(if (ui.level) R.string.camera_level else R.string.camera_tilt)
            }
            Text(
                status,
                Modifier.padding(horizontal = 20.dp).background(if (ui.level && ui.problem == null) BowlsTheme.board.signal else Color.Black.copy(alpha = 0.78f), MaterialTheme.shapes.small)
                    .padding(horizontal = 16.dp, vertical = 10.dp).semantics { liveRegion = LiveRegionMode.Polite },
                color = if (ui.level && ui.problem == null) BowlsTheme.board.onSignal else Color.White,
                style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            Shutter(enabled = ui.level && !ui.busy && ui.problem != CameraProblem.NO_CAMERA, busy = ui.busy, onShoot)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun OverlayIcon(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(56.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.72f)).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), null, Modifier.size(28.dp), tint = Color.White) }
}

@Composable
private fun Shutter(enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.camera_shoot)
    Box(
        Modifier.size(92.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).border(5.dp, if (enabled) Color.White else Color(0xFF9A9A9A), CircleShape)
            .clickable(enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label; if (!enabled) disabled() },
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(color = Color.White)
        } else {
            Box(Modifier.size(68.dp).background(if (enabled) BowlsTheme.board.signal else Color(0xFF6B6B6B), CircleShape))
        }
    }
}

/** A spirit level. The bubble floats to the high side, and the ring is the limit of 5 degrees. */
@Composable
fun LevelBubble(gravity: Vec3?, level: Boolean, modifier: Modifier = Modifier) {
    val signal = BowlsTheme.board.signal
    val text = stringResource(if (level) R.string.camera_level else R.string.camera_tilt)
    Canvas(modifier.semantics { contentDescription = text }) {
        val r = size.minDimension / 2
        val limit = r * 0.62f
        drawCircle(Color.Black.copy(alpha = 0.45f), r)
        drawCircle(Color.White, r - 2.dp.toPx(), style = Stroke(3.dp.toPx()))
        drawCircle(if (level) signal else Color.White, limit, style = Stroke((if (level) 5 else 2).dp.toPx()))
        for (i in 0..3) {
            val dir = if (i % 2 == 0) Offset(1f, 0f) else Offset(0f, 1f)
            val s = if (i < 2) 1 else -1
            drawLine(Color.White, center + dir * (s * limit), center + dir * (s * (r - 2.dp.toPx())), 2.dp.toPx())
        }
        if (gravity == null) return@Canvas
        val scale = limit / sin(Math.toRadians(Tilt.MAX_DEGREES)).toFloat()
        var at = Offset(-gravity.x.toFloat() * scale, -gravity.y.toFloat() * scale)
        val far = r * 0.86f
        if (at.getDistance() > far) at = at / at.getDistance() * far
        drawCircle(Color.Black, r * 0.17f, center + at)
        drawCircle(if (level) signal else Color.White, r * 0.14f, center + at)
    }
}

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun CameraPreview() = BowlsTheme(dark = false) {
    CameraScreen(CameraUi(gravity = Vec3(0.02, -0.03, 0.999)), {}, {}, {}, { Box(it.background(Color(0xFF3E6B35))) })
}

@Preview(widthDp = 390, heightDp = 800)
@Composable
private fun PermissionPreview() = BowlsTheme(dark = false) { PermissionScreen(false, {}, {}) }
