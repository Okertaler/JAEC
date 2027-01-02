package com.mailchat.ui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.mailchat.R
import com.mailchat.data.model.Attachment
import com.mailchat.data.model.Message
import com.mailchat.ui.component.PollAppearanceTheme
import com.mailchat.ui.theme.ChatBubbleColors
import com.mailchat.ui.theme.WhatsAppBubbleIn
import com.mailchat.ui.theme.WhatsAppBubbleOut
import com.mailchat.ui.theme.WhatsAppDarkBubbleIn
import com.mailchat.ui.theme.WhatsAppDarkBubbleOut
import com.mailchat.ui.theme.WhatsAppDarkTextSecondary
import com.mailchat.ui.theme.WhatsAppTextSecondary
import com.mailchat.util.AttachmentUtils
import com.mailchat.util.DateUtils
import com.mailchat.util.PdfPreviewRenderer
import com.mailchat.util.PollAppearance
import com.mailchat.util.SettingsUtils
import com.mailchat.util.normalizeWhitespace
import com.mailchat.util.stripHtml

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatBubble(
    message: Message,
    attachments: List<Attachment> = emptyList(),
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onAttachmentClick: ((Attachment) -> Unit)? = null,
    onImageClick: ((Attachment) -> Unit)? = null,
    senderName: String? = null,
    senderPhotoUri: String? = null,
    isGroup: Boolean = false,
    isSummarizing: Boolean = false,
    isEncrypted: Boolean = false,
    /** Creation time of the currently verified contact key; enables trusted signature display. */
    verifiedContactKeyCreated: Long? = null,
    onImportKey: (() -> Unit)? = null,
    /** When set, this message is a scheduled (delayed) send: show a countdown + stop button. */
    pendingSend: com.mailchat.util.PendingSend? = null,
    onStopSend: (() -> Unit)? = null,
    /** Offline mode: true while this message is queued in the outbox (not sent yet). Shows a
     *  small "sending…" marker below the bubble until the email goes out. */
    queued: Boolean = false,
    /** Number of identical stored messages represented by this bubble. */
    groupedCount: Int = 1,
    /** When set, a yellow "Bewerten" (rate) chip hangs below the bubble; tapping it opens the
     *  rating dialog. Only passed for chats that allow replies (not for no-reply chats). */
    onRate: (() -> Unit)? = null,
    /** All ratings for this message (one per rater, e.g. in group chats). The chosen smileys are
     *  shown below the bubble (one chip per rater); WHO rated is not shown in the chat — it is
     *  visible in the message's details dialog. */
    ratings: List<com.mailchat.data.model.MessageRating> = emptyList(),
    /** When set, tapping a tag chip (a spam category other than newsletter/unwanted, or the custom
     *  tag) opens the message's details dialog. */
    onShowDetails: (() -> Unit)? = null,
    /** When set, tapping the "Newsletter" or "Ungewollt" spam tag opens the newsletter
     *  unsubscribe dialog (List-Unsubscribe). */
    onUnsubscribeTag: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isOutgoing = !message.isIncoming
    val darkTheme = when (com.mailchat.util.SettingsUtils.getDarkMode(context)) {
        com.mailchat.util.SettingsUtils.DARK_MODE_LIGHT -> false
        com.mailchat.util.SettingsUtils.DARK_MODE_DARK -> true
        else -> isSystemInDarkTheme()
    }
    val appearance = remember(message.body, message.bodyFull) {
        PollAppearance.fromBody(message.bodyFull.ifBlank { message.body }) ?: PollAppearance()
    }
    val cleanBody = remember(message.body, message.bodyFull) {
        PollAppearance.stripFromBody(message.body.ifBlank { message.bodyFull })
            .stripHtml().normalizeWhitespace()
    }
    // The custom-tag field may hold a comma-separated list; the badge below the bubble shows
    // only the first tag (the full list stays available in the tag dialogs).
    val firstTag = remember(message.customTag) {
        message.customTag.split(",").map { it.trim() }.firstOrNull { it.isNotBlank() } ?: ""
    }
    val isPgpKeyEmail = remember(message.bodyFull) { message.bodyFull.contains("MAILCHAT_PGP:") }
    val transcriptionText = remember(message.transcription) {
        com.mailchat.util.EmailStatusText.quotedTranscription(message.transcription)
    }
    // Sticky notes always show their own text — never an AI summary (they are local notes,
    // not emails, and must not be summarized). Voice transcripts use their quoted text instead
    // of an additional AI summary.
    val hasAiSummary = !message.isStickyNote && transcriptionText.isEmpty() && message.summary.isNotBlank()
    val displayBody = if (isPgpKeyEmail) {
        stringResource(com.mailchat.R.string.pgp_key_received)
    } else if (transcriptionText.isNotEmpty()) {
        transcriptionText
    } else if (hasAiSummary) {
        message.summary.normalizeWhitespace()
    } else {
        cleanBody
    }
    // Sticky notes (Notizzettel) use the selected color (yellow default, pink, orange, purple) —
    // they are local notes, never sent.
    val noteColor = com.mailchat.util.StickyNoteColors.byKey(message.stickyNoteColor)
    SettingsUtils.chatAppearanceVersion.value
    val incomingBubbleColorKey = SettingsUtils.getChatIncomingBubbleColor(context)
    val outgoingBubbleColorKey = SettingsUtils.getChatOutgoingBubbleColor(context)
    val activeBubbleColorKey = if (isOutgoing) outgoingBubbleColorKey else incomingBubbleColorKey
    val activeBubblePreset = ChatBubbleColors.preset(activeBubbleColorKey)
    val defaultBubbleColor = if (message.isStickyNote) {
        if (darkTheme) noteColor.bubbleDark else noteColor.bubbleLight
    } else if (isOutgoing) {
        ChatBubbleColors.background(outgoingBubbleColorKey, darkTheme)
            ?: if (darkTheme) WhatsAppDarkBubbleOut else WhatsAppBubbleOut
    } else {
        ChatBubbleColors.background(incomingBubbleColorKey, darkTheme)
            ?: if (darkTheme) WhatsAppDarkBubbleIn else WhatsAppBubbleIn
    }
    val defaultBubbleTextColor = if (message.isStickyNote) {
        if (darkTheme) noteColor.textDark else noteColor.textLight
    } else {
        ChatBubbleColors.text(activeBubbleColorKey, darkTheme, MaterialTheme.colorScheme.onSurface)
    }
    val bubbleColor = appearance.backgroundColor.takeIf { it != 0L }?.let { Color(it) }
        ?: defaultBubbleColor
    val bubbleTextColor = appearance.textColor.takeIf { it != 0L }?.let { Color(it) }
        ?: defaultBubbleTextColor
    val bubbleSecondaryTextColor = if (message.isStickyNote) {
        if (darkTheme) noteColor.textDark else noteColor.textLight
    } else {
        ChatBubbleColors.secondaryText(
            activeBubbleColorKey,
            darkTheme,
            if (darkTheme) WhatsAppDarkTextSecondary else WhatsAppTextSecondary
        )
    }
    val bubbleSubjectColor = if (activeBubblePreset != null) {
        bubbleTextColor
    } else {
        MaterialTheme.colorScheme.primary
    }
    val shape = if (isOutgoing) {
        RoundedCornerShape(12.dp, 12.dp, 4.dp, 12.dp)
    } else {
        RoundedCornerShape(12.dp, 12.dp, 12.dp, 4.dp)
    }

    // Nur lokal vorliegende Anhänge/Einbettungen anzeigen - niemals Remote-URLs laden.
    // PDF page-one previews are rendered locally and then share the existing image mosaic.
    var pdfPreviewFiles by remember { mutableStateOf<Map<Long, java.io.File>>(emptyMap()) }
    LaunchedEffect(attachments, message.isSpam) {
        if (message.isSpam) {
            pdfPreviewFiles = emptyMap()
            return@LaunchedEffect
        }
        val previews = withContext(Dispatchers.IO) {
            attachments.filter { isPdfFile(it) }.take(4).mapNotNull { att ->
                AttachmentUtils.resolveFile(context, att)?.let { file ->
                    PdfPreviewRenderer.renderFirstPage(context, file, att.id)?.let { att.id to it }
                }
            }.toMap()
        }
        pdfPreviewFiles = previews
    }
    // Up to 4 images/PDF previews are shown as a mosaic at the top of the bubble;
    // the rest fall back to the attachment bar below.
    val mosaicImages = attachments.mapNotNull { att ->
        when {
            isImageFile(att) -> AttachmentUtils.resolveFile(context, att)?.let { att to it }
            isPdfFile(att) && !message.isSpam -> pdfPreviewFiles[att.id]?.let { att to it }
            else -> null
        }
    }.take(4)
    val singleImageUri = if (mosaicImages.size == 1) mosaicImages[0].second.absolutePath else null
    val openMosaicAttachment: (Attachment) -> Unit = { att ->
        if (isPdfFile(att)) {
            (onAttachmentClick ?: onImageClick)?.invoke(att)
        } else {
            onImageClick?.invoke(att)
        }
    }

    // Aspect ratio (height/width) of the single image, decoded cheaply (bounds only) so the
    // bubble image keeps its natural proportions instead of a fixed height.
    var imageAspectRatio by remember(singleImageUri) { mutableStateOf(1f) }
    LaunchedEffect(singleImageUri) {
        singleImageUri?.let { uri ->
            imageAspectRatio = withContext(Dispatchers.IO) {
                runCatching {
                    val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    android.graphics.BitmapFactory.decodeFile(uri, opts)
                    val w = opts.outWidth
                    val h = opts.outHeight
                    if (w > 0 && h > 0) h.toFloat() / w else 1f
                }.getOrDefault(1f)
            }
        }
    }

    PollAppearanceTheme(appearance, fillMaxSize = false, applyBackground = false) {
        BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // The bubble may grow to the full available width (screen width minus the row
        // padding) so long AI summaries are not truncated. Short messages still wrap to
        // their content width.
        val bubbleMaxWidth = (maxWidth - 56.dp).coerceAtLeast(0.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isOutgoing) 48.dp else 8.dp,
                    end = if (isOutgoing) 8.dp else 48.dp,
                    bottom = 8.dp
                ),
            horizontalArrangement = if (isOutgoing) Arrangement.End else Arrangement.Start
        ) {
            Column(
                modifier = Modifier
                    // Image and text bubbles share the same width cap so an image bubble
                    // is never wider than a text bubble.
                    .widthIn(max = bubbleMaxWidth)
                    .align(Alignment.Bottom)
            ) {
                // The sending email address is no longer shown above outgoing bubbles (it is
                // visible in the message's details dialog).
                if (!isOutgoing && isGroup && senderName != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 2.dp)
                    ) {
                        if (senderPhotoUri != null) {
                            AsyncImage(
                                model = senderPhotoUri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = senderName,
                            style = chatTextStyle(MaterialTheme.typography.labelSmall),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                // Email authentication badge: only an explicitly server-verified status may
                // produce a green badge. Message-supplied Authentication-Results/Received-SPF
                // headers are untrusted and are shown as unverified instead.
                val authVerified = message.isIncoming && !message.isStickyNote &&
                    com.mailchat.util.EmailAuth.isServerVerified(message.authStatus) &&
                    !com.mailchat.util.EmailAuth.hasFailure(message.authStatus) &&
                    !com.mailchat.util.EmailAuth.isUnauthenticated(message.authStatus)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .align(if (isOutgoing) Alignment.End else Alignment.Start)
                        .then(if (message.isSpam || message.summary.isNotBlank() || transcriptionText.isNotEmpty() || firstTag.isNotBlank() || isEncrypted || message.isStickyNote || authVerified) Modifier.padding(bottom = 2.dp) else Modifier)
                ) {
                    // Sticky note (Notizzettel): local note, never sent as an email.
                    if (message.isStickyNote) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(noteColor.accent)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = LucideIcons.StickyNote,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(com.mailchat.R.string.sticky_note_not_sent),
                                    style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                    color = Color(0xFF5D4037)
                                )
                            }
                        }
                    }
                    if (isEncrypted) {
                        // Tapping the encryption badge opens the message's details dialog.
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF4CAF50))
                                .then(onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } } ?: Modifier)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(10.dp),
                                tint = Color.White
                            )
                        }
                    }
                    // Pink microphone tag: marks a message whose audio was transcribed by AI.
                    if (transcriptionText.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFFE91E63))
                                .then(onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } } ?: Modifier)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = LucideIcons.Mic,
                                    contentDescription = stringResource(R.string.ai_transcribed),
                                    modifier = Modifier.size(10.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.ai_transcribed_short),
                                    style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                    color = Color.White
                                )
                            }
                        }
                    }
                    // A green double check is shown only after an actual MDN "displayed" or
                    // "processed" receipt; a requested receipt alone never gets a green check.
                    if (isOutgoing && message.readReceiptStatus == com.mailchat.util.ReadReceipt.STATUS_READ) {
                        Icon(
                            imageVector = LucideIcons.CheckCheck,
                            contentDescription = stringResource(R.string.read_receipt_read),
                            tint = Color(0xFF4CAF50),
                            modifier = Modifier
                                .size(14.dp)
                                .then(onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } } ?: Modifier)
                        )
                    }
                    // Signature status badge (incoming messages that were signed + encrypted).
                    // Only set for incoming mail, so this naturally limits the badge to those.
                    // Only OpenPGP's UNVERIFIED status may be upgraded after explicit contact
                    // verification. S/MIME VERIFIED requires the full trust/revocation checks.
                    val sigStatus = resolveSignatureStatus(message, verifiedContactKeyCreated)
                    if (sigStatus.isNotBlank()) {
                        val sigColor = when (sigStatus) {
                            "TRUSTED" -> Color(0xFF4CAF50)
                            "INVALID" -> Color(0xFFD32F2F)
                            else -> Color(0xFFF9A825) // VERIFIED/UNVERIFIED/NOT_SIGNED/NO_KEY
                        }
                        val sigIcon = when (sigStatus) {
                            "TRUSTED" -> LucideIcons.CircleCheck
                            "INVALID" -> LucideIcons.X
                            "VERIFIED", "UNVERIFIED" -> LucideIcons.ShieldAlert
                            else -> LucideIcons.AlertTriangle
                        }
                        val sigLabel = when (sigStatus) {
                            "TRUSTED" -> stringResource(R.string.sig_verified)
                            "VERIFIED", "UNVERIFIED" -> stringResource(R.string.sig_unverified)
                            "INVALID" -> stringResource(R.string.sig_invalid)
                            "NOT_SIGNED" -> stringResource(R.string.sig_not_signed)
                            else -> stringResource(R.string.sig_no_key)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(sigColor)
                                // Tapping the signature badge opens the message's details dialog.
                                .then(onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } } ?: Modifier)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = sigIcon,
                                    contentDescription = if (sigStatus == "TRUSTED") {
                                        stringResource(R.string.sig_verified)
                                    } else null,
                                    modifier = Modifier.size(10.dp),
                                    tint = Color.White
                                )
                                if (sigStatus != "TRUSTED") {
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = sigLabel,
                                        style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                    // Authentication badge: green only for a trusted server result with at
                    // least one pass and no failure. No badge for unverified/unknown mail.
                    if (authVerified) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF4CAF50))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = LucideIcons.CircleCheck,
                                    contentDescription = null,
                                    modifier = Modifier.size(10.dp),
                                    tint = Color.White
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = stringResource(R.string.auth_verified),
                                    style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                    color = Color.White
                                )
                            }
                        }
                    }
                    if (message.isSpam) {
                        val spamColor = when (message.spamCategory) {
                            "phishing" -> Color(0xFFD32F2F)
                            "unwanted_ad" -> Color(0xFFF9A825)
                            "newsletter" -> Color(0xFF388E3C)
                            else -> MaterialTheme.colorScheme.error
                        }
                        val spamLabel = when (message.spamCategory) {
                            "phishing" -> stringResource(R.string.spam_phishing)
                            "unwanted_ad" -> stringResource(R.string.spam_unwanted)
                            "newsletter" -> stringResource(R.string.spam_newsletter)
                            else -> stringResource(R.string.spam)
                        }
                        // Tapping the tag opens the message's details dialog — except for the
                        // "Newsletter" and "Ungewollt" tags, which open the unsubscribe dialog
                        // (List-Unsubscribe) instead.
                        val spamTagClick = if (message.spamCategory == "newsletter" || message.spamCategory == "unwanted_ad") {
                            onUnsubscribeTag?.let { fn -> Modifier.clickable { fn.invoke() } }
                        } else {
                            onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(spamColor)
                                .then(spamTagClick ?: Modifier)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = spamLabel,
                                style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                color = Color.White
                            )
                        }
                    }
                    // No "AI" badge for sticky notes (they are never summarized).
                    if (!message.isStickyNote && transcriptionText.isEmpty() && message.summary.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF7C4DFF))
                                // Tapping the AI badge opens the message's details dialog.
                                .then(onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } } ?: Modifier)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Icon(
                                imageVector = LucideIcons.Bot,
                                contentDescription = stringResource(R.string.ai_summarize),
                                modifier = Modifier.size(12.dp),
                                tint = Color.White
                            )
                        }
                    }
                    if (firstTag.isNotBlank()) {
                        // Tapping the custom tag opens the message's details dialog.
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF1565C0))
                                .then(onShowDetails?.let { fn -> Modifier.clickable { fn.invoke() } } ?: Modifier)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = firstTag,
                                style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                color = Color.White
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .clip(shape)
                        .background(bubbleColor)
                        .then(
                            if (onClick != null || onLongClick != null) {
                                Modifier.combinedClickable(
                                    onClick = { onClick?.invoke() },
                                    onLongClick = { onLongClick?.invoke() }
                                )
                            } else Modifier
                        )
                ) {
                if (mosaicImages.isNotEmpty()) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val bubbleWidth = maxWidth
                        if (mosaicImages.size == 1) {
                            val (att, file) = mosaicImages[0]
                            // Keep the natural aspect ratio, but cap the height so the image
                            // can't be more than 2x taller than wide (crop beyond that).
                            val maxRatio = 2f
                            val targetHeight = (bubbleWidth * imageAspectRatio)
                                .coerceAtMost(bubbleWidth * maxRatio)
                            AsyncImage(
                                model = file.absolutePath,
                                contentDescription = att.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(targetHeight)
                                    .clip(shape)
                                    .clickable { openMosaicAttachment(att) }
                            )
                        } else {
                            // 2-4 images: square tiles in a grid (2 / 2+1 / 2x2), never wider
                            // than the bubble.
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
                                        row.forEach { (att, file) ->
                                            AsyncImage(
                                                model = file.absolutePath,
                                                contentDescription = att.fileName,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(tile)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { openMosaicAttachment(att) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = message.subject,
                        style = chatTextStyle(MaterialTheme.typography.labelSmall),
                        color = bubbleSubjectColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    if (isSummarizing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(32.dp),
                                strokeWidth = 3.dp,
                                color = Color(0xFF7C4DFF)
                            )
                        }
                    } else {
                        Text(
                            text = displayBody,
                            style = chatTextStyle(MaterialTheme.typography.bodyMedium),
                            color = bubbleTextColor,
                            // AI summaries must be shown in full (they are short, ~5 lines);
                            // regular message bodies stay truncated to 6 lines.
                            maxLines = if (hasAiSummary) Int.MAX_VALUE else 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (isPgpKeyEmail && onImportKey != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        androidx.compose.material3.Button(
                            onClick = { onImportKey() },
                            modifier = Modifier.fillMaxWidth(),
                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF4CAF50)
                            )
                        ) {
                            Icon(
                                LucideIcons.KeyRound,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(com.mailchat.R.string.import_key))
                        }
                    }

                    val audioAttachments = attachments.filter { isAudioFile(it) }
                    // Images already shown in the mosaic above must not appear again in the bar.
                    val mosaicIds = mosaicImages.map { it.first.id }.toSet()
                    val otherAttachments = attachments.filter {
                        !isAudioFile(it) && it.contentId.isEmpty() && it.id !in mosaicIds
                    }
                    if (audioAttachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        audioAttachments.forEach { audio ->
                            AudioPlayer(attachment = audio)
                            Spacer(modifier = Modifier.height(4.dp))
                        }
                    }
                    if (otherAttachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AttachmentBar(
                            attachments = otherAttachments,
                            onAttachmentClick = onAttachmentClick
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Note: the rating smiley is no longer shown here — the "Bewerten" chip
                        // below the bubble carries the rating (and re-opens the dialog on tap).
                        if (message.isProcessed) {
                            Icon(
                                imageVector = LucideIcons.CircleCheck,
                                contentDescription = null,
                                tint = Color(0xFF2E7D32),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (message.isTodo) {
                            Icon(
                                imageVector = LucideIcons.Flag,
                                contentDescription = null,
                                tint = Color(0xFFD32F2F),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (groupedCount > 1) {
                            Text(
                                text = "${groupedCount}×",
                                style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                color = bubbleSecondaryTextColor,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                        Text(
                            text = DateUtils.formatChatBubble(context, message.timestamp),
                            style = chatTextStyle(MaterialTheme.typography.labelSmall),
                            color = bubbleSecondaryTextColor
                        )
                    }

                    // Delayed send: countdown pinned below the message until the email goes out.
                    pendingSend?.let { pending ->
                        SendCountdown(
                            scheduledTime = pending.scheduledTime,
                            onStop = { onStopSend?.invoke() }
                        )
                    }

                    // Offline mode: the email is queued (composed while offline) and will be
                    // sent automatically once the device is back online.
                    if (queued) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            Icon(
                                LucideIcons.Clock,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp),
                                tint = if (darkTheme) WhatsAppDarkTextSecondary else WhatsAppTextSecondary
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = stringResource(com.mailchat.R.string.queued_sending),
                                style = chatTextStyle(MaterialTheme.typography.labelSmall),
                                color = bubbleSecondaryTextColor
                            )
                        }
                    }
                }
                }
                // Rate (Bewerten): chips hanging below the bubble with a transparent background.
                // Unrated incoming messages: a black laughing smiley with a pen (tapping opens the
                // rating dialog). Rated messages: the chosen smileys replace the pen-smiley — one
                // chip per rater, side by side (group chats: several people can rate the same
                // message). WHO rated is not shown here (it is in the message's details dialog).
                // The rating entry point (pen-smiley + tap) is only offered for incoming messages
                // (onRate != null): the sender cannot rate their own outgoing emails. Existing
                // ratings (e.g. from the chat partner) are still shown on outgoing messages, but
                // are not clickable there.
                val validRatings = ratings.filter { com.mailchat.util.EmailRating.isValid(it.rating) }
                val legacyRating = message.rating.takeIf { com.mailchat.util.EmailRating.isValid(it) }
                if (onRate != null || validRatings.isNotEmpty() || legacyRating != null) {
                    Row(
                        modifier = Modifier
                            .align(if (isOutgoing) Alignment.End else Alignment.Start)
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .then(if (onRate != null) Modifier.clickable { onRate.invoke() } else Modifier)
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when {
                            validRatings.isNotEmpty() -> validRatings.forEach { r ->
                                Text(
                                    text = r.rating,
                                    style = chatTextStyle(MaterialTheme.typography.titleMedium)
                                )
                            }
                            legacyRating != null -> Text(
                                // Fallback for messages without per-rater rows (e.g. sticky notes,
                                // which are rated locally only).
                                text = legacyRating,
                                style = chatTextStyle(MaterialTheme.typography.titleMedium)
                            )
                            else -> Icon(
                                painter = androidx.compose.ui.res.painterResource(R.drawable.ic_rate_smiley),
                                contentDescription = stringResource(R.string.rate_email),
                                modifier = Modifier.size(18.dp),
                                // Black on light backgrounds; white in dark theme so the icon
                                // stays visible on the dark chat background.
                                tint = if (darkTheme) Color.White else Color.Black
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

/**
 * Countdown for a scheduled (delayed) send, pinned below the message bubble:
 * "Wird in 0:45 gesendet" + a stop button. Ticks twice a second so the label stays accurate.
 */
@Composable
private fun SendCountdown(scheduledTime: Long, onStop: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(scheduledTime) {
        while (true) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    val remainingMs = (scheduledTime - now).coerceAtLeast(0L)
    val totalSeconds = (remainingMs + 999L) / 1000L
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    val label = if (minutes > 0) {
        String.format(java.util.Locale.getDefault(), "%d:%02d", minutes, seconds)
    } else {
        String.format(java.util.Locale.getDefault(), "%02d", seconds)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = LucideIcons.Clock,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = stringResource(com.mailchat.R.string.send_countdown, label),
            style = chatTextStyle(MaterialTheme.typography.labelSmall),
            color = Color(0xFF1565C0)
        )
        Spacer(modifier = Modifier.width(8.dp))
        TextButton(onClick = onStop) {
            Text(
                text = stringResource(com.mailchat.R.string.stop_send),
                color = Color(0xFFD32F2F)
            )
        }
    }
}

private fun isAudioFile(attachment: Attachment): Boolean {
    val name = attachment.fileName.lowercase()
    val mime = attachment.mimeType.lowercase()
    return name.endsWith(".m4a") || name.endsWith(".mp3") || name.endsWith(".ogg") ||
        name.endsWith(".wav") || name.endsWith(".aac") ||
        mime.startsWith("audio/")
}

private fun isPdfFile(attachment: Attachment): Boolean {
    val name = attachment.fileName.lowercase()
    val mime = attachment.mimeType.lowercase()
    return mime == "application/pdf" || name.endsWith(".pdf")
}

private fun isImageFile(attachment: Attachment): Boolean {
    val name = attachment.fileName.lowercase()
    val mime = attachment.mimeType.lowercase()
    return mime.startsWith("image/") || name.endsWith(".jpg") || name.endsWith(".jpeg") ||
        name.endsWith(".png") || name.endsWith(".gif") || name.endsWith(".webp")
}

