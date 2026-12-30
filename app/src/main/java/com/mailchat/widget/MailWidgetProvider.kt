package com.mailchat.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.RemoteViews
import com.mailchat.MainActivity
import com.mailchat.R
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.model.Message
import com.mailchat.util.InternalIntents
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Home-screen widget with a native scrolling ListView. The list is backed by
 * [MailWidgetListService]; each row keeps its own chat/detail PendingIntent. The header and empty
 * view only bring the app to the foreground.
 */
class MailWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    /**
     * Called when the widget is first bound and whenever the user resizes it. We simply rebuild
     * the widget — [buildWidget] reads the current height live from the AppWidgetManager and
     * shows as many item slots as fit.
     */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        // The widget was resized (or just bound). Rebuild it — buildWidget reads the current
        // height live from the options bundle and shows as many item slots as fit.
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    companion object {
        // Base offset for per-item PendingIntent request codes so they never collide with the
        // header (1), the empty view (0) or the notification request codes (chatId).
        const val REQUEST_CODE_ITEM_BASE = 2_000_000

        /**
         * (Re)builds the widget with id [appWidgetId]. Public so the app can refresh it after
         * new emails arrive (e.g. after a sync).
         */
        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            // Always fetch the maximum number of slots; buildWidget decides how many of them
            // actually fit into the widget's current height.
            val limit = Int.MAX_VALUE
            val contentMode = SettingsUtils.getWidgetContentMode(context)

            // Fetch the emails on a background thread (database access must not block the main
            // thread), then build and apply the widget on the main thread.
            CoroutineScope(Dispatchers.Main.immediate).launch {
                val messages = withContext(Dispatchers.IO) {
                    try {
                        val db = MailchatDatabase.getInstance(context)
                        when (contentMode) {
                            SettingsUtils.WIDGET_CONTENT_UNREAD -> db.messageDao().getUnreadMessages(limit)
                            SettingsUtils.WIDGET_CONTENT_TODO -> db.messageDao().getTodoMessages(limit)
                            SettingsUtils.WIDGET_CONTENT_PROCESSED -> db.messageDao().getProcessedMessages(limit)
                            else -> db.messageDao().getLatestMessages(limit)
                        }
                    } catch (e: Exception) {
                        emptyList()
                    }
                }
                try {
                    buildWidget(context, appWidgetManager, appWidgetId, messages)
                    android.util.Log.i("MailchatWidget", "buildWidget OK: ${messages.size} messages, appWidgetId=$appWidgetId")
                } catch (e: Exception) {
                    android.util.Log.e("MailchatWidget", "buildWidget FAILED", e)
                }
            }
        }

        private fun buildWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int,
            messages: List<Message>
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_mail_list)

            // Background color and transparency (user-configurable). Every color has drawables
            // for all 10% steps, so RemoteViews can retain the rounded widget shape.
            val colorKey = SettingsUtils.getWidgetColor(context)
            val transparency = SettingsUtils.getWidgetTransparency(context)
            val bgRes = WidgetColorResources.backgroundResource(colorKey, transparency / 10)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            val colorPreset = WidgetColors.preset(colorKey)
            val textColor = colorPreset?.text ?: 0xFFFFFFFF.toInt()
            val secondaryTextColor = colorPreset?.secondaryText
                ?: 0xB3FFFFFF.toInt()
            views.setTextColor(R.id.widget_title, textColor)
            views.setTextColor(R.id.widget_empty, textColor)

            // User-configurable font size (small / normal / large) — a scale factor applied
            // onto the base sp sizes defined in widget_mail_list.xml.
            val fontScale = SettingsUtils.getWidgetFontScale(context)
            fun scaledSp(baseSp: Int): Float = (baseSp * fontScale).toFloat()

            // Privacy mode: when notification masking is on, the widget must not reveal sender,
            // subject or preview. Instead of the email list it shows a single neutral message that
            // only states that mail has arrived (the item slots are hidden below via showCount = 0).
            val masked = SettingsUtils.isNotificationMaskingEnabled(context)
            // Empty view text depends on the content mode (latest vs. unread), or the masked notice.
            val contentMode = SettingsUtils.getWidgetContentMode(context)
            val contentModeLabel = when (contentMode) {
                SettingsUtils.WIDGET_CONTENT_UNREAD -> context.getString(R.string.widget_content_unread)
                SettingsUtils.WIDGET_CONTENT_TODO -> context.getString(R.string.widget_content_todo)
                SettingsUtils.WIDGET_CONTENT_PROCESSED -> context.getString(R.string.widget_content_processed)
                else -> context.getString(R.string.widget_content_latest)
            }
            views.setTextViewText(
                R.id.widget_title,
                "${context.getString(R.string.app_name)} · $contentModeLabel"
            )
            val emptyText = when {
                masked && messages.isNotEmpty() -> context.getString(R.string.notification_masked_title)
                contentMode == SettingsUtils.WIDGET_CONTENT_UNREAD -> context.getString(R.string.widget_no_unread_emails)
                contentMode == SettingsUtils.WIDGET_CONTENT_TODO -> context.getString(R.string.widget_no_todo_emails)
                contentMode == SettingsUtils.WIDGET_CONTENT_PROCESSED -> context.getString(R.string.widget_no_processed_emails)
                else -> context.getString(R.string.widget_no_emails)
            }
            views.setTextViewText(R.id.widget_empty, emptyText)
            views.setTextViewTextSize(R.id.widget_empty, android.util.TypedValue.COMPLEX_UNIT_SP, scaledSp(13))

            // Tapping the header only brings the app to the foreground (NEW_TASK + CLEAR_TOP
            // reuse the existing task instead of starting a second instance).
            val headerIntent = InternalIntents.protect(
                context,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
            val headerPendingIntent = PendingIntent.getActivity(
                context, 1, headerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_header, headerPendingIntent)

            // Three-dot menu in the header: opens the app directly on the widget settings
            // (the flag is consumed by MainActivity → MailchatNavHost → SettingsScreen).
            val settingsIntent = InternalIntents.protect(
                context,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra("open_widget_settings", true)
                }
            )
            val settingsPendingIntent = PendingIntent.getActivity(
                context, 2, settingsIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_settings, settingsPendingIntent)

            // Tapping the empty view only brings the app to the foreground.
            val emptyIntent = InternalIntents.protect(
                context,
                Intent(context, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
            val emptyPendingIntent = PendingIntent.getActivity(
                context, 0, emptyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_empty, emptyPendingIntent)

            // Collection widgets require a PendingIntent template on the ListView. Each row
            // supplies only its chat/message extras as a fill-in intent.
            val openChatTemplateIntent = InternalIntents.protect(
                context,
                Intent(context, MainActivity::class.java).apply {
                    action = "com.mailchat.action.OPEN_WIDGET_CHAT"
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                }
            )
            val openChatTemplate = PendingIntent.getActivity(
                context,
                REQUEST_CODE_ITEM_BASE + appWidgetId,
                openChatTemplateIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            )
            views.setPendingIntentTemplate(R.id.widget_list, openChatTemplate)
            val adapterIntent = Intent(context, MailWidgetListService::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                data = android.net.Uri.parse(toUri(Intent.URI_INTENT_SCHEME))
            }
            views.setRemoteAdapter(R.id.widget_list, adapterIntent)
            views.setEmptyView(R.id.widget_list, R.id.widget_empty)
            appWidgetManager.updateAppWidget(appWidgetId, views)
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list)
        }

        /** Refreshes all instances of the widget (called after new emails are fetched). */
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, MailWidgetProvider::class.java))
            android.util.Log.i("MailchatWidget", "refreshAll: ids=${ids.toList()}")
            if (ids.isNotEmpty()) {
                for (id in ids) updateWidget(context, manager, id)
            }
        }
    }
}
