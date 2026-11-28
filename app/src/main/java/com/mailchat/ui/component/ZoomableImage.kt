package com.mailchat.ui.component

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Full-screen zoomable image viewer: pinch to zoom (1x-8x), drag to pan, double-tap to
 * toggle between 1x and 2.5x. The bitmap is decoded once (downsampled to keep memory low)
 * on a background thread.
 *
 * When [onEdit] is set, a pencil button is shown (below the close button the caller draws at
 * TopEnd). Tapping it hands the CURRENTLY VISIBLE image area (zoom + pan aware) to the
 * callback as a cropped bitmap — e.g. to open it in the drawing window for editing.
 */
@Composable
fun ZoomableImage(
    filePath: String,
    modifier: Modifier = Modifier,
    onEdit: ((Bitmap) -> Unit)? = null
) {
    var bitmap by remember(filePath) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(filePath) { mutableStateOf(false) }
    LaunchedEffect(filePath) {
        val b = withContext(Dispatchers.IO) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(filePath, opts)
                // Downsample so the longest side is at most ~2048px (enough for 8x zoom on
                // most screens, safe for memory).
                val target = 2048f
                var sample = 1
                val longest = if (opts.outWidth > opts.outHeight) opts.outWidth else opts.outHeight
                while (longest / (sample * 2f) > target) sample *= 2
                BitmapFactory.decodeFile(
                    filePath,
                    BitmapFactory.Options().apply { inSampleSize = sample }
                )
            }.getOrNull()
        }
        if (b == null) loadFailed = true else bitmap = b
    }
    val b = bitmap
    if (b == null) {
        Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loadFailed) {
                Text(stringResource(R.string.attachment_not_found), color = Color.White)
            } else {
                CircularProgressIndicator(color = Color.White)
            }
        }
        return
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    var viewWidth by remember { mutableIntStateOf(0) }
    var viewHeight by remember { mutableIntStateOf(0) }
    // Size of the bitmap when fitted (letterboxed) into the view. The transform is applied
    // around the view center, which is also the fitted image center.
    val fittedW: Float
    val fittedH: Float
    if (viewWidth == 0 || viewHeight == 0) {
        fittedW = 0f
        fittedH = 0f
    } else {
        val s = (viewWidth.toFloat() / b.width).coerceAtMost(viewHeight.toFloat() / b.height)
        fittedW = b.width * s
        fittedH = b.height * s
    }
    // The currently visible region in bitmap coordinates (zoom + pan + letterbox aware).
    // The transform is applied around the view center: view = (local - c) * scale + c + offset,
    // so the inverse is local = (view - c - offset) / scale + c.
    fun visibleBitmapRect(): Rect {
        if (viewWidth == 0 || viewHeight == 0) return Rect(0, 0, b.width, b.height)
        val s = minOf(viewWidth.toFloat() / b.width, viewHeight.toFloat() / b.height)
        val fittedW = b.width * s
        val fittedH = b.height * s
        val cx = viewWidth / 2f
        val cy = viewHeight / 2f
        val qMinX = (0f - cx - offsetX) / scale + cx
        val qMaxX = (viewWidth.toFloat() - cx - offsetX) / scale + cx
        val qMinY = (0f - cy - offsetY) / scale + cy
        val qMaxY = (viewHeight.toFloat() - cy - offsetY) / scale + cy
        // Image-local coordinates -> bitmap coordinates (the fitted image is centered in the view).
        val left = ((qMinX - (viewWidth - fittedW) / 2f) / s).toInt().coerceIn(0, b.width)
        val top = ((qMinY - (viewHeight - fittedH) / 2f) / s).toInt().coerceIn(0, b.height)
        val right = ((qMaxX - (viewWidth - fittedW) / 2f) / s).toInt().coerceIn(0, b.width)
        val bottom = ((qMaxY - (viewHeight - fittedH) / 2f) / s).toInt().coerceIn(0, b.height)
        return Rect(left, top, maxOf(right, left + 1), maxOf(bottom, top + 1))
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged {
                viewWidth = it.width
                viewHeight = it.height
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            bitmap = b.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offsetX
                    translationY = offsetY
                }
                .pointerInput(b) {
                    // Compose 1.7 signature: (centroid, pan, zoom, rotation)
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 8f)
                        val applied = if (scale > 0f) newScale / scale else 1f
                        scale = newScale
                        if (scale <= 1.01f) {
                            // Fully zoomed out: snap back to center.
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            val maxOX = (fittedW * scale - viewWidth) / 2f
                            val maxOY = (fittedH * scale - viewHeight) / 2f
                            val limX = if (maxOX > 0f) maxOX else 0f
                            val limY = if (maxOY > 0f) maxOY else 0f
                            offsetX = (offsetX * applied + pan.x).coerceIn(-limX, limX)
                            offsetY = (offsetY * applied + pan.y).coerceIn(-limY, limY)
                        }
                    }
                }
                .pointerInput(b) {
                    detectTapGestures(onDoubleTap = { offset ->
                        if (scale > 1.5f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                        } else {
                            val k = 2.5f
                            val maxOX = (fittedW * k - viewWidth) / 2f
                            val maxOY = (fittedH * k - viewHeight) / 2f
                            val limX = if (maxOX > 0f) maxOX else 0f
                            val limY = if (maxOY > 0f) maxOY else 0f
                            // Keep the tapped point in place while zooming.
                            offsetX = ((viewWidth / 2f - offset.x) * (k - 1f)).coerceIn(-limX, limX)
                            offsetY = ((viewHeight / 2f - offset.y) * (k - 1f)).coerceIn(-limY, limY)
                            scale = k
                        }
                    })
                }
        )
        // Pencil (edit) button: hands the currently visible image area to the caller
        // (e.g. to open it in the drawing window). Placed below the close button the
        // caller draws at TopEnd (48dp icon + 8dp padding = 56dp).
        if (onEdit != null) {
            IconButton(
                onClick = {
                    val rect = visibleBitmapRect()
                    try {
                        onEdit(Bitmap.createBitmap(b, rect.left, rect.top, rect.width(), rect.height()))
                    } catch (e: Throwable) {
                        onEdit(b) // Fallback: the whole image.
                    }
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 56.dp, end = 8.dp)
            ) {
                Icon(
                    Icons.Default.Draw,
                    contentDescription = stringResource(R.string.edit_image_drawing),
                    tint = Color.White
                )
            }
        }
    }
}
