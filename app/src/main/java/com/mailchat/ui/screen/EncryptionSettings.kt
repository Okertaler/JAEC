package com.mailchat.ui.screen

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.data.model.EmailAccount
import com.mailchat.util.SettingsUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Method selection for all newly composed outgoing messages. */
@Composable
fun EncryptionMethodSelector(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var encryptionMethod by remember { mutableStateOf(SettingsUtils.getEncryptionMethod(context)) }

    Column(modifier.fillMaxWidth()) {
        Text(
            text = stringResource(R.string.encryption_method_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TextButton(
                onClick = {
                    encryptionMethod = SettingsUtils.ENCRYPTION_OPENPGP
                    SettingsUtils.setEncryptionMethod(context, encryptionMethod)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (encryptionMethod == SettingsUtils.ENCRYPTION_OPENPGP) "✓ OpenPGP" else "OpenPGP")
            }
            TextButton(
                onClick = {
                    encryptionMethod = SettingsUtils.ENCRYPTION_SMIME
                    SettingsUtils.setEncryptionMethod(context, encryptionMethod)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (encryptionMethod == SettingsUtils.ENCRYPTION_SMIME) "✓ S/MIME"
                    else "S/MIME (Business)"
                )
            }
        }
        Text(
            text = stringResource(
                if (encryptionMethod == SettingsUtils.ENCRYPTION_SMIME)
                    R.string.encryption_method_smime_hint else R.string.encryption_method_openpgp_hint
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
    }
}

/** OpenPGP behavior shared by all outgoing message types. */
@Composable
fun EncryptionBehaviorSettings() {
    val context = LocalContext.current
    var encryptSubjectEnabled by remember {
        mutableStateOf(com.mailchat.crypto.OpenPgpKeyService.isEncryptSubjectEnabled(context))
    }
    ListItem(
        headlineContent = { Text("🔏 " + stringResource(R.string.secure_encrypt_subject_title)) },
        supportingContent = { Text(stringResource(R.string.secure_encrypt_subject_hint)) },
        trailingContent = {
            Switch(
                checked = encryptSubjectEnabled,
                onCheckedChange = {
                    encryptSubjectEnabled = it
                    com.mailchat.crypto.OpenPgpKeyService.setEncryptSubjectEnabled(context, it)
                }
            )
        }
    )

    if (remember { com.mailchat.crypto.OpenPgpKeyService.hasIdentity(context) }) {
        var signOnlyEnabled by remember { mutableStateOf(SettingsUtils.isSignOnlyEnabled(context)) }
        ListItem(
            headlineContent = { Text("✍️ " + stringResource(R.string.secure_sign_only_title)) },
            supportingContent = { Text(stringResource(R.string.secure_sign_only_hint)) },
            trailingContent = {
                Switch(
                    checked = signOnlyEnabled,
                    onCheckedChange = {
                        signOnlyEnabled = it
                        SettingsUtils.setSignOnlyEnabled(context, it)
                    }
                )
            }
        )
    }
}

/**
 * S/MIME identities, recipient certificates and trusted CAs.
 *
 * This composable owns its import state so the large settings screen does not need to know
 * about file launchers, passphrase dialogs or certificate refresh versions.
 */
@Composable
fun SmimeCertificateSettings(accounts: List<EmailAccount>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var smimeKeyVersion by remember { mutableIntStateOf(0) }
    var smimeImportAccountEmail by remember { mutableStateOf("") }
    var smimeImportData by remember { mutableStateOf<ByteArray?>(null) }
    var showSmimePassphraseDialog by remember { mutableStateOf(false) }
    var smimePassphrase by remember { mutableStateOf("") }
    var smimeImportError by remember { mutableStateOf("") }
    var isImportingSmime by remember { mutableStateOf(false) }
    var smimeRecipientData by remember { mutableStateOf<ByteArray?>(null) }
    var smimeRecipientEmail by remember { mutableStateOf("") }
    var showSmimeRecipientEmailDialog by remember { mutableStateOf(false) }
    var smimeRecipientError by remember { mutableStateOf("") }

    val smimeIdentityLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read certificate")
                smimeImportData = data
                smimePassphrase = ""
                smimeImportError = ""
                showSmimePassphraseDialog = true
            } catch (e: Exception) {
                smimeImportError = e.message.orEmpty()
                showSmimePassphraseDialog = true
            }
        }
    }

    val smimeRecipientLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read certificate")
                smimeRecipientData = data
                smimeRecipientEmail = ""
                smimeRecipientError = ""
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            com.mailchat.crypto.SmimeKeyService.importCertificate(context, data)
                        }
                        android.widget.Toast.makeText(
                            context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        if (e.message?.contains("Enter the recipient email") == true) {
                            showSmimeRecipientEmailDialog = true
                        } else {
                            android.widget.Toast.makeText(
                                context,
                                "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                                android.widget.Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    smimeKeyVersion++
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    context,
                    "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val smimeCaLauncher = rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val data = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Could not read CA certificate")
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) {
                            com.mailchat.crypto.SmimeKeyService.importCaCertificate(context, data)
                        }
                        android.widget.Toast.makeText(
                            context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                        ).show()
                    } catch (e: Exception) {
                        android.widget.Toast.makeText(
                            context,
                            "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    smimeKeyVersion++
                }
            } catch (e: Exception) {
                android.widget.Toast.makeText(
                    context,
                    "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                    android.widget.Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    SecureGroupHeader(
        title = "🔐 " + stringResource(R.string.smime_group_title),
        helpTitle = stringResource(R.string.smime_help_title),
        helpText = stringResource(R.string.smime_help_text)
    )
    accounts.forEach { account ->
        val hasSmimeIdentity = remember(smimeKeyVersion, account.emailAddress) {
            com.mailchat.crypto.SmimeKeyService.hasIdentityForAccount(context, account.emailAddress)
        }
        ListItem(
            headlineContent = { Text("🔐 " + account.emailAddress) },
            supportingContent = {
                Text(
                    if (hasSmimeIdentity) stringResource(R.string.smime_own_certificate)
                    else stringResource(R.string.smime_no_certificate)
                )
            },
            trailingContent = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = {
                        smimeImportAccountEmail = account.emailAddress
                        smimeIdentityLauncher.launch(
                            arrayOf(
                                "application/pkcs12", "application/x-pkcs12",
                                "application/octet-stream"
                            )
                        )
                    }) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = stringResource(R.string.smime_certificate_import),
                            tint = Color(0xFF1976D2)
                        )
                    }
                    if (hasSmimeIdentity) {
                        IconButton(onClick = {
                            com.mailchat.crypto.SmimeKeyService.deleteIdentity(
                                context, account.emailAddress
                            )
                            smimeKeyVersion++
                        }) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.smime_certificate_delete),
                                tint = Color(0xFFD32F2F)
                            )
                        }
                    }
                }
            }
        )
    }
    TextButton(onClick = {
        smimeRecipientLauncher.launch(
            arrayOf(
                "application/pkcs7-mime", "application/x-x509-ca-cert",
                "application/octet-stream", "text/plain"
            )
        )
    }) {
        Icon(Icons.Default.Download, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.smime_recipient_import))
    }
    val smimePeers = remember(smimeKeyVersion) { com.mailchat.crypto.SmimeKeyService.getPeers(context) }
    if (smimePeers.isEmpty()) {
        Text(
            text = stringResource(R.string.smime_no_recipients),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    } else {
        smimePeers.forEach { peer ->
            ListItem(
                headlineContent = { Text(peer.email) },
                supportingContent = {
                    Text(
                        "${peer.fingerprint.take(23)}… · " + stringResource(
                            if (peer.valid) R.string.smime_valid else R.string.smime_expired
                        )
                    )
                },
                trailingContent = {
                    IconButton(onClick = {
                        com.mailchat.crypto.SmimeKeyService.deletePeer(context, peer.email)
                        smimeKeyVersion++
                    }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.smime_certificate_delete),
                            tint = Color(0xFFD32F2F)
                        )
                    }
                }
            )
        }
    }

    Text(
        text = stringResource(R.string.smime_ca_title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
    )
    TextButton(onClick = {
        smimeCaLauncher.launch(
            arrayOf(
                "application/pkix-cert", "application/x-x509-ca-cert",
                "application/octet-stream", "text/plain"
            )
        )
    }) {
        Icon(Icons.Default.Download, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(stringResource(R.string.smime_ca_import))
    }
    val smimeCaCertificates = remember(smimeKeyVersion) {
        com.mailchat.crypto.SmimeKeyService.getTrustedCaCertificates(context)
    }
    if (smimeCaCertificates.isEmpty()) {
        Text(
            text = stringResource(R.string.smime_no_ca),
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
    } else {
        smimeCaCertificates.forEach { ca ->
            val fingerprint = com.mailchat.crypto.SmimeKeyService.fingerprint(ca)
            ListItem(
                headlineContent = { Text(ca.subjectX500Principal.name) },
                supportingContent = { Text(fingerprint.take(23) + "…") },
                trailingContent = {
                    IconButton(onClick = {
                        com.mailchat.crypto.SmimeKeyService.deleteCaCertificate(context, fingerprint)
                        smimeKeyVersion++
                    }) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = stringResource(R.string.smime_certificate_delete),
                            tint = Color(0xFFD32F2F)
                        )
                    }
                }
            )
        }
    }

    if (showSmimePassphraseDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isImportingSmime) {
                    showSmimePassphraseDialog = false
                    smimeImportData = null
                }
            },
            title = { Text(stringResource(R.string.smime_passphrase_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.smime_passphrase_hint))
                    OutlinedTextField(
                        value = smimePassphrase,
                        onValueChange = { smimePassphrase = it },
                        label = { Text(stringResource(R.string.smime_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = KeyboardType.Password
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (smimeImportError.isNotBlank()) {
                        Text(smimeImportError, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isImportingSmime,
                    onClick = {
                        val data = smimeImportData
                        if (data == null) {
                            smimeImportError = context.getString(R.string.smime_import_failed)
                            return@TextButton
                        }
                        isImportingSmime = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    com.mailchat.crypto.SmimeKeyService.importPkcs12(
                                        context, data, smimePassphrase, smimeImportAccountEmail
                                    )
                                }
                                android.widget.Toast.makeText(
                                    context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } catch (e: Exception) {
                                smimeImportError = e.message.orEmpty()
                                android.widget.Toast.makeText(
                                    context,
                                    "${context.getString(R.string.smime_import_failed)}: ${e.message}",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                            isImportingSmime = false
                            showSmimePassphraseDialog = false
                            smimeImportData = null
                            smimePassphrase = ""
                            smimeKeyVersion++
                        }
                    }
                ) {
                    if (isImportingSmime) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                    } else {
                        Text(stringResource(R.string.ok))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showSmimePassphraseDialog = false
                    smimeImportData = null
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
    if (showSmimeRecipientEmailDialog) {
        AlertDialog(
            onDismissRequest = { showSmimeRecipientEmailDialog = false },
            title = { Text(stringResource(R.string.smime_recipient_email_title)) },
            text = {
                Column {
                    Text(stringResource(R.string.smime_recipient_email_hint))
                    OutlinedTextField(
                        value = smimeRecipientEmail,
                        onValueChange = { smimeRecipientEmail = it },
                        label = { Text(stringResource(R.string.smime_recipient_email_title)) },
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = KeyboardType.Email
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (smimeRecipientError.isNotBlank()) {
                        Text(smimeRecipientError, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = smimeRecipientEmail.contains('@'),
                    onClick = {
                        val data = smimeRecipientData
                        if (data == null) return@TextButton
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    com.mailchat.crypto.SmimeKeyService.importCertificate(
                                        context, data, smimeRecipientEmail
                                    )
                                }
                                showSmimeRecipientEmailDialog = false
                                smimeRecipientData = null
                                android.widget.Toast.makeText(
                                    context, R.string.smime_import_success, android.widget.Toast.LENGTH_SHORT
                                ).show()
                            } catch (e: Exception) {
                                smimeRecipientError = e.message.orEmpty()
                            }
                            smimeKeyVersion++
                        }
                    }
                ) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSmimeRecipientEmailDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
