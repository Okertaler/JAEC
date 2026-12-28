# JAEC – Google Play Store Content

Zentrale Vorlage für alle Texte, die in der Play Console eingetragen werden müssen.
Jeder Abschnitt ist kopierbereit. Zeichenlimits sind angegeben.

---

## 1. App-Name
```
JAEC
```

Slogan (für Marketing/Store-Texte):
```
JAEC – Just Another Email Client – but it's a chat client.
```

---

## 1.1 What's new / Release Notes (max. 500 Zeichen)

In der Play Console unter **Release → What's new** eintragen.

### Englisch (305 Zeichen)
```
Version 4.0 – New: optional Exchange ActiveSync accounts with HTTPS Basic Auth, email send/receive and direct push; S/MIME with PKCS#12/X.509 import and encrypted attachments; complete OpenPGP key rings; usage statistics, cybersecurity and feature help; safer forwarding and direct newsletter unsubscribe.
```

### Deutsch (332 Zeichen)
```
Version 4.0 – Neu: optionale Exchange-ActiveSync-Konten mit HTTPS-Basic-Auth, E-Mail-Versand/Empfang und Direct Push; S/MIME mit PKCS#12-/X.509-Import und verschlüsselten Anhängen; vollständige OpenPGP-Schlüsselringe; Nutzungsstatistik, Cybersicherheit und Feature-Hilfe; sicherere Weiterleitung und direkte Newsletter-Abbestellung.
```

> Hinweis: In der Play Console unter **Release → What's new** wird der Text **ohne** die `<de-DE>`/`<en-GB>`-Tags eingetragen (die Tags sind nur für `version.md` im Repo). Pro Sprache ein eigener Eintrag, jeweils ≤ 500 Zeichen.

---

## 2. Kurzbeschreibung (max. 80 Zeichen)

### Englisch (65 Zeichen)
```
Email as private, encrypted chats with on-device AI. No tracking.
```

### Deutsch (67 Zeichen)
```
E-Mails als private, verschlüsselte Chats. KI direkt auf dem Gerät.
```

---

## 3. Vollbeschreibung (max. 4000 Zeichen)

### Englisch
```
JAEC – Just Another Email Client – but it's a chat client.

JAEC turns your inbox into private, chat-style conversations — with OpenPGP and S/MIME encryption and AI that runs entirely on your device.

🔒 PRIVACY FIRST
• Local storage and direct IMAP/SMTP sync (TLS), plus optional Exchange ActiveSync over HTTPS. No ads, tracking, analytics or crash reporters.
• OpenPGP encryption and digital signatures; private keys protected by a passphrase in Android Keystore.
• SQLCipher database, AES-256-GCM backups and device lock / screenshot blocking.

🤖 ALL AI FEATURES
• 5-line summaries, spam/phishing/unwanted detection with probability scores.
• Custom tags, formal/informal reply suggestions, quick replies and subject suggestions.
• Grammar check and translation into many languages (including Hindi and Arabic).
• Real-name, appointment and task/follow-up detection with reminders.
• Business card scanning with contact import, AI assistant (chat with your data).
• Image analysis in the drawing window: handwriting recognition and image description.
• On-device via NPU/GPU (LiteRT) or your own OpenAI-compatible endpoint.

💬 EMAIL AS CHATS
• Conversations instead of a flat list; group chats, quick replies, voice messages and attachments.
• Rich text formatting as clean HTML; sticky notes in four colors (never sent).
• Delayed send with countdown and stop; smart auto-replies with location, map and weather.
• Polls and appointment polls with graphical results and calendar integration.

🛡️ SECURITY
• OpenPGP key management, optional keyserver lookup and verified contacts.
• S/MIME business encryption: PKCS#12/X.509 import; text and attachments are signed and encrypted together; PKIX/CA, signing-time and HTTPS revocation checks.
• TLS hostname verification for mail and AI endpoints.
• AES-256-GCM backups, device lock and screenshot/screen-recording blocking.

📱 MORE FEATURES
• Image mosaic with full-screen zoom and drawing editor.
• Smiley ratings, message details (SPF/DKIM/DMARC), spam image blocking.
• Home-screen widget, templates, spell check, attachment compression.
• Poll/appointment forwarding and detail-view actions.
• Optional Exchange ActiveSync accounts with direct push and MIME attachments.
• Usage statistics, cybersecurity documentation and contextual help.

JAEC is a private, non-commercial app. Free to use.
Documents: https://okertaler.github.io/JAEC/
Source code: https://github.com/Okertaler/JAEC/
```

### Deutsch
```
JAEC – Just Another Email Client – but it's a chat client.

JAEC verwandelt dein Postfach in private, chatartige Gespräche — mit OpenPGP- und S/MIME-Verschlüsselung sowie KI, die komplett auf deinem Gerät läuft.

🔒 PRIVATHEIT VOR ALLEM
• Lokale Speicherung und direkte IMAP/SMTP-Synchronisation (TLS), optional mit Exchange ActiveSync über HTTPS. Keine Werbung, kein Tracking, keine Analyse, keine Crash-Reporter.
• OpenPGP-Verschlüsselung und digitale Signaturen; privater Schlüssel durch Passphrase im Android Keystore geschützt.
• SQLCipher-Datenbank, AES-256-GCM-Backups sowie Gerätesperre und Screenshot-Sperre.

🤖 ALLE KI-FUNKTIONEN
• Zusammenfassungen (5 Zeilen), Spam-/Phishing-/Ungewollt-Erkennung mit Wahrscheinlichkeitswerten.
• Eigene Tags, Antwortvorschläge (formell/locker), Quick-Replies und Betreff-Vorschläge.
• Grammatikprüfung und Übersetzung in viele Sprachen (inkl. Hindi und Arabisch).
• Echte Namen, Termin- und Aufgaben-Erkennung mit Follow-ups/Erinnerungen.
• Visitenkarten scannen mit Kontaktimport, KI-Assistent (Chat mit deinen Daten).
• Bildanalyse im Zeichnungsfenster: Erkennung von Handschrift und Bildbeschreibung.
• On-Device via NPU/GPU (LiteRT) oder eigener OpenAI-kompatibler Endpunkt.

💬 E-MAIL ALS CHATS
• Gespräche statt flacher Liste; Gruppenchats, Quick-Replies, Sprachnachrichten und Anhänge.
• Text-Formatierung als sauberes HTML; Notizzettel in vier Farben (nie gesendet).
• Verzögertes Senden mit Countdown und Stopp; clevere Auto-Antworten mit Standort, Karte und Wetter.
• Umfragen und Terminabfragen mit graphischem Ergebnis und Kalender-Integration.

🛡️ SICHERHEIT
• OpenPGP-Schlüsselverwaltung, optionaler Key-Server-Lookup und verifizierte Kontakte.
• S/MIME-Business-Verschlüsselung: PKCS#12-/X.509-Import; Text und Anhänge werden gemeinsam signiert und verschlüsselt; PKIX-/CA-, Signing-Time- und HTTPS-Revocation-Prüfung.
• TLS-Hostnamenprüfung für Mail- und KI-Endpunkte.
• AES-256-GCM-Backups, Gerätesperre und Screenshot-/Bildschirmaufnahme-Sperre.

📱 MEHR FUNKTIONEN
• Bild-Mosaik mit Vollbild-Zoom und Zeichnungseditor.
• Smiley-Bewertung, Nachrichten-Details (SPF/DKIM/DMARC), Spam-Bildblockierung.
• Startbildschirm-Widget, Templates, Rechtschreibprüfung, Anhang-Komprimierung.
• Umfrage-/Termin-Weiterleitung und Aktionen in der Detailansicht.
• Optionale Exchange-ActiveSync-Konten mit Direct Push und MIME-Anhängen.
• Nutzungsstatistik, Cybersicherheitsdokumentation und kontextbezogene Hilfe.

JAEC ist eine private, nicht-gewerbliche App. Kostenlos in der Nutzung.
Dokumente: https://okertaler.github.io/JAEC/
Quellcode: https://github.com/Okertaler/JAEC/
```

---

## 4. Data Safety (Daten-Deklaration)

In der Console unter **App Information → Data safety**. Wichtige Punkte für JAEC:

### Daten, die die App SAMMELT (collected):
| Datenkategorie | Gesammelt? | Hinweis |
|---|---|---|
| **E-Mail-Adressen / Kontakte** | ✅ Ja | Nur lokal gelesen (Anzeige/Auswahl), nicht an Dritte |
| **Messages (Nachrichten)** | ✅ Ja | E-Mail-Inhalte, lokal gespeichert |
| **Location (Standort)** | ✅ Ja | Nur mit Berechtigung, nur an gewählten Kontakt |
| **Photos/Videos (Kamera)** | ✅ Ja | Lokal, nur als Anhang an Empfänger |
| **Audio (Mikrofon)** | ✅ Ja | Lokal, nur als Anhang an Empfänger |
| **Device IDs** | ❌ Nein | — |
| **Usage data / Diagnostics** | ❌ Nein | Kein Tracking, keine Crash-Reporter |

### Daten, die GETEILT werden (shared):
| Datenkategorie | Geteilt mit wem | Zweck |
|---|---|---|
| **Messages / E-Mail-Inhalt** | E-Mail-Provider (IMAP/SMTP oder Exchange ActiveSync) + Empfänger | Sync & Versand |
| **E-Mail-Adresse des Empfängers** | keys.openpgp.org (optional) | OpenPGP-Schlüssel-Lookup |
| **Standort-Koordinaten** | open-meteo.com (nur bei aktiver Wetter-Option) | Wetter-Vorhersage |
| **Standort-Kacheln (ungefähre Position)** | tile.openstreetmap.org (nur bei Kartenbild) | Kartenbild-Erstellung |
| **E-Mail-Inhalt (optional)** | Eigener OpenAI-Endpunkt (nur wenn konfiguriert) | KI-Verarbeitung |

### Wichtige Angaben im Formular:
- **Zweck der Datenverarbeitung:** App-Funktionalität (Sync, Versand, KI).
- **Art der Daten:** Wie oben.
- **Geteilt mit:** E-Mail-Provider, keys.openpgp.org (optional), open-meteo.com (optional), tile.openstreetmap.org (optional), eigener OpenAI-Endpunkt (optional).
- **Verschlüsselung:** In Transit (TLS) + lokal (OpenPGP / S/MIME / Android Keystore).
- **Löschung:** „You can delete data by uninstalling the app" (Daten sind nur lokal).
- **Kinder:** App ist **nicht** an Kinder gerichtet (E-Mail-App, Altersfreigabe 12+/16+ je nach KI/Standort).

> ⚠️ **Wichtig:** Die optionalen Cloud-Dienste (OpenAI-Endpunkt, open-meteo, tile.openstreetmap.org, keys.openpgp.org) müssen als „optional" deklariert werden, da sie standardmäßig deaktiviert sind.

---

## 5. Content Rating (IARC-Fragebogen)

Unter **App Information → Content rating**. Empfohlene Antworten:
- **Violence:** None
- **Alcohol/Drugs:** None
- **Sex/Nudity:** None
- **Language:** None (oder "Mild" falls KI-Antworten unvorhersehbar sein können)
- **Medical/Health:** None
- **Products/Brands:** None
- **Sharing of user data:** Yes (E-Mail-Versand)
- **In-App Purchases:** None (die PayPal-Spende ist extern, kein IAP)

→ Ergebnis: voraussichtlich **Everyone** oder **Teen** (je nach KI-Antworten).

---

## 6. App-spezifische Deklarationen

### Standort (Pflicht, Frist 27.01.2027)
Unter **App Information → Targeting → Location** oder im Data-Safety-Formular:
- Die App verwendet `ACCESS_FINE_LOCATION` für:
  - „Mein Standort" (Plus-Menü)
  - Auto-Antwort „Wo bist Du?"
- `ACCESS_BACKGROUND_LOCATION` wird **nicht** verwendet (aus dem Manifest entfernt, Play-Richtlinie „Zugriff auf Standortermittlung im Hintergrund"). Die „Wo bist Du?"-Auto-Antwort nutzt im Hintergrund die zuletzt bekannte (gecachte) Position; nur wenn keine gecachte Position verfügbar ist und die App im Hintergrund läuft, wird keine Standort-Antwort gesendet.
- Deklarationstext (Beispiel):
  > „Die App kann mit deiner Erlaubnis deinen genauen Standort abrufen, um ihn auf Wunsch als Karten-Link und optionales Kartenbild an einen von dir gewählten Kontakt zu senden (Funktion 'Wo bist Du?'). Der Standort wird nicht an Dritte übermittelt."

### Kontakte
- Die App liest Kontakte **nur lokal** (zur Anzeige und Auswahl als Empfänger).
- Keine Übermittlung an Dritte.

### Kamera & Mikrofon
- Für Anhänge (Fotos) und Sprachnachrichten.
- Lokal gespeichert, nur als E-Mail-Anhang an den gewählten Empfänger gesendet.

---

## 7. Privacy-Policy-Hosting (Pflicht)

Die Play Console verlangt eine **öffentliche Privacy-Policy-URL**.

### Option A: GitHub Pages (kostenlos, passt zu deinem Repo)
1. In der Console: **Setup → Account details** → Privacy policy URL eintragen.
2. Hosting der `legal/`-Dateien:
   - **Einfachste Variante:** Die Dateien `legal/datenschutz.html` + `legal/privacy.html` auf GitHub Pages hosten.
   - Oder: Eine statische Seite mit beiden Versionen (DE + EN).

### ✅ Live-URLs (GitHub Pages, aktiviert):
- **Landing Page (beide Sprachen):** `https://okertaler.github.io/JAEC/`
- **Privacy Policy (EN):** `https://okertaler.github.io/JAEC/privacy.html`
- **Datenschutzerklärung (DE):** `https://okertaler.github.io/JAEC/datenschutz.html`
- **Disclaimer (EN):** `https://okertaler.github.io/JAEC/disclaimer.html`
- **Hinweise (DE):** `https://okertaler.github.io/JAEC/hinweise.html`
- **Impressum (DE):** `https://okertaler.github.io/JAEC/impressum.html`
- **Imprint (EN):** `https://okertaler.github.io/JAEC/imprint.html`
- **Open-Source-Lizenzen (DE):** `https://okertaler.github.io/JAEC/lizenzen.html`
- **Open Source Licenses (EN):** `https://okertaler.github.io/JAEC/licenses.html`

> **Für die Play Console:** Unter **Setup → Account details → Privacy policy** die **englische Version** eintragen (internationaler Standard):
> `https://okertaler.github.io/JAEC/privacy.html`
> …oder die Landing Page (bietet beide Sprachen): `https://okertaler.github.io/JAEC/`

---

## 8. Offene Play-Store-Fristen (aus dem Kontext)

| Frist | Was | Status |
|---|---|---|
| **Nov 2026 (JETZT)** | Händlerstatus in der Play Console angeben | ⏳ offen |
| **01.12.2026** | Japan-PSA — **nur bei Zahlungen** (hier: keine IAP → nicht relevant) | ✅ N/A |
| **27.01.2027** | Standort-Deklaration (`ACCESS_FINE_LOCATION`) | ⏳ offen (Text in Abschnitt 10) |
| **Feb 2027** | App-Qualitäts-Anforderungen (RAM/Code-Optimierung) | ⏳ beobachten |

---

## 9. Technische Bereitschaft

- ✅ Release-AAB: `app/build/outputs/bundle/release/app-release.aab` (signiert)
- ✅ Source: `https://github.com/Okertaler/JAEC`
- ✅ Legal-Dokumente: in der App + `legal/`-Ordner
- ✅ Google-Play-Release vorbereitet: Version 4.0, versionCode 107 (targetSdk 36 / Android 16)
- ✅ Release-APK über GitHub Pages/F-Droid: `https://okertaler.github.io/JAEC/fdroid-repo/de.florescu.mailchat_107.apk`
- ✅ Release-AAB: `/media/homemarc/app-release-4.0.aab`

---

## 10. Richtlinien-Compliance (Mitteilung vom 29.10.2026)

Analyse der Play-Richtlinienänderungen für JAEC. Die meisten neuen Richtlinien
betreffen JAEC **nicht** (keine lokalen Netzwerk-Permissions, nur `READ_CONTACTS`
ohne `WRITE_CONTACTS`, keine AppFunctions, keine Abos, kein `MANAGE_EXTERNAL_STORAGE`,
keine Accessibility/Crypto/SMS/Anrufliste, keine In-App-Käufe, kein Spiel/XR).

### 10.1 Händlerstatus (Frist: November 2026 — JETZT)
In der Play Console unter **Setup → Account-Details** den Händlerstatus angeben.
JAEC wird in **privater, nicht-gewerblicher Tätigkeit** veröffentlicht →
**Privatperson / nicht-gewerblich** wählen (passt zum Impressum).

### 10.2 Standort-Erklärung (Frist: 27.01.2027)
JAEC nutzt `ACCESS_FINE_LOCATION` für die „Wo bist Du?"-Auto-Antwort.
Eine Play-Console-Erklärung ist erforderlich, warum ungefähre Genauigkeit nicht
ausreicht. Der neue Android-„Standort"-Button gilt **nur** für Apps mit
Ziel-Android 17 (API 37+) — JAEC targetet API 36, daher **nicht** Pflicht.

**Beispieltertext (kopierbereit):**
```
Die App teilt auf Wunsch des Nutzers dessen genauen Standort als Karten-Link an einen von ihm gewählten Kontakt (Funktion „Wo bist Du?"). Der genaue Standort (GPS) ist erforderlich, damit der Empfänger die Person auf einer Karte eindeutig finden kann — ein ungefährer Standort (Zellstufe/WLAN) wäre dafür zu ungenau. Der Standort wird nur an den gewählten Kontakt gesendet, nicht an Dritte.
```

### 10.3 App-Qualität (Frist: Februar 2027)
Grenzwerte für Arbeitsspeicher- und Code-Optimierung einhalten. Aktuelles AAB:
19,3 MB (R8-Minification + Resource-Shrinking aktiv) — im grünen Bereich.
Kein sofortiges Handeln, aber beobachten.

### 10.4 Japan (Frist: 01.12.2026) — nicht relevant
Betrifft nur den Verkauf von Produkten/Dienstleistungen (Zahlungen) nach/von Japan.
JAEC ist kostenlos ohne In-App-Käufe → **nicht anwendbar**.
