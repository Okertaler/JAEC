package com.mailchat.service

import android.content.Context
import com.mailchat.data.model.Chat
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.model.Message
import com.mailchat.data.model.Poll
import com.mailchat.data.model.PollVote
import com.mailchat.data.repository.AccountRepository
import com.mailchat.data.repository.ChatRepository
import com.mailchat.data.repository.MessageRepository
import com.mailchat.data.repository.PollRepository
import com.mailchat.network.SmtpService
import com.mailchat.util.AppointmentFormat
import com.mailchat.util.ChecklistFormat
import com.mailchat.util.EmailGrouping
import com.mailchat.util.PollFormat
import com.mailchat.util.PollAppearance
import com.mailchat.util.SettingsUtils
import com.mailchat.util.stripHtml
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.json.JSONArray
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Detects polls and poll answers in incoming/sent messages, records votes, renders the results
 * and handles the automatic close ("all have answered") plus the result email.
 *
 * Detection (see [PollFormat]):
 *  1. `[[poll-answer:<id>:<indices>]]`  → a MailChat answer.
 *  2. `[[poll:<id>:<m|s>]]`             → the original poll (creates the Poll record) or a
 *     reference to an existing poll (a regular-email answer when it also contains X marks).
 *  3. No markers, but a reply in a chat with a single open poll + X marks → a markerless
 *     regular-email answer.
 */
@Singleton
class PollProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
    private val pollRepository: PollRepository,
    private val messageRepository: MessageRepository,
    private val chatRepository: ChatRepository,
    private val accountRepository: AccountRepository,
    private val smtpService: SmtpService
) {
    // Background scope for sending the result email (must not block the sync loop).
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Inspects a newly inserted [message] and, when it is a poll or a poll answer, records it and
     * updates the message (pollId / isPollAnswer). Returns the (possibly updated) message.
     */
    suspend fun processMessageForPolls(message: Message, chat: Chat): Message {
        val rawBody = message.bodyFull.ifBlank { message.body }
        if (rawBody.isBlank()) return message
        // The stored body may be HTML (multipart/alternative prefers the HTML part). The poll
        // format is line-based, so strip HTML before parsing — this also decodes the &gt; quote
        // prefixes used by regular email programs (e.g. Thunderbird) so the checkbox lines and
        // the quoted poll marker are recognized.
        val body = if (rawBody.contains("<")) rawBody.stripHtml() else rawBody

        // Interim results are snapshots only: link them to the poll for the result view, but never
        // close the poll or replace the original poll message.
        PollFormat.parseInterimResultMarker(body)?.let { resultId ->
            return updateMessageForPoll(message, resultId, isAnswer = false)
        }

        // 0. Result email (sent when a poll closes): mark it as a poll message so it gets no
        // AI tagging/spam detection, but don't create a poll or record a vote. The marker carries
        // the per-recipient poll-ID, so the recipient's local copy of the poll is closed too
        // (they can't vote anymore).
        PollFormat.parseResultMarker(body)?.let { resultId ->
            val poll = pollRepository.getPoll(resultId, message.accountId)
            if (poll != null && poll.status == Poll.STATUS_OPEN) {
                pollRepository.updatePoll(
                    poll.copy(
                        status = Poll.STATUS_CLOSED,
                        closedBy = Poll.CLOSED_BY_ALL_ANSWERED,
                        closedAt = System.currentTimeMillis()
                    )
                )
            }
            // Update the recipient's poll message to show the result (the bubble then displays
            // it). The ASCII result is the email body minus the result-marker line.
            val asciiResult = body.lineSequence()
                .filter { !it.trim().startsWith("[[poll-result:") }
                .joinToString("\n")
                .trim()
            if (asciiResult.isNotBlank()) updatePollMessageBody(resultId, asciiResult)
            return updateMessageForPoll(message, resultId, isAnswer = false)
        }

        // 0a. Appointment result email (sent when an appointment closes): same handling as the poll
        // result — close the local copy and show the result in the chat bubble.
        AppointmentFormat.parseApptResultMarker(body)?.let { resultId ->
            val poll = pollRepository.getPoll(resultId, message.accountId)
            if (poll != null && poll.status == Poll.STATUS_OPEN) {
                pollRepository.updatePoll(
                    poll.copy(
                        status = Poll.STATUS_CLOSED,
                        closedBy = Poll.CLOSED_BY_ALL_ANSWERED,
                        closedAt = System.currentTimeMillis()
                    )
                )
            }
            val asciiResult = body.lineSequence()
                .filter { !it.trim().startsWith("[[appt-result:") }
                .joinToString("\n")
                .trim()
            if (asciiResult.isNotBlank()) updatePollMessageBody(resultId, asciiResult)
            return updateMessageForPoll(message, resultId, isAnswer = false)
        }

        // 1a. MailChat numeric answer (explicit numeric answer marker). Checked FIRST: the literal
        // "poll-answer:" is a prefix of "poll-answer-num:", so the numeric marker must win.
        PollFormat.parseAnswerNumMarker(body)?.let { answer ->
            return recordVote(message, chat, answer.pollId, answer.optionIndices, answer.values)
        }

        // 1b. MailChat appointment answer (explicit appointment answer marker, with comment).
        AppointmentFormat.parseApptAnswerMarker(body)?.let { answer ->
            com.mailchat.ai.AppLogger.log(
                context,
                "APPT-ANSWER: marker apptId=${answer.apptId} choice=${answer.choice} " +
                    "account=${message.accountId} subject=${message.subject.take(40)}"
            )
            return recordApptVote(message, chat, answer.apptId, answer.choice, answer.comment)
        }

        // 1. MailChat answer (explicit answer marker).
        PollFormat.parseAnswerMarker(body)?.let { answer ->
            return recordVote(message, chat, answer.pollId, answer.optionIndices)
        }

        // 1c. Checklist email: create a checklist record instead of a voting poll. Answers still
        // use the existing poll-answer markers and therefore keep comments/audit data. Keep the
        // raw HTML as well: stripping it would discard Thunderbird's strikethrough formatting.
        val checklistMarker = ChecklistFormat.parseMarker(rawBody) ?: ChecklistFormat.parseMarker(body)
        checklistMarker?.let { marker ->
            val existing = pollRepository.getPoll(marker.checklistId, message.accountId)
                ?: pollRepository.getPollAnyAccount(marker.checklistId)
            return if (existing != null) {
                handleExistingPollReference(message, chat, existing, body, rawBody)
            } else {
                // A reply can arrive before the original checklist. If it contains completed
                // options, record the answer instead of creating a duplicate checklist.
                val data = ChecklistFormat.parseBody(body)
                val options = data?.options ?: PollFormat.parseAllCheckboxOptions(body)
                val marked = completedOptions(body, rawBody, checklist = true)
                val indices = PollFormat.matchOptionsToIndices(marked, options)
                val comments = ChecklistFormat.parseComments(body) ?: ChecklistFormat.parseComments(rawBody)
                if (indices.isNotEmpty() || comments != null) {
                    recordVote(message, chat, marker.checklistId, indices)
                } else {
                    createChecklist(message, chat, marker, body)
                }
            }
        }

        // 2. Poll marker present.
        PollFormat.parsePollMarker(body)?.let { marker ->
            // Try the current account first, then all accounts (Thunderbird replies carry the
            // recipient's per-recipient poll ID, which only exists in the recipient's account).
            val existing = pollRepository.getPoll(marker.pollId, message.accountId)
                ?: pollRepository.getPollAnyAccount(marker.pollId)
            return if (existing != null) {
                // A reference to an existing poll: a regular-email answer when it has X marks.
                handleExistingPollReference(message, chat, existing, body)
            } else {
                // A reply can arrive before the original poll. Do not turn its quoted, marked
                // options into a new poll: record the explicit answer under the marker ID instead.
                val marked = PollFormat.parseXMarkedOptions(body)
                val checkboxOptions = PollFormat.parseAllCheckboxOptions(body)
                val indices = PollFormat.matchOptionsToIndices(marked, checkboxOptions)
                if (indices.isNotEmpty()) {
                    recordVote(message, chat, marker.pollId, indices)
                } else if (marker.numberMode) {
                    val numericOptions = PollFormat.parseNumberBoxOptions(body)
                        .ifEmpty { PollFormat.parseAllCheckboxOptions(body) }
                    val hasNumericBoxes = PollFormat.parseNumberBoxOptions(body).isNotEmpty()
                    // Only a quoted reply (or explicit numeric boxes) is treated as an answer
                    // here; a subject alone must not turn an original numeric poll into a vote.
                    val isQuotedReply = body.lineSequence().any { it.trim().startsWith(">") }
                    val values = if (numericOptions.isNotEmpty() && (hasNumericBoxes || isQuotedReply)) {
                        PollFormat.parseNumberAnswer(body, numericOptions)
                    } else {
                        emptyList()
                    }
                    if (values.isNotEmpty() && (hasNumericBoxes || values.any { it != 0.0 })) {
                        recordVote(message, chat, marker.pollId, values = values)
                    } else {
                        createPoll(message, chat, marker.pollId, marker.multi, marker.numberMode, marker.personMode, body)
                    }
                } else {
                    createPoll(message, chat, marker.pollId, marker.multi, marker.numberMode, marker.personMode, body)
                }
            }
        }

        // 2a. Appointment marker present.
        AppointmentFormat.parseApptMarker(body)?.let { marker ->
            val existing = pollRepository.getPoll(marker.apptId, message.accountId)
                ?: pollRepository.getPollAnyAccount(marker.apptId)
            return if (existing != null) {
                // A reference to an existing appointment: a regular-email answer when it has X marks.
                handleExistingApptReference(message, chat, existing, body)
            } else {
                val marked = PollFormat.parseXMarkedOptions(body)
                val options = PollFormat.parseAllCheckboxOptions(body)
                val choice = PollFormat.matchOptionsToIndices(marked, options).firstOrNull()
                if (choice != null) {
                    recordApptVote(message, chat, marker.apptId, choice, AppointmentFormat.parseApptComment(body))
                } else {
                    createAppointment(message, chat, marker, body)
                }
            }
        }

        // 3. No markers: a markerless regular-email answer (X marks + the chat's single open poll).
        return handleMarkerlessAnswer(message, chat, body, rawBody)
    }

    // --- Poll creation ---

    private suspend fun createPoll(
        message: Message,
        chat: Chat,
        pollId: String,
        multi: Boolean,
        numberMode: Boolean,
        personMode: Boolean,
        body: String
    ): Message {
        val data = PollFormat.parsePollBody(body)
        val options = data?.options ?: emptyList()
        val poll = Poll(
            id = pollId,
            accountId = message.accountId,
            chatId = chat.id,
            title = data?.title ?: message.subject,
            question = data?.question ?: "",
            options = optionsToJson(options),
            multi = multi,
            numberMode = numberMode,
            personMode = personMode,
            creatorEmail = if (message.isIncoming) message.from else accountEmailFor(message.accountId),
            pollMessageId = message.messageId,
            status = Poll.STATUS_OPEN,
            createdAt = message.timestamp,
            appearance = PollAppearance.fromBody(body)?.toJson().orEmpty()
        )
        pollRepository.insertPoll(poll)
        val updated = updateMessageForPoll(message, pollId, isAnswer = false)
        // Votes may have arrived before this poll record (early-answer handling above).
        checkAutoClose(poll, chat)
        return updated
    }

    /** Creates the local checklist record from a received checklist email. */
    private suspend fun createChecklist(
        message: Message,
        chat: Chat,
        marker: ChecklistFormat.Marker,
        body: String
    ): Message {
        val data = ChecklistFormat.parseBody(body)
        val options = data?.options ?: PollFormat.parseAllCheckboxOptions(body)
        if (options.isEmpty()) return message
        val poll = Poll(
            id = marker.checklistId,
            accountId = message.accountId,
            chatId = chat.id,
            groupId = marker.groupId,
            title = data?.title ?: message.subject,
            question = data?.question ?: "",
            options = PollFormat.optionsToJson(options),
            multi = true,
            creatorEmail = if (message.isIncoming) message.from else accountEmailFor(message.accountId),
            pollMessageId = message.messageId,
            status = Poll.STATUS_OPEN,
            createdAt = message.timestamp,
            appearance = PollAppearance.fromBody(body)?.toJson().orEmpty()
        )
        pollRepository.insertPoll(poll)
        return updateMessageForPoll(message, marker.checklistId, isAnswer = false)
    }

    // --- Appointment (Termin) creation ---

    /**
     * Creates the local appointment poll record when the original appointment email is received.
     * The dates come from the marker; the title/question/location/options from the body.
     */
    private suspend fun createAppointment(
        message: Message,
        chat: Chat,
        marker: AppointmentFormat.ApptMarker,
        body: String
    ): Message {
        val data = AppointmentFormat.parseApptBody(body)
        val options = PollFormat.parseAllCheckboxOptions(body)
        val poll = Poll(
            id = marker.apptId,
            accountId = message.accountId,
            chatId = chat.id,
            title = data?.title ?: message.subject,
            question = data?.question ?: "",
            options = optionsToJson(options),
            multi = false,
            numberMode = false,
            personMode = false,
            appointmentMode = true,
            startDate = data?.startDate ?: "",
            startTime = data?.startTime ?: "",
            endDate = data?.endDate ?: "",
            endTime = data?.endTime ?: "",
            allDay = data?.allDay ?: marker.allDay,
            location = data?.location ?: "",
            creatorEmail = if (message.isIncoming) message.from else accountEmailFor(message.accountId),
            pollMessageId = message.messageId,
            status = Poll.STATUS_OPEN,
            createdAt = message.timestamp,
            appearance = PollAppearance.fromBody(body)?.toJson().orEmpty()
        )
        pollRepository.insertPoll(poll)
        val updated = updateMessageForPoll(message, marker.apptId, isAnswer = false)
        checkAutoClose(poll, chat)
        return updated
    }

    /**
     * Records an appointment answer (choice 0/1/2 + optional comment). [choice] is the 0-based
     * index of the selected option (Ja/Nein/Vielleicht).
     */
    private suspend fun recordApptVote(
        message: Message,
        chat: Chat,
        apptId: String,
        choice: Int,
        comment: String
    ): Message {
        // The poll may live in ANOTHER account (the creator's): a recipient's answer references the
        // creator's per-recipient poll-ID, which only exists in the creator's account. Fall back to
        // a cross-account lookup (same as the poll/appointment marker handling in steps 2/2a).
        val poll = pollRepository.getPoll(apptId, message.accountId)
            ?: pollRepository.getPollAnyAccount(apptId)
        if (choice !in 0..2) return message
        if (poll == null) {
            // An answer can arrive before the original poll (or its poll record can be missing
            // after a restore). Keep the explicit vote now; the poll view will pick it up as soon
            // as the poll record exists. Dropping it here permanently loses the respondent.
            com.mailchat.ai.AppLogger.log(
                context,
                "APPT-ANSWER: poll NOT FOUND (apptId=$apptId, account=${message.accountId}) — vote kept for later aggregation"
            )
        } else {
            com.mailchat.ai.AppLogger.log(
                context,
                "APPT-ANSWER: poll found (id=${poll.id}, account=${poll.accountId}, groupId=${poll.groupId}) — vote recorded"
            )
        }
        val votePollId = poll?.let { resolveVotePollId(it, chat) } ?: apptId
        val vote = PollVote(
            pollId = votePollId,
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = indicesToJson(listOf(choice)),
            values = "[]",
            comment = comment,
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll?.id ?: apptId, isAnswer = true)
        if (poll != null) checkAutoClose(poll, chat)
        return updated
    }

    /**
     * A body that references an existing appointment (quoted marker). An answer when it has an X
     * mark on one of the Ja/Nein/Vielleicht options; the optional comment is read from a
     * "Kommentar:" line.
     */
    private suspend fun handleExistingApptReference(
        message: Message,
        chat: Chat,
        poll: Poll,
        body: String
    ): Message {
        val marked = PollFormat.parseXMarkedOptions(body)
        if (marked.isEmpty()) return message // just a reference (e.g. a forwarded appointment)
        val options = parseOptions(poll.options)
        val choice = PollFormat.matchOptionsToIndices(marked, options).firstOrNull() ?: return message
        val comment = AppointmentFormat.parseApptComment(body)
        val votePollId = resolveVotePollId(poll, chat)
        val vote = PollVote(
            pollId = votePollId,
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = indicesToJson(listOf(choice)),
            values = "[]",
            comment = comment,
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll.id, isAnswer = true)
        checkAutoClose(poll, chat)
        return updated
    }

    // --- Vote recording ---

    private suspend fun recordVote(
        message: Message,
        chat: Chat,
        pollId: String,
        optionIndices: List<Int> = emptyList(),
        values: List<Double> = emptyList()
    ): Message {
        // Cross-account fallback (see recordApptVote): the poll may live in the creator's account.
        val poll = pollRepository.getPoll(pollId, message.accountId)
            ?: pollRepository.getPollAnyAccount(pollId)
        val rawMessageBody = message.bodyFull.ifBlank { message.body }
        val commentBody = if (rawMessageBody.contains("<")) rawMessageBody.stripHtml() else rawMessageBody
        val checklistComments = ChecklistFormat.parseComments(commentBody)
        // A checklist marker may contain comments without a completed option. Ordinary poll
        // answers still require at least one option or numeric value.
        if (optionIndices.isEmpty() && values.isEmpty() && checklistComments == null) return message
        // Keep explicit answers even when the poll record has not arrived yet. The vote is linked
        // to the marker ID and is aggregated as soon as that poll is created.
        val votePollId = poll?.let { resolveVotePollId(it, chat) } ?: pollId
        val vote = PollVote(
            pollId = votePollId,
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = indicesToJson(optionIndices),
            values = valuesToJson(values),
            comment = checklistComments?.let { ChecklistFormat.buildCommentsMarker(it) }
                ?: AppointmentFormat.parseApptComment(commentBody),
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll?.id ?: pollId, isAnswer = true)
        if (poll != null) checkAutoClose(poll, chat)
        return updated
    }

    /**
     * Resolves the poll ID to use for a vote. For recipient-side single polls (groupId empty),
     * finds the corresponding group poll in the creator's account so the vote is recorded with a
     * poll ID the auto-close check can find across all accounts.
     */
    private suspend fun resolveVotePollId(poll: Poll, chat: Chat): String {
        if (poll.groupId.isNotBlank()) return poll.id
        val creatorAccount = findAccountByEmail(poll.creatorEmail) ?: return poll.id
        // The same per-recipient poll ID is normally present in both accounts. Prefer that direct
        // match; local chat IDs must never be used to choose a different poll across devices.
        pollRepository.getPoll(poll.id, creatorAccount.id)?.let { return it.id }
        return pollRepository.getPollsByChatSync(chat.id, creatorAccount.id)
            .firstOrNull { it.recipientEmail.trim().lowercase() == poll.recipientEmail.trim().lowercase() }
            ?.id ?: poll.id
    }

    /**
     * A body that references an existing poll (quoted marker). An answer when it has X marks
     * (checkbox poll) or numbers next to the options (numeric poll).
     */
    private suspend fun handleExistingPollReference(
        message: Message,
        chat: Chat,
        poll: Poll,
        body: String,
        rawBody: String = body
    ): Message {
        // Numeric poll: parse the numbers from the reply (e.g. "Option = 5", "Option (5)", "Option 5").
        if (poll.numberMode) {
            return recordNumberVoteFromBody(message, chat, poll, body) ?: message
        }
        val isChecklist = poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX) ||
            ChecklistFormat.parseMarker(rawBody) != null
        val marked = completedOptions(body, rawBody, isChecklist)
        val checklistComments = if (isChecklist) {
            ChecklistFormat.parseComments(body) ?: ChecklistFormat.parseComments(rawBody)
        } else {
            null
        }
        if (marked.isEmpty() && checklistComments == null) return message
        val options = parseOptions(poll.options)
        val indices = PollFormat.matchOptionsToIndices(marked, options)
        if (indices.isEmpty() && checklistComments == null) return message
        val votePollId = resolveVotePollId(poll, chat)
        val vote = PollVote(
            pollId = votePollId,
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = indicesToJson(indices),
            comment = commentFromBody(body),
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll.id, isAnswer = true)
        checkAutoClose(poll, chat)
        return updated
    }

    /**
     * No markers at all: match the reply against the chat's single open poll — X marks (checkbox
     * poll) or numbers next to the options (numeric poll).
     */
    private suspend fun handleMarkerlessAnswer(
        message: Message,
        chat: Chat,
        body: String,
        rawBody: String = body
    ): Message {
        if (!message.isIncoming) return message
        val openPolls = pollRepository.getPollsByChatSync(chat.id, message.accountId)
            .filter { it.status == Poll.STATUS_OPEN }
        val poll = if (openPolls.size == 1) {
            openPolls[0]
        } else {
            findMarkerlessChecklist(openPolls, message, chat, body, rawBody) ?: return message
        }
        // Appointment (Termin): X mark on Ja/Nein/Vielleicht + optional "Kommentar:" line.
        if (poll.appointmentMode) {
            return handleMarkerlessApptAnswer(message, chat, poll, body)
        }
        // Numeric poll: parse the numbers from the reply.
        if (poll.numberMode) {
            return recordNumberVoteFromBody(message, chat, poll, body) ?: message
        }
        val isChecklist = poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)
        val marked = completedOptions(body, rawBody, isChecklist)
        val checklistComments = if (isChecklist) {
            ChecklistFormat.parseComments(body) ?: ChecklistFormat.parseComments(rawBody)
        } else {
            null
        }
        if (marked.isEmpty() && checklistComments == null) return message
        val options = parseOptions(poll.options)
        val indices = PollFormat.matchOptionsToIndices(marked, options)
        if (indices.isEmpty() && checklistComments == null) return message
        val vote = PollVote(
            pollId = resolveVotePollId(poll, chat),
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = indicesToJson(indices),
            comment = commentFromBody(body),
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll.id, isAnswer = true)
        checkAutoClose(poll, chat)
        return updated
    }

    /** Finds one unambiguous checklist when a markerless reply belongs to a multi-poll group. */
    private suspend fun findMarkerlessChecklist(
        openPolls: List<Poll>,
        message: Message,
        chat: Chat,
        body: String,
        rawBody: String
    ): Poll? {
        val marked = completedOptions(body, rawBody, checklist = true)
        if (marked.isEmpty()) return null
        val matches = openPolls.filter { it.groupId.startsWith(ChecklistFormat.GROUP_PREFIX) }
            .filter { poll ->
                PollFormat.matchOptionsToIndices(marked, parseOptions(poll.options)).isNotEmpty()
            }
        if (matches.map { it.groupId }.distinct().size != 1) return null

        // If several per-recipient records belong to the same group, prefer the respondent's own
        // record. Otherwise any record in that group can aggregate the vote.
        val voter = voterEmail(message, chat)
        matches.firstOrNull {
            it.recipientEmail.trim().equals(voter, ignoreCase = true)
        }?.let { return it }

        // Titles provide a safe fallback when two checklists have identical options.
        val subject = message.subject.trim()
            .removePrefix("Re:").trim()
            .removePrefix("AW:").trim()
        val titled = matches.filter { poll ->
            poll.title.equals(subject, ignoreCase = true) || subject.endsWith(poll.title, true)
        }
        return titled.singleOrNull() ?: matches.singleOrNull()
    }

    /**
     * Records a numeric vote parsed from a regular email reply body (numbers next to the options).
     * Returns the updated message when a vote was recorded, or null when no numbers were found
     * (the body is then just a reference to the poll, not an answer).
     */
    private suspend fun recordNumberVoteFromBody(
        message: Message,
        chat: Chat,
        poll: Poll,
        body: String
    ): Message? {
        val options = parseOptions(poll.options)
        val values = PollFormat.parseNumberAnswer(body, options)
        if (values.all { it == 0.0 }) return null
        val vote = PollVote(
            pollId = resolveVotePollId(poll, chat),
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = "[]",
            values = valuesToJson(values),
            comment = commentFromBody(body),
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll.id, isAnswer = true)
        checkAutoClose(poll, chat)
        return updated
    }

    /**
     * No markers at all: match the reply against the chat's single open APPOINTMENT — an X mark on
     * one of the Ja/Nein/Vielleicht options + an optional "Kommentar:" line.
     */
    private suspend fun handleMarkerlessApptAnswer(
        message: Message,
        chat: Chat,
        poll: Poll,
        body: String
    ): Message {
        val marked = PollFormat.parseXMarkedOptions(body)
        if (marked.isEmpty()) return message
        val options = parseOptions(poll.options)
        val choice = PollFormat.matchOptionsToIndices(marked, options).firstOrNull() ?: return message
        val comment = AppointmentFormat.parseApptComment(body)
        val vote = PollVote(
            pollId = resolveVotePollId(poll, chat),
            accountId = message.accountId,
            voterEmail = voterEmail(message, chat),
            optionIndices = indicesToJson(listOf(choice)),
            values = "[]",
            comment = comment,
            messageId = message.messageId,
            answeredAt = message.timestamp
        )
        pollRepository.insertVote(vote)
        val updated = updateMessageForPoll(message, poll.id, isAnswer = true)
        checkAutoClose(poll, chat)
        return updated
    }

    // --- Auto close + result ---

    /**
     * Checks whether a poll (or the group it belongs to) can be auto-closed because everyone has
     * answered. The poll is always managed from the CREATOR's account (the "source of truth"), so
     * the result email is sent from there — regardless of which account the triggering vote
     * arrived in (multi-account setup: the creator reads several accounts).
     */
    private suspend fun checkAutoClose(poll: Poll, chat: Chat) {
        if (poll.status != Poll.STATUS_OPEN) return
        val creatorAccount = findAccountByEmail(poll.creatorEmail) ?: return
        // The "source of truth" is the poll in the creator's account. For recipient-side polls
        // (groupId is empty, single-poll copies), the poll ID doesn't exist in the creator's
        // account — find the group poll by matching recipientEmail + chatId instead.
        // For single polls created from Thunderbird (no groupId, empty recipientEmail), fall
        // back to looking up the poll by ID in the creator's account.
        val sourcePoll = (if (poll.groupId.isNotBlank()) {
            pollRepository.getPoll(poll.id, creatorAccount.id)
        } else {
            // Prefer the shared poll ID. The chat IDs of two devices are not comparable; only use
            // the legacy chat/recipient fallback when the direct ID lookup has no match.
            pollRepository.getPoll(poll.id, creatorAccount.id)
                ?: pollRepository.getPollsByChatSync(chat.id, creatorAccount.id)
                    .firstOrNull { it.recipientEmail.trim().lowercase() == poll.recipientEmail.trim().lowercase() }
        }) ?: return
        if (sourcePoll.status != Poll.STATUS_OPEN) return
        // Result recipients and required voters must come from the creator's chat, not from a
        // recipient-side chat with a different local ID.
        val sourceChat = chatRepository.getChatById(sourcePoll.chatId) ?: chat
        if (sourcePoll.groupId.isNotBlank()) {
            checkAutoCloseGroup(sourcePoll, sourceChat, creatorAccount)
        } else {
            checkAutoCloseSingle(sourcePoll, sourceChat)
        }
    }

    /** Group (creator's logical poll): auto-close when every recipient has answered. */
    private suspend fun checkAutoCloseGroup(poll: Poll, chat: Chat, creatorAccount: EmailAccount) {
        val groupPolls = pollRepository.getPollsByGroupSync(poll.groupId, creatorAccount.id)
        if (groupPolls.isEmpty()) {
            return
        }
        // Everyone (all recipients + the creator) must have voted — across ALL accounts.
        val allVotes = pollRepository.getVotesForPollsAllAccounts(groupPolls.map { it.id })
        val voted = allVotes.map { it.voterEmail.trim().lowercase() }.toSet()
        val required = groupPolls.map { it.recipientEmail.trim().lowercase() }
            .filter { it.isNotBlank() }.toMutableSet()
        if (poll.creatorEmail.isNotBlank()) required.add(poll.creatorEmail.trim().lowercase())
        if (required.isNotEmpty() && required.all { it in voted }) {
            closePollGroup(groupPolls, chat, Poll.CLOSED_BY_ALL_ANSWERED)
        }
    }

    /** Single poll (legacy / recipient's copy): auto-close when every required voter answered. */
    private suspend fun checkAutoCloseSingle(poll: Poll, chat: Chat) {
        val allVotes = pollRepository.getVotesForPollsAllAccounts(listOf(poll.id))
        val voted = allVotes.map { it.voterEmail.trim().lowercase() }.toSet()
        val required = requiredVoters(chat, poll.creatorEmail)
        if (required.isNotEmpty() && required.all { it in voted }) {
            closeAndSendResult(poll, chat, Poll.CLOSED_BY_ALL_ANSWERED)
        }
    }

    /**
     * Closes an open poll (manually by the creator) and sends the result email. Returns true when
     * the poll was open and has now been closed.
     */
    suspend fun closePollByCreator(poll: Poll, chat: Chat): Boolean {
        if (poll.status != Poll.STATUS_OPEN) return false
        return closeAndSendResult(poll, chat, Poll.CLOSED_BY_CREATOR)
    }

    /**
     * Closes a whole poll group (all per-recipient poll-IDs) and sends one result email per
     * recipient (each carrying that recipient's poll-ID, which also closes their local copy).
     * Returns true when at least one poll was open and has now been closed.
     */
    suspend fun closePollGroup(polls: List<Poll>, chat: Chat, closedBy: String = Poll.CLOSED_BY_CREATOR): Boolean {
        var anyClosed = false
        for (poll in polls) {
            val current = pollRepository.getPoll(poll.id, poll.accountId) ?: continue
            if (current.status == Poll.STATUS_OPEN) {
                pollRepository.updatePoll(
                    current.copy(
                        status = Poll.STATUS_CLOSED,
                        closedBy = closedBy,
                        closedAt = System.currentTimeMillis()
                    )
                )
                anyClosed = true
            }
        }
        if (!anyClosed) return false
        scope.launch { sendGroupResultEmails(polls, chat) }
        return true
    }

    private suspend fun closeAndSendResult(poll: Poll, chat: Chat, closedBy: String): Boolean {
        // Re-read to avoid a double close (two votes arriving in the same sync).
        val current = pollRepository.getPoll(poll.id, poll.accountId) ?: return false
        if (current.status != Poll.STATUS_OPEN) return false
        val closed = current.copy(
            status = Poll.STATUS_CLOSED,
            closedBy = closedBy,
            closedAt = System.currentTimeMillis()
        )
        pollRepository.updatePoll(closed)
        scope.launch { sendResultEmail(closed, chat) }
        return true
    }

    /** Sends a result snapshot without closing the poll or replacing its original message. */
    suspend fun sendInterimResult(poll: Poll, chat: Chat) {
        if (poll.status != Poll.STATUS_OPEN) return
        sendResultEmail(poll, chat, interim = true)
    }

    /** Sends interim snapshots for all open polls in a group. */
    suspend fun sendInterimResults(polls: List<Poll>, chat: Chat) {
        val openPolls = polls.filter { it.status == Poll.STATUS_OPEN }
        if (openPolls.isEmpty()) return
        sendGroupResultEmails(openPolls, chat, interim = true)
    }

    private suspend fun sendResultEmail(poll: Poll, chat: Chat, interim: Boolean = false) {
        val account = accountRepository.getAccountById(poll.accountId) ?: return
        // A vote can be stored in the recipient's account while the poll itself belongs to the
        // creator's account. Include all accounts so the closing email contains every respondent.
        val votes = pollRepository.getVotesForPollsAllAccounts(listOf(poll.id))
        val isGerman = SettingsUtils.isGermanUi(context)
        val body = PollAppearance.appendToBody(
            buildResultBody(poll, votes, isGerman),
            PollAppearance.fromJson(poll.appearance)
        )
        // Update the poll message in the chat to show the result (the bubble then displays it).
        // The poll message carries pollId = poll.id.
        if (!interim) updatePollMessageBody(poll.id, body)
        // The result marker keeps the email part of the poll flow (no AI tagging/spam) in
        // MailChat; regular email programs just see a short line at the end. The marker also
        // carries the structured result so the recipient's result view matches the creator's.
        val marker = if (interim) {
            PollFormat.buildInterimResultMarker(
                poll.id,
                buildResultData(poll, votes, requiredVoters(chat, poll.creatorEmail).toList())
            )
        } else {
            buildResultMarkerFor(poll, votes, requiredVoters(chat, poll.creatorEmail).toList(), isGerman)
        }
        // The "do not reply" hint is added to the EMAIL only (not the in-app chat bubble).
        val bodyWithMarker = body + "\n" + noReplyHint(isGerman) + "\n" + marker
        val resultLabel = if (interim) {
            if (isGerman) "Zwischenergebnis" else "Interim result"
        } else {
            if (isGerman) "Ergebnis" else "Result"
        }
        val subject = (if (poll.appointmentMode) "📅" else if (poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)) "✅" else "📊") +
            " ${poll.title} — $resultLabel"
        val recipient = if (EmailGrouping.isGroupKey(chat.participantEmail)) {
            chat.participantEmail.split(";")
                .map { it.trim() }
                .filter { it.isNotBlank() && it != EmailGrouping.normalize(account.emailAddress) }
                .joinToString(",")
                .ifBlank { chat.participantEmail }
        } else {
            chat.participantEmail
        }
        try {
            // Encrypt the result email like a regular message; legacy formats are decrypt-only.
            val recipients = recipient.split(",").map { it.trim().lowercase() }.filter { it.isNotBlank() }
            val isGroupChat = EmailGrouping.isGroupKey(chat.participantEmail)
            val enc = com.mailchat.crypto.EncryptionHelper.encryptForRecipients(
                context, bodyWithMarker, recipients, isGroupChat, chat.isEncrypted, subject = subject, accountEmail = account.emailAddress, account = account
            )
            val extraHeaders = mutableMapOf(
                (if (interim) "X-MailChat-Poll-Interim-Result" else "X-MailChat-Poll-Result") to poll.id
            )
            extraHeaders.putAll(enc.headers)
            smtpService.sendEmail(
                account = account,
                to = recipient,
                subject = enc.subject ?: subject,
                body = enc.body,
                extraHeaders = extraHeaders,
                bodyFormat = com.mailchat.network.BodyFormat.PLAIN
            )
        } catch (e: com.mailchat.crypto.EncryptionHelper.EncryptionFailed) {
            // No UI here (background send): respect the encryption rules and skip the send.
            android.util.Log.w("MailchatPoll", "send result email skipped (encryption failed)", e)
        } catch (e: Exception) {
            android.util.Log.w("MailchatPoll", "send result email failed", e)
        }
    }

    /**
     * Sends the aggregated result of a poll group: ONE result email per recipient, each carrying
     * that recipient's poll-ID (so their local copy of the poll is closed too). The counts are
     * aggregated across ALL per-recipient poll-IDs and ALL accounts (all votes counted, not
     * deduped).
     */
    private suspend fun sendGroupResultEmails(polls: List<Poll>, chat: Chat, interim: Boolean = false) {
        val account = accountRepository.getAccountById(polls.first().accountId) ?: return
        // Aggregate votes across all accounts for all per-recipient poll-IDs.
        // Bar chart: sum ALL votes from all respondents (not deduped).
        // Person table: deduped votes show the last answer per voter (one row per person).
        val allVotes = pollRepository.getVotesForPollsAllAccounts(polls.map { it.id })
        val isGerman = SettingsUtils.isGermanUi(context)
        val body = PollAppearance.appendToBody(
            buildResultBody(polls.first(), allVotes, isGerman),
            PollAppearance.fromJson(polls.first().appearance)
        )
        val resultLabel = if (interim) {
            if (isGerman) "Zwischenergebnis" else "Interim result"
        } else {
            if (isGerman) "Ergebnis" else "Result"
        }
        val subject = (if (polls.first().appointmentMode) "📅" else if (polls.first().groupId.startsWith(ChecklistFormat.GROUP_PREFIX)) "✅" else "📊") +
            " ${polls.first().title} — $resultLabel"
        // Update the poll message(s) in the chat to show the result (the bubble then displays it).
        // The creator's poll messages carry pollId = groupId.
        if (!interim) updatePollMessageBody(polls.first().groupId, body)
        for (poll in polls) {
            val recipient = poll.recipientEmail
            if (recipient.isBlank()) continue
            // Skip the creator's own entry (recipientEmail == creatorEmail, no poll email was
            // ever sent for it): the creator already sees the result in the poll view and their
            // local copy is closed by closePollGroup. Sending a result email to the creator's
            // own address would create a stray message in the wrong chat.
            if (poll.creatorEmail.isNotBlank() &&
                recipient.trim().lowercase() == poll.creatorEmail.trim().lowercase()
            ) continue
            // The result marker carries the per-recipient poll-ID (closes the recipient's copy)
            // plus the structured result (so the recipient's result view matches the creator's).
            // The "do not reply" hint is added to the EMAIL only (not the in-app chat bubble).
            val marker = if (interim) {
                PollFormat.buildInterimResultMarker(
                    poll.id,
                    buildResultData(polls.first(), allVotes, polls.map { it.recipientEmail })
                )
            } else {
                buildResultMarkerFor(poll, allVotes, polls.map { it.recipientEmail }, isGerman)
            }
            val bodyWithMarker = body + "\n" + noReplyHint(isGerman) + "\n" + marker
            try {
                val isGroupChat = EmailGrouping.isGroupKey(chat.participantEmail)
                val enc = com.mailchat.crypto.EncryptionHelper.encryptForRecipients(
                    context, bodyWithMarker, listOf(recipient), isGroupChat, chat.isEncrypted, subject = subject, accountEmail = account.emailAddress, account = account
                )
                val extraHeaders = mutableMapOf(
                (if (interim) "X-MailChat-Poll-Interim-Result" else "X-MailChat-Poll-Result") to poll.id
            )
                extraHeaders.putAll(enc.headers)
                smtpService.sendEmail(
                    account = account,
                    to = recipient,
                    subject = enc.subject ?: subject,
                    body = enc.body,
                    extraHeaders = extraHeaders,
                    bodyFormat = com.mailchat.network.BodyFormat.PLAIN
                )
            } catch (e: com.mailchat.crypto.EncryptionHelper.EncryptionFailed) {
                android.util.Log.w("MailchatPoll", "send result email skipped (encryption failed)", e)
            } catch (e: Exception) {
                android.util.Log.w("MailchatPoll", "send result email failed", e)
            }
        }
    }

    // --- Helpers ---

    private fun commentFromBody(body: String): String {
        val plain = if (body.contains("<")) body.stripHtml() else body
        return ChecklistFormat.parseComments(plain)?.let { ChecklistFormat.buildCommentsMarker(it) }
            ?: AppointmentFormat.parseApptComment(plain)
    }

    /** Combines MailChat/Thunderbird X marks with checklist strikethrough answers. */
    private fun completedOptions(body: String, rawBody: String, checklist: Boolean): List<String> {
        val marked = PollFormat.parseXMarkedOptions(body).toMutableList()
        if (checklist) marked += ChecklistFormat.parseStruckThroughOptions(rawBody)
        return marked.distinct()
    }

    private suspend fun updateMessageForPoll(message: Message, pollId: String, isAnswer: Boolean): Message {
        if (message.id <= 0) return message
        val updated = message.copy(pollId = pollId, isPollAnswer = isAnswer)
        messageRepository.updateMessage(updated)
        return updated
    }

    /**
     * Replaces the body of the poll message(s) in the chat with the aggregated ASCII result, so
     * the chat bubble shows the result directly (instead of the original question/options). The
     * message keeps its pollId (still recognized as a poll → tapping opens the interactive view
     * with the bar chart), and the result marker is NOT added (so it's not treated as a result
     * email). Poll answers and result emails are left untouched.
     */
    private suspend fun updatePollMessageBody(pollId: String, asciiResult: String) {
        if (pollId.isBlank()) return
        val messages = messageRepository.getMessagesByPollId(pollId)
        for (msg in messages) {
            if (msg.isPollAnswer) continue
            val existingBody = msg.bodyFull.ifBlank { msg.body }
            if (PollFormat.parseResultMarker(existingBody) != null ||
                AppointmentFormat.parseApptResultMarker(existingBody) != null
            ) continue
            messageRepository.updateMessage(msg.copy(body = asciiResult, bodyFull = asciiResult))
        }
    }

    private suspend fun accountEmailFor(accountId: Long): String =
        accountRepository.getAccountById(accountId)?.emailAddress ?: ""

    /** Normalizes the respondent address and provides a safe fallback for locally created mail. */
    private suspend fun voterEmail(message: Message, chat: Chat): String {
        val raw = message.from.trim()
        val address = Regex("<([^>]+)>").find(raw)?.groupValues?.get(1) ?: raw
        val normalized = EmailGrouping.normalize(address)
        if (normalized.isNotBlank()) return normalized
        val accountEmail = accountEmailFor(message.accountId).trim()
        if (accountEmail.isNotBlank() && !message.isIncoming) {
            return EmailGrouping.normalize(accountEmail)
        }
        return EmailGrouping.normalize(chat.participantEmail.substringBefore(';'))
    }

    /** Finds the local account that belongs to [email] (the creator's account), or null. */
    private suspend fun findAccountByEmail(email: String): EmailAccount? {
        if (email.isBlank()) return null
        val target = email.trim().lowercase()
        val accounts = accountRepository.getAllAccounts().first()
        return accounts.firstOrNull { it.emailAddress.trim().lowercase() == target }
    }

    /** All participants that must vote (including the creator), excluding no-reply addresses. */
    private fun requiredVoters(chat: Chat, creatorEmail: String): Set<String> {
        val isGroup = EmailGrouping.isGroupKey(chat.participantEmail)
        val members = if (isGroup) {
            chat.participantEmail.split(";").map { it.trim().lowercase() }.filter { it.isNotBlank() }
        } else {
            listOf(chat.participantEmail.trim().lowercase()).filter { it.isNotBlank() }
        }
        val all = members.toMutableSet()
        if (creatorEmail.isNotBlank()) all.add(creatorEmail.trim().lowercase())
        return all.filter { !EmailGrouping.isNoReplyEmail(it) }.toSet()
    }

    private fun parseOptions(optionsJson: String): List<String> = PollFormat.optionsFromJson(optionsJson)

    private fun parseIndices(indicesJson: String): List<Int> = PollFormat.indicesFromJson(indicesJson)

    private fun parseValues(valuesJson: String): List<Double> = PollFormat.valuesFromJson(valuesJson)

    private fun optionsToJson(options: List<String>): String = PollFormat.optionsToJson(options)

    private fun indicesToJson(indices: List<Int>): String = PollFormat.indicesToJson(indices)

    private fun valuesToJson(values: List<Double>): String = PollFormat.valuesToJson(values)

    /**
     * Builds the result body for a closed poll:
     *  - Person-related poll: an ASCII TABLE (persons × options, bottom row = column sums), using
     *    the DEDUPED votes (one row per person, last answer wins).
     *  - Otherwise: the ASCII bar chart (counts sum ALL votes, not deduped).
     */
    /**
     * The "do not reply" hint appended to result emails (for foreign email systems such as
     * Thunderbird, where a recipient could otherwise accidentally reply to the result).
     */
    private fun noReplyHint(isGerman: Boolean): String =
        if (isGerman) "⚠️ Nicht antworten!" else "⚠️ Do not reply!"

    private fun buildChecklistResultBody(
        poll: Poll,
        votes: List<PollVote>,
        isGerman: Boolean
    ): String {
        val options = parseOptions(poll.options)
        val completed = votes.flatMap { parseIndices(it.optionIndices) }.toSet()
        val deduped = dedupeVotesByVoter(votes).sortedByDescending { it.answeredAt }
        val dateFormat = java.text.SimpleDateFormat(
            "dd.MM.yyyy HH:mm",
            java.util.Locale.getDefault()
        )
        return buildString {
            append("✅ ").append(poll.title).append('\n')
            if (poll.question.isNotBlank()) append("❓ ").append(poll.question).append('\n')
            append('\n')
            options.forEachIndexed { index, option ->
                append(if (index in completed) "[X] " else "[ ] ").append(option).append('\n')
                deduped.forEach { vote ->
                    val comments = ChecklistFormat.parseComments(vote.comment)
                    val itemComment = comments?.items?.get(index)
                    val selected = index in parseIndices(vote.optionIndices)
                    if (selected || !itemComment.isNullOrBlank()) {
                        append("  ")
                        if (vote.answeredAt > 0) {
                            append(dateFormat.format(java.util.Date(vote.answeredAt))).append(" · ")
                        }
                        append(vote.voterEmail).append('\n')
                        if (!itemComment.isNullOrBlank()) {
                            append("  ").append(if (isGerman) "Kommentar: " else "Comment: ")
                                .append(itemComment).append('\n')
                        }
                    }
                }
            }
            val generalVotes = deduped.mapNotNull { vote ->
                val parsed = ChecklistFormat.parseComments(vote.comment)
                val text = parsed?.text ?: vote.comment
                if (text.isBlank()) null else vote to text
            }
            if (generalVotes.isNotEmpty()) {
                append('\n')
                generalVotes.forEach { (vote, text) ->
                    append(if (isGerman) "Kommentar: " else "Comment: ")
                        .append(text).append(" (").append(vote.voterEmail).append(")\n")
                }
            }
        }
    }

    private fun buildResultBody(poll: Poll, votes: List<PollVote>, isGerman: Boolean): String {
        if (poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)) {
            return buildChecklistResultBody(poll, votes, isGerman)
        }
        val options = parseOptions(poll.options)
        val resultLabel = if (isGerman) "Ergebnis" else "Result"
        if (poll.appointmentMode) {
            val deduped = dedupeVotesByVoter(votes)
            val responses = deduped.map { vote ->
                val choice = parseIndices(vote.optionIndices).firstOrNull() ?: -1
                AppointmentFormat.ApptResponse(vote.voterEmail, choice, vote.comment)
            }
            return AppointmentFormat.buildApptAsciiResult(
                title = poll.title,
                question = poll.question,
                dateLabel = apptDateLabel(poll, isGerman),
                location = poll.location,
                responses = responses,
                optionLabels = options,
                resultLabel = resultLabel,
                personLabel = "Person",
                answerLabel = if (isGerman) "Antwort" else "Answer",
                commentLabel = if (isGerman) "Kommentar" else "Comment"
            )
        }
        if (poll.personMode) {
            val deduped = dedupeVotesByVoter(votes)
            val header = listOf(if (isGerman) "Person" else "Person") + options
            val rows = PollFormat.personTableRows(options, deduped, poll.numberMode)
            val sums = PollFormat.personColumnSums(options, deduped, poll.numberMode)
            val footer = listOf(if (isGerman) "Summe" else "Sum") + sums.map { it.toString() }
            return PollFormat.buildAsciiTable(poll.title, poll.question, header, rows, footer, resultLabel)
        }
        val (counts, totalVotes) = computeCounts(options, votes, poll.numberMode)
        return PollFormat.buildAsciiResult(
            title = poll.title,
            question = poll.question,
            options = options,
            counts = counts,
            totalVotes = totalVotes,
            resultLabel = resultLabel,
            votesLabel = if (poll.numberMode) (if (isGerman) "Summe" else "Total")
                else (if (isGerman) "Stimmen" else "votes")
        )
    }

    /** The human-readable date label for an appointment poll (for the result email). */
    private fun apptDateLabel(poll: Poll, isGerman: Boolean): String =
        AppointmentFormat.dateLabel(poll.startDate, poll.startTime, poll.endDate, poll.endTime, poll.allDay, isGerman)

    /**
     * Builds the result marker for a result email, choosing the appointment or poll format. For
     * appointments the marker carries the structured per-person responses (choice + comment) so a
     * recipient renders the same result view as the creator.
     */
    private fun buildResultMarkerFor(
        poll: Poll,
        votes: List<PollVote>,
        recipientEmails: List<String>,
        isGerman: Boolean
    ): String {
        if (poll.groupId.startsWith(ChecklistFormat.GROUP_PREFIX)) {
            return PollFormat.buildResultMarker(poll.id)
        }
        if (poll.appointmentMode) {
            val deduped = dedupeVotesByVoter(votes)
            val responses = deduped.map { vote ->
                val choice = parseIndices(vote.optionIndices).firstOrNull() ?: -1
                AppointmentFormat.ApptResponse(vote.voterEmail, choice, vote.comment)
            }
            return AppointmentFormat.buildApptResultMarker(poll.id, AppointmentFormat.ApptResultData(responses))
        }
        val data = buildResultData(poll, votes, recipientEmails)
        return PollFormat.buildResultMarker(poll.id, data)
    }

    /**
     * Builds the structured result carried in the result email's marker, so a recipient can
     * render the same result view as the creator (aggregated counts or person-table rows, plus
     * who has voted).
     */
    private fun buildResultData(poll: Poll, votes: List<PollVote>, recipientEmails: List<String>): PollFormat.PollResultData {
        val options = parseOptions(poll.options)
        val recipients = recipientEmails
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .map { email -> email to votes.any { it.voterEmail.trim().lowercase() == email } }
        return if (poll.personMode) {
            val deduped = dedupeVotesByVoter(votes)
            PollFormat.PollResultData(
                recipients = recipients,
                rows = PollFormat.personTableRows(options, deduped, poll.numberMode),
                sums = PollFormat.personColumnSums(options, deduped, poll.numberMode)
            )
        } else {
            val (counts, total) = computeCounts(options, votes, poll.numberMode)
            PollFormat.PollResultData(counts = counts, total = total, recipients = recipients)
        }
    }

    /** Dedupes votes by voter (last answer wins, by answeredAt) — one entry per person. */
    private fun dedupeVotesByVoter(votes: List<PollVote>): List<PollVote> =
        votes.groupBy { it.voterEmail.trim().lowercase() }
            .values
            .mapNotNull { it.maxByOrNull { v -> v.answeredAt } }
            .toList()

    /**
     * Computes the per-option result and the total for a poll.
     *  - Checkbox poll: [counts][Int] = number of voters who selected each option; total = total
     *    selections (sum of the counts).
     *  - Numeric poll: [counts][Int] = SUM of the numbers entered per option; total = grand total
     *    of all numbers (so the percentage is each option's share of the total).
     * Returns (counts, total).
     */
    private fun computeCounts(options: List<String>, votes: List<PollVote>, numberMode: Boolean): Pair<List<Int>, Int> {
        val counts = IntArray(options.size)
        var total = 0
        for (vote in votes) {
            if (numberMode) {
                val values = parseValues(vote.values)
                for (i in options.indices) {
                    counts[i] += values.getOrElse(i) { 0.0 }.toInt()
                }
                total += values.sum().toInt()
            } else {
                val indices = parseIndices(vote.optionIndices)
                for (i in indices) if (i in options.indices) counts[i]++
                total += indices.size
            }
        }
        return counts.toList() to total
    }
}
