package com.mailchat.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.util.AppointmentFormat
import com.mailchat.util.IcsParser
import com.mailchat.util.SettingsUtils

/**
 * Einladungskarte für eine eingehende ICS-Einladung (METHOD:REQUEST): zeigt die Termin-Details
 * (Titel, Datum/Zeit, Ort, Organisator) und die Buttons „Annehmen“ / „Ablehnen“ (optional
 * „Vielleicht“). Ein Button-Tipp sendet eine iTIP-Antwort (METHOD:REPLY mit PARTSTAT) über
 * [onAccept] / [onDecline] / [onMaybe].
 *
 * Wird auch für eigene JAEC-Termin-Umfragen verwendet (dann mit Vielleicht-Button).
 */
@Composable
fun InvitationCard(
    event: IcsParser.VEvent,
    isSending: Boolean = false,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onMaybe: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isGerman = SettingsUtils.isGermanUi(context)
    val dateLabel = AppointmentFormat.dateLabel(
        event.startDate, event.startTime, event.endDate, event.endTime, event.allDay, isGerman
    )
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📅", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.width(8.dp))
                Text(
                    text = event.summary.ifBlank {
                        if (isGerman) "Termin-Einladung" else "Invitation"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🗓 ", style = MaterialTheme.typography.bodyMedium)
                Text(dateLabel, style = MaterialTheme.typography.bodyMedium)
            }
            if (event.location.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("📍 ", style = MaterialTheme.typography.bodyMedium)
                    Text(event.location, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (event.organizerEmail.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = (if (isGerman) "Von: " else "From: ") +
                        event.organizerName.ifBlank { event.organizerEmail },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
            if (isSending) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isGerman) "Wird gesendet…" else "Sending…",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAccept,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(stringResource(R.string.invitation_accept), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onDecline,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text(stringResource(R.string.invitation_decline), maxLines = 1)
                    }
                    if (onMaybe != null) {
                        OutlinedButton(
                            onClick = onMaybe,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(stringResource(R.string.invitation_maybe), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}