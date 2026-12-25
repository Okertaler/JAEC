package com.mailchat.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Monochrome Lucide icons generated from the original 24dp SVG paths (v0.263.0).
 * Tint them with MaterialTheme.colorScheme.onSurface/onSurfaceVariant.
 * Source: https://lucide.dev/ (ISC license; see LICENSES/LUCIDE.txt).
 */
@Suppress("unused")
object LucideIcons {
    val Mail: ImageVector = icon("Mail", listOf(
        "M 4,4 H 20 A 2,2 0 0 1 22,6 V 18 A 2,2 0 0 1 20,20 H 4 A 2,2 0 0 1 2,18 V 6 A 2,2 0 0 1 4,4 Z",
        "m22 7-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 7",
    ))

    val MailOpen: ImageVector = icon("MailOpen", listOf(
        "M21.2 8.4c.5.38.8.97.8 1.6v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V10a2 2 0 0 1 .8-1.6l8-6a2 2 0 0 1 2.4 0l8 6Z",
        "m22 10-8.97 5.7a1.94 1.94 0 0 1-2.06 0L2 10",
    ))

    val Settings: ImageVector = icon("Settings", listOf(
        "M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z",
        "M 9,12 A 3,3 0 1 0 15,12 A 3,3 0 1 0 9,12 Z",
    ))

    val Lock: ImageVector = icon("Lock", listOf(
        "M 5,11 H 19 A 2,2 0 0 1 21,13 V 20 A 2,2 0 0 1 19,22 H 5 A 2,2 0 0 1 3,20 V 13 A 2,2 0 0 1 5,11 Z",
        "M7 11V7a5 5 0 0 1 10 0v4",
    ))

    val LockKeyhole: ImageVector = icon("LockKeyhole", listOf(
        "M 5,11 H 19 A 2,2 0 0 1 21,13 V 20 A 2,2 0 0 1 19,22 H 5 A 2,2 0 0 1 3,20 V 13 A 2,2 0 0 1 5,11 Z",
        "M7 11V7a5 5 0 0 1 10 0v4",
    ))

    val LockOpen: ImageVector = icon("LockOpen", listOf(
        "M 5,11 H 19 A 2,2 0 0 1 21,13 V 20 A 2,2 0 0 1 19,22 H 5 A 2,2 0 0 1 3,20 V 13 A 2,2 0 0 1 5,11 Z",
        "M7 11V7a5 5 0 0 1 9.9-1",
    ))

    val KeyRound: ImageVector = icon("KeyRound", listOf(
        "M2 18v3c0 .6.4 1 1 1h4v-3h3v-3h2l1.4-1.4a6.5 6.5 0 1 0-4-4Z",
        "M 16,7.5 A 0.5,0.5 0 1 0 17,7.5 A 0.5,0.5 0 1 0 16,7.5 Z",
    ))

    val Shield: ImageVector = icon("Shield", listOf(
        "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z",
    ))

    val ShieldCheck: ImageVector = icon("ShieldCheck", listOf(
        "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z",
        "m9 12 2 2 4-4",
    ))

    val ShieldAlert: ImageVector = icon("ShieldAlert", listOf(
        "M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z",
        "M12 8v4",
        "M12 16h.01",
    ))

    val Globe: ImageVector = icon("Globe", listOf(
        "M 2,12 A 10,10 0 1 0 22,12 A 10,10 0 1 0 2,12 Z",
        "M 2,12 L 22,12",
        "M12 2a15.3 15.3 0 0 1 4 10 15.3 15.3 0 0 1-4 10 15.3 15.3 0 0 1-4-10 15.3 15.3 0 0 1 4-10z",
    ))

    val Users: ImageVector = icon("Users", listOf(
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
        "M 5,7 A 4,4 0 1 0 13,7 A 4,4 0 1 0 5,7 Z",
        "M22 21v-2a4 4 0 0 0-3-3.87",
        "M16 3.13a4 4 0 0 1 0 7.75",
    ))

    val User: ImageVector = icon("User", listOf(
        "M19 21v-2a4 4 0 0 0-4-4H9a4 4 0 0 0-4 4v2",
        "M 8,7 A 4,4 0 1 0 16,7 A 4,4 0 1 0 8,7 Z",
    ))

    val BookOpen: ImageVector = icon("BookOpen", listOf(
        "M2 3h6a4 4 0 0 1 4 4v14a3 3 0 0 0-3-3H2z",
        "M22 3h-6a4 4 0 0 0-4 4v14a3 3 0 0 1 3-3h7z",
    ))

    val PenLine: ImageVector = icon("PenLine", listOf(
        "M12 20h9",
        "M16.5 3.5a2.12 2.12 0 0 1 3 3L7 19l-4 1 1-4Z",
    ))

    val Pencil: ImageVector = icon("Pencil", listOf(
        "M17 3a2.85 2.83 0 1 1 4 4L7.5 20.5 2 22l1.5-5.5Z",
        "m15 5 4 4",
    ))

    val Bot: ImageVector = icon("Bot", listOf(
        "M 5,11 H 19 A 2,2 0 0 1 21,13 V 19 A 2,2 0 0 1 19,21 H 5 A 2,2 0 0 1 3,19 V 13 A 2,2 0 0 1 5,11 Z",
        "M 10,5 A 2,2 0 1 0 14,5 A 2,2 0 1 0 10,5 Z",
        "M12 7v4",
        "M 8,16 L 8,16",
        "M 16,16 L 16,16",
    ))

    val Tag: ImageVector = icon("Tag", listOf(
        "M12 2H2v10l9.29 9.29c.94.94 2.48.94 3.42 0l6.58-6.58c.94-.94.94-2.48 0-3.42L12 2Z",
        "M7 7h.01",
    ))

    val DatabaseBackup: ImageVector = icon("DatabaseBackup", listOf(
        "M 3,5 A 9,3 0 1 0 21,5 A 9,3 0 1 0 3,5 Z",
        "M3 5v14c0 1.4 3 2.7 7 3",
        "M3 12c0 1.2 2 2.5 5 3",
        "M21 5v4",
        "M13 20a5 5 0 0 0 9-3 4.5 4.5 0 0 0-4.5-4.5c-1.33 0-2.54.54-3.41 1.41L12 16",
        "M12 12v4h4",
    ))

    val Archive: ImageVector = icon("Archive", listOf(
        "M 4,4 H 20 A 2,2 0 0 1 22,6 V 7 A 2,2 0 0 1 20,9 H 4 A 2,2 0 0 1 2,7 V 6 A 2,2 0 0 1 4,4 Z",
        "M4 9v9a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9",
        "M10 13h4",
    ))

    val ListChecks: ImageVector = icon("ListChecks", listOf(
        "m3 17 2 2 4-4",
        "m3 7 2 2 4-4",
        "M13 6h8",
        "M13 12h8",
        "M13 18h8",
    ))

    val Moon: ImageVector = icon("Moon", listOf(
        "M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z",
    ))

    val ScrollText: ImageVector = icon("ScrollText", listOf(
        "M8 21h12a2 2 0 0 0 2-2v-2H10v2a2 2 0 1 1-4 0V5a2 2 0 1 0-4 0v3h4",
        "M19 17V5a2 2 0 0 0-2-2H4",
        "M15 8h-5",
        "M15 12h-5",
    ))

    val FileText: ImageVector = icon("FileText", listOf(
        "M14.5 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V7.5L14.5 2z",
        "M 14,2 L 14,8 L 20,8",
        "M 16,13 L 8,13",
        "M 16,17 L 8,17",
        "M 10,9 L 8,9",
    ))

    val RefreshCw: ImageVector = icon("RefreshCw", listOf(
        "M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8",
        "M21 3v5h-5",
        "M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16",
        "M8 16H3v5",
    ))

    val Upload: ImageVector = icon("Upload", listOf(
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
        "M 17,8 L 12,3 L 7,8",
        "M 12,3 L 12,15",
    ))

    val Download: ImageVector = icon("Download", listOf(
        "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4",
        "M 7,10 L 12,15 L 17,10",
        "M 12,15 L 12,3",
    ))

    val CloudUpload: ImageVector = icon("CloudUpload", listOf(
        "M4 14.899A7 7 0 1 1 15.71 8h1.79a4.5 4.5 0 0 1 2.5 8.242",
        "M12 12v9",
        "m16 16-4-4-4 4",
    ))

    val Cloud: ImageVector = icon("Cloud", listOf(
        "M17.5 19H9a7 7 0 1 1 6.71-9h1.79a4.5 4.5 0 1 1 0 9Z",
    ))

    val CloudOff: ImageVector = icon("CloudOff", listOf(
        "m2 2 20 20",
        "M5.782 5.782A7 7 0 0 0 9 19h8.5a4.5 4.5 0 0 0 1.307-.193",
        "M21.532 16.5A4.5 4.5 0 0 0 17.5 10h-1.79A7.008 7.008 0 0 0 10 5.07",
    ))

    val Plus: ImageVector = icon("Plus", listOf(
        "M5 12h14",
        "M12 5v14",
    ))

    val Trash2: ImageVector = icon("Trash2", listOf(
        "M3 6h18",
        "M19 6v14c0 1-1 2-2 2H7c-1 0-2-1-2-2V6",
        "M8 6V4c0-1 1-2 2-2h4c1 0 2 1 2 2v2",
        "M 10,11 L 10,17",
        "M 14,11 L 14,17",
    ))

    val Check: ImageVector = icon("Check", listOf(
        "M 20,6 L 9,17 L 4,12",
    ))

    val CircleCheck: ImageVector = icon("CircleCheck", listOf(
        "M22 11.08V12a10 10 0 1 1-5.93-9.14",
        "M 22,4 L 12,14.01 L 9,11.01",
    ))

    val X: ImageVector = icon("X", listOf(
        "M18 6 6 18",
        "m6 6 12 12",
    ))

    val ChevronDown: ImageVector = icon("ChevronDown", listOf(
        "m6 9 6 6 6-6",
    ))

    val ChevronUp: ImageVector = icon("ChevronUp", listOf(
        "m18 15-6-6-6 6",
    ))

    val ArrowLeft: ImageVector = icon("ArrowLeft", listOf(
        "m12 19-7-7 7-7",
        "M19 12H5",
    ))

    val ArrowRight: ImageVector = icon("ArrowRight", listOf(
        "M5 12h14",
        "m12 5 7 7-7 7",
    ))

    val Send: ImageVector = icon("Send", listOf(
        "m22 2-7 20-4-9-9-4Z",
        "M22 2 11 13",
    ))

    val Reply: ImageVector = icon("Reply", listOf(
        "M 9,17 L 4,12 L 9,7",
        "M20 18v-2a4 4 0 0 0-4-4H4",
    ))

    val Forward: ImageVector = icon("Forward", listOf(
        "M 15,17 L 20,12 L 15,7",
        "M4 18v-2a4 4 0 0 1 4-4h12",
    ))

    val Paperclip: ImageVector = icon("Paperclip", listOf(
        "m21.44 11.05-9.19 9.19a6 6 0 0 1-8.49-8.49l8.57-8.57A4 4 0 1 1 18 8.84l-8.59 8.57a2 2 0 0 1-2.83-2.83l8.49-8.48",
    ))

    val Search: ImageVector = icon("Search", listOf(
        "M 3,11 A 8,8 0 1 0 19,11 A 8,8 0 1 0 3,11 Z",
        "m21 21-4.3-4.3",
    ))

    val Star: ImageVector = icon("Star", listOf(
        "M 12,2 L 15.09,8.26 L 22,9.27 L 17,14.14 L 18.18,21.02 L 12,17.77 L 5.82,21.02 L 7,14.14 L 2,9.27 L 8.91,8.26 L 12,2 Z",
    ))

    val Flag: ImageVector = icon("Flag", listOf(
        "M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z",
        "M 4,22 L 4,15",
    ))

    val Clock: ImageVector = icon("Clock", listOf(
        "M 2,12 A 10,10 0 1 0 22,12 A 10,10 0 1 0 2,12 Z",
        "M 12,6 L 12,12 L 16,14",
    ))

    val Eye: ImageVector = icon("Eye", listOf(
        "M2 12s3-7 10-7 10 7 10 7-3 7-10 7-10-7-10-7Z",
        "M 9,12 A 3,3 0 1 0 15,12 A 3,3 0 1 0 9,12 Z",
    ))

    val EyeOff: ImageVector = icon("EyeOff", listOf(
        "M9.88 9.88a3 3 0 1 0 4.24 4.24",
        "M10.73 5.08A10.43 10.43 0 0 1 12 5c7 0 10 7 10 7a13.16 13.16 0 0 1-1.67 2.68",
        "M6.61 6.61A13.526 13.526 0 0 0 2 12s3 7 10 7a9.74 9.74 0 0 0 5.39-1.61",
        "M 2,2 L 22,22",
    ))

    val QrCode: ImageVector = icon("QrCode", listOf(
        "M 4,3 H 7 A 1,1 0 0 1 8,4 V 7 A 1,1 0 0 1 7,8 H 4 A 1,1 0 0 1 3,7 V 4 A 1,1 0 0 1 4,3 Z",
        "M 17,3 H 20 A 1,1 0 0 1 21,4 V 7 A 1,1 0 0 1 20,8 H 17 A 1,1 0 0 1 16,7 V 4 A 1,1 0 0 1 17,3 Z",
        "M 4,16 H 7 A 1,1 0 0 1 8,17 V 20 A 1,1 0 0 1 7,21 H 4 A 1,1 0 0 1 3,20 V 17 A 1,1 0 0 1 4,16 Z",
        "M21 16h-3a2 2 0 0 0-2 2v3",
        "M21 21v.01",
        "M12 7v3a2 2 0 0 1-2 2H7",
        "M3 12h.01",
        "M12 3h.01",
        "M12 16v.01",
        "M16 12h1",
        "M21 12v.01",
        "M12 21v-1",
    ))

    val Camera: ImageVector = icon("Camera", listOf(
        "M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3z",
        "M 9,13 A 3,3 0 1 0 15,13 A 3,3 0 1 0 9,13 Z",
    ))

    val Nfc: ImageVector = icon("Nfc", listOf(
        "M6 8.32a7.43 7.43 0 0 1 0 7.36",
        "M9.46 6.21a11.76 11.76 0 0 1 0 11.58",
        "M12.91 4.1a15.91 15.91 0 0 1 .01 15.8",
        "M16.37 2a20.16 20.16 0 0 1 0 20",
    ))

    val HelpCircle: ImageVector = icon("HelpCircle", listOf(
        "M 2,12 A 10,10 0 1 0 22,12 A 10,10 0 1 0 2,12 Z",
        "M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3",
        "M12 17h.01",
    ))

    val Info: ImageVector = icon("Info", listOf(
        "M 2,12 A 10,10 0 1 0 22,12 A 10,10 0 1 0 2,12 Z",
        "M12 16v-4",
        "M12 8h.01",
    ))

    val MoreVertical: ImageVector = icon("MoreVertical", listOf(
        "M 11,12 A 1,1 0 1 0 13,12 A 1,1 0 1 0 11,12 Z",
        "M 11,5 A 1,1 0 1 0 13,5 A 1,1 0 1 0 11,5 Z",
        "M 11,19 A 1,1 0 1 0 13,19 A 1,1 0 1 0 11,19 Z",
    ))

    val Filter: ImageVector = icon("Filter", listOf(
        "M 22,3 L 2,3 L 10,12.46 L 10,19 L 14,21 L 14,12.46 L 22,3 Z",
    ))

    val List: ImageVector = icon("List", listOf(
        "M 8,6 L 21,6",
        "M 8,12 L 21,12",
        "M 8,18 L 21,18",
        "M 3,6 L 3.01,6",
        "M 3,12 L 3.01,12",
        "M 3,18 L 3.01,18",
    ))

    val Calendar: ImageVector = icon("Calendar", listOf(
        "M 5,4 H 19 A 2,2 0 0 1 21,6 V 20 A 2,2 0 0 1 19,22 H 5 A 2,2 0 0 1 3,20 V 6 A 2,2 0 0 1 5,4 Z",
        "M 16,2 L 16,6",
        "M 8,2 L 8,6",
        "M 3,10 L 21,10",
    ))

    val Bell: ImageVector = icon("Bell", listOf(
        "M6 8a6 6 0 0 1 12 0c0 7 3 9 3 9H3s3-2 3-9",
        "M10.3 21a1.94 1.94 0 0 0 3.4 0",
    ))

    val Wifi: ImageVector = icon("Wifi", listOf(
        "M5 13a10 10 0 0 1 14 0",
        "M8.5 16.5a5 5 0 0 1 7 0",
        "M2 8.82a15 15 0 0 1 20 0",
        "M 12,20 L 12.01,20",
    ))

    val Fingerprint: ImageVector = icon("Fingerprint", listOf(
        "M2 12C2 6.5 6.5 2 12 2a10 10 0 0 1 8 4",
        "M5 19.5C5.5 18 6 15 6 12c0-.7.12-1.37.34-2",
        "M17.29 21.02c.12-.6.43-2.3.5-3.02",
        "M12 10a2 2 0 0 0-2 2c0 1.02-.1 2.51-.26 4",
        "M8.65 22c.21-.66.45-1.32.57-2",
        "M14 13.12c0 2.38 0 6.38-1 8.88",
        "M2 16h.01",
        "M21.8 16c.2-2 .131-5.354 0-6",
        "M9 6.8a6 6 0 0 1 9 5.2c0 .47 0 1.17-.02 2",
    ))

    val MessageCircle: ImageVector = icon("MessageCircle", listOf(
        "m3 21 1.9-5.7a8.5 8.5 0 1 1 3.8 3.8z",
    ))

    val AlertTriangle: ImageVector = icon("AlertTriangle", listOf(
        "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3Z",
        "M12 9v4",
        "M12 17h.01",
    ))

    val LogOut: ImageVector = icon("LogOut", listOf(
        "M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4",
        "M 16,17 L 21,12 L 16,7",
        "M 21,12 L 9,12",
    ))

    val Save: ImageVector = icon("Save", listOf(
        "M19 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h11l5 5v11a2 2 0 0 1-2 2z",
        "M 17,21 L 17,13 L 7,13 L 7,21",
        "M 7,3 L 7,8 L 15,8",
    ))

    val Folder: ImageVector = icon("Folder", listOf(
        "M4 20h16a2 2 0 0 0 2-2V8a2 2 0 0 0-2-2h-7.93a2 2 0 0 1-1.66-.9l-.82-1.2A2 2 0 0 0 7.93 3H4a2 2 0 0 0-2 2v13c0 1.1.9 2 2 2Z",
    ))

    val AtSign: ImageVector = icon("AtSign", listOf(
        "M 8,12 A 4,4 0 1 0 16,12 A 4,4 0 1 0 8,12 Z",
        "M16 8v5a3 3 0 0 0 6 0v-1a10 10 0 1 0-4 8",
    ))

    val Link: ImageVector = icon("Link", listOf(
        "M10 13a5 5 0 0 0 7.54.54l3-3a5 5 0 0 0-7.07-7.07l-1.72 1.71",
        "M14 11a5 5 0 0 0-7.54-.54l-3 3a5 5 0 0 0 7.07 7.07l1.71-1.71",
    ))

    val Copy: ImageVector = icon("Copy", listOf(
        "M 10,8 H 20 A 2,2 0 0 1 22,10 V 20 A 2,2 0 0 1 20,22 H 10 A 2,2 0 0 1 8,20 V 10 A 2,2 0 0 1 10,8 Z",
        "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
    ))

    val ExternalLink: ImageVector = icon("ExternalLink", listOf(
        "M18 13v6a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h6",
        "M 15,3 L 21,3 L 21,9",
        "M 10,14 L 21,3",
    ))

    val SlidersHorizontal: ImageVector = icon("SlidersHorizontal", listOf(
        "M 21,4 L 14,4",
        "M 10,4 L 3,4",
        "M 21,12 L 12,12",
        "M 8,12 L 3,12",
        "M 21,20 L 16,20",
        "M 12,20 L 3,20",
        "M 14,2 L 14,6",
        "M 8,10 L 8,14",
        "M 16,18 L 16,22",
    ))

    val Database: ImageVector = icon("Database", listOf(
        "M 3,5 A 9,3 0 1 0 21,5 A 9,3 0 1 0 3,5 Z",
        "M3 5V19A9 3 0 0 0 21 19V5",
        "M3 12A9 3 0 0 0 21 12",
    ))

    val Key: ImageVector = icon("Key", listOf(
        "M 2,15.5 A 5.5,5.5 0 1 0 13,15.5 A 5.5,5.5 0 1 0 2,15.5 Z",
        "m21 2-9.6 9.6",
        "m15.5 7.5 3 3L22 7l-3-3",
    ))

    val SquarePen: ImageVector = icon("SquarePen", listOf(
        "M11 4H4a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2v-7",
        "M18.5 2.5a2.12 2.12 0 0 1 3 3L12 15l-4 1 1-4Z",
    ))

    val ListFilter: ImageVector = icon("ListFilter", listOf(
        "M3 6h18",
        "M7 12h10",
        "M10 18h4",
    ))

    val ArchiveRestore: ImageVector = icon("ArchiveRestore", listOf(
        "M 4,4 H 20 A 2,2 0 0 1 22,6 V 7 A 2,2 0 0 1 20,9 H 4 A 2,2 0 0 1 2,7 V 6 A 2,2 0 0 1 4,4 Z",
        "M12 13v7",
        "m9 16 3-3 3 3",
        "M4 9v9a2 2 0 0 0 2 2h2",
        "M20 9v9a2 2 0 0 1-2 2h-2",
    ))

    val PenTool: ImageVector = icon("PenTool", listOf(
        "m12 19 7-7 3 3-7 7-3-3z",
        "m18 13-1.5-7.5L2 2l3.5 14.5L13 18l5-5z",
        "m2 2 7.586 7.586",
        "M 9,11 A 2,2 0 1 0 13,11 A 2,2 0 1 0 9,11 Z",
    ))

    val Columns: ImageVector = icon("Columns", listOf(
        "M 5,3 H 19 A 2,2 0 0 1 21,5 V 19 A 2,2 0 0 1 19,21 H 5 A 2,2 0 0 1 3,19 V 5 A 2,2 0 0 1 5,3 Z",
        "M 12,3 L 12,21",
    ))

    val Square: ImageVector = icon("Square", listOf(
        "M 5,3 H 19 A 2,2 0 0 1 21,5 V 19 A 2,2 0 0 1 19,21 H 5 A 2,2 0 0 1 3,19 V 5 A 2,2 0 0 1 5,3 Z",
    ))

    val ArrowLeftRight: ImageVector = icon("ArrowLeftRight", listOf(
        "M8 3 4 7l4 4",
        "M4 7h16",
        "m16 21 4-4-4-4",
        "M20 17H4",
    ))

    val Sparkles: ImageVector = icon("Sparkles", listOf(
        "m12 3-1.912 5.813a2 2 0 0 1-1.275 1.275L3 12l5.813 1.912a2 2 0 0 1 1.275 1.275L12 21l1.912-5.813a2 2 0 0 1 1.275-1.275L21 12l-5.813-1.912a2 2 0 0 1-1.275-1.275L12 3Z",
        "M5 3v4",
        "M19 17v4",
        "M3 5h4",
        "M17 19h4",
    ))

    val StarHalf: ImageVector = icon("StarHalf", listOf(
        "M12 17.8 5.8 21 7 14.1 2 9.3l7-1L12 2",
    ))

    val GitMerge: ImageVector = icon("GitMerge", listOf(
        "M 15,18 A 3,3 0 1 0 21,18 A 3,3 0 1 0 15,18 Z",
        "M 3,6 A 3,3 0 1 0 9,6 A 3,3 0 1 0 3,6 Z",
        "M6 21V9a9 9 0 0 0 9 9",
    ))

    val Briefcase: ImageVector = icon("Briefcase", listOf(
        "M 4,7 H 20 A 2,2 0 0 1 22,9 V 19 A 2,2 0 0 1 20,21 H 4 A 2,2 0 0 1 2,19 V 9 A 2,2 0 0 1 4,7 Z",
        "M16 21V5a2 2 0 0 0-2-2h-4a2 2 0 0 0-2 2v16",
    ))

    val MapPin: ImageVector = icon("MapPin", listOf(
        "M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z",
        "M 9,10 A 3,3 0 1 0 15,10 A 3,3 0 1 0 9,10 Z",
    ))

    val Car: ImageVector = icon("Car", listOf(
        "M14 16H9m10 0h3v-3.15a1 1 0 0 0-.84-.99L16 11l-2.7-3.6a1 1 0 0 0-.8-.4H5.24a2 2 0 0 0-1.8 1.1l-.8 1.63A6 6 0 0 0 2 12.42V16h2",
        "M 4,16.5 A 2.5,2.5 0 1 0 9,16.5 A 2.5,2.5 0 1 0 4,16.5 Z",
        "M 14,16.5 A 2.5,2.5 0 1 0 19,16.5 A 2.5,2.5 0 1 0 14,16.5 Z",
    ))

    val Languages: ImageVector = icon("Languages", listOf(
        "m5 8 6 6",
        "m4 14 6-6 2-3",
        "M2 5h12",
        "M7 2h1",
        "m22 22-5-10-5 10",
        "M14 18h6",
    ))

    val PhoneCall: ImageVector = icon("PhoneCall", listOf(
        "M22 16.92v3a2 2 0 0 1-2.18 2 19.79 19.79 0 0 1-8.63-3.07 19.5 19.5 0 0 1-6-6 19.79 19.79 0 0 1-3.07-8.67A2 2 0 0 1 4.11 2h3a2 2 0 0 1 2 1.72 12.84 12.84 0 0 0 .7 2.81 2 2 0 0 1-.45 2.11L8.09 9.91a16 16 0 0 0 6 6l1.27-1.27a2 2 0 0 1 2.11-.45 12.84 12.84 0 0 0 2.81.7A2 2 0 0 1 22 16.92z",
        "M14.05 2a9 9 0 0 1 8 7.94",
        "M14.05 6A5 5 0 0 1 18 10",
    ))

    val UserPlus: ImageVector = icon("UserPlus", listOf(
        "M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2",
        "M 5,7 A 4,4 0 1 0 13,7 A 4,4 0 1 0 5,7 Z",
        "M 19,8 L 19,14",
        "M 22,11 L 16,11",
    ))

    val Undo2: ImageVector = icon("Undo2", listOf(
        "M9 14 4 9l5-5",
        "M4 9h10.5a5.5 5.5 0 0 1 5.5 5.5v0a5.5 5.5 0 0 1-5.5 5.5H11",
    ))

    val Redo2: ImageVector = icon("Redo2", listOf(
        "m15 14 5-5-5-5",
        "M20 9H9.5A5.5 5.5 0 0 0 4 14.5v0A5.5 5.5 0 0 0 9.5 20H13",
    ))

    val Minimize2: ImageVector = icon("Minimize2", listOf(
        "M 4,14 L 10,14 L 10,20",
        "M 20,10 L 14,10 L 14,4",
        "M 14,10 L 21,3",
        "M 3,21 L 10,14",
    ))

    val Mic: ImageVector = icon("Mic", listOf(
        "M12 2a3 3 0 0 0-3 3v7a3 3 0 0 0 6 0V5a3 3 0 0 0-3-3Z",
        "M19 10v2a7 7 0 0 1-14 0v-2",
        "M 12,19 L 12,22",
    ))

    val Image: ImageVector = icon("Image", listOf(
        "M 5,3 H 19 A 2,2 0 0 1 21,5 V 19 A 2,2 0 0 1 19,21 H 5 A 2,2 0 0 1 3,19 V 5 A 2,2 0 0 1 5,3 Z",
        "M 7,9 A 2,2 0 1 0 11,9 A 2,2 0 1 0 7,9 Z",
        "m21 15-3.086-3.086a2 2 0 0 0-2.828 0L6 21",
    ))

    val Share2: ImageVector = icon("Share2", listOf(
        "M 15,5 A 3,3 0 1 0 21,5 A 3,3 0 1 0 15,5 Z",
        "M 3,12 A 3,3 0 1 0 9,12 A 3,3 0 1 0 3,12 Z",
        "M 15,19 A 3,3 0 1 0 21,19 A 3,3 0 1 0 15,19 Z",
        "M 8.59,13.51 L 15.42,17.49",
        "M 15.41,6.51 L 8.59,10.49",
    ))

    val Bold: ImageVector = icon("Bold", listOf(
        "M14 12a4 4 0 0 0 0-8H6v8",
        "M15 20a4 4 0 0 0 0-8H6v8Z",
    ))

    val Italic: ImageVector = icon("Italic", listOf(
        "M 19,4 L 10,4",
        "M 14,20 L 5,20",
        "M 15,4 L 9,20",
    ))

    val Underline: ImageVector = icon("Underline", listOf(
        "M6 4v6a6 6 0 0 0 12 0V4",
        "M 4,20 L 20,20",
    ))

    val Palette: ImageVector = icon("Palette", listOf(
        "M 13,6.5 A 0.5,0.5 0 1 0 14,6.5 A 0.5,0.5 0 1 0 13,6.5 Z",
        "M 17,10.5 A 0.5,0.5 0 1 0 18,10.5 A 0.5,0.5 0 1 0 17,10.5 Z",
        "M 8,7.5 A 0.5,0.5 0 1 0 9,7.5 A 0.5,0.5 0 1 0 8,7.5 Z",
        "M 6,12.5 A 0.5,0.5 0 1 0 7,12.5 A 0.5,0.5 0 1 0 6,12.5 Z",
        "M12 2C6.5 2 2 6.5 2 12s4.5 10 10 10c.926 0 1.648-.746 1.648-1.688 0-.437-.18-.835-.437-1.125-.29-.289-.438-.652-.438-1.125a1.64 1.64 0 0 1 1.668-1.668h1.996c3.051 0 5.555-2.503 5.555-5.554C21.965 6.012 17.461 2 12 2z",
    ))

    val PaintBucket: ImageVector = icon("PaintBucket", listOf(
        "m19 11-8-8-8.6 8.6a2 2 0 0 0 0 2.8l5.2 5.2c.8.8 2 .8 2.8 0L19 11Z",
        "m5 2 5 5",
        "M2 13h15",
        "M22 20a2 2 0 1 1-4 0c0-1.6 1.7-2.4 2-4 .3 1.6 2 2.4 2 4Z",
    ))

    val AlignLeft: ImageVector = icon("AlignLeft", listOf(
        "M 21,6 L 3,6",
        "M 15,12 L 3,12",
        "M 17,18 L 3,18",
    ))

    val AlignCenter: ImageVector = icon("AlignCenter", listOf(
        "M 21,6 L 3,6",
        "M 17,12 L 7,12",
        "M 19,18 L 5,18",
    ))

    val AlignRight: ImageVector = icon("AlignRight", listOf(
        "M 21,6 L 3,6",
        "M 21,12 L 9,12",
        "M 21,18 L 7,18",
    ))

    val ListOrdered: ImageVector = icon("ListOrdered", listOf(
        "M 10,6 L 21,6",
        "M 10,12 L 21,12",
        "M 10,18 L 21,18",
        "M4 6h1v4",
        "M4 10h2",
        "M6 18H4c0-1 2-2 2-3s-1-1.5-2-1",
    ))

    val Pause: ImageVector = icon("Pause", listOf(
        "M 6,4 H 10 V 20 H 6 Z",
        "M 14,4 H 18 V 20 H 14 Z",
    ))

    val Play: ImageVector = icon("Play", listOf(
        "M 5,3 L 19,12 L 5,21 L 5,3 Z",
    ))

    val Minus: ImageVector = icon("Minus", listOf(
        "M5 12h14",
    ))

    val Circle: ImageVector = icon("Circle", listOf(
        "M 2,12 A 10,10 0 1 0 22,12 A 10,10 0 1 0 2,12 Z",
    ))

    val RotateCw: ImageVector = icon("RotateCw", listOf(
        "M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8",
        "M21 3v5h-5",
    ))

    val FileSearch: ImageVector = icon("FileSearch", listOf(
        "M4 22h14a2 2 0 0 0 2-2V7.5L14.5 2H6a2 2 0 0 0-2 2v3",
        "M 14,2 L 14,8 L 20,8",
        "M5 17a3 3 0 1 0 0-6 3 3 0 0 0 0 6z",
        "m9 18-1.5-1.5",
    ))

    val CheckCheck: ImageVector = icon("CheckCheck", listOf(
        "M18 6 7 17l-5-5",
        "m22 10-7.5 7.5L13 16",
    ))

    val Type: ImageVector = icon("Type", listOf(
        "M 4,7 L 4,4 L 20,4 L 20,7",
        "M 9,20 L 15,20",
        "M 12,4 L 12,20",
    ))

    val StickyNote: ImageVector = icon("StickyNote", listOf(
        "M15.5 3H5a2 2 0 0 0-2 2v14c0 1.1.9 2 2 2h14a2 2 0 0 0 2-2V8.5L15.5 3Z",
        "M15 3v6h6",
    ))

    val Smartphone: ImageVector = icon("Smartphone", listOf(
        "M 7,2 H 17 A 2,2 0 0 1 19,4 V 20 A 2,2 0 0 1 17,22 H 7 A 2,2 0 0 1 5,20 V 4 A 2,2 0 0 1 7,2 Z",
        "M12 18h.01",
    ))

    val Coffee: ImageVector = icon("Coffee", listOf(
        "M17 8h1a4 4 0 1 1 0 8h-1",
        "M3 8h14v9a4 4 0 0 1-4 4H7a4 4 0 0 1-4-4Z",
        "M 6,2 L 6,4",
        "M 10,2 L 10,4",
        "M 14,2 L 14,4",
    ))

    private fun icon(name: String, paths: List<String>): ImageVector =
        ImageVector.Builder(
            name = "Lucide.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            paths.forEach { pathData ->
                addPath(
                    pathData = PathParser().parsePathString(pathData).toNodes(),
                    fill = SolidColor(Color.Transparent),
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = 2f,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round
                )
            }
        }.build()
}
