package com.mailchat.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mailchat.data.model.Attachment
import com.mailchat.util.AttachmentUtils
import com.mailchat.util.PdfPreviewRenderer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Image/PDF mosaic used by checklist messages. It mirrors ChatBubble: up to four local images
 * or PDF first-page previews, with the remaining files in the normal attachment bar.
 */
@Composable
fun AttachmentMosaic(
    attachments: List<Attachment>,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    isSpam: Boolean = false,
    onAttachmentClick: ((Attachment) -> Unit)? = null,
    onImageClick: ((Attachment) -> Unit)? = null
) {
    val context = LocalContext.current
    var pdfPreviewFiles by remember { mutableStateOf<Map<Long, File>>(emptyMap()) }
    LaunchedEffect(attachments, isSpam) {
        if (isSpam) {
            pdfPreviewFiles = emptyMap()
            return@LaunchedEffect
        }
        val previews = withContext(Dispatchers.IO) {
            attachments.filter { isPdfFile(it) }.take(4).mapNotNull { attachment ->
                AttachmentUtils.resolveFile(context, attachment)?.let { file ->
                    PdfPreviewRenderer.renderFirstPage(context, file, attachment.id)?.let {
                        attachment.id to it
                    }
                }
            }.toMap()
        }
        pdfPreviewFiles = previews
    }

    val mosaicImages = attachments.mapNotNull { attachment ->
        when {
            isImageFile(attachment) -> AttachmentUtils.resolveFile(context, attachment)?.let {
                attachment to it
            }
            isPdfFile(attachment) && !isSpam -> pdfPreviewFiles[attachment.id]?.let {
                attachment to it
            }
            else -> null
        }
    }.take(4)
    val singleImageUri = if (mosaicImages.size == 1) mosaicImages[0].second.absolutePath else null
    val openMosaicAttachment: (Attachment) -> Unit = { attachment ->
        if (isPdfFile(attachment)) {
            (onAttachmentClick ?: onImageClick)?.invoke(attachment)
        } else {
            onImageClick?.invoke(attachment)
        }
    }

    var imageAspectRatio by remember(singleImageUri) { mutableStateOf(1f) }
    LaunchedEffect(singleImageUri) {
        singleImageUri?.let { uri ->
            imageAspectRatio = withContext(Dispatchers.IO) {
                runCatching {
                    val options = android.graphics.BitmapFactory.Options().apply {
                        inJustDecodeBounds = true
                    }
                    android.graphics.BitmapFactory.decodeFile(uri, options)
                    val width = options.outWidth
                    val height = options.outHeight
                    if (width > 0 && height > 0) height.toFloat() / width else 1f
                }.getOrDefault(1f)
            }
        }
    }

    if (mosaicImages.isNotEmpty()) {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
            val bubbleWidth = maxWidth
            if (mosaicImages.size == 1) {
                val (attachment, file) = mosaicImages[0]
                val targetHeight = (bubbleWidth * imageAspectRatio)
                    .coerceAtMost(bubbleWidth * 2f)
                AsyncImage(
                    model = file.absolutePath,
                    contentDescription = attachment.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(targetHeight)
                        .clip(shape)
                        .clickable { openMosaicAttachment(attachment) }
                )
            } else {
                val gap = 4.dp
                val tile = (bubbleWidth - gap) / 2
                val rows = if (mosaicImages.size == 2) {
                    listOf(mosaicImages)
                } else {
                    mosaicImages.chunked(2)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                            row.forEach { (attachment, file) ->
                                AsyncImage(
                                    model = file.absolutePath,
                                    contentDescription = attachment.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(tile)
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable { openMosaicAttachment(attachment) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val mosaicIds = mosaicImages.map { it.first.id }.toSet()
    val otherAttachments = attachments.filter {
        !isAudioFile(it) && it.contentId.isEmpty() && it.id !in mosaicIds
    }
    if (otherAttachments.isNotEmpty()) {
        AttachmentBar(
            attachments = otherAttachments,
            onAttachmentClick = onAttachmentClick
        )
    }
}

private fun isImageFile(attachment: Attachment): Boolean =
    attachment.isImage || attachment.mimeType.startsWith("image/") ||
        attachment.fileName.substringAfterLast('.', "").lowercase() in setOf("jpg", "jpeg", "png", "gif", "webp")

private fun isPdfFile(attachment: Attachment): Boolean =
    attachment.mimeType.contains("pdf", ignoreCase = true) ||
        attachment.fileName.endsWith(".pdf", ignoreCase = true)

private fun isAudioFile(attachment: Attachment): Boolean =
    attachment.mimeType.startsWith("audio/") ||
        attachment.fileName.substringAfterLast('.', "").lowercase() in setOf("mp3", "m4a", "wav", "ogg")
