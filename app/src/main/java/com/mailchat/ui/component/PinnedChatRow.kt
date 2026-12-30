@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.mailchat.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.mailchat.data.model.Chat
import com.mailchat.ui.theme.WhatsAppUnreadBadge
import com.mailchat.util.EmailGrouping

/**
 * Fixed, compact row for favorite or important chats. The overview keeps every chat; this row is
 * only an additional shortcut. Avatar drags scroll the row; vertical drags remove the chat from
 * this pinned row. Contact names intentionally have no horizontal swipe action.
 */
@Composable
fun PinnedChatRow(
    chats: List<Chat>,
    accountColors: Map<Long, Int>,
    contactPhotos: Map<String, String?>,
    contactNames: Map<String, String>,
    selectionMode: Boolean,
    selectedChatIds: Set<Long>,
    activeChatId: Long?,
    onChatClick: (Chat) -> Unit,
    onLongClick: (Chat) -> Unit,
    onSelectionToggle: (Chat) -> Unit,
    swipeUpToUnpin: Boolean,
    onVerticalSwipe: (Chat) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    var previousIds by remember { mutableStateOf(chats.map { it.id }.toSet()) }
    LaunchedEffect(chats) {
        val ids = chats.map { it.id }
        val added = ids.firstOrNull { it !in previousIds }
        if (added != null) {
            // A newly pinned chat must not disappear outside the visible part of the row.
            listState.animateScrollToItem(ids.indexOf(added))
        }
        previousIds = ids.toSet()
    }

    LazyRow(
        state = listState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(items = chats, key = { it.id }) { chat ->
            // Use the same visible name as the chat overview. A manually edited chat/contact name
            // wins; while the chat still has only its email as participantName, use the resolved
            // address-book/internal contact name instead.
            val contactName = contactNames[chat.participantEmail.lowercase()]
                ?.takeIf { it.isNotBlank() }
            val visibleName = if (chat.participantName == chat.participantEmail) {
                contactName ?: chat.participantEmail
            } else {
                chat.participantName.takeIf { it.isNotBlank() } ?: contactName ?: chat.participantEmail
            }
            PinnedChatItem(
                chat = chat,
                accountColors = accountColors,
                photoUri = contactPhotos[chat.participantEmail],
                displayName = visibleName,
                clearName = visibleName,
                selectionMode = selectionMode,
                selected = chat.id in selectedChatIds,
                active = chat.id == activeChatId,
                onClick = onChatClick,
                onLongClick = onLongClick,
                onSelectionToggle = onSelectionToggle,
                swipeUpToUnpin = swipeUpToUnpin,
                onVerticalSwipe = onVerticalSwipe
            )
        }
    }
}

@Composable
private fun PinnedChatItem(
    chat: Chat,
    accountColors: Map<Long, Int>,
    photoUri: String?,
    displayName: String?,
    clearName: String,
    selectionMode: Boolean,
    selected: Boolean,
    active: Boolean,
    onClick: (Chat) -> Unit,
    onLongClick: (Chat) -> Unit,
    onSelectionToggle: (Chat) -> Unit,
    swipeUpToUnpin: Boolean,
    onVerticalSwipe: (Chat) -> Unit
) {
    val scope = rememberCoroutineScope()
    val releaseProgress = remember { Animatable(0f) }
    var dragProgress by remember { mutableFloatStateOf(0f) }
    var animationRunning by remember { mutableStateOf(false) }
    val visualProgress = if (animationRunning) releaseProgress.value else dragProgress
    val starColor = if (chat.favorite) Color.Red else Color(0xFFF9A825)

    Box(
        modifier = Modifier
            .width(80.dp)
            .verticalUnpinGesture(
                chatId = chat.id,
                swipeUp = swipeUpToUnpin,
                enabled = !animationRunning,
                onProgress = { dragProgress = it },
                onComplete = { completed ->
                    if (completed && !animationRunning) {
                        animationRunning = true
                        scope.launch {
                            releaseProgress.snapTo(0.65f)
                            dragProgress = 0f
                            releaseProgress.animateTo(1f, tween(180))
                            delay(120)
                            onVerticalSwipe(chat)
                            releaseProgress.animateTo(0f, tween(120))
                            animationRunning = false
                        }
                    } else if (!animationRunning) {
                        dragProgress = 0f
                    }
                },
                onCancel = { if (!animationRunning) dragProgress = 0f }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (active || selected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.surface
                )
                .padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (selectionMode) {
                Checkbox(
                    checked = selected,
                    onCheckedChange = { onSelectionToggle(chat) },
                    modifier = Modifier.size(24.dp)
                )
            }
            PinnedAvatar(
                chat = chat,
                accountColors = accountColors,
                photoUri = photoUri,
                displayName = displayName,
                onClick = {
                    if (selectionMode) onSelectionToggle(chat) else onClick(chat)
                },
                onLongClick = { onLongClick(chat) }
            )
            Box(
                modifier = Modifier
                    .width(76.dp)
                    .height(24.dp)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = clearName,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                    modifier = Modifier
                        .width(74.dp)
                        .padding(horizontal = 3.dp, vertical = 1.dp)
                )
            }
        }
        if (visualProgress > 0.01f) {
            CrossedStarIndicator(
                progress = visualProgress,
                color = starColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

/** Tracks a deliberate vertical unpin gesture and reports its progress to the animated star. */
private fun Modifier.verticalUnpinGesture(
    chatId: Long,
    swipeUp: Boolean,
    enabled: Boolean,
    onProgress: (Float) -> Unit,
    onComplete: (Boolean) -> Unit,
    onCancel: () -> Unit
): Modifier = this.pointerInput(chatId, swipeUp, enabled) {
    if (!enabled) return@pointerInput
    val threshold = with(density) { 64.dp.toPx() }
    var total = 0f
    detectVerticalDragGestures(
        onDragStart = {
            total = 0f
            onProgress(0f)
        },
        onVerticalDrag = { change, amount ->
            total += amount
            val inDirection = if (swipeUp) total < 0f else total > 0f
            val progress = if (inDirection) {
                (kotlin.math.abs(total) / threshold).coerceIn(0f, 1f)
            } else {
                0f
            }
            onProgress(progress)
            if (progress > 0f) change.consume()
        },
        onDragEnd = {
            val completed = if (swipeUp) total <= -threshold else total >= threshold
            onComplete(completed)
        },
        onDragCancel = {
            onProgress(0f)
            onCancel()
        }
    )
}

/** Animated crossed-out star shown while a pinned chat is being removed from its row. */
@Composable
private fun CrossedStarIndicator(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(64.dp)
            .graphicsLayer(
                alpha = progress,
                scaleX = 0.65f + 0.35f * progress,
                scaleY = 0.65f + 0.35f * progress,
                rotationZ = (1f - progress) * -25f
            )
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f))
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = LucideIcons.Star,
            contentDescription = null,
            tint = color,
            modifier = Modifier.fillMaxSize()
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawLine(
                color = color,
                start = Offset(size.width * 0.12f, size.height * 0.12f),
                end = Offset(size.width * 0.88f, size.height * 0.88f),
                strokeWidth = 3.dp.toPx()
            )
        }
    }
}

@Composable
private fun PinnedAvatar(
    chat: Chat,
    accountColors: Map<Long, Int>,
    photoUri: String?,
    displayName: String?,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val isGroup = EmailGrouping.isGroupKey(chat.participantEmail)
    val shownName = displayName?.takeIf { it.isNotBlank() } ?: chat.participantName
    val involvedAccountIds = (if (chat.accountIdList.isNotEmpty()) chat.accountIdList else listOf(chat.accountId))
        .distinct().sorted()
    val pieColors = involvedAccountIds.mapNotNull { accountColors[it] }
    val avatarColor = accountColors[chat.accountId] ?: 0xFF128C7E.toInt()

    Box(
        modifier = Modifier
            .size(52.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        when {
            isGroup -> Box(modifier = Modifier.size(52.dp)) {
                GroupAvatar(color = avatarColor, size = 52)
                PieRingBorder(
                    colors = pieColors.ifEmpty { listOf(avatarColor) },
                    modifier = Modifier.fillMaxSize()
                )
            }
            photoUri != null -> {
                AsyncImage(
                    model = photoUri,
                    contentDescription = shownName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .then(
                            if (pieColors.size > 1) Modifier
                            else Modifier.border(2.dp, Color(avatarColor), CircleShape)
                        )
                )
                if (pieColors.size > 1) {
                    PieRingBorder(colors = pieColors, modifier = Modifier.fillMaxSize())
                }
            }
            else -> Box(modifier = Modifier.size(52.dp)) {
                AccountAvatar(
                    name = shownName,
                    color = avatarColor,
                    size = 52,
                    colors = if (pieColors.size > 1) pieColors else emptyList()
                )
                PieRingBorder(
                    colors = pieColors.ifEmpty { listOf(avatarColor) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.85f))
                .padding(1.dp)
        ) {
            if (chat.favorite) {
                Icon(
                    imageVector = LucideIcons.Star,
                    contentDescription = null,
                    tint = Color.Red,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (chat.important) {
                Icon(
                    imageVector = LucideIcons.Star,
                    contentDescription = null,
                    tint = Color(0xFFF9A825),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        if (chat.unreadCount > 0) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(WhatsAppUnreadBadge),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (chat.unreadCount > 99) "99+" else chat.unreadCount.toString(),
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}
