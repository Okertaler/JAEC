package com.mailchat.util

import android.content.Context
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.font.FontFamily
import com.mailchat.ai.NetworkSecurity

object SettingsUtils {

    private const val PREFS = "mailchat_prefs"
    private const val KEY_DARK_MODE = "dark_mode"
    private const val KEY_MAX_EMAIL_SIZE_MB = "max_email_size_mb"
    private const val KEY_SYNC_PERIOD_DAYS = "sync_period_days"
    private const val KEY_SYNC_INTERVAL_MINUTES = "sync_interval_minutes"
    private const val KEY_IMAP_FALLBACK_INTERVAL_MINUTES = "imap_fallback_interval_minutes"
    private const val KEY_SIGNATURE = "signature"
    private const val KEY_SPELL_CHECK = "spell_check_enabled"
    private const val KEY_CUSTOM_WORDS = "custom_spell_words"

    const val DARK_MODE_SYSTEM = "system"
    const val DARK_MODE_LIGHT = "light"
    const val DARK_MODE_DARK = "dark"

    const val DEFAULT_MAX_EMAIL_SIZE_MB = 5
    const val DEFAULT_SYNC_PERIOD_DAYS = 30
    const val DEFAULT_SYNC_INTERVAL_MINUTES = 15
    // IMAP fallback poll interval (ImapPushService). 0 = off (rely on IDLE push only).
    const val DEFAULT_IMAP_FALLBACK_INTERVAL_MINUTES = 3

    // Delayed send modes (Settings -> Mail -> Delayed send).
    const val DELAYED_SEND_OFF = "off"
    const val DELAYED_SEND_TEN_SECONDS = "ten_seconds"
    const val DELAYED_SEND_ONE_MINUTE = "one_minute"
    const val DELAYED_SEND_ASK = "ask"

    /** Encryption method used for new outgoing messages. OpenPGP remains the default. */
    const val ENCRYPTION_OPENPGP = "openpgp"
    const val ENCRYPTION_SMIME = "smime"

    fun getEncryptionMethod(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("encryption_method", ENCRYPTION_OPENPGP) ?: ENCRYPTION_OPENPGP

    fun setEncryptionMethod(context: Context, method: String) {
        require(method == ENCRYPTION_OPENPGP || method == ENCRYPTION_SMIME)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("encryption_method", method).apply()
    }

    /**
     * Bumped whenever an auto-reply-related setting changes (location/weather contact lists,
     * away switch, away contact list). UI composables that render the auto-reply badges read
     * [autoReplySettingsVersion] to subscribe to these changes: SharedPreferences are not
     * observable by Compose, so without this the badges would linger after switching
     * auto-reply off (they would only refresh on the next unrelated recomposition).
     */
    val autoReplySettingsVersion = mutableStateOf(0)

    fun getActiveChatId(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("active_chat_id", 0L)

    fun setActiveChatId(context: Context, chatId: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong("active_chat_id", chatId)
            .apply()
    }

    fun getDarkMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_DARK_MODE, DARK_MODE_SYSTEM) ?: DARK_MODE_SYSTEM

    fun setDarkMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DARK_MODE, mode)
            .apply()
    }

    /** Bumped whenever chat appearance or ordering changes so Compose screens refresh immediately. */
    val chatAppearanceVersion = mutableStateOf(0)

    const val CHAT_COLOR_DEFAULT = "default"
    const val CHAT_COLOR_WHITE = "white"
    const val CHAT_COLOR_GREEN = "green"
    const val CHAT_COLOR_BLUE = "blue"
    const val CHAT_COLOR_GREY = "grey"
    const val CHAT_COLOR_YELLOW = "yellow"
    const val CHAT_COLOR_PINK = "pink"

    const val CHAT_FONT_DEFAULT = "default"
    const val CHAT_FONT_SANS = "sans"
    const val CHAT_FONT_SERIF = "serif"
    const val CHAT_FONT_MONOSPACE = "monospace"

    private fun chatAppearanceChanged() {
        chatAppearanceVersion.value++
    }

    fun isChatListSortAscending(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("chat_list_sort_ascending", false)

    fun setChatListSortAscending(context: Context, ascending: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("chat_list_sort_ascending", ascending).apply()
        chatAppearanceChanged()
    }

    fun isChatMessagesSortAscending(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("chat_messages_sort_ascending", true)

    fun setChatMessagesSortAscending(context: Context, ascending: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("chat_messages_sort_ascending", ascending).apply()
        chatAppearanceChanged()
    }

    fun getChatIncomingBubbleColor(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("chat_incoming_bubble_color", CHAT_COLOR_DEFAULT) ?: CHAT_COLOR_DEFAULT

    fun setChatIncomingBubbleColor(context: Context, color: String) {
        require(color in setOf(
            CHAT_COLOR_DEFAULT, CHAT_COLOR_WHITE, CHAT_COLOR_GREEN, CHAT_COLOR_BLUE,
            CHAT_COLOR_GREY, CHAT_COLOR_YELLOW, CHAT_COLOR_PINK
        ))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("chat_incoming_bubble_color", color).apply()
        chatAppearanceChanged()
    }

    fun getChatOutgoingBubbleColor(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("chat_outgoing_bubble_color", CHAT_COLOR_DEFAULT) ?: CHAT_COLOR_DEFAULT

    fun setChatOutgoingBubbleColor(context: Context, color: String) {
        require(color in setOf(
            CHAT_COLOR_DEFAULT, CHAT_COLOR_WHITE, CHAT_COLOR_GREEN, CHAT_COLOR_BLUE,
            CHAT_COLOR_GREY, CHAT_COLOR_YELLOW, CHAT_COLOR_PINK
        ))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("chat_outgoing_bubble_color", color).apply()
        chatAppearanceChanged()
    }

    fun getChatFontFamilyKey(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("chat_font_family", CHAT_FONT_DEFAULT) ?: CHAT_FONT_DEFAULT

    fun setChatFontFamilyKey(context: Context, font: String) {
        require(font in setOf(CHAT_FONT_DEFAULT, CHAT_FONT_SANS, CHAT_FONT_SERIF, CHAT_FONT_MONOSPACE))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("chat_font_family", font).apply()
        chatAppearanceChanged()
    }

    fun getChatFontFamily(context: Context): FontFamily = when (getChatFontFamilyKey(context)) {
        CHAT_FONT_SANS -> FontFamily.SansSerif
        CHAT_FONT_SERIF -> FontFamily.Serif
        CHAT_FONT_MONOSPACE -> FontFamily.Monospace
        else -> FontFamily.Default
    }

    fun getChatBackgroundImageUri(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("chat_background_image_uri", "") ?: ""

    fun setChatBackgroundImageUri(context: Context, uri: String?) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (uri.isNullOrBlank()) editor.remove("chat_background_image_uri")
        else editor.putString("chat_background_image_uri", uri)
        editor.apply()
        chatAppearanceChanged()
    }

    fun getMaxEmailSizeMb(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_MAX_EMAIL_SIZE_MB, DEFAULT_MAX_EMAIL_SIZE_MB)

    fun setMaxEmailSizeMb(context: Context, sizeMb: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_MAX_EMAIL_SIZE_MB, sizeMb)
            .apply()
    }

    fun getEncryptionPin(context: Context): String =
        com.mailchat.crypto.CryptoService.getPin(context)

    fun getSyncPeriodDays(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_SYNC_PERIOD_DAYS, DEFAULT_SYNC_PERIOD_DAYS)

    fun setSyncPeriodDays(context: Context, days: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SYNC_PERIOD_DAYS, days)
            .apply()
    }

    fun getSyncIntervalMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_SYNC_INTERVAL_MINUTES, DEFAULT_SYNC_INTERVAL_MINUTES)

    fun setSyncIntervalMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SYNC_INTERVAL_MINUTES, minutes)
            .apply()
    }

    /**
     * IMAP fallback poll interval in minutes (Settings -> Mail -> Automatic sync). This is the
     * "additional pull time" on top of the WorkManager auto-sync: ImapPushService re-opens a fresh
     * IMAP-TLS connection per account on every tick, so a shorter interval means fresher mail for
     * push-weak providers but noticeably more battery and data usage. 0 disables the fallback poll
     * entirely (mail then relies solely on the IDLE push channel).
     */
    fun getImapFallbackIntervalMinutes(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_IMAP_FALLBACK_INTERVAL_MINUTES, DEFAULT_IMAP_FALLBACK_INTERVAL_MINUTES)

    fun setImapFallbackIntervalMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_IMAP_FALLBACK_INTERVAL_MINUTES, minutes)
            .apply()
    }

    /**
     * Delayed-send mode: [DELAYED_SEND_OFF] (default, send immediately),
     * [DELAYED_SEND_TEN_SECONDS] (every send is delayed by ten seconds),
     * [DELAYED_SEND_ONE_MINUTE] (every send is delayed by one minute) or
     * [DELAYED_SEND_ASK] (a dialog asks for the delay before every send).
     */
    fun getDelayedSendMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("delayed_send_mode", DELAYED_SEND_OFF) ?: DELAYED_SEND_OFF

    fun setDelayedSendMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("delayed_send_mode", mode)
            .apply()
    }

    // --- Device security features (Settings -> Security -> Device security) ---

    /**
     * When enabled, the app window gets FLAG_SECURE: no screenshots, no screen recording and
     * the app is hidden from the recent-apps switcher. This blocks other apps and AI systems
     * from reading the screen content.
     */
    fun isBlockScreenshotsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("block_screenshots", false)

    fun setBlockScreenshotsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("block_screenshots", enabled)
            .apply()
    }

    /** When enabled, the device lock (PIN/pattern/biometrics) is asked before the settings open. */
    fun isLockSettingsEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("lock_settings", false)

    fun setLockSettingsEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("lock_settings", enabled)
            .apply()
    }

    /** When enabled, the device lock (PIN/pattern/biometrics) is asked when the app is opened. */
    fun isLockAppEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("lock_app", false)

    fun setLockAppEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("lock_app", enabled)
            .apply()
    }

    /** Explicit opt-in for HTTP to local-only destinations. Default is always off. */
    fun isLocalHttpAllowed(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("allow_local_http", false)

    fun setLocalHttpAllowed(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("allow_local_http", enabled)
            .apply()
    }

    fun getSignature(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SIGNATURE, "Sent by JAEC (Just Another Email Client)") ?: "Sent by JAEC (Just Another Email Client)"

    fun setSignature(context: Context, signature: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SIGNATURE, signature)
            .apply()
    }

    /**
     * Appends [signature] to the message [body], HTML-aware. The signature may be plain text
     * or HTML (produced by the signature's formatting editor), and the body may be plain or
     * HTML, so all four combinations are handled:
     * - HTML signature + HTML body: inserted as a raw block (a <div> safely nests any content),
     *   preceded by a blank-line separator so it stays visually distinct.
     * - HTML signature + plain body: tags are stripped and the plain text is appended.
     * - Plain signature: escaped into a paragraph for an HTML body, or appended as-is for a
     *   plain body.
     * A blank signature leaves [body] unchanged.
     */
    fun appendSignatureToBody(body: String, signature: String, bodyIsHtml: Boolean): String {
        if (signature.isBlank()) return body
        val signatureIsHtml = com.mailchat.network.SmtpService.looksLikeHtml(signature)
        return if (bodyIsHtml) {
            if (signatureIsHtml) {
                body + "<p></p><div>" + signature + "</div>"
            } else {
                body + "<p>" + com.mailchat.network.SmtpService.escapeHtml(signature).replace("\n", "<br>") + "</p>"
            }
        } else {
            val plainSignature = if (signatureIsHtml) signature.stripHtml() else signature
            body + "\n\n" + plainSignature
        }
    }

    // Values for the key signature (second signature on encrypted emails).
    const val KEY_SIG_OFF = "off"
    const val KEY_SIG_KEY = "key"
    const val KEY_SIG_LINK = "link"

    /**
     * What to append as a second signature to encrypted emails:
     * [KEY_SIG_OFF] (default), [KEY_SIG_KEY] (own armored public key) or
     * [KEY_SIG_LINK] (link to the key on keys.openpgp.org).
     */
    fun getEncryptedKeySignature(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ENCRYPTED_KEY_SIGNATURE, KEY_SIG_OFF) ?: KEY_SIG_OFF

    fun setEncryptedKeySignature(context: Context, value: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENCRYPTED_KEY_SIGNATURE, value)
            .apply()
    }

    /**
     * Builds the second signature for encrypted emails based on the key-signature setting.
     * Returns "" when the setting is off or no key/fingerprint is available. When [accountEmail]
     * is given and that account has its own key pair, the account's key is used (per-account
     * keys); otherwise the legacy global identity is used.
     */
    fun getEncryptedKeySignatureText(context: Context, accountEmail: String? = null): String {
        val useAccount = !accountEmail.isNullOrBlank() &&
            com.mailchat.crypto.OpenPgpKeyService.hasIdentityForAccount(context, accountEmail)
        return when (getEncryptedKeySignature(context)) {
            KEY_SIG_KEY -> {
                val key = if (useAccount) com.mailchat.crypto.OpenPgpKeyService.getPublicKeyArmoredForAccount(context, accountEmail!!)
                else com.mailchat.crypto.OpenPgpKeyService.getPublicKeyArmored(context)
                if (key.isBlank()) "" else context.getString(com.mailchat.R.string.key_sig_heading_key) + "\n" + key
            }
            KEY_SIG_LINK -> {
                val fp = if (useAccount) com.mailchat.crypto.OpenPgpKeyService.getFingerprintForAccount(context, accountEmail!!)
                else com.mailchat.crypto.OpenPgpKeyService.getFingerprint(context)
                if (fp.isBlank()) "" else context.getString(com.mailchat.R.string.key_sig_heading_link) + "\n" +
                    "https://keys.openpgp.org/vks/v1/by-fingerprint/${fp.replace(" ", "")}"
            }
            else -> ""
        }
    }

    private const val KEY_DELETED_MSG_IDS = "deleted_msg_ids"
    private const val KEY_SMTP_PROVIDER = "smtp_provider"
    private const val KEY_SENDER_ACCOUNT_ID = "sender_account_id"
    private const val KEY_AI_ENABLED = "ai_enabled"
    private const val KEY_AI_MODEL = "ai_model"
    private const val KEY_PREVIOUS_COMPOSE_WORDS = "previous_compose_words"
    private const val KEY_AI_PROVIDER = "ai_provider"
    private const val KEY_OPENAI_API_KEY = "openai_api_key"
    private const val KEY_OPENAI_ENDPOINT = "openai_endpoint"
    private const val KEY_OPENAI_MODEL = "openai_model"
    private const val KEY_OPENAI_CONTEXT_SIZE = "openai_context_size"
    private const val KEY_IMAP_PUSH_ENABLED = "imap_push_enabled"
    private const val KEY_SIGN_ONLY = "sign_only"
    private const val KEY_ENCRYPTED_KEY_SIGNATURE = "encrypted_key_signature"

    const val DEFAULT_AI_MODEL = "gemma-4-e2b"
    const val AI_PROVIDER_ON_DEVICE = "on_device"
    const val AI_PROVIDER_OPENAI = "openai"
    const val DEFAULT_OPENAI_ENDPOINT = "https://api.openai.com/v1"
    const val DEFAULT_OPENAI_MODEL = "gpt-4o-mini"
    const val DEFAULT_OPENAI_CONTEXT_SIZE = 100_000

    fun getAiProvider(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AI_PROVIDER, AI_PROVIDER_ON_DEVICE) ?: AI_PROVIDER_ON_DEVICE

    fun setAiProvider(context: Context, provider: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AI_PROVIDER, provider)
            .apply()
    }

    fun getOpenAiApiKey(context: Context): String =
        Secrets.getSecret(context, "openai_api_key")
            ?: context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_OPENAI_API_KEY, "") ?: ""

    fun setOpenAiApiKey(context: Context, key: String) {
        if (key.isBlank()) {
            Secrets.removeSecret(context, "openai_api_key")
        } else {
            Secrets.putSecret(context, "openai_api_key", key)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_OPENAI_API_KEY)
            .apply()
    }

    fun isValidOpenAiEndpoint(context: Context, endpoint: String): Boolean =
        NetworkSecurity.isValidEndpoint(endpoint, isLocalHttpAllowed(context))

    fun getOpenAiEndpoint(context: Context): String {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_OPENAI_ENDPOINT, DEFAULT_OPENAI_ENDPOINT) ?: DEFAULT_OPENAI_ENDPOINT
        return if (isValidOpenAiEndpoint(context, stored)) stored else DEFAULT_OPENAI_ENDPOINT
    }

    /** Saves only a valid endpoint. Returns false when the value must not be used. */
    fun setOpenAiEndpoint(context: Context, endpoint: String): Boolean {
        val normalized = endpoint.trim().trimEnd('/')
        if (!isValidOpenAiEndpoint(context, normalized)) return false
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OPENAI_ENDPOINT, normalized)
            .apply()
        return true
    }

    fun getOpenAiModel(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_OPENAI_MODEL, DEFAULT_OPENAI_MODEL) ?: DEFAULT_OPENAI_MODEL

    fun setOpenAiModel(context: Context, model: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_OPENAI_MODEL, model)
            .apply()
    }

    fun getOpenAiContextSize(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_OPENAI_CONTEXT_SIZE, DEFAULT_OPENAI_CONTEXT_SIZE)

    fun setOpenAiContextSize(context: Context, size: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_OPENAI_CONTEXT_SIZE, size.coerceIn(1000, 1_000_000))
            .apply()
    }

    fun getAiEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AI_ENABLED, false)

    fun setAiEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_AI_ENABLED, enabled)
            .apply()
    }

    /** In-app spell check (red wavy underlines + suggestion popup). Enabled by default. */
    fun getSpellCheckEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SPELL_CHECK, true)

    fun setSpellCheckEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SPELL_CHECK, enabled)
            .apply()
    }

    /**
     * Benutzerwörter für die Rechtschreibprüfung (alles kleingeschrieben). Diese Wörter werden
     * nie mehr als Rechtschreibfehler markiert. Siehe [com.mailchat.util.SpellCheckEngine].
     */
    fun getCustomWords(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_CUSTOM_WORDS, emptySet()) ?: emptySet()

    fun setCustomWords(context: Context, words: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_CUSTOM_WORDS, words)
            .apply()
    }

    fun getAiAutoProcess(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("ai_auto_process", false)

    fun setAiAutoProcess(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("ai_auto_process", enabled)
            .apply()
    }

    /**
     * When enabled, a display name (Klarnamen) is created automatically for a new sender the
     * first time an email is received, using the AI (see [com.mailchat.ai.GeminiService.extractDisplayName]).
     * Only chats whose name is still the bare email address are affected.
     */
    fun getAiAutoRealNames(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("ai_auto_real_names", false)

    fun setAiAutoRealNames(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("ai_auto_real_names", enabled)
            .apply()
    }

    /** Request a standard read receipt for newly composed outgoing emails. Off by default. */
    fun isReadReceiptRequestEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("read_receipt_request", false)

    fun setReadReceiptRequestEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("read_receipt_request", enabled).apply()
    }

    /** Automatically answer incoming messages that explicitly requested a read receipt. */
    fun isReadReceiptAutoSendEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("read_receipt_auto_send", false)

    fun setReadReceiptAutoSendEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("read_receipt_auto_send", enabled).apply()
    }

    /** Optional AI transcription of incoming audio messages, in the AI translation language. */
    fun isVoiceTranscriptionEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("ai_voice_transcription", false)

    fun setVoiceTranscriptionEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("ai_voice_transcription", enabled).apply()
    }

    /**
     * When enabled, one-tap quick-reply chips are generated automatically while the user types in
     * the compose field (see [com.mailchat.ui.viewmodel.ChatDetailViewModel]). The chips suggest
     * short replies to the latest incoming message.
     */
    fun getQuickRepliesEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("quick_replies_enabled", true)

    fun setQuickRepliesEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("quick_replies_enabled", enabled)
            .apply()
    }

    fun getAiModel(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_AI_MODEL, DEFAULT_AI_MODEL) ?: DEFAULT_AI_MODEL

    fun setAiModel(context: Context, model: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_AI_MODEL, model)
            .apply()
    }

    fun getPreviousComposeWords(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_PREVIOUS_COMPOSE_WORDS, emptySet())
            ?.toList()
            ?.reversed()
            ?: emptyList()

    fun addComposeWords(context: Context, words: List<String>) {
        val current = getPreviousComposeWords(context).toMutableList()
        current.addAll(words.filter { it.isNotBlank() })
        val trimmed = current.takeLast(200)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_PREVIOUS_COMPOSE_WORDS, trimmed.toSet())
            .apply()
    }

    fun getSmtpProvider(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SMTP_PROVIDER, "") ?: ""

    fun setSmtpProvider(context: Context, provider: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SMTP_PROVIDER, provider)
            .apply()
    }

    /** Globaler Absender fuer alle Chats; 0 = Konto des jeweiligen Chats. */
    fun getSenderAccountId(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_SENDER_ACCOUNT_ID, 0L)

    fun setSenderAccountId(context: Context, accountId: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_SENDER_ACCOUNT_ID, accountId)
            .apply()
    }

    /**
     * Chat-spezifisches Absender-Konto; 0 = Standard (globales Konto oder Konto des Chats).
     * [chatKey] muss pro Chat eindeutig sein (z. B. "accountId_participantEmail").
     */
    fun getChatSenderAccountId(context: Context, chatKey: String): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("${KEY_SENDER_ACCOUNT_ID}_chat_$chatKey", 0L)

    fun setChatSenderAccountId(context: Context, chatKey: String, accountId: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong("${KEY_SENDER_ACCOUNT_ID}_chat_$chatKey", accountId)
            .apply()
    }

    /**
     * Chat-spezifischer Antwort-Empfänger (grüner Haken im "Empfänger auswählen"-Dialog);
     * null = Standard (an alle bzw. Haupt-Teilnehmer).
     */
    fun getChatSelectedRecipient(context: Context, chatKey: String): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("selected_recipient_chat_$chatKey", null)

    fun setChatSelectedRecipient(context: Context, chatKey: String, recipient: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .apply {
                if (recipient.isNullOrBlank()) remove("selected_recipient_chat_$chatKey")
                else putString("selected_recipient_chat_$chatKey", recipient)
            }
            .apply()
    }

    fun getDeletedMessageIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_DELETED_MSG_IDS, emptySet()) ?: emptySet()

    fun addDeletedMessageIds(context: Context, ids: List<String>) {
        val current = getDeletedMessageIds(context).toMutableSet()
        current.addAll(ids.filter { it.isNotBlank() })
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_DELETED_MSG_IDS, current)
            .apply()
    }

    fun isImapPushEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_IMAP_PUSH_ENABLED, true)

    fun setImapPushEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_IMAP_PUSH_ENABLED, enabled)
            .apply()
    }

    /**
     * When enabled, outgoing messages are signed with an OpenPGP *cleartext signature* instead of
     * being encrypted: the body stays readable plaintext, but recipients can verify the sender's
     * identity ("sign only, do not encrypt"). Attachments also remain unencrypted in this mode.
     * Signing failure aborts the send; it never falls back to encryption. Incoming signed messages
     * are always verified regardless of this setting.
     */
    fun isSignOnlyEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SIGN_ONLY, false)

    fun setSignOnlyEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SIGN_ONLY, enabled)
            .apply()
    }

    data class CustomTag(val name: String, val description: String)

    // Default tag definitions. The tag NAME is stored in the app's current language (German or
    // English) so the UI shows a single, clean name; the DESCRIPTION is always English because
    // the on-device AI classifies best in English. The descriptions are deliberately specific and
    // mutually exclusive to avoid misclassification (e.g. a marketing "Marketing" tag must not be
    // classified as "Arbeit / Work").
    private data class TagDef(val nameEn: String, val nameDe: String, val desc: String)

    private val TAG_DEFS = listOf(
        TagDef("Invoice", "Rechnung", "invoices, bills, payment requests, receipts, payment reminders, payment due dates from companies or providers"),
        TagDef("Appointment", "Termin", "appointments, meetings, deadlines, reservations, calendar invitations, booking and reservation confirmations"),
        TagDef("Shipping", "Versand", "shipping info, delivery dates, package tracking, parcel notifications, courier and delivery updates"),
        TagDef("Medical", "Medizin", "doctor reports, medical appointments, prescriptions, lab results, health insurance, pharmacy"),
        TagDef("Personal", "Privat", "private emails from known personal contacts, family and friends, personal matters"),
        TagDef("Work", "Arbeit", "work-related emails from employer, colleagues or clients; projects, internal company communication, HR, payroll — not marketing newsletters"),
        TagDef("Marketing", "Marketing", "marketing newsletters, promotional content, advertisements, product updates, sales offers and discount codes — not work or business emails"),
        TagDef("Finance", "Bank", "bank statements, credit card, loan, insurance, tax, investment and financial institution notices")
    )

    /** Whether the UI language is German (explicit setting, or the system locale when "system"). */
    fun isGermanUi(context: Context): Boolean {
        val lang = LanguageUtils.getLanguage(context)
        return when (lang) {
            LanguageUtils.GERMAN -> true
            LanguageUtils.ENGLISH -> false
            else -> java.util.Locale.getDefault().language.equals("de", ignoreCase = true)
        }
    }

    /** The default tags in the given language (name localized, description always English). */
    fun defaultTags(german: Boolean): List<CustomTag> =
        TAG_DEFS.map { if (german) CustomTag(it.nameDe, it.desc) else CustomTag(it.nameEn, it.desc) }

    /**
     * Maps the old bilingual default tag names ("Rechnung / Invoice") to the new single-language
     * names, so already-applied tags (on messages/chats and in the tag list) can be renamed
     * without wiping the user's custom tags.
     */
    fun bilingualTagRenameMapping(german: Boolean): Map<String, String> =
        TAG_DEFS.associate { def ->
            "${def.nameDe} / ${def.nameEn}" to (if (german) def.nameDe else def.nameEn)
        }

    // Bumped when the default tags are redesigned so existing installs pick up the new set
    // on the next launch.
    private const val TAGS_VERSION = 2

    fun getCustomTags(context: Context): List<CustomTag> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = defaultTags(isGermanUi(context))
        val storedVersion = prefs.getInt("custom_tags_version", 1)
        if (storedVersion < TAGS_VERSION) {
            // Tags were redesigned — reset to the new defaults (one-time migration).
            saveCustomTags(context, defaults)
            return defaults
        }
        val json = prefs.getString("custom_tags_json", null)
        if (json == null) {
            saveCustomTags(context, defaults)
            return defaults
        }
        val tags = try {
            val arr = org.json.JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                CustomTag(obj.getString("name"), obj.getString("desc"))
            }
        } catch (_: Exception) {
            defaults
        }
        // One-time rename: the default tags were bilingual ("Rechnung / Invoice") and are now
        // single-language. Rename the known bilingual names, preserving any custom tags.
        val renamed = renameBilingualTagNames(tags, isGermanUi(context))
        if (renamed != tags) saveCustomTags(context, renamed)
        return renamed
    }

    private fun renameBilingualTagNames(tags: List<CustomTag>, german: Boolean): List<CustomTag> {
        val mapping = bilingualTagRenameMapping(german)
        return tags.map { tag -> mapping[tag.name]?.let { tag.copy(name = it) } ?: tag }
    }

    fun saveCustomTags(context: Context, tags: List<CustomTag>) {
        val arr = org.json.JSONArray()
        tags.forEach { tag ->
            val obj = org.json.JSONObject()
            obj.put("name", tag.name)
            obj.put("desc", tag.description)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("custom_tags_json", arr.toString())
            .putInt("custom_tags_version", TAGS_VERSION)
            .apply()
    }

    // ---------------------------------------------------------------------------
    // Email templates (Vorlagen)
    // ---------------------------------------------------------------------------

    /**
     * An email template managed in Settings: a [subject] and a [body]. The body (and subject) may
     * contain mail-merge placeholders (e.g. `$NAME`, `$FIRMA`, `$ADRESSE_PRIVAT`) which are filled
     * from the contact data of the chat partner when the template is applied in the compose screen.
     */
    data class Template(val subject: String, val body: String)

    fun getTemplates(context: Context): List<Template> {
        val json = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("email_templates_json", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                Template(obj.getString("subject"), obj.getString("body"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveTemplates(context: Context, templates: List<Template>) {
        val arr = org.json.JSONArray()
        templates.forEach { t ->
            val obj = org.json.JSONObject()
            obj.put("subject", t.subject)
            obj.put("body", t.body)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("email_templates_json", arr.toString())
            .apply()
    }

    // ---------------------------------------------------------------------------
    // Assistant ("Chat with your data") prompt suggestions
    // ---------------------------------------------------------------------------

    /**
     * A suggested question shown as a chip in the assistant's empty state. [name] is the short
     * label displayed on the chip (localized); [prompt] is the text actually sent to the AI when
     * the chip is tapped. Users can edit and add these in Settings, mirroring the custom-tag model
     * (a name plus a description/prompt).
     */
    data class AssistantPrompt(val name: String, val prompt: String)

    // Default prompt definitions. The NAME is localized (German/English) so the chip shows a clean
    // short label; the PROMPT is always English because the on-device AI understands English best
    // (same reasoning as the custom-tag descriptions). Users can override both in Settings.
    private data class PromptDef(val nameEn: String, val nameDe: String, val prompt: String)

    private val PROMPT_DEFS = listOf(
        PromptDef("Last 24 hours", "Letzte 24 Stunden", "Create an overview of all emails from the last 24 hours"),
        PromptDef("This month", "Dieser Monat", "Summarize the latest emails from this month"),
        PromptDef("Last invoice", "Letzte Rechnung", "When was my last invoice?"),
        PromptDef("Spam senders", "Spam-Absender", "Which senders were marked as spam?")
    )

    /** The default assistant prompts in the given language (name localized, prompt always English). */
    fun defaultAssistantPrompts(german: Boolean): List<AssistantPrompt> =
        PROMPT_DEFS.map { if (german) AssistantPrompt(it.nameDe, it.prompt) else AssistantPrompt(it.nameEn, it.prompt) }

    // Bumped when the default prompts are redesigned so existing installs pick up the new set.
    private const val PROMPTS_VERSION = 1

    fun getAssistantPrompts(context: Context): List<AssistantPrompt> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val defaults = defaultAssistantPrompts(isGermanUi(context))
        val storedVersion = prefs.getInt("assistant_prompts_version", 0)
        if (storedVersion < PROMPTS_VERSION) {
            // Prompts were (re)designed or never stored — seed the defaults once.
            saveAssistantPrompts(context, defaults)
            return defaults
        }
        val json = prefs.getString("assistant_prompts_json", null) ?: return defaults
        return try {
            val arr = org.json.JSONArray(json)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                AssistantPrompt(obj.getString("name"), obj.getString("prompt"))
            }
        } catch (_: Exception) {
            defaults
        }
    }

    fun saveAssistantPrompts(context: Context, prompts: List<AssistantPrompt>) {
        val arr = org.json.JSONArray()
        prompts.forEach { p ->
            val obj = org.json.JSONObject()
            obj.put("name", p.name)
            obj.put("prompt", p.prompt)
            arr.put(obj)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("assistant_prompts_json", arr.toString())
            .putInt("assistant_prompts_version", PROMPTS_VERSION)
            .apply()
    }

    private const val KEY_ASSISTANT_EXCLUDED_ACCOUNTS = "assistant_excluded_account_ids"

    /** Accounts whose messages must never be sent to the assistant model. */
    fun getAssistantExcludedAccountIds(context: Context): Set<Long> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_ASSISTANT_EXCLUDED_ACCOUNTS, emptySet()).orEmpty()
            .mapNotNull { it.toLongOrNull() }
            .toSet()

    fun setAssistantExcludedAccountIds(context: Context, accountIds: Set<Long>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(
                KEY_ASSISTANT_EXCLUDED_ACCOUNTS,
                accountIds.map { it.toString() }.toSet()
            )
            .apply()
    }

    // ---------------------------------------------------------------------------
    // Notification masking (privacy): when enabled, new-email notifications and the home-screen
    // widget only reveal THAT mail arrived — never sender, subject or preview.
    // ---------------------------------------------------------------------------

    private const val KEY_NOTIFICATION_MASKING = "notification_masking_enabled"

    fun isNotificationMaskingEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_NOTIFICATION_MASKING, false)

    fun setNotificationMaskingEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_NOTIFICATION_MASKING, enabled)
            .apply()
    }

    /**
     * One-time flag: the old bilingual default tag names ("Rechnung / Invoice") have been renamed
     * to single-language names on already-tagged messages and chats (see
     * [com.mailchat.ui.viewmodel.ChatListViewModel.migrateTagNames]).
     */
    fun getTagNamesMigratedV3(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("tag_names_migrated_v3", false)

    fun setTagNamesMigratedV3(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("tag_names_migrated_v3", true)
            .apply()
    }

    // ------------------------------------------------------------------
    // Auto-reply "Wo bist Du?" (per contact) + central contact lists
    // ------------------------------------------------------------------

    /**
     * One-time migration of the old per-contact "Wo bist Du?" booleans
     * (auto_location_reply_<email>, auto_weather_<email>) into the central contact lists.
     * Guarded by a flag so it only runs once. The old boolean keys are removed after
     * migration so they can't re-add a contact the user later removed from a list.
     */
    private fun migrateAutoReplyContactLists(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean("auto_reply_contacts_migrated", false)) return
        val location = prefs.getStringSet("auto_location_reply_contacts", emptySet())!!.toMutableSet()
        val weather = prefs.getStringSet("auto_weather_reply_contacts", emptySet())!!.toMutableSet()
        val toRemove = mutableListOf<String>()
        for ((key, value) in prefs.all) {
            if (value != true) continue
            when {
                key.startsWith("auto_location_reply_") -> {
                    location.add(key.removePrefix("auto_location_reply_"))
                    toRemove.add(key)
                }
                key.startsWith("auto_weather_") -> {
                    weather.add(key.removePrefix("auto_weather_"))
                    toRemove.add(key)
                }
            }
        }
        val editor = prefs.edit()
            .putStringSet("auto_location_reply_contacts", location)
            .putStringSet("auto_weather_reply_contacts", weather)
            .putBoolean("auto_reply_contacts_migrated", true)
        for (key in toRemove) {
            editor.remove(key)
        }
        editor.apply()
    }

    /**
     * Central list of contacts that receive the location auto-reply ("Wo bist Du?").
     */
    fun getAutoLocationReplyContacts(context: Context): Set<String> {
        migrateAutoReplyContactLists(context)
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("auto_location_reply_contacts", emptySet())!!.toSet()
    }

    fun setAutoLocationReplyContacts(context: Context, contacts: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet("auto_location_reply_contacts", contacts.map { it.trim().lowercase() }.toSet())
            .apply()
        autoReplySettingsVersion.value++
    }

    /**
     * Central list of contacts that additionally receive the weather in the auto-reply.
     */
    fun getAutoWeatherReplyContacts(context: Context): Set<String> {
        migrateAutoReplyContactLists(context)
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("auto_weather_reply_contacts", emptySet())!!.toSet()
    }

    fun setAutoWeatherReplyContacts(context: Context, contacts: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet("auto_weather_reply_contacts", contacts.map { it.trim().lowercase() }.toSet())
            .apply()
        autoReplySettingsVersion.value++
    }

    /**
     * Whether the app should automatically reply to the "Wo bist Du?" question from [email]
     * with the user's current location. Backed by the central location contact list
     * ([getAutoLocationReplyContacts]).
     */
    fun getAutoLocationReply(context: Context, email: String): Boolean {
        val key = email.trim().lowercase()
        if (key.isBlank()) return false
        return key in getAutoLocationReplyContacts(context)
    }

    fun setAutoLocationReply(context: Context, email: String, enabled: Boolean) {
        val key = email.trim().lowercase()
        if (key.isBlank()) return
        val contacts = getAutoLocationReplyContacts(context).toMutableSet()
        if (enabled) contacts.add(key) else contacts.remove(key)
        setAutoLocationReplyContacts(context, contacts)
    }

    /**
     * Whether the "away" auto-reply is active for [email]: the contact is in the away contact list
     * — i.e. the "Auto-Antwort: Abwesenheit" toggle in the "Empfänger auswählen" dialog is on.
     * Used to show the auto-reply badge on the contact's avatar (chat list + chat header). The
     * location auto-reply ("Wo bist Du?") deliberately does NOT light up this badge.
     */
    fun isAutoReplyActive(context: Context, email: String): Boolean {
        val key = email.trim().lowercase()
        if (key.isBlank()) return false
        return key in getAwayAutoReplyContacts(context)
    }



    /**
     * Whether the auto-reply for [email] should additionally include the weather at the user's
     * location for the next 4 hours (fetched from open-meteo.com). Only relevant when
     * [getAutoLocationReply] is enabled. Backed by the central weather contact list
     * ([getAutoWeatherReplyContacts]).
     */
    fun getAutoWeather(context: Context, email: String): Boolean {
        val key = email.trim().lowercase()
        if (key.isBlank()) return false
        return key in getAutoWeatherReplyContacts(context)
    }

    fun setAutoWeather(context: Context, email: String, enabled: Boolean) {
        val key = email.trim().lowercase()
        if (key.isBlank()) return
        val contacts = getAutoWeatherReplyContacts(context).toMutableSet()
        if (enabled) contacts.add(key) else contacts.remove(key)
        setAutoWeatherReplyContacts(context, contacts)
    }

    /**
     * Whether the auto-reply for [email] should additionally attach a small OpenStreetMap map
     * image of the user's location (tiles fetched from tile.openstreetmap.org). Only relevant
     * when [getAutoLocationReply] is enabled.
     */
    /**
     * Message IDs for which the CID-image repair was attempted but could not fix the message
     * (the server copy has no content-ID mapping either). These are skipped on every repair
     * pass — without this, the same messages would be re-fetched from the server on every
     * periodic sync forever (a persistent network/battery drain).
     */
    fun getCidRepairFailedMessageIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("cid_repair_failed_message_ids", emptySet())!!.toSet()

    fun addCidRepairFailedMessageId(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("cid_repair_failed_message_ids", emptySet())!!.toMutableSet()
        current.add(messageId)
        val trimmed = if (current.size > 500) current.toList().takeLast(500).toSet() else current
        prefs.edit().putStringSet("cid_repair_failed_message_ids", trimmed).apply()
    }

    /**
     * Message IDs for which the missing-attachment repair was attempted but the server copy has
     * no attachments (a genuinely text-only email) or could not be found. These are skipped on
     * every repair pass — without this, the same messages would be re-fetched from the server on
     * every chat open forever (a persistent network/battery drain).
     */
    fun getAttachRepairFailedMessageIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("attach_repair_failed_message_ids", emptySet())!!.toSet()

    fun addAttachRepairFailedMessageId(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("attach_repair_failed_message_ids", emptySet())!!.toMutableSet()
        current.add(messageId)
        val trimmed = if (current.size > 500) current.toList().takeLast(500).toSet() else current
        prefs.edit().putStringSet("attach_repair_failed_message_ids", trimmed).apply()
    }

    fun getAutoMap(context: Context, email: String): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("auto_map_" + email.trim().lowercase(), false)

    fun setAutoMap(context: Context, email: String, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_map_" + email.trim().lowercase(), enabled)
            .apply()
    }

    /**
     * The set of message IDs that have already received an automatic "Wo bist Du?" reply.
     * Used to avoid replying twice to the same message (e.g. on re-sync).
     */
    fun getAutoRepliedMessageIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("auto_replied_message_ids", emptySet())!!.toSet()

    fun addAutoRepliedMessageId(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("auto_replied_message_ids", emptySet())!!.toMutableSet()
        current.add(messageId)
        // Keep the set bounded so it doesn't grow without limit.
        val trimmed = if (current.size > 500) current.toList().takeLast(500).toSet() else current
        prefs.edit().putStringSet("auto_replied_message_ids", trimmed).apply()
    }

    /**
     * The set of message IDs for which the "auto-reply skipped: no location permission" notice
     * has already been shown in the chat. Used to avoid inserting the notice again on every
     * re-sync of the same message.
     */
    fun getAutoReplyErrorShownMessageIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("auto_reply_error_shown_message_ids", emptySet())!!.toSet()

    fun addAutoReplyErrorShownMessageId(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("auto_reply_error_shown_message_ids", emptySet())!!.toMutableSet()
        current.add(messageId)
        val trimmed = if (current.size > 500) current.toList().takeLast(500).toSet() else current
        prefs.edit().putStringSet("auto_reply_error_shown_message_ids", trimmed).apply()
    }

    /**
     * The set of poll IDs for which an "unanswered poll" reminder notification has already
     * been posted. Used to remind the user only once per poll (not on every sync).
     */
    fun getPollReminderSentIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("poll_reminder_sent_ids", emptySet())!!.toSet()

    fun addPollReminderSentId(context: Context, pollId: String) {
        if (pollId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("poll_reminder_sent_ids", emptySet())!!.toMutableSet()
        current.add(pollId)
        // Keep the set bounded so it doesn't grow without limit.
        val trimmed = if (current.size > 500) current.toList().takeLast(500).toSet() else current
        prefs.edit().putStringSet("poll_reminder_sent_ids", trimmed).apply()
    }

    // --- Away auto-reply: automatically reply to selected contacts with a fixed message ---

    fun getAwayAutoReplyEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("away_auto_reply_enabled", false)

    fun setAwayAutoReplyEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean("away_auto_reply_enabled", enabled).apply()
        autoReplySettingsVersion.value++
    }

    fun getAwayAutoReplyMessage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("away_auto_reply_message", "") ?: ""

    fun setAwayAutoReplyMessage(context: Context, message: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("away_auto_reply_message", message).apply()
    }

    /** The set of contact email addresses (lowercase) that receive the away auto-reply. */
    fun getAwayAutoReplyContacts(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("away_auto_reply_contacts", emptySet())!!.toSet()

    fun setAwayAutoReplyContacts(context: Context, contacts: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet("away_auto_reply_contacts", contacts.map { it.trim().lowercase() }.toSet())
            .apply()
        autoReplySettingsVersion.value++
    }

    /**
     * The set of message IDs that have already received the away auto-reply.
     * Used to avoid replying twice to the same message (e.g. on re-sync).
     */
    fun getAwayAutoRepliedMessageIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet("away_auto_replied_message_ids", emptySet())!!.toSet()

    fun addAwayAutoRepliedMessageId(context: Context, messageId: String) {
        if (messageId.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val current = prefs.getStringSet("away_auto_replied_message_ids", emptySet())!!.toMutableSet()
        current.add(messageId)
        // Keep the set bounded so it doesn't grow without limit.
        val trimmed = if (current.size > 500) current.toList().takeLast(500).toSet() else current
        prefs.edit().putStringSet("away_auto_replied_message_ids", trimmed).apply()
    }

    /**
     * One-time flag: the chat list previews (lastMessageSubject/timestamp) have been backfilled
     * from the latest message. Older app versions did not update lastMessageSubject when
     * messages were fetched via background sync, leaving some chats with an empty or stale
     * subject on the overview page.
     */
    fun getChatPreviewsRepaired(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean("chat_previews_repaired", false)

    fun setChatPreviewsRepaired(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("chat_previews_repaired", true)
            .apply()
    }

    // ------------------------------------------------------------------
    // Phishing blacklist (persists even if the chat is deleted)
    // ------------------------------------------------------------------

    private const val KEY_PHISHING_BLACKLIST = "phishing_blacklist"

    /** All blacklisted sender addresses (lowercase). */
    fun getPhishingBlacklist(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_PHISHING_BLACKLIST, emptySet())
            ?.map { it.lowercase() }?.toSet() ?: emptySet()

    fun isPhishingBlacklisted(context: Context, email: String): Boolean =
        email.isNotBlank() && email.lowercase() in getPhishingBlacklist(context)

    /** Add sender addresses to the phishing blacklist (idempotent). */
    fun addPhishingBlacklist(context: Context, emails: Collection<String>) {
        if (emails.isEmpty()) return
        val current = getPhishingBlacklist(context).toMutableSet()
        emails.forEach { current.add(it.lowercase()) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_PHISHING_BLACKLIST, current)
            .apply()
    }

    /** Remove sender addresses from the phishing blacklist (e.g. when marked as "ham"). */
    fun removePhishingBlacklist(context: Context, emails: Collection<String>) {
        if (emails.isEmpty()) return
        val current = getPhishingBlacklist(context).toMutableSet()
        emails.forEach { current.remove(it.lowercase()) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_PHISHING_BLACKLIST, current)
            .apply()
    }

    // ------------------------------------------------------------------
    // Home-screen widget
    // ------------------------------------------------------------------

    const val WIDGET_MODE_CHAT = "chat"
    const val WIDGET_MODE_DETAIL = "detail"

    /** Observable version for widget appearance controls. */
    val widgetAppearanceVersion = mutableStateOf(0)

    fun getWidgetColor(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("widget_color", CHAT_COLOR_DEFAULT) ?: CHAT_COLOR_DEFAULT

    fun setWidgetColor(context: Context, color: String) {
        require(color in setOf(
            CHAT_COLOR_DEFAULT, CHAT_COLOR_WHITE, CHAT_COLOR_GREEN, CHAT_COLOR_BLUE,
            CHAT_COLOR_GREY, CHAT_COLOR_YELLOW, CHAT_COLOR_PINK
        ))
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString("widget_color", color).apply()
        widgetAppearanceVersion.value++
        com.mailchat.widget.MailWidgetProvider.refreshAll(context)
    }

    /** What the widget opens when an email is tapped: [WIDGET_MODE_CHAT] (default) or [WIDGET_MODE_DETAIL]. */
    fun getWidgetOpenMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("widget_open_mode", WIDGET_MODE_CHAT) ?: WIDGET_MODE_CHAT

    fun setWidgetOpenMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("widget_open_mode", mode)
            .apply()
    }

    const val WIDGET_CONTENT_LATEST = "latest"
    const val WIDGET_CONTENT_UNREAD = "unread"
    const val WIDGET_CONTENT_TODO = "todo"
    const val WIDGET_CONTENT_PROCESSED = "processed"

    /** What the widget lists: latest, unread, to-do/open, or processed/done emails. */
    fun getWidgetContentMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("widget_content_mode", WIDGET_CONTENT_UNREAD) ?: WIDGET_CONTENT_UNREAD

    fun setWidgetContentMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("widget_content_mode", mode)
            .apply()
    }

    /** Widget background transparency in percent (0 = opaque, 100 = fully transparent). */
    fun getWidgetTransparency(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt("widget_transparency", 0)
            .coerceIn(0, 100)

    fun setWidgetTransparency(context: Context, percent: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt("widget_transparency", percent.coerceIn(0, 100))
            .apply()
    }

    const val WIDGET_FONT_SMALL = "small"
    const val WIDGET_FONT_NORMAL = "normal"
    const val WIDGET_FONT_LARGE = "large"

    /** Widget font size: [WIDGET_FONT_SMALL], [WIDGET_FONT_NORMAL] (default) or [WIDGET_FONT_LARGE]. */
    fun getWidgetFontSize(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("widget_font_size", WIDGET_FONT_NORMAL) ?: WIDGET_FONT_NORMAL

    fun setWidgetFontSize(context: Context, size: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("widget_font_size", size)
            .apply()
    }

    /** Scale factor for the widget font size setting (multiplied onto the base sp sizes). */
    fun getWidgetFontScale(context: Context): Float = when (getWidgetFontSize(context)) {
        WIDGET_FONT_SMALL -> 0.85f
        WIDGET_FONT_LARGE -> 1.2f
        else -> 1.0f
    }

    // --- AI translation target language ---
    // ISO 639-1 codes offered in Settings → General → "AI translation language".

    const val TRANSLATION_LANG_EN = "en"
    const val TRANSLATION_LANG_DE = "de"
    const val TRANSLATION_LANG_ES = "es"
    const val TRANSLATION_LANG_IT = "it"
    const val TRANSLATION_LANG_FR = "fr"
    const val TRANSLATION_LANG_RU = "ru"
    const val TRANSLATION_LANG_KO = "ko"
    const val TRANSLATION_LANG_JA = "ja"
    const val TRANSLATION_LANG_ZH = "zh"
    const val TRANSLATION_LANG_SV = "sv"
    const val TRANSLATION_LANG_NO = "no"
    const val TRANSLATION_LANG_DA = "da"
    const val TRANSLATION_LANG_HI = "hi"
    const val TRANSLATION_LANG_AR = "ar"

    /**
     * Default target language for the AI translation (the "Translate" action in the chat
     * detail menu). Returns the stored choice, or — when nothing was set yet — the app's
     * current UI language (German/English), so the behaviour matches earlier versions.
     */
    fun getTranslationLanguage(context: Context): String {
        val stored = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("translation_language", "") ?: ""
        if (stored.isNotBlank()) return stored
        return when (LanguageUtils.getLanguage(context)) {
            LanguageUtils.GERMAN -> TRANSLATION_LANG_DE
            else -> TRANSLATION_LANG_EN
        }
    }

    fun setTranslationLanguage(context: Context, language: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("translation_language", language)
            .apply()
    }
}
