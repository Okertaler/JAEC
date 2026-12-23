package com.mailchat.util

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.net.Uri
import com.mailchat.MainActivity
import com.mailchat.R
import com.mailchat.data.repository.ChatRepository
import com.mailchat.service.ContactService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Publishes dynamic shortcuts so JAEC shows up in the share sheet's "direct share" row —
 * the favorites row at the top where WhatsApp lists its recent chats. Android only puts an
 * app in that row when it publishes dynamic shortcuts, so this is the mechanism that makes
 * JAEC a first-class share target.
 *
 * The shortcut set is: a "Neue E-Mail" compose shortcut (always) plus the favorite chats
 * (with their contact photo as the icon). Tapping a chat shortcut opens that chat; if the
 * shortcut was tapped from the share sheet, the shared content is delivered with it.
 *
 * Uses the framework [ShortcutManager] (minSdk 26) — [setDynamicShortcuts] replaces the whole
 * set on every refresh, which is exactly what a rebuild needs.
 */
object ShortcutHelper {

    private const val COMPOSE_SHORTCUT_ID = "compose_new_email"
    private const val MAX_CHAT_SHORTCUTS = 4
    private const val ICON_SIZE = 128

    /**
     * Category that links a dynamic shortcut to the <share-target> declared in
     * res/xml/shortcuts.xml. The Sharesheet only shows a dynamic shortcut in the
     * direct-share row when it carries a category matching a declared share target.
     */
    const val SHARE_TARGET_CATEGORY = "com.mailchat.category.SHARE_TARGET"

    /**
     * Rebuilds the dynamic shortcuts. Called on app start (and after sync) so the share
     * sheet's direct-share row stays current. Best-effort: never throws.
     */
    suspend fun refreshShortcuts(
        context: Context,
        chatRepository: ChatRepository,
        contactService: ContactService
    ) = withContext(Dispatchers.IO) {
        try {
            val sm = context.getSystemService(ShortcutManager::class.java) ?: return@withContext
            // The launcher/share sheet caps how many dynamic shortcuts an activity may publish.
            val maxShortcuts = try {
                sm.maxShortcutCountPerActivity
            } catch (_: Exception) {
                5
            }
            val maxChats = (maxShortcuts - 1).coerceIn(0, MAX_CHAT_SHORTCUTS)

            val shortcuts = mutableListOf<ShortcutInfo>()

            // 1. Compose shortcut (always first, rank 0).
            val composeIntent = InternalIntents.protect(
                context,
                Intent(context, MainActivity::class.java).apply {
                    action = Intent.ACTION_VIEW
                    putExtra("shortcut_compose", true)
                }
            )
            shortcuts.add(
                ShortcutInfo.Builder(context, COMPOSE_SHORTCUT_ID)
                    .setShortLabel(context.getString(R.string.compose_new_email))
                    .setIcon(Icon.createWithResource(context, R.drawable.ic_shortcut_compose))
                    .setIntent(composeIntent)
                    .setRank(0)
                    .setCategories(setOf(SHARE_TARGET_CATEGORY))
                    .setLongLived(true)
                    .build()
            )

            // 2. Favorite chats (marked as favorite in the app), most recent activity first,
            // with contact photos as icons. Non-favorite chats are no longer listed here.
            if (maxChats > 0) {
                val chats = chatRepository.getAllChats().first()
                    .filter { !it.hidden && it.favorite }
                    .sortedByDescending { it.lastMessageTimestamp }
                    .take(maxChats)
                val photos = contactService.getPhotoUrisByEmails(chats.map { it.participantEmail })

                chats.forEachIndexed { index, chat ->
                    val chatIntent = InternalIntents.protect(
                        context,
                        Intent(context, MainActivity::class.java).apply {
                            action = Intent.ACTION_VIEW
                            putExtra("chat_id", chat.id)
                        }
                    )
                    shortcuts.add(
                        ShortcutInfo.Builder(context, "chat_${chat.id}")
                            .setShortLabel(chat.participantName.ifBlank { chat.participantEmail })
                            .setIcon(loadIcon(context, photos[chat.participantEmail]))
                            .setIntent(chatIntent)
                            .setRank(index + 1)
                            .setCategories(setOf(SHARE_TARGET_CATEGORY))
                            .setLongLived(true)
                            .build()
                    )
                }
            }

            sm.setDynamicShortcuts(shortcuts)
        } catch (_: Exception) {
            // Publishing shortcuts is best-effort; never crash the app over it.
        }
    }

    /**
     * Loads a contact photo as a (downscaled) shortcut icon, falling back to the app icon.
     */
    private fun loadIcon(context: Context, photoUri: String?): Icon {
        if (!photoUri.isNullOrBlank()) {
            try {
                val uri = Uri.parse(photoUri)
                // First pass: read the bounds to compute a sensible sample size.
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                // Double the sample size until the image is at most ~2x the icon size.
                // NOTE: `sample` must be part of the condition — without it the loop
                // never terminates for photos larger than 2*ICON_SIZE (busy-loop bug).
                var sample = 1
                while (bounds.outWidth / (sample * 2) > ICON_SIZE || bounds.outHeight / (sample * 2) > ICON_SIZE) sample *= 2
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bitmap = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
                if (bitmap != null) {
                    return Icon.createWithBitmap(bitmap)
                }
            } catch (_: Exception) {
                // Fall through to the app icon.
            }
        }
        return Icon.createWithResource(context, R.mipmap.ic_launcher)
    }
}