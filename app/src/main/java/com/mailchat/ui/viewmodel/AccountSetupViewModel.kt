package com.mailchat.ui.viewmodel

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mailchat.R
import com.mailchat.data.model.EmailAccount
import com.mailchat.data.repository.AccountRepository
import com.mailchat.network.AutoConfig
import com.mailchat.network.ImapService
import com.mailchat.util.SettingsUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MailProvider(
    val name: String,
    val imapHost: String,
    val imapPort: Int,
    val smtpHost: String,
    val smtpPort: Int,
    // Email domains that belong to this provider. Used to auto-fill the server
    // settings as soon as the user types a matching email address.
    val domains: List<String> = emptyList(),
    val protocol: String = EmailAccount.PROTOCOL_IMAP
)

data class AccountSetupUiState(
    val displayName: String = "",
    val emailAddress: String = "",
    val imapHost: String = "",
    val imapPort: String = "993",
    val smtpHost: String = "",
    val smtpPort: String = "587",
    val username: String = "",
    val password: String = "",
    val isTesting: Boolean = false,
    val testResultRes: Int? = null,
    val testResultDetail: String? = null,
    val isSaving: Boolean = false,
    val saveErrorRes: Int? = null,
    val saveErrorDetail: String? = null,
    val isEditing: Boolean = false,
    val editingAccountId: Long = -1L,
    val availableFolders: List<String> = emptyList(),
    val selectedFolders: Set<String> = emptySet(),
    val isLoadingFolders: Boolean = false,
    val showFolderPicker: Boolean = false,
    // Name of the provider whose server settings were auto-filled (from the email
    // domain or the provider dropdown). Empty means the user owns the host fields
    // (typed or edited manually), so auto-fill must not overwrite them.
    val autoFilledProvider: String = "",
    // True while the Mozilla-Autoconfig lookup for an unknown domain is running.
    val isAutoConfiguring: Boolean = false,
    // Master switch for the automatic server detection (known-provider fill + Mozilla
    // Autoconfig + heuristic fallback). Default OFF: typing the email does nothing
    // automatically until the user opts in.
    val autoDetectEnabled: Boolean = false,
    val protocol: String = EmailAccount.PROTOCOL_IMAP,
    val easEndpoint: String = "",
    val easDomain: String = ""
)

@HiltViewModel
class AccountSetupViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    @ApplicationContext private val appContext: Context,
    private val accountRepository: AccountRepository,
    private val imapService: ImapService,
    private val smtpService: com.mailchat.network.SmtpService,
    private val syncEngine: com.mailchat.service.SyncEngine,
    private val easService: com.mailchat.network.eas.EasService
) : ViewModel() {

    private val editingAccountId: Long = savedStateHandle.get<Long>("accountId") ?: -1L

    private val _uiState = MutableStateFlow(AccountSetupUiState(editingAccountId = editingAccountId))
    val uiState: StateFlow<AccountSetupUiState> = _uiState.asStateFlow()

    // Debounced job for the Mozilla-Autoconfig lookup (cancelled on every keystroke).
    private var autoConfigJob: Job? = null

    init {
        if (editingAccountId != -1L) {
            viewModelScope.launch {
                accountRepository.getAccountById(editingAccountId)?.let { account ->
                    val selected = account.syncFolders
                        .split(",")
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .toSet()
                    _uiState.update {
                        it.copy(
                            isEditing = true,
                            displayName = account.displayName,
                            emailAddress = account.emailAddress,
                            imapHost = account.imapHost,
                            imapPort = account.imapPort.toString(),
                            smtpHost = account.smtpHost,
                            smtpPort = account.smtpPort.toString(),
                            username = account.username,
                            password = account.passwordEncrypted,
                            selectedFolders = selected,
                            protocol = account.protocol,
                            easEndpoint = account.easEndpoint,
                            easDomain = account.easDomain
                        )
                    }
                }
            }
        }
    }

    fun loadFolders() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingFolders = true, showFolderPicker = true) }
            val state = _uiState.value
            if (state.protocol == EmailAccount.PROTOCOL_EAS) {
                _uiState.update { it.copy(isLoadingFolders = false, showFolderPicker = false) }
                return@launch
            }
            val account = buildAccount(state)
            try {
                val folders = imapService.listFolders(account)
                _uiState.update { state ->
                    // For accounts without an explicit folder selection, pre-select ALL default
                    // folders that exist on the server (INBOX + the outgoing folder). This keeps
                    // the default folders selected when the user adds another folder, so their
                    // emails do not disappear (previously only INBOX + the first outgoing folder
                    // were pre-selected, which could drop the others on save).
                    val defaults = if (state.selectedFolders.isEmpty()) {
                        val defaultFolders = imapService.defaultSyncFolders()
                        buildSet {
                            folders.filter { f ->
                                defaultFolders.any { it.equals(f, ignoreCase = true) }
                            }.forEach { add(it) }
                        }
                    } else state.selectedFolders
                    state.copy(availableFolders = folders, isLoadingFolders = false, selectedFolders = defaults)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoadingFolders = false, testResultRes = R.string.error_with_detail, testResultDetail = e.message) }
            }
        }
    }

    fun toggleFolder(folder: String) {
        _uiState.update { state ->
            val selected = state.selectedFolders.toMutableSet()
            if (selected.contains(folder)) selected.remove(folder) else selected.add(folder)
            state.copy(selectedFolders = selected)
        }
    }

    fun dismissFolderPicker() = _uiState.update { it.copy(showFolderPicker = false) }

    fun onDisplayNameChange(value: String) = _uiState.update { it.copy(displayName = value) }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(emailAddress = value) }
        runAutoDetect()
    }

    /**
     * Toggles the "auto-detect server settings" switch (default: off). When turned on, the
     * detection runs immediately for the already-entered email address; when turned off, any
     * pending lookup is cancelled.
     */
    fun onAutoDetectToggled(enabled: Boolean) {
        _uiState.update { it.copy(autoDetectEnabled = enabled) }
        if (enabled) {
            runAutoDetect()
        } else {
            autoConfigJob?.cancel()
            _uiState.update { it.copy(isAutoConfiguring = false) }
        }
    }

    /**
     * Auto-detects the server settings from the email domain, but only while the
     * "auto-detect" switch is on. Known providers are filled synchronously (no network);
     * unknown domains trigger a debounced Mozilla-Autoconfig lookup with a heuristic fallback.
     */
    private fun runAutoDetect() {
        if (_uiState.value.protocol == EmailAccount.PROTOCOL_EAS) return
        if (!_uiState.value.autoDetectEnabled) return

        val value = _uiState.value.emailAddress
        val domain = value.substringAfter('@', "").lowercase().trim()
        val tld = domain.substringAfterLast('.', "")
        // Only look things up once the address looks complete (domain + TLD >= 2 chars).
        val domainLooksComplete = domain.contains('.') && tld.length >= 2

        // Cancel any pending lookup; a fresh email change restarts it.
        autoConfigJob?.cancel()
        if (!domainLooksComplete) return

        // 1) Known provider? Fill synchronously — no network needed.
        val provider = providerForEmailDomain(value)
        if (provider != null) {
            fillFromProvider(provider.name, provider.imapHost, provider.imapPort, provider.smtpHost, provider.smtpPort)
            return
        }

        // 2) Unknown domain → debounced Mozilla-Autoconfig lookup, heuristic as fallback.
        autoConfigJob = viewModelScope.launch {
            delay(600)
            // Re-read state: the user may have typed a host manually or turned the switch off.
            val state = _uiState.value
            if (!state.autoDetectEnabled) return@launch
            if (state.autoFilledProvider.isEmpty() && state.imapHost.isNotBlank()) return@launch
            _uiState.update { it.copy(isAutoConfiguring = true) }
            try {
                val result = AutoConfig.lookup(
                    domain,
                    allowLocalHttp = SettingsUtils.isLocalHttpAllowed(appContext)
                )
                if (result != null) {
                    fillFromProvider("auto", result.imapHost, result.imapPort, result.smtpHost, result.smtpPort)
                } else {
                    // 3) Heuristic fallback: imap.<domain> / smtp.<domain>.
                    fillFromProvider("auto", "imap.$domain", 993, "smtp.$domain", 587)
                }
            } finally {
                _uiState.update { it.copy(isAutoConfiguring = false) }
            }
        }
    }

    /**
     * Fills the server fields, but only while they are still "ours" (blank or previously
     * auto-filled). Once the user edits a host manually, auto-fill stops overwriting it.
     */
    private fun fillFromProvider(marker: String, imapHost: String, imapPort: Int, smtpHost: String, smtpPort: Int) {
        _uiState.update { state ->
            val userOwnsHost = state.autoFilledProvider.isEmpty() && state.imapHost.isNotBlank()
            if (userOwnsHost) return@update state
            state.copy(
                imapHost = imapHost,
                imapPort = imapPort.toString(),
                smtpHost = smtpHost,
                smtpPort = smtpPort.toString(),
                autoFilledProvider = marker
            )
        }
    }

    fun onHostChange(value: String) = _uiState.update { it.copy(imapHost = value, autoFilledProvider = "") }
    fun onPortChange(value: String) = _uiState.update { it.copy(imapPort = value) }
    fun onSmtpHostChange(value: String) = _uiState.update { it.copy(smtpHost = value) }
    fun onSmtpPortChange(value: String) = _uiState.update { it.copy(smtpPort = value) }
    fun onUsernameChange(value: String) = _uiState.update { it.copy(username = value) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value) }

    fun onProviderSelected(providerName: String) {
        val provider = PROVIDERS.find { it.name == providerName } ?: return
        val eas = provider.protocol == EmailAccount.PROTOCOL_EAS
        _uiState.update {
            it.copy(
                protocol = provider.protocol,
                imapHost = if (eas) "" else provider.imapHost,
                imapPort = provider.imapPort.toString(),
                smtpHost = if (eas) "" else provider.smtpHost,
                smtpPort = provider.smtpPort.toString(),
                easEndpoint = "",
                easDomain = "",
                autoFilledProvider = provider.name
            )
        }
    }

    fun onEasEndpointChange(value: String) = _uiState.update { it.copy(easEndpoint = value) }
    fun onEasDomainChange(value: String) = _uiState.update { it.copy(easDomain = value) }

    fun testConnection() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTesting = true, testResultRes = null, testResultDetail = null) }
            val state = _uiState.value
            val account = buildAccount(state)
            if (state.protocol == EmailAccount.PROTOCOL_EAS) {
                try {
                    easService.createClient(account, state.password).listFolders()
                    _uiState.update {
                        it.copy(isTesting = false, testResultRes = R.string.connection_success, testResultDetail = null)
                    }
                } catch (e: Exception) {
                    _uiState.update {
                        it.copy(isTesting = false, testResultRes = R.string.error_with_detail, testResultDetail = e.message)
                    }
                }
                return@launch
            }
            try {
                val result = imapService.fetchNewMessages(account, 0, maxMessages = 1)
                if (result.messages.isEmpty() && result.errors.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            isTesting = false,
                            testResultRes = R.string.error_with_detail,
                            testResultDetail = result.errors.first()
                        )
                    }
                    return@launch
                }
                // Test SMTP if host is filled
                if (state.smtpHost.isNotBlank()) {
                    try {
                        smtpService.sendEmail(
                            account = account,
                            to = state.emailAddress,
                            subject = "Mailchat SMTP Test",
                            body = "SMTP connection test - please ignore."
                        )
                        _uiState.update { it.copy(isTesting = false, testResultRes = R.string.connection_success, testResultDetail = null) }
                    } catch (e: Exception) {
                        _uiState.update {
                            it.copy(
                                isTesting = false,
                                testResultRes = R.string.error_with_detail,
                                testResultDetail = "SMTP: ${e.message}"
                            )
                        }
                    }
                } else {
                    _uiState.update { it.copy(isTesting = false, testResultRes = R.string.connection_success, testResultDetail = null) }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isTesting = false, testResultRes = R.string.error_with_detail, testResultDetail = e.message) }
            }
        }
    }

    fun saveAccount(onDone: () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, saveErrorRes = null, saveErrorDetail = null) }
            val state = _uiState.value
            val missingServer = if (state.protocol == EmailAccount.PROTOCOL_EAS) {
                state.easEndpoint.isBlank()
            } else {
                state.imapHost.isBlank()
            }
            if (state.emailAddress.isBlank() || missingServer || state.password.isBlank()) {
                _uiState.update { it.copy(isSaving = false, saveErrorRes = R.string.fill_required_fields, saveErrorDetail = null) }
                return@launch
            }
            try {
                val existing = if (state.isEditing) {
                    accountRepository.getAccountById(state.editingAccountId)
                } else null
                val account = buildAccount(state, existing)
                // Editing an existing account must use UPDATE, not INSERT OR REPLACE:
                // the REPLACE strategy deletes the old row first, which (with
                // PRAGMA foreign_keys = ON) cascades to all chats/messages of the
                // account and wipes the whole local history.
                if (existing != null) {
                    accountRepository.updateAccount(account)
                } else {
                    accountRepository.insertAccount(account)
                    // Trigger an immediate sync so old emails are fetched right away
                    // instead of waiting for the next periodic WorkManager run (which can
                    // be an hour or more with Gmail).
                    try {
                        syncEngine.syncAll()
                    } catch (_: Exception) {
                        // Sync failure is non-fatal — the periodic worker will retry later.
                    }
                }
                _uiState.update { it.copy(isSaving = false) }
                onDone()
            } catch (e: Exception) {
                _uiState.update { it.copy(isSaving = false, saveErrorRes = R.string.error_with_detail, saveErrorDetail = e.message) }
            }
        }
    }

    private fun buildAccount(
        state: AccountSetupUiState,
        existing: EmailAccount? = null
    ): EmailAccount {
        val eas = state.protocol == EmailAccount.PROTOCOL_EAS
        return EmailAccount(
            id = existing?.id ?: 0,
            displayName = state.displayName.ifBlank { state.emailAddress },
            emailAddress = state.emailAddress,
            imapHost = if (eas) "" else state.imapHost.trim(),
            imapPort = if (eas) 443 else state.imapPort.toIntOrNull() ?: 993,
            imapSsl = true,
            username = state.username.ifBlank { state.emailAddress },
            passwordEncrypted = state.password,
            smtpHost = if (eas) "" else state.smtpHost.trim(),
            smtpPort = if (eas) 443 else state.smtpPort.toIntOrNull() ?: 587,
            smtpSsl = existing?.smtpSsl ?: true,
            avatarColor = existing?.avatarColor ?: generateColor(state.emailAddress),
            lastSyncTimestamp = existing?.lastSyncTimestamp ?: 0,
            syncFolders = if (eas) "" else state.selectedFolders.joinToString(","),
            protocol = if (eas) EmailAccount.PROTOCOL_EAS else EmailAccount.PROTOCOL_IMAP,
            easEndpoint = if (eas) state.easEndpoint.trim() else "",
            easDomain = if (eas) state.easDomain.trim() else ""
        )
    }

    private fun generateColor(email: String): Int {
        val hash = email.hashCode()
        val hue = (hash % 360 + 360) % 360
        return android.graphics.Color.HSVToColor(floatArrayOf(hue.toFloat(), 0.5f, 0.8f))
    }

    companion object {
        val PROVIDERS = listOf(
            MailProvider("Gmail", "imap.gmail.com", 993, "smtp.gmail.com", 587,
                domains = listOf("gmail.com", "googlemail.com")),
            MailProvider("Outlook / Hotmail", "outlook.office365.com", 993, "smtp-mail.outlook.com", 587,
                domains = listOf("outlook.com", "outlook.de", "hotmail.com", "hotmail.de", "live.com", "live.de", "msn.com")),
            MailProvider("Web.de", "imap.web.de", 993, "smtp.web.de", 587,
                domains = listOf("web.de")),
            MailProvider("GMX", "imap.gmx.net", 993, "mail.gmx.net", 465,
                domains = listOf("gmx.net", "gmx.de", "gmx.at", "gmx.ch")),
            MailProvider("T-Online", "imap.t-online.de", 993, "smtp.t-online.de", 587,
                domains = listOf("t-online.de")),
            MailProvider("Freenet", "imap.freenet.de", 993, "smtp.freenet.de", 587,
                domains = listOf("freenet.de")),
            MailProvider("Yahoo", "imap.mail.yahoo.com", 993, "smtp.mail.yahoo.com", 587,
                domains = listOf("yahoo.com", "yahoo.de")),
            MailProvider(
                "Exchange ActiveSync (EAS)", "", 443, "", 443,
                protocol = EmailAccount.PROTOCOL_EAS
            )
        )

        /** Returns the provider that owns the domain of the given email address, or null. */
        fun providerForEmailDomain(email: String): MailProvider? {
            val domain = email.substringAfter('@', "").lowercase().trim()
            if (domain.isBlank()) return null
            return PROVIDERS.find { provider -> provider.domains.any { it == domain } }
        }
    }
}
