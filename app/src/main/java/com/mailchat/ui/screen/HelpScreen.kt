package com.mailchat.ui.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mailchat.R
import com.mailchat.ui.component.LucideIcons

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onBack: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.help)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            LucideIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // ── About Mailchat ─────────────────────────────────────────────
            HelpCategory(stringResource(R.string.help_category_about))
            HelpSection(
                title = stringResource(R.string.app_intro_title),
                text = stringResource(R.string.app_intro_text)
            )
            HelpSection(
                title = stringResource(R.string.help_quickstart_title),
                text = stringResource(R.string.help_quickstart_text)
            )

            // ── Email & Accounts ───────────────────────────────────────────
            HelpCategory(stringResource(R.string.help_category_email))
            HelpSection(
                title = stringResource(R.string.help_add_account_title),
                text = stringResource(R.string.help_add_account_text)
            )
            HelpSection(
                title = stringResource(R.string.help_eas_title),
                text = stringResource(R.string.help_eas_text)
            )
            HelpSection(
                title = stringResource(R.string.help_chats_title),
                text = stringResource(R.string.help_chats_text)
            )
            HelpSection(
                title = stringResource(R.string.help_quote_title),
                text = stringResource(R.string.help_quote_text)
            )
            HelpSection(
                title = stringResource(R.string.help_full_email_title),
                text = stringResource(R.string.help_full_email_text)
            )
            HelpSection(
                title = stringResource(R.string.help_smtp_title),
                text = stringResource(R.string.help_smtp_text)
            )
            HelpSection(
                title = stringResource(R.string.help_smtp_title2),
                text = stringResource(R.string.help_smtp_text2)
            )
            HelpSection(
                title = stringResource(R.string.help_sync_title),
                text = stringResource(R.string.help_sync_text)
            )
            HelpSection(
                title = stringResource(R.string.help_fallback_sync_title),
                text = stringResource(R.string.help_fallback_sync_text)
            )
            HelpSection(
                title = stringResource(R.string.help_offline_title),
                text = stringResource(R.string.help_offline_text)
            )
            HelpSection(
                title = stringResource(R.string.help_contact_title),
                text = stringResource(R.string.help_contact_text)
            )
            HelpSection(
                title = stringResource(R.string.help_contact_header_title),
                text = stringResource(R.string.help_contact_header_text)
            )
            HelpSection(
                title = stringResource(R.string.help_add_contact_title),
                text = stringResource(R.string.help_add_contact_text)
            )
            HelpSection(
                title = stringResource(R.string.help_group_title),
                text = stringResource(R.string.help_group_text)
            )
            HelpSection(
                title = stringResource(R.string.help_new_chat_title),
                text = stringResource(R.string.help_new_chat_text)
            )
            HelpSection(
                title = stringResource(R.string.help_templates_title),
                text = stringResource(R.string.help_templates_text)
            )
            HelpSection(
                title = stringResource(R.string.help_mail_merge_title),
                text = stringResource(R.string.help_mail_merge_text)
            )
            HelpSection(
                title = stringResource(R.string.help_spell_check_title),
                text = stringResource(R.string.help_spell_check_text)
            )
            HelpSection(
                title = stringResource(R.string.help_hidden_title),
                text = stringResource(R.string.help_hidden_text)
            )
            HelpSection(
                title = stringResource(R.string.help_delete_title),
                text = stringResource(R.string.help_delete_text)
            )
            HelpSection(
                title = stringResource(R.string.help_message_actions_title),
                text = stringResource(R.string.help_message_actions_text)
            )
            HelpSection(
                title = stringResource(R.string.help_subject_title),
                text = stringResource(R.string.help_subject_text)
            )
            HelpSection(
                title = stringResource(R.string.help_delayed_send_title),
                text = stringResource(R.string.help_delayed_send_text)
            )
            HelpSection(
                title = stringResource(R.string.help_read_receipts_title),
                text = stringResource(R.string.help_read_receipts_text)
            )
            HelpSection(
                title = stringResource(R.string.help_embedded_images_title),
                text = stringResource(R.string.help_embedded_images_text)
            )
            HelpSection(
                title = stringResource(R.string.help_poll_title),
                text = stringResource(R.string.help_poll_text)
            )
            HelpSection(
                title = stringResource(R.string.help_appt_title),
                text = stringResource(R.string.help_appt_text)
            )
            HelpSection(
                title = stringResource(R.string.help_checklist_title),
                text = stringResource(R.string.help_checklist_text)
            )
            HelpSection(
                title = stringResource(R.string.help_appearance_title),
                text = stringResource(R.string.help_appearance_text)
            )
            HelpSection(
                title = stringResource(R.string.help_mailing_title),
                text = stringResource(R.string.help_mailing_text)
            )
            HelpSection(
                title = stringResource(R.string.help_forward_poll_title),
                text = stringResource(R.string.help_forward_poll_text)
            )
            HelpSection(
                title = stringResource(R.string.help_forward_title),
                text = stringResource(R.string.help_forward_text)
            )

            // ── Encryption ─────────────────────────────────────────────────
            HelpCategory(stringResource(R.string.help_category_encryption))
            HelpSection(
                title = stringResource(R.string.help_secure_title),
                text = stringResource(R.string.help_secure_text)
            )
            HelpSection(
                title = stringResource(R.string.help_missing_key_title),
                text = stringResource(R.string.help_missing_key_text)
            )
            HelpSection(
                title = stringResource(R.string.smime_help_title),
                text = stringResource(R.string.smime_help_text)
            )
            HelpSection(
                title = stringResource(R.string.help_digital_signature_title),
                text = stringResource(R.string.help_digital_signature_text)
            )
            HelpSection(
                title = stringResource(R.string.help_sign_only_title),
                text = stringResource(R.string.help_sign_only_text)
            )
            HelpSection(
                title = stringResource(R.string.help_sig_vs_auth_title),
                text = stringResource(R.string.help_sig_vs_auth_text)
            )
            HelpComparisonTable(
                headers = listOf(
                    "",
                    stringResource(R.string.sig_vs_auth_h_pgp),
                    stringResource(R.string.sig_vs_auth_h_auth)
                ),
                rows = listOf(
                    listOf(
                        stringResource(R.string.sig_vs_auth_r1_label),
                        stringResource(R.string.sig_vs_auth_r1_pgp),
                        stringResource(R.string.sig_vs_auth_r1_auth)
                    ),
                    listOf(
                        stringResource(R.string.sig_vs_auth_r2_label),
                        stringResource(R.string.sig_vs_auth_r2_pgp),
                        stringResource(R.string.sig_vs_auth_r2_auth)
                    ),
                    listOf(
                        stringResource(R.string.sig_vs_auth_r3_label),
                        stringResource(R.string.sig_vs_auth_r3_pgp),
                        stringResource(R.string.sig_vs_auth_r3_auth)
                    ),
                    listOf(
                        stringResource(R.string.sig_vs_auth_r4_label),
                        stringResource(R.string.sig_vs_auth_r4_pgp),
                        stringResource(R.string.sig_vs_auth_r4_auth)
                    ),
                    listOf(
                        stringResource(R.string.sig_vs_auth_r5_label),
                        stringResource(R.string.sig_vs_auth_r5_pgp),
                        stringResource(R.string.sig_vs_auth_r5_auth)
                    )
                )
            )

            HelpSection(
                title = stringResource(R.string.secure_group_directory),
                text = stringResource(R.string.help_secure_directory_text)
            )
            HelpSection(
                title = stringResource(R.string.secure_peers_title),
                text = stringResource(R.string.help_secure_contacts_text)
            )
            HelpSection(
                title = stringResource(R.string.help_verified_contact_title),
                text = stringResource(R.string.help_verified_contact_text)
            )
            HelpSection(
                title = stringResource(R.string.help_security_title),
                text = stringResource(R.string.help_security_text)
            )

            // ── AI ─────────────────────────────────────────────────────────
            HelpCategory(stringResource(R.string.help_category_ai))
            HelpSection(
                title = stringResource(R.string.help_ai_settings_title),
                text = stringResource(R.string.help_ai_settings_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_summary_title),
                text = stringResource(R.string.help_ai_summary_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_provider_title),
                text = stringResource(R.string.help_ai_provider_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_npu_title),
                text = stringResource(R.string.help_ai_npu_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_reply_title),
                text = stringResource(R.string.help_ai_reply_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_reply_options_title),
                text = stringResource(R.string.help_ai_reply_options_text)
            )
            HelpSection(
                title = stringResource(R.string.help_voice_transcription_title),
                text = stringResource(R.string.help_voice_transcription_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_spam_title),
                text = stringResource(R.string.help_ai_spam_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_phishing_title),
                text = stringResource(R.string.help_ai_phishing_text)
            )
            HelpSection(
                title = stringResource(R.string.help_phishing_blacklist_title),
                text = stringResource(R.string.help_phishing_blacklist_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_tag_title),
                text = stringResource(R.string.help_ai_tag_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_image_block_title),
                text = stringResource(R.string.help_ai_image_block_text)
            )
            HelpSection(
                title = stringResource(R.string.help_business_card_title),
                text = stringResource(R.string.help_business_card_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_summarize_menu_title),
                text = stringResource(R.string.help_ai_summarize_menu_text)
            )
            HelpSection(
                title = stringResource(R.string.help_ai_translation_title),
                text = stringResource(R.string.help_ai_translation_text)
            )

            // ── Handling ───────────────────────────────────────────────────
            HelpCategory(stringResource(R.string.help_category_handling))
            HelpSection(
                title = stringResource(R.string.help_search_title),
                text = stringResource(R.string.help_search_text)
            )
            HelpSection(
                title = stringResource(R.string.help_share_title),
                text = stringResource(R.string.help_share_text)
            )
            HelpSection(
                title = stringResource(R.string.help_pdf_export_title),
                text = stringResource(R.string.help_pdf_export_text)
            )
            HelpSection(
                title = stringResource(R.string.help_swipe_title),
                text = stringResource(R.string.help_swipe_text)
            )
            HelpSection(
                title = stringResource(R.string.help_pinning_title),
                text = stringResource(R.string.help_pinning_text)
            )
            HelpSection(
                title = stringResource(R.string.help_pdf_preview_title),
                text = stringResource(R.string.help_pdf_preview_text)
            )
            HelpSection(
                title = stringResource(R.string.help_duplicate_messages_title),
                text = stringResource(R.string.help_duplicate_messages_text)
            )
            HelpSection(
                title = stringResource(R.string.help_detail_navigation_title),
                text = stringResource(R.string.help_detail_navigation_text)
            )
            HelpSection(
                title = stringResource(R.string.help_log_select_title),
                text = stringResource(R.string.help_log_select_text)
            )
            HelpSection(
                title = stringResource(R.string.help_selection_title),
                text = stringResource(R.string.help_selection_text)
            )
            HelpSection(
                title = stringResource(R.string.help_filter_menu_title),
                text = stringResource(R.string.help_filter_menu_text)
            )
            HelpSection(
                title = stringResource(R.string.help_unread_filter_title),
                text = stringResource(R.string.help_unread_filter_text)
            )
            HelpSection(
                title = stringResource(R.string.help_star_filter_title),
                text = stringResource(R.string.help_star_filter_text)
            )
            HelpSection(
                title = stringResource(R.string.help_pinch_zoom_title),
                text = stringResource(R.string.help_pinch_zoom_text)
            )
            HelpSection(
                title = stringResource(R.string.help_image_mosaic_title),
                text = stringResource(R.string.help_image_mosaic_text)
            )
            HelpSection(
                title = stringResource(R.string.help_sticky_note_title),
                text = stringResource(R.string.help_sticky_note_text)
            )
            HelpSection(
                title = stringResource(R.string.help_drawing_title),
                text = stringResource(R.string.help_drawing_text)
            )
            HelpSection(
                title = stringResource(R.string.help_rating_title),
                text = stringResource(R.string.help_rating_text)
            )
            HelpSection(
                title = stringResource(R.string.help_no_reply_title),
                text = stringResource(R.string.help_no_reply_text)
            )
            HelpSection(
                title = stringResource(R.string.help_watch_reply_title),
                text = stringResource(R.string.help_watch_reply_text)
            )
            HelpSection(
                title = stringResource(R.string.help_permissions_title),
                text = stringResource(R.string.help_permissions_text)
            )

            // ── Other topics ───────────────────────────────────────────────
            HelpCategory(stringResource(R.string.help_category_other))
            HelpSection(
                title = stringResource(R.string.help_language_title),
                text = stringResource(R.string.help_language_text)
            )
            HelpSection(
                title = stringResource(R.string.help_backup_title),
                text = stringResource(R.string.help_backup_text)
            )
            HelpSection(
                title = stringResource(R.string.help_dark_mode_title),
                text = stringResource(R.string.help_dark_mode_text)
            )
            HelpSection(
                title = stringResource(R.string.help_two_pane_title),
                text = stringResource(R.string.help_two_pane_text)
            )
            HelpSection(
                title = stringResource(R.string.help_widget_title),
                text = stringResource(R.string.help_widget_text)
            )
            HelpSection(
                title = stringResource(R.string.help_mask_notifications_title),
                text = stringResource(R.string.help_mask_notifications_text)
            )
        }
    }
}

@Composable
private fun HelpCategory(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp)
    )
    androidx.compose.material3.HorizontalDivider()
}

@Composable
private fun HelpSection(title: String, text: String) {
    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

/**
 * A compact comparison table (label column + two value columns) used in the help screen, e.g. to
 * contrast OpenPGP signatures with SPF/DKIM/DMARC. The first column is slightly wider.
 */
@Composable
private fun HelpComparisonTable(headers: List<String>, rows: List<List<String>>) {
    Column(
        modifier = Modifier
            .padding(vertical = 12.dp)
            .fillMaxWidth()
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            headers.forEachIndexed { i, h ->
                Text(
                    text = h,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .weight(if (i == 0) 1.1f else 1f)
                        .padding(4.dp)
                )
            }
        }
        androidx.compose.material3.HorizontalDivider()
        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                row.forEachIndexed { i, cell ->
                    Text(
                        text = cell,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .weight(if (i == 0) 1.1f else 1f)
                            .padding(4.dp)
                    )
                }
            }
        }
    }
}
