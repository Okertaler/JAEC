package com.mailchat.ui.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.mailchat.crypto.OpenPgpKeyService
import com.mailchat.data.model.Message

/**
 * Resolves the badge status for one message. A verified OpenPGP peer can upgrade an existing
 * UNVERIFIED signature only when the message was created with the currently verified key.
 * S/MIME VERIFIED is deliberately not changed here.
 */
@Composable
fun resolveSignatureStatus(
    message: Message,
    fallbackVerifiedKeyCreated: Long? = null
): String {
    val context = LocalContext.current
    val verifiedPeersVersion = OpenPgpKeyService.verifiedPeersVersion
    return remember(
        message.from,
        message.signatureStatus,
        message.timestamp,
        message.isIncoming,
        verifiedPeersVersion,
        fallbackVerifiedKeyCreated
    ) {
        val keyCreated = if (message.from.isNotBlank()) {
            OpenPgpKeyService.verifiedPeerKeyCreationTime(context, message.from)
        } else {
            fallbackVerifiedKeyCreated
        }
        upgradeUnverifiedSignature(
            isIncoming = message.isIncoming,
            signatureStatus = message.signatureStatus,
            timestamp = message.timestamp,
            verifiedKeyCreated = keyCreated
        )
    }
}

/** Pure trust rule shared by the bubble and the full-message details view. */
internal fun upgradeUnverifiedSignature(
    isIncoming: Boolean,
    signatureStatus: String,
    timestamp: Long,
    verifiedKeyCreated: Long?
): String {
    return if (isIncoming && signatureStatus == "UNVERIFIED" &&
        verifiedKeyCreated != null && timestamp >= verifiedKeyCreated
    ) {
        "TRUSTED"
    } else {
        signatureStatus
    }
}
