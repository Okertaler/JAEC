package com.mailchat.ui.component

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.nfc.NfcAdapter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.mailchat.R
import com.mailchat.crypto.KeyExchangeService
import com.mailchat.crypto.OpenPgpKeyService

enum class ScanResult { SUCCESS, INVALID, DECODE_ERROR, PERMISSION, CANCELLED }

data class ContactItem(
    val name: String,
    val email: String,
    val photoUri: String?
)

@Composable
fun SecureConnectionDialog(
    ownEmails: List<String> = emptyList(),
    contacts: List<ContactItem> = emptyList(),
    initialTargetEmail: String = "",
    onDismiss: () -> Unit,
    onConnected: (fingerprint: String) -> Unit,
    onSendKeyByEmail: (recipient: String, keyData: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val verificationOnly = remember(context, initialTargetEmail) {
        initialTargetEmail.isNotBlank() &&
            OpenPgpKeyService.getPeer(context, initialTargetEmail) != null
    }
    var selectedTab by remember { mutableStateOf(if (verificationOnly) 4 else 0) }
    var showContactPicker by remember { mutableStateOf(false) }
    var selectedOwnEmail by remember { mutableStateOf(ownEmails.firstOrNull() ?: "") }
    var pinInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var scanResult by remember { mutableStateOf<ScanResult?>(null) }
    var pasteKeyInput by remember { mutableStateOf("") }
    var targetEmail by remember { mutableStateOf(initialTargetEmail) }
    var emailInput by remember { mutableStateOf(initialTargetEmail) }
    var verificationSuccess by remember { mutableStateOf(false) }
    var verificationInput by remember { mutableStateOf("") }
    var pendingPeer by remember { mutableStateOf<OpenPgpKeyService.OpenPgpPeer?>(null) }

    LaunchedEffect(targetEmail) {
        verificationSuccess = false
        verificationInput = ""
    }

    val hasKey = OpenPgpKeyService.hasIdentity(context)
    // Die für den Austausch genutzte eigene Adresse: die ausgewählte, sonst die erste. Der
    // angezeigte Fingerprint muss dem Schlüssel entsprechen, der auch geteilt wird (QR/NFC/E-Mail),
    // daher den pro-Account-Schlüssel bevorzugen und auf die Legacy-globale Identität zurückfallen.
    val effectiveOwnEmail = selectedOwnEmail.ifBlank { ownEmails.firstOrNull() ?: "" }
    val myFingerprint = if (effectiveOwnEmail.isNotBlank() && OpenPgpKeyService.hasIdentityForAccount(context, effectiveOwnEmail)) {
        OpenPgpKeyService.getFingerprintForAccount(context, effectiveOwnEmail)
    } else {
        OpenPgpKeyService.getFingerprint(context)
    }
    val isVerified = targetEmail.isNotBlank() && OpenPgpKeyService.isPeerVerified(context, targetEmail)
    val isOwnAddress = targetEmail.isNotBlank() && ownEmails.any { it.lowercase() == targetEmail.lowercase() }
    val ownAddressError = stringResource(R.string.secure_peer_own_address)
    val emailRequiredError = stringResource(R.string.secure_peer_email)

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        if (result.contents != null) {
            val qrData = result.contents
            val parsed = KeyExchangeService.parseQrScanResult(qrData)
            if (parsed != null) {
                val (qrEmail, fingerprint, pubKey) = parsed
                if (qrEmail.isNotBlank()) {
                    targetEmail = qrEmail
                }
                val effectiveEmail = if (qrEmail.isNotBlank()) qrEmail else targetEmail
                if (ownEmails.any { it.lowercase() == effectiveEmail.lowercase() }) {
                    error = ownAddressError
                } else if (effectiveEmail.isBlank()) {
                    error = emailRequiredError
                } else {
                    val peer = OpenPgpKeyService.OpenPgpPeer(
                        email = effectiveEmail,
                        publicKeyArmored = pubKey,
                        fingerprint = fingerprint
                    )
                    when (OpenPgpKeyService.importPeer(context, peer)) {
                        OpenPgpKeyService.PeerImportResult.IMPORTED -> {
                            scanResult = ScanResult.SUCCESS
                            error = ""
                        }
                        OpenPgpKeyService.PeerImportResult.FINGERPRINT_MISMATCH,
                        OpenPgpKeyService.PeerImportResult.INVALID_KEY -> {
                            scanResult = ScanResult.INVALID
                            error = context.getString(R.string.secure_key_invalid)
                        }
                        OpenPgpKeyService.PeerImportResult.REPLACEMENT_REQUIRES_CONFIRMATION -> {
                            pendingPeer = peer
                            error = ""
                        }
                    }
                }
            } else {
                scanResult = ScanResult.INVALID
            }
        } else {
            scanResult = ScanResult.CANCELLED
        }
    }

    // NFC: just show status, actual tag reading handled at Activity level

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    LucideIcons.Lock,
                    contentDescription = null,
                    tint = if (isVerified) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    stringResource(R.string.secure_connection),
                    modifier = Modifier.weight(1f)
                )
                com.mailchat.ui.component.HelpIcon(
                    title = stringResource(R.string.help_secure_title),
                    text = stringResource(R.string.help_secure_text)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isVerified) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFF4CAF50).copy(alpha = 0.1f))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            LucideIcons.CircleCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            stringResource(R.string.secure_connected),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFF4CAF50)
                        )
                    }
                }

                if (!hasKey) {
                    Text(
                        stringResource(R.string.secure_no_key),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            stringResource(R.string.secure_my_fingerprint, myFingerprint.take(4)),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = " (i)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                android.widget.Toast.makeText(context, myFingerprint, android.widget.Toast.LENGTH_LONG).show()
                            }
                        )
                    }

                    // Schlüsselauswahl: welcher der eigenen Schlüssel (Konten) für den Austausch
                    // genutzt wird. Nur angezeigt, wenn es mehrere Konten gibt und in einem Tab,
                    // der den eigenen Schlüssel teilt (QR anzeigen / E-Mail senden).
                    // Dropdown statt Chips: bei mehreren langen Adressen läuft eine Chip-Zeile
                    // über die Dialogbreite hinaus (es waren nur die ersten beiden sichtbar).
                    // Das Dropdown zeigt die ausgewählte Adresse vollständig und listet beim
                    // Antippen alle Adressen auf.
                    if (ownEmails.size > 1 && (selectedTab == 0 || selectedTab == 3)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                stringResource(R.string.secure_email_select_own),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.size(4.dp))
                            var showOwnEmailDropdown by remember { mutableStateOf(false) }
                            Box(modifier = Modifier.fillMaxWidth()) {
                                OutlinedButton(
                                    onClick = { showOwnEmailDropdown = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = selectedOwnEmail.ifBlank { ownEmails.first() },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        LucideIcons.ChevronDown,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                DropdownMenu(
                                    expanded = showOwnEmailDropdown,
                                    onDismissRequest = { showOwnEmailDropdown = false }
                                ) {
                                    ownEmails.forEach { email ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = email,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            },
                                            onClick = {
                                                showOwnEmailDropdown = false
                                                selectedOwnEmail = email
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!verificationOnly) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SecureTabButton(
                            label = stringResource(R.string.secure_tab_qr),
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 }
                        ) {
                            Icon(LucideIcons.QrCode, null, modifier = Modifier.size(16.dp))
                        }
                        SecureTabButton(
                            label = stringResource(R.string.secure_tab_scan),
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 }
                        ) {
                            Icon(LucideIcons.Camera, null, modifier = Modifier.size(16.dp))
                        }
                        SecureTabButton(
                            label = stringResource(R.string.secure_tab_nfc),
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 }
                        ) {
                            Icon(LucideIcons.Nfc, null, modifier = Modifier.size(16.dp))
                        }
                        SecureTabButton(
                            label = stringResource(R.string.secure_tab_email),
                            selected = selectedTab == 3,
                            onClick = { selectedTab = 3 }
                        ) {
                            Icon(LucideIcons.Mail, null, modifier = Modifier.size(16.dp))
                        }
                    }

                    val tabHelpText = when (selectedTab) {
                        0 -> stringResource(R.string.help_secure_qr)
                        1 -> stringResource(R.string.help_secure_scan)
                        2 -> stringResource(R.string.help_secure_nfc)
                        3 -> stringResource(R.string.help_secure_email)
                        else -> ""
                    }
                    if (tabHelpText.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                tabHelpText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            com.mailchat.ui.component.HelpIcon(
                                title = stringResource(R.string.help_secure_title),
                                text = tabHelpText
                            )
                        }
                    }

                    when (selectedTab) {
                        0 -> {
                            // QR teilt den Schlüssel der ausgewählten Adresse (effectiveOwnEmail),
                            // konsistent zum oben angezeigten Fingerprint.
                            val qrBitmap = remember(effectiveOwnEmail) {
                                KeyExchangeService.generateQrBitmap(context, effectiveOwnEmail, 300)
                            }
                            if (qrBitmap != null) {
                                Box(
                                    modifier = Modifier
                                        .size(200.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = qrBitmap.asImageBitmap(),
                                        contentDescription = stringResource(R.string.secure_qr_desc),
                                        modifier = Modifier.size(180.dp)
                                    )
                                }
                                Text(
                                    stringResource(R.string.secure_qr_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Text(
                                    stringResource(R.string.secure_qr_unavailable),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        1 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    stringResource(R.string.secure_scan_hint),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Spacer(modifier = Modifier.size(12.dp))
                                val scanPromptText = stringResource(R.string.secure_scan_hint)
                                TextButton(
                                    onClick = {
                                        if (context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                                            val options = ScanOptions().apply {
                                                setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                                setPrompt(scanPromptText)
                                                setBeepEnabled(false)
                                                setOrientationLocked(true)
                                            }
                                            scanLauncher.launch(options)
                                        } else {
                                            scanResult = ScanResult.PERMISSION
                                        }
                                    }
                                ) {
                                    Icon(LucideIcons.Camera, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.secure_scan_button))
                                }
                                scanResult?.let { result ->
                                    Spacer(modifier = Modifier.size(8.dp))
                                    val (msg, color) = when (result) {
                                        ScanResult.SUCCESS -> stringResource(R.string.secure_key_unverified) to Color(0xFFF9A825)
                                        ScanResult.INVALID -> stringResource(R.string.secure_qr_invalid) to MaterialTheme.colorScheme.error
                                        ScanResult.DECODE_ERROR -> stringResource(R.string.secure_qr_decode_error) to MaterialTheme.colorScheme.error
                                        ScanResult.PERMISSION -> stringResource(R.string.secure_camera_permission) to MaterialTheme.colorScheme.error
                                        ScanResult.CANCELLED -> "" to Color.Transparent
                                    }
                                    if (msg.isNotBlank()) {
                                        Text(
                                            msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = color
                                        )
                                    }
                                }
                            }
                        }
                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val nfcAdapter = NfcAdapter.getDefaultAdapter(context)
                                if (nfcAdapter != null && nfcAdapter.isEnabled) {
                                    Button(
                                        onClick = {
                                            context.startActivity(android.content.Intent(context, com.mailchat.ui.screen.NfcExchangeActivity::class.java))
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(LucideIcons.Nfc, null)
                                        Spacer(modifier = Modifier.size(8.dp))
                                        Text(stringResource(R.string.nfc_phone_to_phone))
                                    }
                                    Spacer(modifier = Modifier.size(12.dp))
                                    Text(
                                        stringResource(R.string.secure_nfc_hint),
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Spacer(modifier = Modifier.size(8.dp))
                                    Text(
                                        stringResource(R.string.secure_nfc_instructions),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        stringResource(R.string.secure_nfc_unavailable),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                        3 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    stringResource(R.string.secure_email_hint),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                OutlinedTextField(
                                    value = emailInput,
                                    onValueChange = {
                                        emailInput = it
                                        targetEmail = it.trim().lowercase()
                                    },
                                    label = { Text(stringResource(R.string.secure_peer_email)) },
                                    singleLine = true,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Email
                                    ),
                                    trailingIcon = {
                                        Row {
                                            if (emailInput.isNotBlank()) {
                                                androidx.compose.material3.IconButton(onClick = {
                                                    emailInput = ""
                                                    targetEmail = ""
                                                }) {
                                                    Icon(LucideIcons.X, contentDescription = null)
                                                }
                                            }
                                            androidx.compose.material3.IconButton(onClick = { showContactPicker = true }) {
                                                Icon(LucideIcons.User, contentDescription = null)
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                // Die Schlüsselauswahl (welches Konto) erfolgt oben im geteilten
                                // Selector; hier wird nur noch der Schlüssel der Auswahl gesendet.
                                TextButton(
                                    onClick = {
                                        if (targetEmail.isBlank()) {
                                            error = emailRequiredError
                                        } else {
                                            val pubKey = OpenPgpKeyService.getPublicKeyForQr(context, effectiveOwnEmail)
                                            onSendKeyByEmail(targetEmail, pubKey)
                                        }
                                    }
                                ) {
                                    Icon(LucideIcons.Mail, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.secure_email_send))
                                }
                                Spacer(modifier = Modifier.size(4.dp))
                                Text(
                                    stringResource(R.string.secure_email_paste_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = pasteKeyInput,
                                    onValueChange = { pasteKeyInput = it },
                                    label = { Text(stringResource(R.string.secure_email_paste_label)) },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                TextButton(
                                    onClick = {
                                        val parsed = KeyExchangeService.parseQrScanResult(pasteKeyInput.trim())
                                        if (parsed != null) {
                                            val (pasteEmail, fingerprint, pubKey) = parsed
                                            if (pasteEmail.isNotBlank()) {
                                                targetEmail = pasteEmail
                                            }
                                            val effectiveEmail = if (pasteEmail.isNotBlank()) pasteEmail else targetEmail
                                            if (ownEmails.any { it.lowercase() == effectiveEmail.lowercase() }) {
                                                error = ownAddressError
                                            } else if (effectiveEmail.isBlank()) {
                                                error = emailRequiredError
                                            } else {
                                                val peer = OpenPgpKeyService.OpenPgpPeer(
                                                    email = effectiveEmail,
                                                    publicKeyArmored = pubKey,
                                                    fingerprint = fingerprint
                                                )
                                                when (OpenPgpKeyService.importPeer(context, peer)) {
                                                    OpenPgpKeyService.PeerImportResult.IMPORTED -> {
                                                        scanResult = ScanResult.SUCCESS
                                                        pasteKeyInput = ""
                                                        error = ""
                                                    }
                                                    OpenPgpKeyService.PeerImportResult.FINGERPRINT_MISMATCH,
                                                    OpenPgpKeyService.PeerImportResult.INVALID_KEY -> {
                                                        scanResult = ScanResult.INVALID
                                                        error = context.getString(R.string.secure_key_invalid)
                                                    }
                                                    OpenPgpKeyService.PeerImportResult.REPLACEMENT_REQUIRES_CONFIRMATION -> {
                                                        pendingPeer = peer
                                                        error = ""
                                                    }
                                                }
                                            }
                                        } else {
                                            scanResult = ScanResult.INVALID
                                        }
                                    },
                                    enabled = pasteKeyInput.isNotBlank()
                                ) {
                                    Icon(LucideIcons.Copy, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.secure_email_import))
                                }
                                scanResult?.let { result ->
                                    if (result == ScanResult.SUCCESS || result == ScanResult.INVALID) {
                                        val (msg, color) = when (result) {
                                            ScanResult.SUCCESS -> stringResource(R.string.secure_key_unverified) to Color(0xFFF9A825)
                                            ScanResult.INVALID -> stringResource(R.string.secure_qr_invalid) to MaterialTheme.colorScheme.error
                                            else -> "" to Color.Transparent
                                        }
                                        if (msg.isNotBlank()) {
                                            Text(
                                                msg,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = color
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    }

                    if (verificationOnly) {
                        Text(
                            stringResource(R.string.secure_existing_key_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                    }
                    val peerFingerprint = OpenPgpKeyService.getPeer(context, targetEmail)?.fingerprint ?: ""
                    if (peerFingerprint.isNotBlank()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(12.dp)
                        ) {
                            Text(
                                stringResource(R.string.secure_verify_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.secure_my_fingerprint, myFingerprint.take(4)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = " (i)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable {
                                        val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Fingerprint", myFingerprint))
                                        android.widget.Toast.makeText(context, myFingerprint, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.size(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(R.string.secure_peer_fingerprint, peerFingerprint.take(4)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = " (i)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.clickable {
                                        val cb = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        cb.setPrimaryClip(android.content.ClipData.newPlainText("Fingerprint", peerFingerprint))
                                        android.widget.Toast.makeText(context, peerFingerprint, android.widget.Toast.LENGTH_LONG).show()
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(
                                stringResource(R.string.secure_verify_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            OutlinedTextField(
                                value = verificationInput,
                                onValueChange = {
                                    verificationInput = it
                                    verificationSuccess = false
                                },
                                label = { Text(stringResource(R.string.secure_contact_fingerprint_input)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!isVerified) {
                                Text(
                                    stringResource(R.string.secure_peer_unverified),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFF9A825)
                                )
                            }
                        }
                    } else if (targetEmail.isNotBlank()) {
                        Text(
                            stringResource(R.string.secure_exchange_first),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (error.isNotBlank()) {
                        Text(
                            error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    val noPeerText = stringResource(R.string.secure_no_peer_found)
                    TextButton(
                        onClick = {
                            val existingPeer = OpenPgpKeyService.getPeer(context, targetEmail)
                            if (existingPeer != null && OpenPgpKeyService.markPeerVerified(
                                    context,
                                    targetEmail,
                                    verificationInput
                                )
                            ) {
                                onConnected(existingPeer.fingerprint)
                                verificationSuccess = true
                                error = ""
                            } else if (existingPeer == null) {
                                error = noPeerText
                            } else {
                                error = context.getString(R.string.secure_fingerprint_mismatch)
                            }
                        },
                        enabled = peerFingerprint.isNotBlank() && verificationInput.isNotBlank()
                    ) {
                        Text(stringResource(R.string.secure_verify_fingerprint))
                    }
                    if (verificationSuccess) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF4CAF50).copy(alpha = 0.1f))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                LucideIcons.CircleCheck,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.secure_verified_success, targetEmail),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF4CAF50)
                            )
                        }
                        Text(
                            stringResource(R.string.secure_verified_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.secure_close))
            }
        }
    )

    if (showContactPicker) {
        com.mailchat.ui.component.ContactPickerDialog(
            contacts = contacts.map { com.mailchat.service.Contact(it.name, it.email, it.photoUri) },
            onSelect = { contact ->
                targetEmail = contact.email.lowercase()
                emailInput = contact.email.lowercase()
                showContactPicker = false
            },
            onDismiss = { showContactPicker = false }
        )
    }

    pendingPeer?.let { peer ->
        AlertDialog(
            onDismissRequest = { pendingPeer = null },
            title = { Text(stringResource(R.string.secure_key_replace_title)) },
            text = { Text(stringResource(R.string.secure_key_replace_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (OpenPgpKeyService.importPeer(context, peer, allowReplace = true)) {
                            OpenPgpKeyService.PeerImportResult.IMPORTED -> {
                                targetEmail = peer.email
                                scanResult = ScanResult.SUCCESS
                                verificationSuccess = false
                                error = ""
                            }
                            else -> error = context.getString(R.string.secure_key_invalid)
                        }
                        pendingPeer = null
                    }
                ) {
                    Text(stringResource(R.string.secure_replace))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingPeer = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun RowScope.SecureTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit
) {
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon()
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
