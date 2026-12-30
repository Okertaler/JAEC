package com.mailchat.widget

import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.mailchat.R
import com.mailchat.data.database.MailchatDatabase
import com.mailchat.data.model.Message
import com.mailchat.util.DateUtils
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking

/** Native scrolling list for the home-screen widget. */
class MailWidgetListService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        MailWidgetListFactory(applicationContext)
}

private class MailWidgetListFactory(
    private val context: Context
) : RemoteViewsService.RemoteViewsFactory {

    private var messages: List<Message> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        messages = runBlocking(Dispatchers.IO) {
            try {
                if (SettingsUtils.isNotificationMaskingEnabled(context)) return@runBlocking emptyList()
                val db = MailchatDatabase.getInstance(context)
                when (SettingsUtils.getWidgetContentMode(context)) {
                    SettingsUtils.WIDGET_CONTENT_UNREAD -> db.messageDao().getUnreadMessages(Int.MAX_VALUE)
                    SettingsUtils.WIDGET_CONTENT_TODO -> db.messageDao().getTodoMessages(Int.MAX_VALUE)
                    SettingsUtils.WIDGET_CONTENT_PROCESSED -> db.messageDao().getProcessedMessages(Int.MAX_VALUE)
                    else -> db.messageDao().getLatestMessages(Int.MAX_VALUE)
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    override fun onDestroy() {
        messages = emptyList()
    }

    override fun getCount(): Int = messages.size

    override fun getViewAt(position: Int): RemoteViews? {
        val message = messages.getOrNull(position) ?: return getLoadingView()
        val views = RemoteViews(context.packageName, R.layout.widget_mail_item)
        val colorPreset = WidgetColors.preset(SettingsUtils.getWidgetColor(context))
        val textColor = colorPreset?.text ?: 0xFFFFFFFF.toInt()
        val secondaryTextColor = colorPreset?.secondaryText ?: 0xB3FFFFFF.toInt()
        val fontScale = SettingsUtils.getWidgetFontScale(context)
        fun scaledSp(baseSp: Int): Float = baseSp * fontScale

        val sender = if (message.isIncoming) message.from else context.getString(R.string.you)
        val statusPrefix = buildString {
            if (message.isTodo) append("🚩 ")
            if (message.isProcessed) append("✅ ")
        }
        val subject = statusPrefix + message.subject.ifBlank { message.body.take(80) }
        views.setTextViewText(R.id.widget_sender, sender)
        views.setTextViewText(R.id.widget_subject, subject)
        views.setTextViewText(R.id.widget_time, DateUtils.formatRelative(context, message.timestamp))
        views.setTextViewTextSize(R.id.widget_sender, android.util.TypedValue.COMPLEX_UNIT_SP, scaledSp(12))
        views.setTextViewTextSize(R.id.widget_subject, android.util.TypedValue.COMPLEX_UNIT_SP, scaledSp(11))
        views.setTextViewTextSize(R.id.widget_time, android.util.TypedValue.COMPLEX_UNIT_SP, scaledSp(10))
        views.setTextColor(R.id.widget_sender, textColor)
        views.setTextColor(R.id.widget_subject, secondaryTextColor)
        views.setTextColor(R.id.widget_time, secondaryTextColor)

        val openDetail = SettingsUtils.getWidgetOpenMode(context) == SettingsUtils.WIDGET_MODE_DETAIL
        val fillInIntent = Intent().apply {
            putExtra("chat_id", message.chatId)
            if (openDetail) putExtra("message_id", message.id)
        }
        // The ListView's mutable template supplies the activity and internal intent token;
        // each row only contributes its chat/message extras.
        views.setOnClickFillInIntent(R.id.widget_item, fillInIntent)
        return views
    }

    override fun getLoadingView(): RemoteViews = RemoteViews(context.packageName, R.layout.widget_mail_item).apply {
        setTextViewText(R.id.widget_sender, "…")
        setTextViewText(R.id.widget_subject, "…")
    }
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = messages.getOrNull(position)?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
