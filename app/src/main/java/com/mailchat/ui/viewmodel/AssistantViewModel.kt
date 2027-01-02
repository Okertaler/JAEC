package com.mailchat.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mailchat.data.model.Chat
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.model.Message
import com.mailchat.data.repository.AccountRepository
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.service.ContactDetails
import com.mailchat.service.ContactService
import com.mailchat.util.AssistantQuery
import com.mailchat.util.AiEngine
import com.mailchat.util.AiReplyFormatter
import com.mailchat.util.EmailGrouping
import com.mailchat.util.SettingsUtils
import com.mailchat.util.normalizeWhitespace
import com.mailchat.util.stripHtml
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class AssistantTimeRange {
    ALL,
    LAST_24_HOURS,
    LAST_7_DAYS,
    LAST_30_DAYS;

    fun since(now: Long): Long = when (this) {
        ALL -> 0L
        LAST_24_HOURS -> now - 24L * 60L * 60L * 1000L
        LAST_7_DAYS -> now - 7L * 24L * 60L * 60L * 1000L
        LAST_30_DAYS -> now - 30L * 24L * 60L * 60L * 1000L
    }
}

data class AssistantSearchScope(
    val timeRange: AssistantTimeRange = AssistantTimeRange.ALL,
    val accountId: Long? = null,
    val chatId: Long? = null
)

data class AssistantReplyDraft(
    val recipient: String,
    val subject: String,
    val body: String
)

data class AssistantTurn(
    val isUser: Boolean,
    val text: String,
    val sources: List<Message> = emptyList()
)

data class AssistantUiState(
    val turns: List<AssistantTurn> = emptyList(),
    val isProcessing: Boolean = false,
    val statusMessage: String? = null,
    val error: String? = null,
    val scope: AssistantSearchScope = AssistantSearchScope(),
    val lastSearchScope: AssistantSearchScope = AssistantSearchScope(),
    val lastSearchCount: Int = 0,
    val hasSearched: Boolean = false,
    val accounts: List<EmailAccount> = emptyList(),
    val chats: List<Chat> = emptyList(),
    val excludedAccountIds: Set<Long> = emptySet(),
    val followUps: List<com.mailchat.ai.GeminiService.FollowUp> = emptyList(),
    val followUpSourceId: Long? = null,
    val isDetectingFollowUps: Boolean = false,
    val replyDraft: AssistantReplyDraft? = null,
    val isCreatingReply: Boolean = false,
    val notice: String? = null
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val messageRepository: MessageRepository,
    private val chatRepository: ChatRepository,
    private val accountRepository: AccountRepository,
    private val contactService: ContactService,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AssistantUiState())
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    init {
        _uiState.update {
            it.copy(
                excludedAccountIds = SettingsUtils.getAssistantExcludedAccountIds(appContext)
            )
        }
        viewModelScope.launch {
            val accounts = accountRepository.getAllAccounts().first()
            val chats = chatRepository.getAllChats().first()
            _uiState.update { it.copy(accounts = accounts, chats = chats) }
        }
    }

    fun ask(
        question: String,
        scope: AssistantSearchScope = _uiState.value.scope
    ) {
        val q = question.trim()
        if (q.isBlank() || _uiState.value.isProcessing) return
        _uiState.update {
            it.copy(
                turns = it.turns + AssistantTurn(isUser = true, text = q),
                isProcessing = true,
                error = null,
                scope = scope,
                hasSearched = false,
                replyDraft = null
            )
        }
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val scopeSince = scope.timeRange.since(now)
                // An explicit time in the question narrows the selected scope. Without one,
                // defaultSince keeps the chosen scope instead of the legacy 90-day default.
                val since = maxOf(
                    scopeSince,
                    AssistantQuery.sinceTimestamp(q, now, defaultSince = scopeSince)
                )
                val keywords = AssistantQuery.extractKeywords(q)
                val intents = com.mailchat.util.AssistantQuery.detectIntents(q)
                // Internal (on-device) models: compact, deterministic pipeline. Emails are
                // pre-selected via SQL (keyword hits, else the whole time range) BEFORE
                // evaluation, and only their short summaries are passed to the model — no body
                // snippets, no SQL/schema prompt noise. Keeps small-model prompts short and
                // focused, so overview questions ("all emails of the last 24h") work reliably.
                val isOnDevice = SettingsUtils.getAiProvider(appContext) == SettingsUtils.AI_PROVIDER_ON_DEVICE
                val excludedAccountIds = _uiState.value.excludedAccountIds
                suspend fun searchMessages(query: String, limit: Int): List<Message> =
                    messageRepository.searchAllFiltered(
                        query, since, limit, scope.accountId, scope.chatId, excludedAccountIds
                    ).filter { it.accountId !in excludedAccountIds }
                suspend fun recentMessages(limit: Int): List<Message> =
                    messageRepository.getRecentMessagesFiltered(
                        since, limit, scope.accountId, scope.chatId, excludedAccountIds
                    ).filter { it.accountId !in excludedAccountIds }
                suspend fun flaggedMessages(limit: Int): List<Message> =
                    messageRepository.getFlaggedMessagesFiltered(
                        since, limit, scope.accountId, scope.chatId, excludedAccountIds
                    ).filter { it.accountId !in excludedAccountIds }

                val top: List<Message>
                val allHits: List<Message>
                if (isOnDevice) {
                    val pool = mutableListOf<Message>()
                    val seenIds = mutableSetOf<Long>()
                    // Meta-Fragen (Spam/ToDo-Markierungen) zuerst im ausgewählten Zeitraum.
                    if (intents.isNotEmpty()) {
                        flaggedMessages(60).forEach { m ->
                            val relevant = (intents.contains("spam") && m.isSpam) || (intents.contains("todo") && m.isTodo)
                            if (relevant && seenIds.add(m.id)) pool.add(m)
                        }
                    }
                    // Uebersichts-Fragen ("alle E-Mails der letzten 24h") werden nicht nach
                    // Keywords gefiltert - sonst goegen die meisten Mails verloren oder
                    // Fuellwoerter wie "letzten" trueten an.
                    val strongKw = if (AssistantQuery.isOverviewQuestion(q)) emptyList() else keywords.filter { it.length >= 5 }
                    for (kw in strongKw) {
                        searchMessages(kw, 10).forEach { m ->
                            if (seenIds.add(m.id)) pool.add(m)
                        }
                    }
                    // Uebersichts-Frage oder keine Keyword-Treffer:
                    // alle E-Mails des Zeitfensters per SQL vorauswaehlen.
                    if (pool.isEmpty()) {
                        recentMessages(30).forEach { m ->
                            if (seenIds.add(m.id)) pool.add(m)
                        }
                    }
                    // On-device semantic ranking uses the existing local embedding model when
                    // it is downloaded. Keep the candidate pool small to avoid a large batch
                    // on phones; keyword/recent results remain the fallback.
                    if (intents.isEmpty() && pool.isNotEmpty() &&
                        com.mailchat.ai.EmbeddingService.isAvailable(appContext)
                    ) {
                        val ranked = semanticRank(
                            q, pool, since, scope, excludedAccountIds, maxCandidates = 60
                        )
                        if (ranked != null) {
                            pool.clear()
                            pool.addAll(ranked)
                        }
                    }
                    allHits = pool
                    // Keep semantic ranking order; keyword/recent queries already return newest first.
                    top = pool.take(30)
                } else {
                    val retrieved = mutableListOf<Message>()
                    val seen = mutableSetOf<Long>()
                    if (intents.isNotEmpty()) {
                        flaggedMessages(60).forEach { m ->
                            val relevant = (intents.contains("spam") && m.isSpam) || (intents.contains("todo") && m.isTodo)
                            if (relevant && seen.add(m.id)) retrieved.add(m)
                        }
                    }
                    for (kw in keywords) {
                        searchMessages(kw, 8).forEach { m ->
                            if (seen.add(m.id)) retrieved.add(m)
                        }
                    }
                    var semanticUsed = false
                    val topRaw = if (intents.isEmpty() && com.mailchat.ai.EmbeddingService.isAvailable(appContext)) {
                        val ranked = semanticRank(q, retrieved, since, scope, excludedAccountIds)
                        if (ranked != null) {
                            semanticUsed = true
                            ranked
                        } else {
                            if (retrieved.isEmpty()) {
                                searchMessages("", 15).forEach { m ->
                                    if (seen.add(m.id)) retrieved.add(m)
                                }
                            }
                            retrieved.sortedByDescending { it.timestamp }.take(40)
                        }
                    } else if (intents.isNotEmpty()) {
                        retrieved.sortedWith(
                            compareByDescending<Message> { m ->
                                (intents.contains("spam") && m.isSpam) || (intents.contains("todo") && m.isTodo)
                            }.thenByDescending { it.timestamp }
                        ).take(40)
                    } else {
                        retrieved.sortedByDescending { it.timestamp }.take(40)
                    }
                    // Relevanz-Gate: LIKE-Treffer auf Fuellwoerter sind Rauschen - ohne echten Keyword-Treffer wie "kein Kontext" behandeln
                    top = if (intents.isEmpty() && !semanticUsed) {
                        val strongKw = keywords.filter { it.length >= 5 }
                        if (strongKw.isEmpty()) emptyList() else topRaw.filter { m ->
                            val hay = "${m.subject} ${m.from} ${m.bodyFull.take(2000)}".lowercase()
                            strongKw.any { k -> hay.contains(k) }
                        }
                    } else topRaw
                    allHits = retrieved
                }
                _uiState.update {
                    it.copy(
                        hasSearched = true,
                        lastSearchScope = scope,
                        lastSearchCount = allHits.size
                    )
                }
                // On-device models must not invent an answer from general model knowledge when
                // the local database has no relevant context. Cloud models may still use their
                // read-only SQL fallback below. Meta questions use a deterministic summary block.
                if (top.isEmpty() && intents.isEmpty() && isOnDevice) {
                    val answer = appContext.getString(com.mailchat.R.string.assistant_no_context)
                    _uiState.update {
                        it.copy(
                            turns = it.turns + AssistantTurn(isUser = false, text = answer),
                            isProcessing = false,
                            statusMessage = null
                        )
                    }
                    return@launch
                }
                // Meta questions still have a deterministic spam/todo summary even when no
                // messages were found, so include that block in the model context.
                val hasContext = top.isNotEmpty() || intents.isNotEmpty()

                val modelId = SettingsUtils.getAiModel(appContext)
                val ctxTokens = com.mailchat.ai.GeminiService.getAssistantContextTokens(modelId)
                val promptCap = com.mailchat.ai.GeminiService.assistantPromptCapFor(modelId)

                val dateFmt = java.text.SimpleDateFormat("dd.MM.yyyy", java.util.Locale.getDefault())
                // Vorgerechnete, eindeutige Liste fuer Meta-Fragen (kleine Modelle brauchen das)
                val summaryBlock = if (intents.isNotEmpty()) {
                    buildString {
                        if (intents.contains("spam")) {
                            val spamMsgs = allHits.filter { it.isSpam }
                            append(if (spamMsgs.isEmpty()) "MARKIERTE SPAM-EMAILS: keine\n" else {
                                append("MARKIERTE SPAM-EMAILS (${spamMsgs.size} Stueck):\n")
                                spamMsgs.groupBy { it.from }.forEach { (sender, msgs) ->
                                    val cats = msgs.map { it.spamCategory.ifBlank { "spam" } }.distinct().joinToString(", ")
                                    append("- $sender (${msgs.size}x, Kategorie: $cats), zuletzt ${dateFmt.format(java.util.Date(msgs.maxOf { it.timestamp }))}\n")
                                }
                            })
                        }
                        if (intents.contains("todo")) {
                            val todoMsgs = allHits.filter { it.isTodo }
                            append(if (todoMsgs.isEmpty()) "TODO-MARKIERUNGEN: keine\n" else {
                                append("TODO-MARKIERUNGEN (${todoMsgs.size} Stueck):\n")
                                todoMsgs.forEach { append("- ${it.from}: ${it.subject.ifBlank { "(ohne Betreff)" }} (${dateFmt.format(java.util.Date(it.timestamp))})\n") }
                            })
                        }
                    }
                } else ""

                val useCompactSummaries = isOnDevice && AssistantQuery.isOverviewQuestion(q)
                val contextBlock = buildString {
                    if (summaryBlock.isNotBlank()) append(summaryBlock).append('\n')
                    // Overview questions stay compact. For concrete questions, use more of the
                    // actual message text (within the configured prompt budget) instead of only
                    // a 150-character snippet.
                    var budget = if (isOnDevice) promptCap - 4000 else promptCap - 8000
                    for (m in top) {
                        val fullText = m.bodyFull.stripHtml().normalizeWhitespace()
                        val content = if (useCompactSummaries) {
                            val summary = m.summary.stripHtml().normalizeWhitespace().trim()
                            if (summary.isNotBlank()) summary.take(400) else fullText.take(300)
                        } else {
                            fullText.take(800)
                        }
                        val flags = if (isOnDevice) "" else buildString {
                            if (m.isSpam) append(" | FLAG: ALS SPAM MARKIERT (${m.spamCategory.ifBlank { "spam" }})")
                            if (m.isTodo) append(" | FLAG: TODO")
                        }
                        val line = """[${m.id}] ${java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.getDefault()).format(java.util.Date(m.timestamp))} | Von: ${m.from} | Betreff: ${m.subject}${flags}\n$content\n"""
                        if (budget - line.length < 0) break
                        budget -= line.length
                        append(line)
                    }
                }
                val historyBlock = buildString {
                    var budget = 3000
                    for (t in _uiState.value.turns.takeLast(4)) {
                        val entry = if (t.isUser) "Frage: ${t.text}" else "Antwort: ${t.text}"
                        if (budget - entry.length < 0) break
                        budget -= entry.length
                        append(entry).append('\n')
                    }
                }

                if (!com.mailchat.ai.GeminiService.isEngineReady()) {
                    _uiState.update { it.copy(statusMessage = appContext.getString(com.mailchat.R.string.assistant_loading_model)) }
                }
                // RAM freigeben: Embedding-Engine nicht parallel zur Chat-Engine halten
                com.mailchat.ai.EmbeddingService.close()
                val engineOk = AiEngine.configureAndInitialize(appContext, ctxTokens)
                _uiState.update { it.copy(statusMessage = null) }
                if (!engineOk) {
                    _uiState.update {
                        it.copy(
                            turns = it.turns + AssistantTurn(isUser = false, text = appContext.getString(com.mailchat.R.string.assistant_model_missing)),
                            isProcessing = false
                        )
                    }
                    return@launch
                }
                // Data access (cloud models): the model may answer from the context OR emit a
                // single read-only SQL query against the local database (contact names, counts,
                // lists, ...). On-device models get NO schema/SQL prompt block — their emails
                // were already pre-selected via SQL above, so they just answer from the context.
                val sqlAllowed = !isOnDevice && scope.accountId == null && scope.chatId == null &&
                    excludedAccountIds.isEmpty()
                val dataAccess = if (sqlAllowed) {
                    com.mailchat.util.AssistantSql.promptBlock(System.currentTimeMillis())
                } else {
                    ""
                }
                val first = com.mailchat.ai.GeminiService.askWithContext(q, contextBlock, historyBlock, hasContext, promptCap, dataAccess = dataAccess, allowSql = sqlAllowed)
                val answer: String
                if (first.trim().startsWith("SQL:", ignoreCase = true)) {
                    _uiState.update { it.copy(statusMessage = appContext.getString(com.mailchat.R.string.assistant_querying_db)) }
                    val query = com.mailchat.util.AssistantSql.sanitize(first)
                    val results = query?.let { com.mailchat.util.AssistantSql.execute(appContext, it) }
                    if (query != null && results != null) {
                        // Second pass: answer the question from the query results (no more SQL).
                        val sqlContext = "ERGEBNIS DER SQL-ABFRAGE:\nAbfrage: $query\n$results\n\n" + contextBlock
                        answer = com.mailchat.ai.GeminiService.askWithContext(q, sqlContext, historyBlock, true, promptCap, dataAccess = "", allowSql = false)
                    } else {
                        // Query invalid or failed: fall back to answering from the context.
                        answer = com.mailchat.ai.GeminiService.askWithContext(q, contextBlock, historyBlock, hasContext, promptCap, dataAccess = "", allowSql = false)
                    }
                } else {
                    answer = first
                }
                _uiState.update {
                    it.copy(
                        turns = it.turns + AssistantTurn(isUser = false, text = answer.ifBlank { "Keine Antwort erhalten." }, sources = if (hasContext) top.take(10) else emptyList()),
                        isProcessing = false,
                        statusMessage = null
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("MailchatAssistant", "ask failed", e)
                _uiState.update { it.copy(isProcessing = false, error = e.message ?: "KI-Fehler") }
            }
        }
    }

    fun setTimeRange(timeRange: AssistantTimeRange) {
        _uiState.update { state ->
            state.copy(scope = state.scope.copy(timeRange = timeRange))
        }
    }

    fun setAccountFilter(accountId: Long?) {
        _uiState.update { state ->
            val chatId = state.scope.chatId?.let { id ->
                state.chats.firstOrNull {
                    it.id == id && (accountId == null || it.accountId == accountId)
                }?.id
            }
            state.copy(scope = state.scope.copy(accountId = accountId, chatId = chatId))
        }
    }

    fun setChatFilter(chatId: Long?) {
        _uiState.update { state ->
            val chat = state.chats.firstOrNull { it.id == chatId }
            state.copy(
                scope = state.scope.copy(
                    chatId = chatId,
                    accountId = chat?.accountId ?: state.scope.accountId
                )
            )
        }
    }

    fun setExcludedAccountIds(accountIds: Set<Long>) {
        SettingsUtils.setAssistantExcludedAccountIds(appContext, accountIds)
        _uiState.update { it.copy(excludedAccountIds = accountIds) }
    }

    /** Reuses the existing AI follow-up/task extraction for one assistant source. */
    fun detectFollowUps(message: Message) {
        if (_uiState.value.isDetectingFollowUps) return
        _uiState.update {
            it.copy(
                isDetectingFollowUps = true,
                followUps = emptyList(),
                followUpSourceId = message.id,
                error = null,
                notice = null
            )
        }
        viewModelScope.launch {
            try {
                val engineOk = AiEngine.configureAndInitialize(appContext)
                if (!engineOk || !com.mailchat.ai.GeminiService.isEngineReady()) {
                    throw IllegalStateException("No model")
                }
                val language = com.mailchat.util.LanguageUtils.getLanguage(appContext)
                val text = message.bodyFull.ifBlank { message.body }
                val result = com.mailchat.ai.GeminiService.extractFollowUps(text, language)
                _uiState.update {
                    it.copy(
                        followUps = result,
                        followUpSourceId = if (result.isEmpty()) null else message.id,
                        isDetectingFollowUps = false,
                        notice = if (result.isEmpty()) {
                            appContext.getString(com.mailchat.R.string.follow_ups_none)
                        } else {
                            appContext.getString(com.mailchat.R.string.follow_ups_found, result.size)
                        }
                    )
                }
            } catch (e: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isDetectingFollowUps = false,
                        error = appContext.getString(com.mailchat.R.string.assistant_model_missing)
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isDetectingFollowUps = false,
                        error = e.message ?: appContext.getString(com.mailchat.R.string.assistant_followup_error)
                    )
                }
            }
        }
    }

    fun clearFollowUps() {
        _uiState.update { it.copy(followUps = emptyList(), followUpSourceId = null) }
    }

    /** Opens the system calendar with a pre-filled event; the user confirms it there. */
    fun createFollowUpReminder(followUp: com.mailchat.ai.GeminiService.FollowUp) {
        val description = buildString {
            if (followUp.date.isNotBlank()) append("🗓 ").append(followUp.date)
            if (followUp.time.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append("🕐 ").append(followUp.time)
            }
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_INSERT).apply {
            data = android.net.Uri.parse("content://com.android.calendar/events")
            putExtra("title", followUp.text)
            if (description.isNotEmpty()) putExtra("description", description)
            addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            appContext.startActivity(intent)
        } catch (_: Exception) {
            _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.assistant_calendar_error)) }
        }
    }

    /** Shares the detected task with an installed tasks/to-do app. */
    fun shareFollowUpToTasks(followUp: com.mailchat.ai.GeminiService.FollowUp) {
        val text = buildString {
            append(followUp.text)
            if (followUp.date.isNotBlank()) append(" · ").append(followUp.date)
            if (followUp.time.isNotBlank()) append(" · ").append(followUp.time)
        }
        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, text)
        }
        val chooser = android.content.Intent.createChooser(
            intent,
            appContext.getString(com.mailchat.R.string.follow_up_to_tasks)
        ).apply { addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK) }
        try {
            appContext.startActivity(chooser)
        } catch (_: Exception) {
            _uiState.update { it.copy(error = appContext.getString(com.mailchat.R.string.assistant_tasks_error)) }
        }
    }

    fun clearReplyDraft() {
        _uiState.update { it.copy(replyDraft = null) }
    }

    fun clearNotice() {
        _uiState.update { it.copy(notice = null) }
    }

    /** Creates a reviewable reply draft for one assistant source; nothing is sent automatically. */
    fun createReplyDraft(message: Message) {
        if (_uiState.value.isCreatingReply) return
        _uiState.update {
            it.copy(isCreatingReply = true, error = null, replyDraft = null, notice = null)
        }
        viewModelScope.launch {
            try {
                val engineOk = AiEngine.configureAndInitialize(appContext)
                if (!engineOk || !com.mailchat.ai.GeminiService.isEngineReady()) {
                    throw IllegalStateException("No model")
                }
                val language = SettingsUtils.getTranslationLanguage(appContext)
                val tone = "informal"
                val emailText = message.bodyFull.ifBlank { message.body }
                    .stripHtml().normalizeWhitespace().take(3000)
                val result = com.mailchat.ai.GeminiService.suggestEmailReply(
                    emailText,
                    "",
                    tone,
                    language,
                    message.subject
                )
                if (result.isBlank()) throw IllegalStateException("No model")
                val parsed = AiReplyFormatter.parse(result, message.subject)
                val account = accountRepository.getAccountById(message.accountId)
                val recipient = replyRecipient(message, account?.emailAddress.orEmpty())
                if (recipient.isBlank()) {
                    throw IllegalArgumentException(
                        appContext.getString(com.mailchat.R.string.assistant_no_recipient)
                    )
                }
                val recipientDetails = contactDetails(
                    recipient.substringBefore(","),
                    message.from
                )
                val senderDetails = account?.let {
                    contactDetails(it.emailAddress, it.displayName)
                } ?: ContactDetails()
                val body = AiReplyFormatter.formatBody(
                    generatedBody = parsed.body,
                    tone = tone,
                    recipient = recipientDetails,
                    sender = senderDetails,
                    language = language
                )
                _uiState.update {
                    it.copy(
                        replyDraft = AssistantReplyDraft(recipient, parsed.subject, body),
                        isCreatingReply = false
                    )
                }
            } catch (e: IllegalStateException) {
                _uiState.update {
                    it.copy(
                        isCreatingReply = false,
                        error = appContext.getString(com.mailchat.R.string.assistant_model_missing)
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isCreatingReply = false,
                        error = e.message ?: appContext.getString(com.mailchat.R.string.assistant_reply_error)
                    )
                }
            }
        }
    }

    /** Applies a confirmed TODO change and keeps the source cards in sync. */
    fun setMessageTodo(message: Message, isTodo: Boolean) {
        viewModelScope.launch {
            try {
                val updated = message.copy(isTodo = isTodo)
                messageRepository.updateMessage(updated)
                _uiState.update { state ->
                    state.copy(
                        turns = state.turns.map { turn ->
                            turn.copy(
                                sources = turn.sources.map { source ->
                                    if (source.id == updated.id) updated else source
                                }
                            )
                        },
                        notice = appContext.getString(
                            if (isTodo) {
                                com.mailchat.R.string.assistant_todo_added
                            } else {
                                com.mailchat.R.string.assistant_todo_removed
                            }
                        )
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(error = e.message ?: appContext.getString(com.mailchat.R.string.assistant_todo_error))
                }
            }
        }
    }

    private suspend fun replyRecipient(message: Message, ownEmail: String): String {
        if (message.isIncoming) return message.from
        val chat = chatRepository.getChatById(message.chatId) ?: return ""
        val own = EmailGrouping.normalize(ownEmail)
        val recipients = chat.participantEmail.split(";")
            .map { EmailGrouping.normalize(it) }
            .filter { it.isNotBlank() && (own.isBlank() || it != own) }
            .distinct()
        return recipients.joinToString(",").ifBlank { chat.participantEmail }
    }

    private suspend fun contactDetails(email: String, fallbackName: String): ContactDetails {
        val details = try {
            contactService.getContactDetails(email)
        } catch (_: Exception) {
            null
        } ?: ContactDetails(displayName = fallbackName, email = email)
        return AiReplyFormatter.withNameFallback(details)
    }

    fun clearError() {
        _uiState.update { it.copy(error = null) }
    }

    override fun onCleared() {
        super.onCleared()
        com.mailchat.ai.EmbeddingService.close()
    }

    /** Semantische Suche: Einbettungen cached, Frage gegen Kandidaten ranken. */
    private suspend fun semanticRank(
        question: String,
        keywordHits: List<Message>,
        since: Long,
        scope: AssistantSearchScope = AssistantSearchScope(),
        excludedAccountIds: Set<Long> = emptySet(),
        maxCandidates: Int = 150
    ): List<Message>? {
        try {
            val pool = (keywordHits + messageRepository.searchAllFiltered(
                "", since, maxCandidates, scope.accountId, scope.chatId, excludedAccountIds
            ))
                .distinctBy { it.id }
                .filter {
                    it.accountId !in excludedAccountIds &&
                        (scope.accountId == null || it.accountId == scope.accountId) &&
                        (scope.chatId == null || it.chatId == scope.chatId)
                }
                .sortedByDescending { it.timestamp }
                .take(maxCandidates)
            if (pool.isEmpty()) return null

            val cached = messageRepository.getEmbeddingsByMessageIds(pool.map { it.id }).associateBy { it.messageId }
            val missing = pool.filter { it.id !in cached }
            if (missing.isNotEmpty()) {
                val texts = missing.map { "${it.subject}\n${it.bodyFull.stripHtml().normalizeWhitespace()}" }
                val vectors = com.mailchat.ai.EmbeddingService.embedBatch(appContext, texts)
                if (vectors.size != missing.size || vectors.isEmpty()) return null
                vectors.forEachIndexed { i, vec ->
                    messageRepository.upsertEmbedding(
                        com.mailchat.data.model.MessageEmbedding(missing[i].id, toBytes(vec))
                    )
                }
            }

            val qVec = com.mailchat.ai.EmbeddingService.embedBatch(appContext, listOf(question)).firstOrNull() ?: return null
            val fresh = messageRepository.getEmbeddingsByMessageIds(pool.map { it.id }).associateBy { it.messageId }
            return pool.mapNotNull { m ->
                val emb = fresh[m.id] ?: return@mapNotNull null
                m to com.mailchat.ai.EmbeddingService.cosine(qVec, fromBytes(emb.embedding))
            }
                .filter { it.second > 0.2f }
                .sortedByDescending { it.second }
                .take(30)
                .map { it.first }
                .ifEmpty { null }
        } catch (e: Exception) {
            android.util.Log.w("MailchatAssistant", "semantic rank failed", e)
            return null
        }
    }

    private fun toBytes(vec: FloatArray): ByteArray {
        val buf = java.nio.ByteBuffer.allocate(vec.size * 4)
        vec.forEach { buf.putFloat(it) }
        return buf.array()
    }

    private fun fromBytes(bytes: ByteArray): FloatArray {
        val buf = java.nio.ByteBuffer.wrap(bytes)
        return FloatArray(bytes.size / 4) { buf.float }
    }
}
