package com.mailchat.util

import android.content.Context
import android.content.Intent
import java.util.UUID

/**
 * Guards app-internal navigation extras on the exported MainActivity.
 *
 * External apps may legitimately use ACTION_SEND, but they must not be able to choose a chat
 * and write a draft into it. Internal notification, widget and shortcut intents carry a random
 * per-install token; the token is never logged and is excluded from backups.
 */
object InternalIntents {

    const val EXTRA_TOKEN: String = "com.mailchat.internal.INTENT_TOKEN"
    private const val PREFS = "mailchat_internal_intent_guard"
    private const val KEY_TOKEN = "token"

    fun protect(context: Context, intent: Intent): Intent {
        intent.putExtra(EXTRA_TOKEN, token(context))
        return intent
    }

    fun isTrusted(context: Context, intent: Intent?): Boolean {
        if (intent == null) return false
        val expected = token(context)
        val actual = intent.getStringExtra(EXTRA_TOKEN)
        return expected.isNotBlank() && actual == expected
    }

    private fun token(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY_TOKEN, null)?.takeIf { it.length >= 32 }?.let { return it }
        val generated = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_TOKEN, generated).apply()
        return generated
    }
}
