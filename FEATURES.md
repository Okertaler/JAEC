# JAEC - Feature List

Complete feature list sorted by function category.

**Current app version:** 4.3 (`versionCode 110`).

## Version 4.3 highlights

- Email checklists with items, strikethrough, per-item comments and audit logs; collapsible sections, general attachments and completion when all items are done.
- Poll interim results for recipients without closing the poll; images and PDFs are shown as a mosaic.
- Background/text colors via a palette with HSV fine adjustment and freely selectable font size for polls, appointments and lists.
- Recycle old emails, polls, appointments and lists as templates without old answers; new option/list-item fields automatically receive focus.
- External strikethrough lists are recognized reliably, including markerless, Unicode and HTML formats.
- AI replies with length, separate address and tone; additional mail-merge recipients and assistant filters.
- Room database version 40 and Google Play versionCode 110.

## Version 4.2 highlights

- Mail merge for selected chats/groups with templates, HTML editor, attachments, sent copies and placeholders inserted directly at the editor cursor.
- Mail-merge formatting toolbar with AI reply, grammar check and audio recording; AI subject suggestion in the subject row.
- AI replies now require tone selection and an acceptance preview; formal replies use the recipient family name, personal replies the given name, and signatures use the sender account names.
- Voice messages can be transcribed on-device or through an API provider; quoted transcripts and a pink microphone tag are shown without an additional AI summary.
- Read receipts and Room database version 39; email details are presented as a clear two-column table.
- Missing keys now send plaintext without a warning; a present key with an actual encryption failure still requires confirmation.
- Delayed-send countdown, compose layout, quick-reply attachment handling and chat navigation were improved.

## Email & Sync

- IMAP email sync (multiple accounts)
- Background sync (WorkManager) + foreground sync
- Configurable sync period (days)
- "E-Mails erneuern" - full re-sync of all emails
- Incremental sync with UID tracking
- Multi-folder sync (Inbox, Sent, custom folders)
- SMTP sending (SSL 465, STARTTLS 587)
- Optional Exchange ActiveSync (EAS) accounts for your own Exchange Server
- EAS Basic Auth only over HTTPS; email send/receive with MIME attachments (no full folder synchronization)
- EAS `Ping` direct push; IMAP IDLE remains unchanged for IMAP/SMTP accounts
- GMX/Google/other provider auto-detection
- Connection test (IMAP + SMTP)
- Sync state tracking per folder
- Period extension re-fetch
- Chat list always shows the latest subject under the contact name (one-time backfill for existing chats after update)

## Chat Interface

- WhatsApp-style chat bubbles
- Chat list with avatar, name, last subject + message preview
- Group chats (toggle, custom name, rename)
- Split a merged chat back apart (move one participant's incoming messages into a new chat)
- Two-pane view (tablet)
- Dark mode (Light/Dark/Auto)
- 12 account colors
- Contact photo and name display
- Sender name in group chats
- Unread count badge
- Favorite/Important star indicators
- No-reply icon on avatar
- Lock icon for encrypted messages
- Custom tag badge on avatar
- Location icon (bottom-left) and weather icon (bottom-right) on the contact photo when the auto-reply is enabled
- Swipe gestures on normal chat rows (right: important → favorite → neutral, left: delete); favorite/important rows use vertical unpin only
- Long-press for selection mode
- Selection mode with batch actions
- Swipe to select/deselect in selection mode
- "Full email" view (Ganze E-Mail) with raw headers and the spam classification menu in the top bar

## Filters & Search

- Filter dropdown menu (top to bottom)
- Favorites filter
- Unread filter
- Processed (Erledigt) filter
- Todo (Offen) filter
- Hidden filter
- Phishing filter
- Unwanted ads filter
- Newsletter filter
- Custom tags filter
- Filter badge with active count (includes custom tags)
- Full-text search (name, email, body)
- Search bar toggle

## Message Actions

- Reply with 5-line quote
- Forward with 5-line quote
- Detail forwarding uses the explicitly selected recipient; an explicit forward without recipient keys may send plaintext including attachments
- Newsletter `mailto:` unsubscribe sends directly with the current account; `https:` opens the browser
- Copy 5-line excerpt
- Mark as read
- Mark as processed (Erledigt)
- Mark as todo (Offen)
- Delete messages
- Set spam category (phishing/unwanted/newsletter/ham)
- Spam category menu in the chat header (whole conversation) and in the full email view (single message)
- Set custom tag
- Hide chat
- No-reply toggle
- Merge chats
- Select all / Deselect all
- Reverse selection
- Select incoming only
- Select outgoing only

## Rich Text Formatting (Replies)

- Formatting toolbar in the compose overlay (top, second row) with compress / mic / AI-answer icons at the start
- Mail-merge toolbar additionally provides AI reply, grammar check and audio recording; AI subject suggestion is in the subject row
- Mail-merge placeholder chips insert the exact `$...` token directly at the editor cursor
- Bold, italic, underline
- Text color and highlight (background) color palettes
- Alignment (left / center / right)
- Font size (A− / A+, browser sizes 2–5)
- Font family picker (Arial, Verdana, Georgia, Times New Roman, Courier New, Tahoma)
- Bullet and numbered lists
- With no text selected, formatting applies to the entire text
- Highlight color with no selection sets the message field background (visual only, not part of the email content)
- Message field grows with the text (stretchy WebView) and scrolls with the surrounding layout
- Emails are sent as HTML with clean formatting

## AI Features

### Providers

- **On-Device (default):** Gemma models via Google LiteRT (GPU accelerated). The model runs fully locally — no email content ever leaves the phone and no internet is needed after the one-time model download (0.5–3 GB). Limitations: the small models (2–4B parameters) are slower, less accurate and consume more battery than cloud models.
- **OpenAI API (OpenAI-compatible):** You configure your own endpoint, API key and model. This usually gives better quality and faster answers, but your email content is sent to that external server.
- All AI features work with both providers — only the engine behind them changes.

### Features

- AI spam detection (heuristic + AI classification)
- Phishing probability (min 40% threshold)
- AI summary per message (5 lines, in your language)
- AI reply (formal/informal tone, own subject, follows the direction/intent of the text already in the message field, e.g. a refusal stays a refusal)
- AI reply preview and explicit acceptance; formal replies use `$NACHNAME`, personal replies `$VORNAME`, and signatures use the sender account names
- Voice-message transcription on-device or through an API provider, with quoted transcript and pink microphone tag; no additional AI summary
- AI real name extraction
- AI custom tag classification (with sender/subject context)
- AI appointment extraction
- Chat with your data (assistant)
- Shared AI pipeline (AiMessageProcessor): spam classification, custom tags and summaries run identically on all sync and processing paths (background sync, foreground sync, chat detail, batch processing)
- AI batch processing (all or selected chats)
- AI Summarize in edit menu (with battery warning)
- Configurable context size (default 100,000 tokens)
- AI enable/disable toggle
- Grammar check, AI revision and translation are available in the editor and templates; streaming/real-time answers are not yet available

## Security & Encryption

- OpenPGP (RFC 4880) via BouncyCastle — standard PGP, compatible with other OpenPGP clients
- Key generation (OpenPGP identity)
- Key exchange via QR code, QR scan, NFC (phone-to-phone) and email
- Automatic key lookup on keys.openpgp.org (freshness check before every send, stored key as fallback)
- Fingerprint-based verification (replaces PIN)
- Side-by-side fingerprint comparison
- Peers dialog with verify button
- PGP/MIME support (inline encrypted parts + .gpg attachments)
- PGP/MIME repair: re-fetches and re-parses messages that were cached before PGP/MIME support
- Complete OpenPGP public-key ring import, including encryption subkeys; existing entries can be repaired
- Legacy MAILCHAT_ENC format: decryption only for older app versions; no new legacy sends
- OpenPGP attachments are encrypted by default for every recipient
- S/MIME with PKCS#12/X.509 import, signatures and AES-256-CMS for the complete MIME package, including attachments
- “Sign only” remains completely unencrypted, including attachments, and fails closed without an encryption fallback
- Missing recipient keys/certificates send plaintext without an unencrypted warning; a present key with an actual encryption failure requires confirmation
- Read receipts (request and automatic sending) with Room database version 39
- Private keys and secrets are protected with Android Keystore AES-256-GCM
- SQLCipher 4.22.0 protects the Room database; existing databases are migrated without destructive data loss
- Encrypted config backup (AES-256-GCM + PBKDF2)
- Config export/import with password
- Min password length 12
- Phishing reply ban
- Image blocking for spam/phishing

## Auto-Reply ("Wo bist Du?")

- Automatic reply to "wo bist du / wo bist ihr / wo seid ihr / where are you"
- Per contact, enabled in the recipient dialog (tap the chat header)
- Sends the current location as OpenStreetMap / Google Maps / Apple Maps links
- Optional weather for the next 4 hours (open-meteo.com, no API key)
- GPS fallback: a fresh GPS/network fix is requested when no last known position exists (up to ~20 s)
- Sent with the selected OpenPGP or S/MIME encryption like a normal email, without a silent plaintext fallback — shows up in your own chat with the lock icon
- Deduplication by Message-ID (no double replies on re-sync)
- Weather warning dialog before enabling
- "Where are you?" entry in the compose (+) menu

## Attachments & Media

- Attachment download and storage
- Inline CID image display (fixed MIME type handling)
- Local first-page PDF previews for non-spam PDFs; original PDF opens on tap
- First CID image shown in chat bubble
- Attachment icons with file suffix
- File size display
- Open attachments (Office, PDF, images, etc.)
- Camera capture (compressed to 800px)
- Audio recording in normal compose and mail merge, with on-device/API transcription options
- Attach contact as .vcf
- My location (OSM/Google/Apple map links)
- Image compression on send
- Pinch-to-zoom in detail view
- External images blocked by default (load via icon)

## Settings & Configuration

- Account management (add/edit/delete)
- IMAP/SMTP server configuration
- EAS endpoint and optional domain configuration; Room database migration 37→38
- Sync period configuration
- Language selection
- Dark mode (Light/Dark/Auto)
- AI settings (enable, provider, context size)
- AI provider configuration (OpenAI endpoint, API key, model)
- Custom tags management
- App log viewer with text selection and copy support
- Backup and restore
- Config export/import
- Version history
- Help screen with new mail-merge, transcription, read-receipt and missing-key sections plus contextual help icons
- Active chat selection

## UI & UX

- Material 3 design
- Compose UI
- Dropdown menus (filter, edit)
- Bottom sheets (message context menu)
- Dialogs (confirm, warning, input)
- Snackbar notifications
- Loading indicators (sync, AI processing)
- Empty state messages
- Help icons (?) on major sections, including account setup/EAS and usage statistics
- Full-page usage statistics with an interactive ten-day XY chart; parameters can be shown or hidden independently and displayed simultaneously
- Separate toggleable storage bars for byte values, keeping units distinct from message counts
- Contextual help icon in the usage-statistics app bar
- Full-page, scrollable cybersecurity documentation
- Horizontal dividers in menus
- Filter badge on icon
- Spinning refresh button
- Haptic feedback

## Data & Storage

- Room database (messages, chats, accounts, attachments), protected by SQLCipher
- Local file storage (attachments, images)
- SharedPreferences (settings, active chat)
- Encrypted backup files
- Config backup includes PGP keys and peers
