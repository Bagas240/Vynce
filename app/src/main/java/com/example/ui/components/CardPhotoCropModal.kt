package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.VynceTheme
import java.util.Locale
import kotlin.math.max

@Composable
internal fun CardPhotoCropModal(
    sourceBitmap: Bitmap?,
    isSaving: Boolean,
    onCancel: () -> Unit,
    onConfirmCrop: (
        zoom: Float,
        panX: Float,
        panY: Float,
        viewportWidthPx: Int,
        viewportHeightPx: Int
    ) -> Unit
) {
    if (sourceBitmap == null) return

    val previewImage = remember(sourceBitmap) { sourceBitmap.asImageBitmap() }
    var zoom by remember(sourceBitmap) { mutableFloatStateOf(1f) }
    var panX by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var panY by remember(sourceBitmap) { mutableFloatStateOf(0f) }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var viewportHeightPx by remember { mutableIntStateOf(0) }

    fun clampPan(rawX: Float, rawY: Float, activeZoom: Float): Pair<Float, Float> {
        val vw = viewportWidthPx.toFloat()
        val vh = viewportHeightPx.toFloat()
        if (vw <= 0f || vh <= 0f) return 0f to 0f
        val srcW = sourceBitmap.width.coerceAtLeast(1).toFloat()
        val srcH = sourceBitmap.height.coerceAtLeast(1).toFloat()
        val baseScale = max(vw / srcW, vh / srcH)
        val totalScale = baseScale * activeZoom
        val maxPanX = ((srcW * totalScale) - vw).coerceAtLeast(0f) / 2f
        val maxPanY = ((srcH * totalScale) - vh).coerceAtLeast(0f) / 2f
        return rawX.coerceIn(-maxPanX, maxPanX) to rawY.coerceIn(-maxPanY, maxPanY)
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onCancel() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = VynceTheme.colors.surfaceContainerLowest,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                VynceModalHeader(
                    title = "Crop gambar kartu",
                    onClose = { if (!isSaving) onCancel() },
                    closeTag = "card_crop_close_button"
                )

                Text(
                    text = "Geser atau perbesar gambar agar desain kartu pas dan proporsional dengan rasio kartu wallet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .clip(RoundedCornerShape(22.dp))
                        .background(VynceTheme.colors.surfaceContainerLow)
                        .onSizeChanged { size ->
                            viewportWidthPx = size.width
                            viewportHeightPx = size.height
                            val clamped = clampPan(panX, panY, zoom)
                            panX = clamped.first
                            panY = clamped.second
                        }
                        .pointerInput(sourceBitmap) {
                            detectTransformGestures { _, pan, gestureZoom, _ ->
                                val nextZoom = (zoom * gestureZoom).coerceIn(1f, 4f)
                                val scaledPanX = panX * (nextZoom / zoom) + pan.x
                                val scaledPanY = panY * (nextZoom / zoom) + pan.y
                                val clamped = clampPan(scaledPanX, scaledPanY, nextZoom)
                                zoom = nextZoom
                                panX = clamped.first
                                panY = clamped.second
                            }
                        }
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(22.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = previewImage,
                        contentDescription = "Preview gambar kartu untuk di-crop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = zoom
                                scaleY = zoom
                                translationX = panX
                                translationY = panY
                            }
                    )

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val guideColor = Color.White.copy(alpha = 0.28f)
                        val thirdW = size.width / 3f
                        val thirdH = size.height / 3f
                        for (i in 1..2) {
                            drawLine(
                                color = guideColor,
                                start = Offset(thirdW * i, 0f),
                                end = Offset(thirdW * i, size.height),
                                strokeWidth = 1f
                            )
                            drawLine(
                                color = guideColor,
                                start = Offset(0f, thirdH * i),
                                end = Offset(size.width, thirdH * i),
                                strokeWidth = 1f
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Zoom (${String.format(Locale.US, "%.1fx", zoom)})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = {
                                zoom = 1f
                                panX = 0f
                                panY = 0f
                            },
                            enabled = !isSaving && (zoom > 1.01f || panX != 0f || panY != 0f),
                            modifier = Modifier.testTag("card_crop_reset_button")
                        ) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                    Slider(
                        value = zoom,
                        onValueChange = { nextZoom ->
                            val ratio = nextZoom / zoom
                            val clamped = clampPan(panX * ratio, panY * ratio, nextZoom)
                            zoom = nextZoom
                            panX = clamped.first
                            panY = clamped.second
                        },
                        valueRange = 1f..4f,
                        colors = SliderDefaults.colors(
                            thumbColor = VynceTheme.colors.accent,
                            activeTrackColor = VynceTheme.colors.accent
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = { if (!isSaving) onCancel() },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("card_crop_cancel_button"),
                        shape = CircleShape,
                        color = VynceTheme.colors.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Batal",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    VyncePrimaryButton(
                        text = if (isSaving) "Menyimpan..." else "Pasang foto",
                        containerColor = VynceTheme.colors.accent,
                        contentColor = VynceTheme.colors.onAccent,
                        enabled = !isSaving && viewportWidthPx > 0 && viewportHeightPx > 0,
                        onClick = {
                            onConfirmCrop(
                                zoom,
                                panX,
                                panY,
                                viewportWidthPx.coerceAtLeast(320),
                                viewportHeightPx.coerceAtLeast(200)
                            )
                        },
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("card_crop_save_button")
                    )
                }
            }
        }
    }
}
