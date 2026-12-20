package com.lumixmonitor.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumixmonitor.ConnectionState
import com.lumixmonitor.MonitorViewModel
import com.lumixmonitor.SettingKind
import com.lumixmonitor.lumix.LiveviewSetting
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.min

@Composable
fun MonitorScreen(viewModel: MonitorViewModel) {
    if(viewModel.isDemo || viewModel.connectionState is ConnectionState.Connected){
        FieldMonitor(viewModel)
        return
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (viewModel.connectionState) {
            is ConnectionState.Connected -> MonitorContent(viewModel)
            else -> ConnectScreen(viewModel)
        }
    }
}

// ------------------------------------------------------------------ connection

@Composable
private fun ConnectScreen(viewModel: MonitorViewModel) {
    var devices by remember { mutableStateOf(viewModel.findDevices()) }
    var showDiagnostics by remember { mutableStateOf(false) }

    // Refresh the device list until connected.
    LaunchedEffect(Unit) {
        while (true) {
            devices = viewModel.findDevices()
            delay(1_000)
        }
    }

    val state = viewModel.connectionState

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "GH5 Monitor",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Connect the camera with a USB cable and select PC(Tether) on the camera.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))

        when (state) {
            is ConnectionState.Connecting -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.width(20.dp).height(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(viewModel.statusText)
                }
            }
            is ConnectionState.Failed -> {
                Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = viewModel.tetherHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            else -> {
                if (devices.isEmpty()) {
                    Text(
                        text = "Camera not found.\n\n" + viewModel.tetherHint,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Text(
                        text = "Devices found: ${devices.size}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                    Spacer(Modifier.height(12.dp))
                    devices.forEach { device ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(device.deviceName, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "VID 0x%04X  PID 0x%04X".format(
                                        device.vendorId, device.productId,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Button(onClick = { viewModel.connect(device) }) {
                                Text("Connect")
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(28.dp))
        OutlinedButton(onClick = { viewModel.startDemo() }) { Text("Demo without camera") }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = { viewModel.reconnect() }) {
                Text("Reconnect")
            }
            if (state is ConnectionState.Connecting) {
                TextButton(onClick = { viewModel.disconnect() }) {
                    Text("Stop")
                }
            }
            OutlinedButton(
                onClick = {
                    viewModel.refreshDiagnostics()
                    showDiagnostics = true
                },
            ) {
                Text("Log")
            }
        }

        if (state is ConnectionState.Failed) {
            TextButton(onClick = { viewModel.reconnectWithCameraPreviewQuality() }) {
                Text("Reconnect with camera preview quality")
            }
        }

        if (showDiagnostics) {
            DiagnosticsDialog(viewModel, onDismiss = { showDiagnostics = false })
        }
    }
}

// --------------------------------------------------------------------- monitor

@Composable
private fun MonitorContent(viewModel: MonitorViewModel) {
    var controlsVisible by remember { mutableStateOf(true) }
    var showQuality by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        // Show video full screen. Tap an empty area to toggle overlays.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { controlsVisible = !controlsVisible },
        ) {
            VideoLayer(viewModel)
        }

        if (controlsVisible) {
            TopOverlay(
                viewModel,
                onQuality = { showQuality = true },
                modifier = Modifier.align(Alignment.TopCenter),
            )
            BottomOverlay(
                viewModel,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }

    if (showQuality) {
        QualityDialog(viewModel, onDismiss = { showQuality = false })
    }

    viewModel.probeReport?.let { report ->
        ProbeDialog(report, onDismiss = { viewModel.clearProbeReport() })
    }
}

/** Report the live view modes and frame sizes observed from the camera. */
@Composable
private fun ProbeDialog(report: String, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live view test") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = report,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

/**
 * Translucent top overlay for camera model, status, and live view quality.
 */
@Composable
private fun TopOverlay(
    viewModel: MonitorViewModel,
    onQuality: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = viewModel.cameraModel ?: "Camera",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
            )
            Text(
                text = viewModel.statusText,
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 11.sp,
                maxLines = 1,
            )
            if (viewModel.performanceText.isNotEmpty()) {
                Text(
                    text = viewModel.performanceText,
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    maxLines = 1,
                )
            }
        }
        // Show the quality button even before the camera reports its active mode.
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable(onClick = onQuality)
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = viewModel.activeLiveviewMode?.label ?: "Quality",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace,
                )
                Text(
                    text = viewModel.actualFrameSize?.let { "Frame $it" } ?: "No frames",
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
    }
}

/**
 * Bottom overlay for camera settings, actions, and monitoring tools.
 */
@Composable
private fun BottomOverlay(viewModel: MonitorViewModel, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.55f))
            .navigationBarsPadding(),
    ) {
        ControlRow {
            SettingChip(
                "ISO",
                viewModel.settings.iso,
                onPrev = { viewModel.cycleSetting(SettingKind.ISO, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.ISO) },
            )
            SettingChip(
                "Shutter speed",
                viewModel.settings.shutter,
                onPrev = { viewModel.cycleSetting(SettingKind.SHUTTER, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.SHUTTER) },
            )
            SettingChip(
                "Aperture",
                viewModel.settings.aperture,
                onPrev = { viewModel.cycleSetting(SettingKind.APERTURE, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.APERTURE) },
            )
            SettingChip(
                "EV",
                viewModel.settings.exposureComp,
                onPrev = { viewModel.cycleSetting(SettingKind.EXPOSURE, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.EXPOSURE) },
            )
            SettingChip(
                "WB",
                viewModel.settings.whiteBalance,
                onPrev = { viewModel.cycleSetting(SettingKind.WHITE_BALANCE, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.WHITE_BALANCE) },
            )
            SettingChip(
                "Photo Style",
                viewModel.settings.photoStyle,
                onPrev = { viewModel.cycleSetting(SettingKind.PHOTO_STYLE, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.PHOTO_STYLE) },
            )
            SettingChip(
                "Framing",
                viewModel.settings.aspect,
                onPrev = { viewModel.cycleSetting(SettingKind.ASPECT, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.ASPECT) },
            )
            SettingChip(
                "Format",
                viewModel.settings.quality,
                onPrev = { viewModel.cycleSetting(SettingKind.QUALITY, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.QUALITY) },
            )
            SettingChip(
                "AF mode",
                viewModel.settings.afMode,
                onPrev = { viewModel.cycleSetting(SettingKind.AF_MODE, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.AF_MODE) },
            )
            SettingChip(
                "AF area",
                viewModel.settings.afZone,
                onPrev = { viewModel.cycleSetting(SettingKind.AF_ZONE, forward = false) },
                onNext = { viewModel.cycleSetting(SettingKind.AF_ZONE) },
            )
        }

        Text(
            text = "Use ◀ and ▶ to adjust. ▶ increases exposure.",
            color = Color.White.copy(alpha = 0.45f),
            fontSize = 10.sp,
            modifier = Modifier.padding(start = 12.dp, top = 2.dp),
        )

        ControlRow {
            ActionButton("Shutter") { viewModel.capture() }
            ActionButton("AF") { viewModel.autoFocus() }
            ActionButton("Focus nearer") { viewModel.focusNear(2) }
            ActionButton("Focus farther") { viewModel.focusFar(2) }
        }

        ControlRow {
            ToolToggle(
                "Thirds",
                viewModel.tools.showThirds,
            ) { viewModel.updateTools { it.copy(showThirds = !it.showThirds) } }
            ToolToggle(
                "Level",
                viewModel.tools.showLevel,
            ) { viewModel.updateTools { it.copy(showLevel = !it.showLevel) } }
            ToolToggle(
                "Frame guides",
                viewModel.tools.showFramelines,
            ) { viewModel.updateTools { it.copy(showFramelines = !it.showFramelines) } }
            ToolToggle(
                "Center",
                viewModel.tools.showCenterMarker,
            ) { viewModel.updateTools { it.copy(showCenterMarker = !it.showCenterMarker) } }
        }

        ControlRow {
            ActionButton("Reconnect") { viewModel.reconnect() }
            ActionButton("Disconnect") { viewModel.disconnect() }
            ActionButton("Live view test") { viewModel.probeLiveview() }
            ActionButton("List setting values") { viewModel.logAllowedValues() }
            ActionButton("AF structure") { viewModel.dumpAfStructure() }
        }
    }
}

/**
 * Live view quality selector for modes reported by the camera.
 */
@Composable
internal fun QualityDialog(viewModel: MonitorViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Live view quality") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                Text(
                    text = "Modes reported by the camera",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                viewModel.liveviewModes.forEach { mode ->
                    ModeRow(mode, mode == viewModel.activeLiveviewMode) {
                        viewModel.selectLiveviewMode(mode)
                        onDismiss()
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Try higher modes (camera support varies)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                viewModel.experimentalModes.forEach { mode ->
                    ModeRow(mode, false) {
                        viewModel.selectLiveviewMode(mode)
                        onDismiss()
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "The frame size in the status bar is the actual JPEG resolution. " +
                        "Available modes and maximum quality vary by camera model.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun ModeRow(mode: LiveviewSetting, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = mode.label,
            modifier = Modifier.weight(1f),
            fontFamily = FontFamily.Monospace,
        )
        if (active) {
            Text(
                "✓",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun VideoLayer(viewModel: MonitorViewModel) {
    val bitmap = viewModel.frame

    if (bitmap == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Waiting for a frame…",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        return
    }

    // Keep the complete camera frame. The phone is wider than 16:9; Crop used
    // to cut off the top/bottom and made composition guides inaccurate.
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.aspectRatio(bitmap.width.toFloat() / bitmap.height.toFloat())) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )

            val tools = viewModel.tools

            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f

                if (tools.showThirds) {
                    for (third in 1..2) {
                        val x = size.width * third / 3f
                        val y = size.height * third / 3f
                        val verticalStart = Offset(x, 0f)
                        val verticalEnd = Offset(x, size.height)
                        val horizontalStart = Offset(0f, y)
                        val horizontalEnd = Offset(size.width, y)
                        // Dark outline keeps the grid visible on both bright and dark scenes.
                        drawLine(Color.Black.copy(alpha = 0.55f), verticalStart, verticalEnd, 3.dp.toPx())
                        drawLine(Color.Black.copy(alpha = 0.55f), horizontalStart, horizontalEnd, 3.dp.toPx())
                        drawLine(Color.White.copy(alpha = 0.65f), verticalStart, verticalEnd, 1.dp.toPx())
                        drawLine(Color.White.copy(alpha = 0.65f), horizontalStart, horizontalEnd, 1.dp.toPx())
                    }
                }

                if (tools.showFramelines) {
                    val guide = Color.White.copy(alpha = 0.35f)
                    // 2.39:1 frame inside 16:9.
                    val targetHeight = size.width / 2.39f
                    if (targetHeight < size.height) {
                        val top = (size.height - targetHeight) / 2f
                        drawRect(
                            color = guide,
                            topLeft = Offset(0f, top),
                            size = Size(size.width, targetHeight),
                            style = Stroke(width = 2f),
                        )
                    }
                    // 90% and 80% safe areas.
                    listOf(0.9f, 0.8f).forEach { factor ->
                        val w = size.width * factor
                        val h = size.height * factor
                        drawRect(
                            color = guide.copy(alpha = 0.22f),
                            topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f),
                            size = Size(w, h),
                            style = Stroke(width = 1.5f),
                        )
                    }
                }

                if (tools.showCenterMarker) {
                    val marker = Color.White.copy(alpha = 0.75f)
                    val arm = min(size.width, size.height) * 0.03f
                    drawLine(marker, Offset(centerX - arm, centerY), Offset(centerX + arm, centerY), 2f)
                    drawLine(marker, Offset(centerX, centerY - arm), Offset(centerX, centerY + arm), 2f)
                }

                val roll = viewModel.levelRoll
                if (tools.showLevel && roll != null) {
                    drawLevel(roll, viewModel.levelPitch, centerX, centerY, size.minDimension)
                }
            }
        }
    }
}

/**
 * Electronic level.
 *
 * The camera reports roll and pitch in tenths of a degree in live view block 0x17000005.
 */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLevel(
    roll: Float,
    pitch: Float?,
    centerX: Float,
    centerY: Float,
    minDimension: Float,
) {
    val radius = minDimension * 0.16f
    val isLevel = abs(roll) < 1.0f
    val lineColor = if (isLevel) Color(0xFF66DD66) else Color(0xFFFFC24B)

    val reference = Color.White.copy(alpha = 0.55f)
    drawLine(reference, Offset(centerX - radius, centerY), Offset(centerX - radius * 0.5f, centerY), 3f)
    drawLine(reference, Offset(centerX + radius * 0.5f, centerY), Offset(centerX + radius, centerY), 3f)

    rotate(degrees = roll, pivot = Offset(centerX, centerY)) {
        drawLine(lineColor, Offset(centerX - radius, centerY), Offset(centerX + radius, centerY), 4f)
        drawLine(
            lineColor,
            Offset(centerX - radius, centerY - 8f),
            Offset(centerX - radius, centerY + 8f),
            4f,
        )
        drawLine(
            lineColor,
            Offset(centerX + radius, centerY - 8f),
            Offset(centerX + radius, centerY + 8f),
            4f,
        )
    }

    if (pitch != null) {
        // Pitch scale to the left of center.
        val barHeight = minDimension * 0.2f
        val x = centerX - radius * 1.35f
        drawLine(
            Color.White.copy(alpha = 0.35f),
            Offset(x, centerY - barHeight / 2f),
            Offset(x, centerY + barHeight / 2f),
            2f,
        )
        val clamped = pitch.coerceIn(-45f, 45f) / 45f
        val y = centerY - clamped * barHeight / 2f
        drawCircle(lineColor, radius = 5f, center = Offset(x, y))
    }
}

// -------------------------------------------------------------------- controls

/**
 * Setting chip with arrows in both directions.
 *
 * The arrows let the operator return to the previous value directly.
 */
@Composable
internal fun SettingChip(
    label: String,
    value: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier
            .border(1.dp, MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StepArrow("◀", onPrev)
        Column(
            modifier = Modifier.padding(horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
        StepArrow("▶", onNext)
    }
}

/** Arrow that steps through setting values. */
@Composable
private fun StepArrow(symbol: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            color = MaterialTheme.colorScheme.primary,
            fontSize = 11.sp,
        )
    }
}

@Composable
internal fun ActionButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    OutlinedButton(onClick = onClick, enabled = enabled) {
        Text(label, fontSize = 13.sp)
    }
}

@Composable
internal fun ToolToggle(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val border = if (active) MaterialTheme.colorScheme.primary
    else MaterialTheme.colorScheme.surfaceVariant
    val background = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
    else Color.Transparent

    Box(
        modifier = Modifier
            .background(background, RoundedCornerShape(6.dp))
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
internal fun ControlRow(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
    }
}

/**
 * Diagnostics log.
 *
 * The selectable log stays available while the camera occupies the USB port.
 */
@Composable
private fun DiagnosticsDialog(viewModel: MonitorViewModel, onDismiss: () -> Unit) {
    LaunchedEffect(Unit) { viewModel.refreshDiagnostics() }
    val lines = viewModel.diagnostics

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Diagnostics log (${lines.size})") },
        text = {
            if (lines.isEmpty()) {
                Text("The log is empty")
            } else {
                SelectionContainer {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 420.dp)
                            .verticalScroll(rememberScrollState()),
                    ) {
                        lines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.refreshDiagnostics() }) { Text("Refresh") }
        },
    )
}
