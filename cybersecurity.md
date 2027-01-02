<de-DE>
# Cybersecurity – JAEC-Mail-App

**Stand:** 02.01.2027
**Repository:** `/home/marc/mailchat`  
**App-Version:** 4.3 (`versionCode 110`, Google Play 110)
**Room-Datenbank:** Version 40
**Lizenz:** GPL v3  
**Git-Ausgangsstand:** siehe `cybersecurity-artifacts.md`.

> Diese Datei dokumentiert Code-Prüfungen, Umsetzungen und Build-/Testberichte. Sie ersetzt keine Penetrationstests oder Geräteabnahme.

## 1. Management Summary

Die App wurde in mehreren Phasen auf Kryptographie, Transportschutz, Speicherschutz, Intent-/Dateisicherheit, Logging und Missbrauch durch externe Komponenten gehärtet.

Aktueller Stand:

- Room-Datenbank mit **SQLCipher 4.22.0** verschlüsselt; Bestandsdaten werden per `sqlcipher_export` migriert.
- OpenPGP mit BouncyCastle 1.87; X25519/X448-Unterstützung und vollständiger BouncyCastle-Provider für `AESWrap`.
- S/MIME mit BouncyCastle 1.87: PKCS#12-/X.509-Import, Signatur und AES-256-CMS für das komplette MIME-Paket; PKIX-Kettenprüfung, Signing Time/RFC 3161 sowie HTTPS-CRL/OCSP für `TRUSTED`.
- Legacy-`MAILCHAT_ENC`-Versand entfernt; Legacy-Entschlüsselung bleibt für Bestandsnachrichten erhalten.
- Neue Nachrichten werden mit dem ausgewählten OpenPGP- oder S/MIME-Verfahren und Schlüsseln/Zertifikaten **für alle Empfänger** versendet. OpenPGP-Anhänge werden standardmäßig ebenfalls verschlüsselt. **Fehlende Schlüssel/Zertifikate führen zu Klartext ohne zusätzliche Unverschlüsselt-Warnung.** Ist ein Schlüssel/Zertifikat vorhanden, aber die Verschlüsselung schlägt tatsächlich fehl, erscheint vor einem unverschlüsselten Retry ein Bestätigungsdialog.
- Versand, Antworten, Weiterleitungen, QuickReply und Auto-Reply verwenden gemeinsam `OutgoingMessage` und `EncryptionHelper.prepare`; Betreff, Anhänge, Header und SMTP-Format werden als eine vorbereitete Nachricht geführt. Die Einstellungen kapseln Methodenauswahl, S/MIME-Zertifikate und Verhalten in `EncryptionSettings.kt`.
- Einstellungen → Verschlüsselung bietet zwei unabhängig aufklappbare Menüs für OpenPGP und S/MIME. Beide Schlüsselbestände bleiben erhalten; nur das aktive Versandverfahren ist mit ✓ markiert.
- Allgemein → Eigene Wörter: Die lange Wortliste ist standardmäßig einklappbar; Titel, Wortanzahl und Pfeil schalten sie um, das Hinzufügen bleibt direkt verfügbar.
- UI: Einheitliches monochromes Lucide-Icon-Set mit 115 Vektoren (v0.263.0) für Navigation, Einstellungen und Aktionen; Emoji-/Material-Icons und farbige Icon-Tints durch Theme-Farben ersetzt.
- Verifizierung: Gespeicherte öffentliche Schlüssel werden direkt verwendet; verifizierte Adressen sind in der Übersicht markiert. Signatur-Badges sind kurz als „Signatur“/„Verify“ mit Warnschild dargestellt.
- Einstellungen → Allgemein: unabhängige Sortierung für Übersicht und Chats, separate Incoming-/Outgoing-Blasenfarben, Chat-Schriftart und app-private Hintergrundfoto-Auswahl.
- Einstellungen → Startbildschirm-Widget: Farbauswahl für Hintergrund und lesbare Textfarben, inklusive aller Transparenzstufen; alle Widget-Instanzen werden aktualisiert.
- Info → Cybersicherheit: zwischen Hilfe und Datenschutzerklärung; separate deutsche und englische HTML-Versionen unter `/de/` und `/en/`; die WebView wählt entsprechend der App-Sprache; die lokalisierte HTML wird per Gradle als Offline-Fallback in den App-Assets übernommen.
- Info → GitHub JAEC - Feature List: vor Nutzungsstatistik; ebenfalls separate deutsche und englische HTML-Versionen mit automatischer Sprachauswahl und Offline-Fallback.
- Statusfehler in der Compose-Leiste: Jede als Statusmeldung angezeigte JAEC-Fehlermeldung wird zusätzlich im App-Log protokolliert.
- Exchange ActiveSync (EAS) als optionaler Konto-Typ für eigene Exchange Server: Basic Auth nur über HTTPS, E-Mail senden/empfangen und Direct Push über EAS `Ping`; der bestehende IMAP/SMTP-Pfad bleibt unverändert. Room-Migration 37→38.
- Detail-E-Mail-Weiterleitung: Der ausdrücklich im Weiterleitungsdialog gewählte Empfänger wird direkt an den SMTP-Versand übergeben. Fehlende Schlüssel/Zertifikate führen zu Klartext ohne zusätzliche Warnung; bei vorhandenem Schlüssel und tatsächlichem Verschlüsselungsfehler ist eine Bestätigung erforderlich.
- Newsletter-Abbestellung: Ein `mailto:`-Eintrag aus `List-Unsubscribe` wird direkt mit dem aktuellen Konto gesendet, ohne Compose und ohne Verschlüsselung; `https:`-Einträge öffnen weiterhin den Browser.
- Info → Nutzungsstatistik: Auswertung der letzten 10 Kalendertage pro Konto mit Kontenutzung, Speicher, SPAM-/Phishing-/Werbe-/Newsletter-Zählern sowie eingegangenen und gesendeten E-Mails.
- Info → Nutzungsstatistik: interaktives 10-Tage-XY-Diagramm mit einzeln ein-/ausblendbaren Parameter-Chips und gleichzeitiger Anzeige mehrerer Serien; Speicherwerte werden wegen Bytes versus Zähler separat als umschaltbare Balken gezeigt.
- Info → Nutzungsstatistik: ?-Icon in der App-Leiste öffnet einen kontextsensitiven, zweisprachigen Hilfetext zur Diagrammbedienung.
- Info → Nutzungsstatistik und Cybersicherheit: eigene Vollbildseiten; Cybersicherheit verwendet wie Impressum/Datenschutzerklärung eine scrollbare HTML-WebView.
- Backup mit versioniertem AES-256-GCM-Format und PBKDF2-HMAC-SHA256 mit **600.000 Iterationen**; alte Formate bleiben lesbar.
- IMAP/SMTP mit JavaMail-Hostname-Prüfung, TLS-1.2-Mindestversion und deaktiviertem Socket-Fallback.
- PDF mit AES-256/R6; ZIP-Archive mit obligatorischem AES-256-Passwort.
- Legacy-PIN-Hash auf PBKDF2 mit 600.000 Iterationen migriert; API-26/27-App-Sperre über Device Credential ergänzt.
- LiteRT-LM **0.21.0** mit LiteRT-GPU/YNNPACK **2.5.0**; nur **arm64-v8a**, 32-Bit-ARM wurde entfernt.
- Visitenkarten-Scan mit Kontaktimport; Umfrage-/Termin-Weiterleitung auch in der Detail-E-Mail-Ansicht und an neue Adressen ohne Foreign-Key-Fehler.
- OpenAI-HTTP-Antworten mit wiederholten nicht-framing-relevanten Headern werden akzeptiert; doppelte Framing-Header bleiben abgelehnt.
- Pro bekanntem OpenPGP-Schlüssel gibt es in den Einstellungen einen **„Verifizieren“-Button**; der Abschnitt heißt **„Verschlüsselungsfähige Adressen & Verifizieren“**.
- **Serienbrief:** pro Chat/Gruppe mit Vorlagen, HTML-Editor, Anhängen, gesendeten Kopien und direkt an der Cursorposition einfügbaren `$...`-Platzhaltern; Formatierungsleiste mit KI-Antwort, Grammatik, Audio und KI-Betreff.
- **KI-Antwort:** Ton-Auswahl und Annehmen-Vorschau; formell `$NACHNAME`, persönlich `$VORNAME`, Signatur aus dem Absenderkonto; doppelte Platzhalterzeilen werden bereinigt.
- **Sprachnachrichten:** On-Device- oder API-Transkript, zitierter Text und pinkes Mikrofon-Tag ohne zusätzliche KI-Zusammenfassung.
- **Lesebestätigungen und Details:** Quittungsanfrage/-versand, Room-Datenbank Version 39 und zweispaltige E-Mail-Detailtabelle.
- Aktuelle Verifikation: **104/104 Unit-Tests erfolgreich**, Debug-APK, Release-APK und signiertes Release-AAB erfolgreich erstellt.

## 2. Prüffelder und Sicherheitsprinzipien

| Bereich | Geprüfte Angriffsfläche | Grundprinzip |
|---|---|---|
| Kryptographie | Datenbanken, Backups, OpenPGP, S/MIME, Legacy-Mail, PDF, ZIP, PIN | Moderne Algorithmen, authentifizierte Verschlüsselung, sichere Schlüsselablage, Altimporte ohne Plaintext-Fallback |
| Transport | IMAP, SMTP, Autoconfig, KI-Endpunkte | TLS/HTTPS, Hostname-Verifikation, keine stillen Cleartext-Fallbacks |
| Speicherung | Room, Preferences, Keystore, Backups | App-private Ablage, Keystore-Schutz, Backup-Ausschlüsse, kontrollierte Migration |
| Intents und Dateien | Externe Intents, Drafts, Shares, ZIP, FileProvider | Installations-Token, Allowlists, kanonische Pfade, Größenlimits, keine Draft-Injection |
| Logging und Automatisierung | KI-, IMAP-, Backup-, Auto-Reply-Logs | Redaction, keine Rohinhalte, No-Reply-/Phishing-Schutz, kein Plaintext-Standort |
| Vertraulichkeit von Schlüsseln | OpenPGP-/S/MIME-Identitäten, Passphrasen, PIN | Keystore-gestützte Ablage, Fingerprint-/Zertifikatsprüfung, keine automatischen Keyserver-Ersetzungen |

## 3. Audit- und Umsetzungsmatrix

| Phase / Bereich | Prüfung oder Befund | Umsetzung | Verifikation / Status |
|---|---|---|---|
| Visitenkarten und Kontaktimport | Kontaktdaten und Foto mussten vollständig und sicher angelegt werden | Kamera/Galerie-Scan, erkannte Felder prüfen, Kontakt inklusive Foto in der App oder System-Kontakt-App anlegen; Konto-Anlage-Fix | Ältere Business-Card-APK getestet; aktuelle APK separat zu testen |
| Security 1–3 | Keyserver- und HTML-/Schlüsselvertrauen | Keine automatischen Keyserver-Schlüsselersetzungen; Fingerprint-Bestätigung; fail-closed HTML-Sanitizing; Keystore-/Backup-Schutz | Implementiert und historisch getestet |
| OpenPGP-Fingerprint-Verifizierung | Gespeicherte Schlüssel besaßen keinen direkten Verifizierungs-Eintrag in den Einstellungen | Abschnitt in „Verschlüsselungsfähige Adressen & Verifizieren“ umbenannt; pro bekanntem Schlüssel ein „Verifizieren“-Button mit vorbelegter Kontaktadresse | 41/41 Tests; Debug/Release erfolgreich; manuelle Bestätigung des vollständigen Fingerprints weiterhin erforderlich |
| Security 4 – Auth-Header | `Authentication-Results` und `Received-SPF` waren nicht als Vertrauensbeweis geeignet | Header gelten als unverifiziert; alte kompakte DB-Werte ebenfalls; nur ausdrücklich serververifizierter Status erzeugt positive Badges | `EmailAuthTest` erfolgreich |
| Security 5 – Netzwerk | Cleartext und unsichere Endpunkte | HTTPS Standard; öffentliches HTTP auch mit Schalter abgelehnt; lokale HTTP-Ausnahme nur nach ausdrücklichem Schalter und validiertem lokalem Transport; Redirects nicht verfolgt | `NetworkSecurityTest`, `HttpTransportTest` erfolgreich |
| OpenAI/HTTP-Antwortheader | Der lokale HTTP-Parser lehnte jeden doppelten Header ab, auch zulässige mehrfache `Set-Cookie`- oder andere nicht-framing-relevante Header | Antwortheader als Listen speichern; wiederholte nicht-framing-relevante Header akzeptieren; doppelte `Content-Length`/`Transfer-Encoding` strikt ablehnen | `HttpTransportTest`: 6/6 erfolgreich; insgesamt 41/41 Tests |
| Security 6 – Kontaktfotos | E-Mail-Adressen und Pfade im Dateizugriff | Strikte E-Mail-Validierung, SHA-256-Dateinamen, kanonische Pfadprüfung und Migration valide alter Namen | `SecurityHardeningTest` erfolgreich |
| Security 7 – Intents/Drafts | Externe Intents konnten chatspezifische Drafts/Navigation auslösen | Zufälliges Token pro Installation; externe `ACTION_SEND`-Inhalte öffnen nur leeren Compose-Flow; `file://` und pfadähnliche Share-Namen abgelehnt; SMTP-CRLF-Schutz | `ZipSecurityTest`, Security-Tests erfolgreich |
| Security 8 – ZIP/FileProvider | Zip-Slip, Zip-Bombs, unbekannte Entries und globale FileProvider-Roots | Relative Entries, kanonische Pfade, Allowlist, Entry-/Gesamtgrößenlimits; Backup-Restore nur `config.json`, `mailchat_database`, `attachments`, `compose_attachments`; konkrete FileProvider-Roots | `ZipSecurityTest` erfolgreich |
| Security 9 – Logs/Auto-Reply | Sensible Loginhalte und unsicherer Auto-Reply | Redaction von Adressen, Secrets, Koordinaten, Pfaden/URIs, Dateinamen, Content-/Message-IDs; Steuerzeichen entfernt; alte Logs bereinigt; No-Reply-/Phishing-Schutz; Standort nur mit verifiziertem Schlüssel und ohne Plaintext-Fallback | `AppLoggerTest` erfolgreich |
| X25519-Provider | `NoSuchAlgorithmException: AESWrap` beim OpenPGP-Roundtrip | `MailChatX25519Provider` kopiert den vollständigen BouncyCastle-Service-Satz einschließlich Aliase/Attributen und `Cipher.AESWrap`; ROM-Workaround bleibt | `OpenPgpX25519Test` erfolgreich; danach 34/34 Tests |
| SQLCipher | Room-Datenbank war nicht verschlüsselt | SQLCipher 4.22.0 über `SupportOpenHelperFactory`; zufälliger 256-Bit-Schlüssel in keystore-gestützten Preferences; Bestandsmigration mit `sqlcipher_export`; WAL-Checkpoint und atomarer Austausch | 34/34 Tests, Debug-/Release-Build erfolgreich |
| LiteRT-LM/ABI | LiteRT-LM war auf 0.19.1 gepinnt; 32-Bit-ARM war weiterhin im ABI-Filter | LiteRT-LM 0.21.0 mit LiteRT-GPU/YNNPACK 2.5.0; ABI-Filter nur `arm64-v8a`; ML Kit GenAI Prompt bleibt `1.0.0-beta5` | 41/41 Tests; Debug/Release/R8 und erneute Builds erfolgreich; keine D8-/Kotlin-Metadatenwarnungen; APKs ohne `armeabi-v7a` |
| Umfrage-/Termin-Weiterleitung | Neue Zieladressen verwendeten einen synthetischen Chat mit `id = 0`; `messages.chatId` verletzte dadurch den Foreign Key auf `chats.id` (SQLite 787). Die Detail-E-Mail-Ansicht bot die Umfrage-Weiterleitung noch nicht an. | Zieladresse normalisieren, vorhandenen Chat/Alias wiederverwenden oder real in Room anlegen, bevor Poll/Message gespeichert werden; Fix in `createPoll` und `createAppointment`; gemeinsamer Weiterleitungsablauf auch im Bearbeiten-Menü der Detailansicht | 41/41 Tests; Debug/Release/AAB erfolgreich; Gerätetest auf SM-S948B ausstehend |
| TLS-Härtung | JavaMail prüft Hostnamen standardmäßig nicht; Socket-Fallback möglich | `checkserveridentity=true`; TLS 1.2 Minimum, TLS 1.3 nur bei unterstütztem `SSLContext`; IMAP/SMTP-Socket-Fallback deaktiviert | `TlsSecurityTest` erfolgreich; Geräteverbindungen noch zu testen |
| Backup-KDF | 100.000 PBKDF2-Iterationen und kein Format-Header | `BackupCrypto`: versioniertes Magic-Header-Format, AES-256-GCM, 600.000 Iterationen; alte 100.000er-Formate bleiben importierbar; Streaming und GCM-Tag-Prüfung | `BackupCryptoTest`: aktuelles Format, Legacy, falsches Passwort, truncated Header |
| PDF/ZIP | PDF AES-128; ZIP optional unverschlüsselt | PDF `ENCRYPTION_AES_256_V3`; ZIP AES-256 mit mindestens 12 Zeichen Passwort, Plaintext-Zweig entfernt | Debug/Release/AAB erfolgreich; PDF-/ZIP-Gerätetest ausstehend |
| OpenPGP/Senden | Veraltete RSA-Tags, Legacy-Fallback, unvollständige Gruppenverschlüsselung, Betreff-Fallback | Neue Identitäten mit `RSA_GENERAL`; Legacy-Versand entfernt; fehlende Empfänger-Schlüssel/Zertifikate senden Klartext ohne Warnung; bei vorhandenem Schlüssel und tatsächlichem Fehler Bestätigung; Anhänge standardmäßig mitverschlüsselt | OpenPGP-Verschlüsselungs-, X25519- und Signatur-Roundtrips erfolgreich; Anhangstest mit gleichen Dateinamen erfolgreich |
| S/MIME/Business | Bisher nur OpenPGP; Anhänge mussten im selben geschützten Paket bleiben | PKCS#12-/X.509-Import, private Schlüssel nur in verschlüsselter App-Ablage; SHA-256-Signatur und AES-256-CMS für komplettes MIME-Paket; Empfänger-Zertifikate und Signaturvertrauen; „Nur signieren“ bleibt ausdrücklich unverschlüsselt und bricht bei Fehlern ab | `SmimeServiceTest`: 4/4 Roundtrip-, MIME-, SMTP- und Signaturtests; `SmimeTrustServiceTest`: 4/4 PKIX-/Pin-Tests erfolgreich |
| PIN/App-Sperre | Einmaliges SHA-256 für PIN; API 26/27 No-op | PBKDF2-HMAC-SHA256 mit 600.000 Iterationen und Keystore-Rückgewinnung; API-26/27-Device-Credential-Dialog über `ActivityResultRegistry` | Kompilierung erfolgreich; API-26/27-Gerätetest ausstehend |

## 4. Aktuelles kryptografisches Bestandsverzeichnis

| Verfahren | Verwendung | Aktueller Stand / Hinweis |
|---|---|---|
| SQLCipher 4.22.0 | Room-Datenbank | AES-256-CFB/HMAC mit SQLCipher-4-Defaults; zufälliger 256-Bit-Schlüssel; Bestandsmigration und Schlüsselprüfung beim Restore |
| OpenPGP / BouncyCastle 1.87 | Nachrichten, Anhänge, Signaturen | Neue Identitäten RSA-3072 mit `RSA_GENERAL`; AES-256; SHA-256-Signaturen; X25519/X448-Empfang; bestehende Schlüssel bleiben lesbar; Anhänge standardmäßig verschlüsselt |
| S/MIME / BouncyCastle 1.87 | Business-Nachrichten mit Anhängen | PKCS#12-/X.509-Import; SHA-256-Signatur; AES-256-CMS `application/pkcs7-mime`; private Schlüssel nur über `Secrets`/Android Keystore; Betreff bleibt lesbar |
| Legacy `MAILCHAT_ENC` / RSA-PEM | Nur Bestandsnachrichten | **Nur Entschlüsselung**; keine neuen Sends mehr |
| Backup `.enc` | Konfigurations-/Database-Backups | AES-256-GCM, PBKDF2-HMAC-SHA256 600.000 Iterationen; Legacy-100.000er-Import; GCM-Authentifizierung |
| App-Secrets | Preferences, Passphrasen, Datenbank-Schlüssel | Direkte Android-Keystore-AES-256-GCM-Speicherung mit frischem IV; alte EncryptedSharedPreferences-Werte nur über eine isolierte, nicht-destruktive Migrationsbrücke |
| PDF | Exportierte PDFs | OpenPDF `ENCRYPTION_AES_256_V3` (AES-256/R6); unverschlüsselte Variante bleibt ausdrücklich wählbar |
| ZIP | Komprimierte Anhänge | zip4j AES-256; Passwort mindestens 12 Zeichen; unverschlüsselte Archivvariante entfernt |
| IMAP/SMTP | Mailtransport | JavaMail-Hostname-Prüfung, TLS 1.2 Minimum, TLS 1.3 bei Unterstützung, kein Socket-Fallback |
| Exchange ActiveSync | Optionaler E-Mail-Transport und Direct Push | HTTPS-only Basic Auth; WBXML-Provisioning, FolderSync, Sync, ItemOperations, SendMail und Ping; keine vollständige Ordnersynchronisation |
| HTTPS KI/AutoConfig | API- und Autoconfig-Endpunkte | `HttpsURLConnection`, System-Trust, Cleartext standardmäßig aus; lokale HTTP-Ausnahme nur validiert |
| HTTP-Antwortparser | Lokale HTTP-Schnittstellen | Wiederholte nicht-framing-relevante Header erlaubt; doppelte `Content-Length`/`Transfer-Encoding` abgelehnt |
| Legacy-PIN | PIN-Verifikation | PBKDF2-HMAC-SHA256 600.000 Iterationen; alte Hashes nur nach Keystore-Rückgewinnung migriert |
| App-Sperre | Biometrie/Device Credential | BiometricPrompt ab API 28; API 26/27 Device-Credential-Activity |
| Kontaktfoto-Dateinamen | Lokaler Foto-Speicher | SHA-256 statt E-Mail-Adresse im Dateinamen; kanonische Pfadprüfung |

**Hinweis:** Es ist keine Post-Quantum-Kryptographie implementiert. RSA-3072 bleibt aus OpenPGP-Interoperabilität erhalten; eine separate RFC-9580-Ed25519-Migration ist nicht Bestandteil dieses Stands.

## 5. Abschlussberichte und Artefakte

| Phase | Unit-Tests / Build | APK/AAB und Bericht | Gerätetest |
|---|---|---|---|
| Security 4–6 | 29 Tests: 28 erfolgreich, 1 bekannter X25519-Fehler zu diesem Zeitpunkt; `assembleDebug` erfolgreich | `/media/homemarc/app-debug-security-4-5-6.apk`; `/media/homemarc/security-4-5-6-report.txt` | SM-S948B ausstehend |
| Security 7–9 | Zunächst 33/34; nach Provider-Fix 34/34; `assembleDebug` erfolgreich | `/media/homemarc/app-debug-security-7-8-9.apk`; `/media/homemarc/security-7-8-9-report.txt` | SM-S948B ausstehend |
| X25519-Fix | 34/34 Tests; `assembleDebug` erfolgreich | `/media/homemarc/app-debug-x25519-fix.apk`; `/media/homemarc/x25519-fix-report.txt` | Aktuelle APK auf SM-S948B ausstehend |
| SQLCipher | 34/34 Tests; Debug und Release erfolgreich; damalige APK mit arm64-v8a/armeabi-v7a | `/media/homemarc/app-debug-sqlcipher.apk`; `/media/homemarc/sqlcipher-report.txt` | Migration, Neustart und Backup auf SM-S948B ausstehend |
| Aktuelle Kryptographie-Härtung | **41/41 Tests**; Debug und Release mit R8 erfolgreich | `/media/homemarc/app-debug-security-hardening.apk`; `/media/homemarc/security-hardening-report.txt` | SM-S948B ausstehend |
| LiteRT-LM/ABI und Release | LiteRT-LM 0.21.0; **41/41 Tests**; Debug, Release/R8 und signiertes AAB erfolgreich | `/media/homemarc/app-debug-security-hardening.apk`; `/media/homemarc/app-release-security-hardening.apk`; `/media/homemarc/app-release-security-hardening.aab` | SM-S948B: LiteRT-Laufzeit und Modell-Inference noch zu testen |
| Version 4.2 | **104/104 Tests**; Debug, Release/R8 und signiertes AAB erfolgreich | `/media/homemarc/app-debug-4.2.apk`; `/media/homemarc/app-release-4.2.apk`; `/media/homemarc/app-release-4.2.aab` | SM-S948B: Serienbrief, KI-Aktionen, Transkript, Quittungen und Missing-Key-Verhalten zu testen |
| Version 4.1 | **79/79 Tests**; Debug, Release/R8 und signiertes AAB erfolgreich | `/media/homemarc/app-debug-4.1.apk`; `/media/homemarc/app-release-4.1.apk`; `/media/homemarc/app-release-4.1.aab` | SM-S948B: neue Gesten, Widget, PDF-Vorschau, Duplikate und Antwortverbot-Schalter zu testen |
| Version 4.0 | **69/69 Tests**; Debug, Release/R8 und signiertes AAB erfolgreich | `/media/homemarc/app-debug-4.0.apk`; `/media/homemarc/app-release-4.0.apk`; `/media/homemarc/app-release-4.0.aab` | SM-S948B: EAS-Konto, Versand/Empfang, MIME-Anhänge und Ping-Direct-Push zu testen |
| Version 3.13 | **69/69 Tests**; Debug, Release/R8 und signiertes AAB erfolgreich | `/media/homemarc/app-debug-3.13.apk`; `/media/homemarc/app-release-3.13.apk`; `/media/homemarc/app-release-3.13.aab` | SM-S948B: S/MIME-Import/Versand/Empfang, OpenPGP-Anhänge und „Nur signieren“ zu testen |

Historischer Release-Stand: Release 3.11 (`versionCode 104`, Commit `e6e20f7`) wurde bereits abgeschlossen und gepusht. Die seit diesem Commit hinzugekommenen Security-/KI-/UI-Änderungen sind in diesem Commit vorbereitet.

### Aktuelle Artefakt-Prüfsummen

Die aktuellen Hashes stehen in `cybersecurity-artifacts.md`.

## 6. Aktuelle Verifikation

Folgende Befehle wurden erfolgreich ausgeführt:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease
./gradlew :app:assembleDebug :app:assembleRelease --rerun-tasks
./gradlew :ai:dependencies --configuration debugRuntimeClasspath
git diff --check
```

Ergebnis:

- **104 Tests, 104 erfolgreich, 0 Fehler, 0 übersprungen.**
- LiteRT-LM **0.21.0**; Dependency-Tree bestätigt `litert-gpu` und `litert-ynnpack` **2.5.0**. ML Kit GenAI Prompt bleibt `1.0.0-beta5`.
- Debug- und Release-APK enthalten native Libraries nur unter `lib/arm64-v8a`; **kein `armeabi-v7a`**.
- Der vollständige 4.2-Build mit Tests, Debug-APK, Release-APK und AAB war erfolgreich. Das aktuelle Log ist `/media/homemarc/release-build-4.2.log`.
- Debug-APK, Release-APK und signiertes Release-AAB wurden erstellt; Google Play ist auf **versionCode 109**.
- Neue Tests: `BackupCryptoTest`, `TlsSecurityTest`, `HttpTransportTest` (wiederholte nicht-framing-relevante Header und doppelte `Content-Length`); `OpenPgpKeyServiceTest` enthält zusätzlich einen Signatur-Roundtrip.
- `ComposeEmailScreen` und Route `COMPOSE` sind unverändert.
- Room DB-Version ist **39** durch die approved Quittungs-/Transkript-Migration 38→39; App-Version ist **4.2/109**.
- Testdateien und Testergebnisse wurden nach `/media/homemarc` kopiert.

Wichtige neue Testdateien:

- `app/src/test/java/com/mailchat/util/BackupCryptoTest.kt`
- `app/src/test/java/com/mailchat/network/TlsSecurityTest.kt`
- `app/src/test/java/com/mailchat/OpenPgpKeyServiceTest.kt`
- `app/src/test/java/com/mailchat/SmimeServiceTest.kt`
- `app/src/test/java/com/mailchat/EncryptionHelperTest.kt`
- `app/src/test/java/com/mailchat/LucideIconsTest.kt`
- `app/src/test/java/com/mailchat/SignatureStatusTest.kt`
- `app/src/test/java/com/mailchat/ChatBubbleColorsTest.kt`
- `app/src/test/java/com/mailchat/WidgetColorsTest.kt`
- `app/src/test/java/com/mailchat/SmimeTrustServiceTest.kt`
- `app/src/test/java/com/mailchat/HttpTransportTest.kt`

## 7. Offene Punkte und Restrisiken

1. **Gerätetest ausstehend:** Die aktuelle APK und die SQLCipher-/Security-APKs müssen auf dem **SM-S948B** geprüft werden. Unit-Tests und Builds ersetzen diese Abnahme nicht.
2. **OpenPGP-Interoperabilität:** RSA-3072 bleibt bewusst erhalten. Ed25519/RFC 9580 und Post-Quantum-Verfahren sind nicht umgestellt.
3. **Security-Crypto-API:** `EncryptedSharedPreferences` und `MasterKey` sind in Version 1.1.0 als deprecated markiert. Die Nutzung bleibt aus Migrationskompatibilität erhalten; Deprecation-Warnungen bleiben bestehen.
4. **SQLCipher-Backup-Portabilität:** Verschlüsselte Backups benötigen denselben Gerätschlüssel. Ein fremder Schlüssel wird abgelehnt, ohne die aktuelle Datenbank zu ersetzen. Eine separate sichere Schlüsselexport-/Restore-Lösung für andere Geräte ist nicht implementiert.
5. **HTTPS-Pinning:** Certificate-Pinning ist nicht implementiert; System-Trust und Hostname-Prüfung bleiben die Basis.
6. **ZIP-Format:** Die WinZip-AES-Kompatibilität und das formatspezifische Passwort-KDF bleiben bestehen; das Passwort ist jetzt obligatorisch, das KDF wurde nicht durch das Backup-KDF ersetzt.
7. **API-Kompatibilität:** Der Device-Credential-Fallback für API 26/27 und die auf neueren APIs deprecated `createConfirmDeviceCredentialIntent`-Methode benötigen einen Gerätetest.
8. **Keine Penetrationstests:** Die Dokumentation beschreibt statische Code-Prüfungen, Unit-Tests und Builds, keine vollständige Penetrationstest-Abnahme.
9. **64-bit-/LiteRT-Kompatibilität:** 32-Bit-ARM wird nicht mehr unterstützt. LiteRT-LM 0.21.0 verwendet Java-25-Classfiles; der aktuelle AGP/D8-Build ist erfolgreich, die LiteRT-Laufzeit einschließlich GPU/NPU muss aber noch auf dem SM-S948B geprüft werden.
10. **S/MIME-Vertragsmodell und Migration:** PKIX-Kettenprüfung, Signing Time/RFC 3161 sowie HTTPS-CRL/OCSP werden umgesetzt. Plain-HTTP-Revocation-Endpunkte werden nicht unsicher abgerufen; bei fehlenden oder nicht erreichbaren Prüfungen bleibt der Status `VERIFIED`. Der alte EncryptedSharedPreferences-Leser bleibt ausschließlich für die einmalige Migration vorhanden. Geräte-/Interoperabilitätstests und Penetrationstests stehen noch aus.

## 8. Empfohlene Gerätetests auf SM-S948B

- Bestehende Plaintext-Room-DB beim ersten Start mit der neuen APK migrieren; Konten, Chats, Nachrichten und Entwürfe nach Neustart prüfen.
- LiteRT-LM 0.21.0 auf dem SM-S948B: Modelldownload, CPU/GPU/NPU-Auswahl, Inference und Fallback bei nicht unterstütztem Accelerator prüfen; die APK enthält nur 64-bit-ARM-Native-Libraries.
- Visitenkarte per Kamera/Galerie scannen, erkannte Felder prüfen und Kontakt inklusive Foto importieren.
- Umfrage und Termin-Umfrage an eine neue, noch nicht im Chat vorhandene Adresse weiterleiten – sowohl aus dem Auswahlmenü als auch aus der Detail-E-Mail-Ansicht; danach Chat, lokale Nachricht und Poll-Eintrag prüfen und den Ablauf ohne SQLite-Foreign-Key-Fehler bestätigen.
- SQLCipher-Backup exportieren und auf demselben Gerät importieren; Backup mit fremdem Schlüssel muss abgelehnt werden.
- Altes Backup mit 100.000er-KDF und neues Backup mit 600.000er-KDF importieren.
- IMAP/SMTP-Verbindungen mit gültigem und ungültigem Zertifikat testen; Cleartext muss abgelehnt werden.
- EAS mit einem eigenen Exchange-Server und Testkonto einrichten; HTTPS-only Basic Auth, E-Mail-Versand/Empfang, MIME-Anhänge und Ping-Direct-Push prüfen; kein IMAP-Fallback verwenden.
- PDF-AES-256-Export und ZIP mit Passwort erstellen/öffnen; ZIP ohne Passwort darf nicht mehr erzeugt werden.
- OpenPGP-Senden, Signaturverifizierung, Gruppen mit fehlendem Empfänger-Schlüssel, QuickReply und Auto-Reply testen; Anhänge einschließlich gleicher Dateinamen auf `.gpg`-Verschlüsselung prüfen.
- S/MIME: PKCS#12 für das sendende Konto und X.509 für den Empfänger importieren; S/MIME senden und auf einem zweiten Client/Text und Anhänge entschlüsselt sowie Signatur prüfen; eingehende S/MIME-Nachricht in JAEC öffnen.
- „Nur signieren“ mit und ohne Anhang testen: Text und Anhänge müssen unverschlüsselt bleiben; bei fehlendem Schlüssel oder Signaturfehler darf nichts versendet werden.
- In „Verschlüsselungsfähige Adressen & Verifizieren“ für jeden bekannten Schlüssel den Button „Verifizieren“ und die Bestätigung des vollständigen Fingerprints prüfen.
- API-26/27-Gerät, falls verfügbar, für den Device-Credential-Fallback testen.

## 9. Commit-Checkliste

- [x] `git diff --check` ohne Fehler
- [x] Interaktives 10-Tage-XY-Diagramm mit Parameter-Auswahl/Abwahl und gleichzeitiger Mehrfachanzeige umgesetzt
- [x] Vollständige Unit-Test-Suite: 104/104 erfolgreich
- [x] `HttpTransportTest`: 6/6 erfolgreich, inklusive HTTP-Header-Regressionstests
- [x] „Verifizieren“-Button pro gespeichertem OpenPGP-Schlüssel und umbenannter Einstellungsabschnitt umgesetzt
- [x] `assembleDebug` erfolgreich
- [x] `assembleRelease` mit R8 erfolgreich
- [x] `bundleRelease` und Signierung des Release-AAB erfolgreich
- [x] Vollständiger 4.2-Build mit Tests, Debug-/Release-APK und AAB erfolgreich
- [x] LiteRT-LM 0.21.0 und LiteRT 2.5.0 im Dependency-Tree bestätigt
- [x] APK-Inspektion: nur `arm64-v8a`, kein `armeabi-v7a`
- [x] DB-Version 39 durch Quittungs-/Transkript-Migration 38→39; App-Version/Google Play auf 4.2/109 gesetzt
- [x] S/MIME-Roundtrip, MIME-Anhang, SMTP-Content-Type und Signaturvertrauen durch 4 neue Tests abgesichert
- [x] PKIX-Kettenprüfung, CA-/Pin-Handling sowie Signing-Time-/RFC-3161-/CRL-/OCSP-Logik ergänzt; 4 Trust-Tests erfolgreich
- [x] Secret-Speicher auf direkte Android-Keystore-AES-GCM umgestellt; Migration und Backup-Ausschlüsse ergänzt
- [x] OpenPGP- und Sign-only-Vorbereitung in `EncryptionHelper` refaktorisiert
- [x] Gemeinsame `OutgoingMessage`-/`prepare`-Pipeline für alle Versandpfade; Einstellungen in `EncryptionSettings.kt` kapselt; 2 Regressionstests erfolgreich
- [x] OpenPGP-Anhangsverschlüsselung zentralisiert; Kollision gleicher Dateinamen behoben
- [x] „Nur signieren“ ohne Verschlüsselungs-Fallback und mit unverschlüsselten Anhängen fail-closed umgesetzt
- [x] `ComposeEmailScreen` und Route `COMPOSE` unverändert
- [x] Versionshistorie, zweisprachige `cybersecurity.md`, `FEATURES.md`/`FEATURES_DE.md`, `version.md`, `PLAY_STORE.md` sowie Help-Texte und Help-Icons für 4.2 aktualisiert
- [x] Abschlussberichte und Testartefakte nach `/media/homemarc` kopiert
- [ ] Gerätetest auf SM-S948B durchführen
- [ ] Offene Restrisiken im Review bestätigen

## 10. Zentrale Quelldateien und Berichte

### Quelldateien

- `app/build.gradle.kts`
- `ai/build.gradle.kts`
- `app/src/main/java/com/mailchat/data/database/SqlCipherDatabase.kt`
- `app/src/main/java/com/mailchat/data/database/MailchatDatabase.kt`
- `app/src/main/java/com/mailchat/util/BackupCrypto.kt`
- `app/src/main/java/com/mailchat/util/ConfigBackupUtils.kt`
- `app/src/main/java/com/mailchat/util/Secrets.kt`
- `app/src/main/java/com/mailchat/util/DeviceLock.kt`
- `app/src/main/java/com/mailchat/util/PdfExportHelper.kt`
- `app/src/main/java/com/mailchat/util/ZipSecurity.kt`
- `app/src/main/java/com/mailchat/util/InternalIntents.kt`
- `app/src/main/java/com/mailchat/network/TlsSecurity.kt`
- `app/src/main/java/com/mailchat/network/ImapService.kt`
- `app/src/main/java/com/mailchat/network/SmtpService.kt`
- `app/src/main/java/com/mailchat/network/eas/EasClient.kt`
- `app/src/main/java/com/mailchat/network/eas/EasMailService.kt`
- `app/src/main/java/com/mailchat/network/eas/EasService.kt`
- `app/src/main/java/com/mailchat/network/eas/Wbxml.kt`
- `app/src/main/java/com/mailchat/crypto/EncryptionHelper.kt`
- `app/src/main/java/com/mailchat/crypto/OutgoingMessage.kt`
- `app/src/main/java/com/mailchat/crypto/OpenPgpKeyService.kt`
- `app/src/main/java/com/mailchat/crypto/SmimeKeyService.kt`
- `app/src/main/java/com/mailchat/crypto/SmimeService.kt`
- `app/src/main/java/com/mailchat/crypto/SmimeTrustService.kt`
- `app/src/main/java/com/mailchat/util/LegacySecretsMigration.kt`
- `app/src/main/java/com/mailchat/network/MimeMessageFactory.kt`
- `app/src/main/java/com/mailchat/crypto/CryptoService.kt`
- `app/src/main/java/com/mailchat/crypto/MailChatX25519Provider.kt`
- `app/src/main/java/com/mailchat/ui/screen/HelpScreen.kt`
- `app/src/main/java/com/mailchat/ui/screen/SettingsScreen.kt`
- `app/src/main/java/com/mailchat/ui/screen/CybersecurityScreen.kt`
- `app/src/main/java/com/mailchat/data/repository/UsageStatsLoader.kt`
- `app/src/main/java/com/mailchat/ui/screen/UsageStatsScreen.kt`
- `app/src/main/java/com/mailchat/ui/screen/UsageXyChart.kt`
- `app/src/main/java/com/mailchat/data/dao/MessageDao.kt`
- `app/src/main/java/com/mailchat/ui/screen/EncryptionSettings.kt`
- `app/src/main/java/com/mailchat/ui/component/LucideIcons.kt`
- `app/src/main/java/com/mailchat/ui/component/LucideIcon.kt`
- `app/src/main/java/com/mailchat/ui/component/SignatureStatus.kt`
- `app/src/main/java/com/mailchat/ui/component/ChatTextStyle.kt`
- `app/src/main/java/com/mailchat/ui/theme/ChatBubbleColors.kt`
- `app/src/main/java/com/mailchat/ui/screen/ChatAppearanceSettings.kt`
- `app/src/main/java/com/mailchat/ui/screen/WidgetColorSettings.kt`
- `app/src/main/java/com/mailchat/widget/WidgetColors.kt`
- `app/src/main/java/com/mailchat/widget/WidgetColorResources.kt`
- `LICENSES/LUCIDE.txt`
- `cybersecurity-artifacts.md`
- `app/src/main/java/com/mailchat/ui/component/SecureConnectionDialog.kt`
- `ai/src/main/java/com/mailchat/ai/AiLogger.kt`
- `ai/src/main/java/com/mailchat/ai/NetworkSecurity.kt`
- `ai/src/main/java/com/mailchat/ai/HttpTransport.kt`

### Externe Abschlussberichte

- `/media/homemarc/security-4-5-6-report.txt`
- `/media/homemarc/security-7-8-9-report.txt`
- `/media/homemarc/x25519-fix-report.txt`
- `/media/homemarc/sqlcipher-report.txt`
- `/media/homemarc/security-hardening-report.txt`
- `/media/homemarc/litert-abi-build.log`
- `/media/homemarc/eas-final-build-4.0.log`
- `/media/homemarc/test-results-4.0/`
- `/media/homemarc/smime-final-build-3.13.log`
- `/media/homemarc/smime-tests-3.13.xml`
- `/media/homemarc/smime-trust-tests-3.13.xml`
- `/media/homemarc/encryption-helper-tests-3.13.xml`
- `/media/homemarc/lucircle-tests-3.13.xml`
- `/media/homemarc/signature-status-tests-3.13.xml`
- `/media/homemarc/chat-bubble-colors-tests-3.13.xml`
- `/media/homemarc/widget-color-tests-3.13.xml`
- `/media/homemarc/xy-chart-final-build-3.13.log`
- `/media/homemarc/encrypted-answers-final-build-3.13.log`
- `/media/homemarc/test-results-3.13/`
## Version 4.3 (02.01.2027)

Seit Version 4.2 wurden folgende Änderungen umgesetzt:

- **Checklisten und Umfragen:** Checklisten-E-Mails mit Punkten, Kommentaren und Protokoll pro Punkt, ein-/ausklappbaren Bereichen, allgemeinen Anhängen und Abschluss bei erledigten Punkten. Umfragen können Zwischenergebnisse an Empfänger senden, ohne geschlossen zu werden; Bilder und PDFs werden als Mosaik dargestellt.
- **Appearance und Editor:** Hintergrund-/Textfarbe per Palette mit HSV-Feinjustierung sowie frei wählbare Schriftgröße für Umfragen, Termine und Listen. Neue Options- und Listenpunkt-Felder erhalten automatisch Fokus.
- **Recyceln und externe Antworten:** Alte E-Mails, Umfragen, Termine und Listen können als Vorlage ohne alte Antworten wiederverwendet werden. Externe Streichlisten werden auch ohne Marker sowie mit HTML, CSS und Unicode-Durchstreichung erkannt.
- **KI, Serienbrief und Assistent:** KI-Antwort mit Länge, getrennter Ansprache und Ton; zusätzliche Serienbrief-Empfänger und Assistenten-Filter.
- **Sicherheit und Dokumentation:** Anhangsdateien, FileProvider und Backup wurden korrigiert; Room-Migration 39→40. Datenschutzerklärung, Disclaimer und Open-Source-Lizenzen wurden geprüft; seit 4.2 wurden keine neuen Abhängigkeiten hinzugefügt.

Verifikation: 130/130 Unit-Tests, Debug-APK, Release-APK und signiertes AAB erfolgreich; App/Google Play 4.3/110. Artefakte: `/media/homemarc/app-debug-4.3.apk`, `/media/homemarc/app-release-4.3.apk`, `/media/homemarc/app-release-4.3.aab`. Gerätetests und Live-API-/EAS-Interoperabilität bleiben ausstehend.

## Version 4.2 (01.01.2027)

Seit Version 4.1 wurden folgende Änderungen umgesetzt:

- **Serienbrief:** eigene gesendete Nachricht pro Chat/Gruppe mit Vorlagen, HTML-Editor, Anhängen und Zielchat-Konto; `$...`-Platzhalter sind klickbar und werden direkt an der Cursorposition eingefügt. Formatierungsleiste mit KI-Antwort, Grammatik, Audioaufzeichnung und KI-Betreff.
- **KI-Antwort:** Ton-Auswahl und Annehmen-Fenster vor der Übernahme; formell `$NACHNAME` des Empfängers, persönlich `$VORNAME`, Signatur mit den Namen des Absenderkontos. Doppelte Gruß-/Signatur- und Platzhalterzeilen werden bereinigt.
- **Sprachnachrichten und Quittungen:** On-Device-/API-Transkript mit zitiertem Text und pinkem Mikrofon-Tag ohne zusätzliche KI-Zusammenfassung; Lesebestätigungen und Room-Migration 38→39.
- **Sicherheit und UI:** Missing-Key-Regel auf Klartext ohne Warnung bei fehlendem Schlüssel umgestellt; bei vorhandenem Schlüssel und tatsächlichem Verschlüsselungsfehler Bestätigung. Detailtabelle, Robotersymbol, Signatur-Badge, Compose-Layout und Countdown korrigiert.
- **Dokumentation und Datenschutz:** Versionshistorie, zweisprachige Cybersecurity-/Feature-Dokumentation, Play-Store-Texte sowie Help-Texte/Icons ergänzt. Datenschutzerklärung, Disclaimer und Open-Source-Lizenzen geprüft; ML-Kit-GenAI-Pakete korrekt als ML Kit Terms of Service ausgewiesen.

Verifikation: 104/104 Unit-Tests, Debug-APK, Release-APK und signiertes AAB erfolgreich; App/Google Play 4.2/109. Gerätetests auf SM-S948B und Live-API-/EAS-Interoperabilität bleiben ausstehend.

## Version 4.1 (30.12.2026)

Seit Version 4.0 wurden folgende Änderungen umgesetzt:

- **Chat, Namen und Navigation:** Favoriten-/Wichtig-Leisten mit konsistenten Kontaktnamen und vertikalem Auspinnen; exakte Duplikate werden mit Zähler gruppiert, ohne Datenbankdaten zu löschen. In der Detail-E-Mail öffnen Links→Rechts ältere und Rechts→Links neuere Nachrichten.
- **Widget, PDF und Editor:** scrollbares Widget mit Offen/Erledigt-Modus und Nachrichtenklicks; lokale PDF-Vorschau der ersten Seite; HTML-Vorlagen mit Rechtschreibprüfung, Grammatik, KI-Überarbeitung und Übersetzung.
- **Zuverlässigkeit und Datenschutz:** Umfrage-/Terminantworten und Abschluss-E-Mails mit Antwortendaten korrigiert; fehlgeschlagene Anhangsabfragen werden persistent übersprungen. Log ist markier-/kopierbar, der Empfänger-Dialog bietet den Antwortverbot-Schalter. Datenschutzerklärung, Disclaimer und Open-Source-Lizenzen wurden geprüft; die App bleibt GPLv3 Open Source, ohne neue externe Datenströme durch die lokalen 4.1-Funktionen.

Verifikation: 79/79 Unit-Tests, Debug-APK, Release-APK und signiertes AAB erfolgreich; App/Google Play 4.1/108. Gerätetests auf SM-S948B und Live-EAS-Interoperabilität bleiben ausstehend.

## Version 4.0 (28.12.2026)

Seit der letzten Version 3.13 wurden folgende Änderungen umgesetzt:

- **Exchange ActiveSync (optional):** Eigene Exchange Server über HTTPS mit Basic Auth; E-Mail-Versand/Empfang, MIME-Anhänge und Direct Push über EAS `Ping`. Der IMAP/SMTP- und IMAP-IDLE-Pfad bleibt unverändert; Room-Migration 37→38.
- **S/MIME-Business-Verschlüsselung:** PKCS#12-/X.509-Import, Signatur und AES-256-CMS für das vollständige MIME-Paket einschließlich Anhängen; PKIX-/CA-, Signing-Time-/RFC-3161- und HTTPS-Revocation-Prüfung.
- **OpenPGP:** Anhänge werden standardmäßig verschlüsselt; vollständige öffentliche Schlüsselringe einschließlich Verschlüsselungs-Subkeys werden importiert und vorhandene Einträge können repariert werden.
- **Gemeinsame Versandpipeline:** Antworten, Weiterleitungen, QuickReply, Auto-Reply sowie Umfrage-, Termin- und Bewertungsantworten verwenden `OutgoingMessage` und `EncryptionHelper.prepare`; Compose-Statusfehler werden zusätzlich protokolliert.
- **Weiterleitung und Newsletter:** Die Detail-Weiterleitung verwendet den ausdrücklich gewählten Empfänger. Nur bei ausdrücklicher Weiterleitung ohne Public Key für keinen Empfänger ist Klartext inklusive Anhängen zulässig; bei vorhandenem Schlüssel bleibt ein Fehler eine Warnung. `mailto:`-Newsletter-Abbestellung wird direkt mit dem aktuellen Konto gesendet, `https:` öffnet den Browser.
- **Nutzungsstatistik und Dokumentation:** Zehn-Tage-Statistik mit interaktivem XY-Diagramm und kontextbezogener Hilfe; lokalisierte Cybersicherheits- und Feature-HTML mit GitHub-Primärquelle und Offline-Fallback.
- **UI und Einstellungen:** Monochrome Lucide-Icons, Chat-/Widget-Farbauswahl, einklappbare eigene Wörter sowie erweiterte Hilfe und Hilfe-Symbole für EAS, Weiterleitung und Abbestellung.

Verifikation: 69/69 Unit-Tests, Debug-APK, Release-APK und signiertes AAB erfolgreich; App/Google Play 4.0/107. Gerätetest auf SM-S948B und Live-EAS-Interoperabilität sind weiterhin ausstehend.

## Version 3.13 (24.12.2026)

Seit dem letzten GitHub-Commit `0ac8f43` wurden folgende sicherheitsrelevante Änderungen umgesetzt:

- **OpenPGP-Keystore-Passwort:** `AndroidKeyStore` erfordert `KeyGenParameterSpec`; das bisherige `kg.init(256)` warf eine Exception. Der AES-256/GCM-Schlüssel wird jetzt mit Alias erzeugt und persistiert. Die Passwort-Migration ist nicht-destruktiv; legacy `plain:`-Passwörter bleiben lesbar.
- **Recovery bei Passwortfehlern:** Falls ein gespeichertes Passwort durch die alte Migration entfernt wurde, kann der private Schlüssel exportiert, gelöscht und mit dem ursprünglichen Passwort erneut importiert werden.
- **Verifizierte Kontakte:** Der Chat-Header zeigt „Verifizierter Kontakt“. Gültige Signatur-Badges in eingehenden Blasen und der Detailansicht werden nach der Verifizierung auf `TRUSTED` hochgestuft, aber nur für Nachrichten der aktuellen Schlüsselgeneration.
- **S/MIME-Business-Verschlüsselung:** PKCS#12-/X.509-Import pro Konto und für Empfänger; Signatur plus AES-256-CMS für das komplette MIME-Paket einschließlich Anhängen; Entschlüsselung und Signaturprüfung beim Empfang. Private Schlüssel werden nur über `Secrets`/Android Keystore gespeichert.
- **OpenPGP-Anhänge:** Zentralisiert für alle Empfänger und mit Kollisionsschutz bei gleichen Dateinamen. **„Nur signieren“ bleibt ausdrücklich unverschlüsselt**, einschließlich Anhängen; Signaturfehler oder fehlender Schlüssel brechen den Versand ab.
- **Verschlüsselte Antworten und Bewertungen:** Umfrage- und Terminantworten werden nach OpenPGP-/S/MIME-Entschlüsselung auch aus dem Gesendet-Ordner registriert; Eigenstimmen bleiben im ursprünglichen Chat. Bewertungen nutzen dieselbe Verschlüsselungspipeline und echte Gruppenempfänger.
- **OpenPGP-Schlüsselimport:** Beim Import wird jetzt der vollständige öffentliche Schlüsselring einschließlich aller Verschlüsselungs-Subkeys gespeichert. Bereits importierte Einträge werden beim Lesen aus dem Geheimschlüsselring repariert; dadurch scheitert der Versand nicht mehr an einem fehlenden Verschlüsselungs-Schlüssel.
- **Weitere Änderungen:** Tastatur-Fokus in den Einstellungen, KI-Modell laden, Hindi/Arabisch, „Zitat“ als einmalige Fünferzeilen-Aktion, HTML-Signatur-Editor und alphabetische KI-Sprachen.

Verifikation: 69/69 Unit-Tests, Debug-APK, Release-APK und signiertes AAB erfolgreich; Room DB ist Version 38; App/Google Play 3.13/106. Gerätetest auf SM-S948B ausstehend.

## 11. Testinventar (104 Tests)

Aktueller Report: **104 Tests, 0 Fehler, 0 Errors, 0 Skips**.

- `com.mailchat.AppLoggerTest` (2): `sensitive values are redacted without losing log lines`; `control characters are removed from a log line`
- `com.mailchat.AssistantQueryTest` (7): `no intent for normal content question`; `default window is about 90 days`; `yesterday window is one day back`; `time window with explicit number`; `extract keywords removes stopwords and keeps content words`; `time window last week is about 7 days back`; `spam intent detected in german question`
- `com.mailchat.CidImageParsingTest` (1): `parse email and verify cid image extraction plus replacement`
- `com.mailchat.EmailAuthTest` (3): `legacy compact results are not treated as verified`; `message supplied authentication headers are not trusted`; `only explicit server status can be verified`
- `com.mailchat.EncryptionHelperTest` (6): `forceUnencryptedPreservesCompleteMessage`; `legacyWrapperDoesNotReportPlaintextSubjectAsEncrypted`; `legacyWrapperForceUnencryptedPreservesRatingHeaders`; `missingRecipientKeyUsesPlaintextWithoutWarning`; `missingRecipientKeyUsesPlaintextByDefault`; `explicitForwardWithoutRecipientKeySendsPlaintextWithAttachments`
- `com.mailchat.NewsletterUnsubscribeTest` (3): `parsesMailtoWithDefaultSubject`; `decodesSubjectAndBodyFromMailtoQuery`; `rejectsOtherSchemesMultipleRecipientsAndInjectedSubject`
- `com.mailchat.WbxmlTest` (3): `textAndPageSwitchRoundTrip`; `opaqueMimeDataRoundTrip`; `leavesExposesApplicationDataFields`
- `com.mailchat.EasClientTest` (4): `syncBootstrapsAndParsesAddedMessage`; `sendMailWrapsMimeAsOpaqueData`; `fetchItemParsesMimeBodyAndAttachmentMetadata`; `pingReturnsChangedFolder`
- `com.mailchat.LucideIconsTest` (1): `allLucideVectorsAreValidAndConsistent`
- `com.mailchat.SignatureStatusTest` (1): `signatureUpgradeIsFailClosed`
- `com.mailchat.ChatBubbleColorsTest` (1): `defaultKeepsThemeAndPresetsProvideBothModes`
- `com.mailchat.ChatPinningTest` (4): swipe cycle, legacy flag normalization, stable pinned order and limits
- `com.mailchat.PollProcessorTest` (3): early poll answers, quoted appointment answers and quoted numeric answers without a local poll
- `com.mailchat.MessageGroupingTest` (4): message-ID grouping, blank-ID content/timestamp matching, separation of different messages and pending-send separation
- `com.mailchat.WidgetColorsTest` (1): `everyWidgetColorHasAllTransparencyResources`
- `com.mailchat.HttpTransportTest` (6): `invalid content length is rejected`; `duplicate content length is rejected`; `local http transport reads content length response`; `public http is rejected before opening a connection`; `local http transport accepts repeated non framing headers`; `local http transport decodes chunked response`
- `com.mailchat.NetworkSecurityTest` (4): `unsafe url components are rejected`; `local http requires the explicit switch`; `endpoint validation rejects insecure stored values`; `https is allowed and public http is never allowed`
- `com.mailchat.OpenPgpCryptoTest` (1): `openpgp round trip generate encrypt decrypt`
- `com.mailchat.OpenPgpKeyServiceTest` (7): `encrypt and decrypt file round trip preserves content and name`; `attachments are encrypted by default with unique names`; `wrong passphrase fails to decrypt`; `new identity signs and verifies round trip`; `generate encrypt decrypt round trip via service`; `fetch key by email from openpgp org`; `multi recipient data decrypts with a later recipient packet`
- `com.mailchat.OpenPgpPoCTest` (1): `fetch key by email from openpgp org, parse and verify fingerprint`
- `com.mailchat.OpenPgpX25519Test` (1): `encrypt to x25519 key and decrypt round trip`
- `com.mailchat.SecurityHardeningTest` (3): `fingerprint is calculated from public key`; `editor sanitizer keeps basic formatting only`; `email sanitizer removes active content`
- `com.mailchat.SmimeServiceTest` (4): `outerSmtpMessageIsPkcs7MimeAndCanBeDecrypted`; `roundTripEncryptsTextAndAttachmentAndVerifiesSignature`; `signerEmailMismatchIsInvalid`; `signatureIsVerifiedButNotTrustedWithoutStoredCertificate`
- `com.mailchat.SmimeTrustServiceTest` (4): `validCaChainIsAccepted`; `unknownCaIsRejected`; `unpinnedSelfSignedCertificateIsNotTrusted`; `selfSignedPinCanBeTrustedWithoutRevocationEndpoints`
- `com.mailchat.ZipSecurityTest` (3): `backup entries are allowlisted`; `archive filenames cannot contain paths`; `zip slip and prefix siblings are rejected`
- `com.mailchat.network.TlsSecurityTest` (1): `protocolsAreModernAndNeverEmpty`
- `com.mailchat.util.BackupCryptoTest` (3): `legacyFormatRemainsReadable`; `truncatedHeaderIsRejected`; `currentFormatRoundTripAndWrongPassword`

### Neue Tests seit Version 4.1

- `com.mailchat.AiMessageProcessorTest` (3): KI-Verarbeitung und Kurztext-/Langtextregeln
- `com.mailchat.AiReplyFormatterTest` (5): SUBJECT/BODY-Parsing, formell/persönlich, Absender-Signatur und Bereinigung doppelter Platzhalterzeilen
- `com.mailchat.EmailStatusTextTest` (6): Status-Vorschauen und zitierte Transkripte
- `com.mailchat.MailMergeUtilsTest` (4): Empfängerauflösung für Einzelchats, Gruppen und leere Teilnehmer
- `com.mailchat.ReadReceiptTest` (4): Quittungs-Header, Status und Verarbeitung

</de-DE>
<en-GB>
# Cybersecurity – JAEC-Mail-App

**Date:** 2 January 2027
**Repository:** `/home/marc/mailchat`  
**App version:** 4.3 (`versionCode 110`, Google Play 110)
**Room database:** version 40
**License:** GPL v3  
**Git baseline:** see `cybersecurity-artifacts.md`.

> This document records code reviews, implementations and build/test reports. It does not replace penetration testing or on-device acceptance testing.

## 1. Management summary

The app has been hardened in several phases covering cryptography, transport security, storage protection, intent/file security, logging and abuse by external components.

Current state:

- Room database encrypted with **SQLCipher 4.22.0**; existing data is migrated using `sqlcipher_export`.
- OpenPGP with BouncyCastle 1.87; X25519/X448 support and a complete BouncyCastle provider for `AESWrap`.
- S/MIME with BouncyCastle 1.87: PKCS#12/X.509 import, signatures and AES-256-CMS for the complete MIME entity; PKIX chain validation, signing time/RFC 3161 and HTTPS CRL/OCSP for `TRUSTED`.
- Legacy `MAILCHAT_ENC` sending removed; legacy decryption remains available for existing messages.
- New messages use the selected OpenPGP or S/MIME method and keys/certificates **for every recipient**. OpenPGP attachments are encrypted by default. **Missing keys/certificates result in plaintext without an additional unencrypted warning.** If a key/certificate exists but encryption actually fails, a confirmation dialog appears before an unencrypted retry.
- Send, reply, forward, QuickReply and auto-reply flows share `OutgoingMessage` and `EncryptionHelper.prepare`; subject, attachments, headers and SMTP format are handled as one prepared message. Settings are encapsulated in `EncryptionSettings.kt` for method selection, S/MIME certificates and behavior.
- Settings → Encryption provides two independently expandable menus for OpenPGP and S/MIME. Both key stores remain available; only the active sending method is marked with ✓.
- General → Custom words: The long word list is collapsed by default; the title, word count and arrow toggle it, while adding words remains directly available.
- UI: A consistent monochrome Lucide icon set with 115 vectors (v0.263.0) for navigation, settings and actions; emoji/Material icons and colored icon tints replaced with theme colors.
- Verification: Stored public keys are used directly; verified addresses are marked in the overview. Signature badges are shortened to “Signature”/“Verify” with a warning shield.
- Settings → General: independent overview/chat sorting, separate incoming/outgoing bubble colors, chat font and app-private background photo selection.
- Settings → Home-screen widget: color selection for the background and readable text colors, including every transparency step; all widget instances are refreshed.
- Info → Cybersecurity: between Help and Privacy Policy; separate German and English HTML documents under `/de/` and `/en/`; the WebView selects the app language; localized HTML is included by Gradle as an offline fallback.
- Info → GitHub JAEC - Feature List: before Usage statistics; also separate German and English HTML documents with automatic language selection and offline fallback.
- Compose status errors: Every JAEC error displayed as a compose status message is also written to the app log.
- Exchange ActiveSync (EAS) as an optional account type for own Exchange servers: Basic Auth only over HTTPS, email send/receive and direct push via EAS `Ping`; the existing IMAP/SMTP path remains unchanged. Room migration 37→38.
- Detail-email forwarding: The recipient explicitly chosen in the forward dialog is passed directly to SMTP. Missing keys/certificates result in plaintext without an additional warning; a present key with an actual encryption failure requires confirmation.
- Newsletter unsubscribe: A `mailto:` entry from `List-Unsubscribe` is sent directly with the current account, without compose and without encryption; `https:` entries continue to open the browser.
- Info → Usage statistics: per-account analysis for the last 10 calendar days with account usage, storage, spam/phishing/ads/newsletter counts and received/sent emails.
- Info → Usage statistics: interactive ten-day XY chart with independently selectable parameter chips and simultaneous display of multiple series; storage values are shown as separate toggleable bars because bytes and message counts use different units.
- Info → Usage statistics: a ? icon in the app bar opens a contextual, bilingual help text for using the chart.
- Info → Usage statistics and Cybersecurity: dedicated full-page screens; Cybersecurity uses a scrollable HTML WebView like the imprint and privacy policy.
- Versioned AES-256-GCM backups using PBKDF2-HMAC-SHA256 with **600,000 iterations**; legacy formats remain readable.
- IMAP/SMTP with JavaMail hostname verification, TLS 1.2 minimum and socket fallback disabled.
- PDF with AES-256/R6; ZIP archives require an AES-256 password.
- Legacy PIN hashes migrated to PBKDF2 with 600,000 iterations; API 26/27 app locking uses Device Credential.
- LiteRT-LM **0.21.0** with LiteRT-GPU/YNNPACK **2.5.0**; only **arm64-v8a** is supported and 32-bit ARM has been removed.
- Business-card scanning with contact import; poll/appointment forwarding also in the detail email view and to new addresses without a foreign-key error.
- OpenAI HTTP responses with repeated non-framing headers are accepted; duplicate framing headers remain rejected.
- Every known OpenPGP key has a **Verify** button in Settings; the section is named **“Encryption-capable addresses & Verify”**.
- **Mail merge:** separate sent message per chat/group with templates, HTML editor, attachments, sent copies and placeholders inserted directly at the editor cursor; formatting toolbar with AI reply, grammar, audio and AI subject.
- **AI reply:** tone selection and acceptance preview; formal `$NACHNAME`, personal `$VORNAME`, sender-account signature names; duplicate greeting/signature/placeholder lines are cleaned up.
- **Voice messages and receipts:** on-device/API transcription with quoted text and pink microphone tag without an additional AI summary; read receipts and Room database version 39.
- Current verification: **104/104 unit tests passed**; debug APK, release APK and signed release AAB built successfully.

## 2. Review areas and security principles

| Area | Attack surface reviewed | Principle |
|---|---|---|
| Cryptography | Databases, backups, OpenPGP, S/MIME, legacy mail, PDF, ZIP, PIN | Modern algorithms, authenticated encryption, protected key storage, legacy imports without plaintext fallback |
| Transport | IMAP, SMTP, autoconfig, AI endpoints | TLS/HTTPS, hostname verification, no silent cleartext fallbacks |
| Storage | Room, preferences, Keystore, backups | App-private storage, Keystore protection, backup exclusions, controlled migration |
| Intents and files | External intents, drafts, shares, ZIP, FileProvider | Installation token, allowlists, canonical paths, size limits, no draft injection |
| Logging and automation | AI, IMAP, backup and auto-reply logs | Redaction, no raw content, no-reply/phishing protection, no plaintext location |
| Key confidentiality | OpenPGP/S/MIME identities, passphrases, PIN | Keystore-backed storage, fingerprint/certificate verification, no automatic keyserver replacement |

## 3. Audit and implementation matrix

| Phase / area | Finding or review | Implementation | Verification / status |
|---|---|---|---|
| Business cards and contact import | Contact data and photo had to be created completely and safely | Camera/gallery scan, review detected fields, create contact with photo in the app or system Contacts app; account-setup fix | Older business-card APK tested; current APK requires separate testing |
| Security 1–3 | Keyserver and HTML/key trust | No automatic keyserver key replacement; fingerprint confirmation; fail-closed HTML sanitizing; Keystore/backup protection | Implemented and historically tested |
| OpenPGP fingerprint verification | Stored keys had no direct verification entry in Settings | Section renamed to “Encryption-capable addresses & Verify”; a Verify button per known key opens the dialog with the contact address preselected | 41/41 tests; debug/release successful; full fingerprint confirmation remains mandatory |
| Security 4 – Auth headers | `Authentication-Results` and `Received-SPF` were not suitable as proof of trust | Headers are treated as unverified, including old compact DB values; only an explicitly server-verified status produces a positive badge | `EmailAuthTest` passed |
| Security 5 – Network | Cleartext and insecure endpoints | HTTPS by default; public HTTP rejected even with the switch; local HTTP exception only after explicit opt-in and validated local transport; redirects not followed | `NetworkSecurityTest`, `HttpTransportTest` passed |
| OpenAI/HTTP response headers | The local HTTP parser rejected every duplicate header, including valid repeated `Set-Cookie` and other non-framing headers | Store response headers as lists; accept repeated non-framing headers; strictly reject duplicate `Content-Length`/`Transfer-Encoding` | `HttpTransportTest`: 6/6 passed; 41/41 tests overall |
| Security 6 – Contact photos | Email addresses and paths in file access | Strict email validation, SHA-256 filenames, canonical path checks and migration of valid old names | `SecurityHardeningTest` passed |
| Security 7 – Intents/drafts | External intents could trigger chat-specific drafts/navigation | Random per-installation token; external `ACTION_SEND` opens only an empty compose flow; `file://` and path-like share names rejected; SMTP CRLF protection | `ZipSecurityTest` and security tests passed |
| Security 8 – ZIP/FileProvider | Zip Slip, zip bombs, unknown entries and global FileProvider roots | Relative entries, canonical paths, allowlist, entry/total size limits; restore only `config.json`, `mailchat_database`, `attachments`, `compose_attachments`; concrete FileProvider roots | `ZipSecurityTest` passed |
| Security 9 – Logs/auto-reply | Sensitive login content and unsafe auto-reply | Redact addresses, secrets, coordinates, paths/URIs, filenames, content/message IDs; remove control characters; clean old logs; no-reply/phishing protection; location only with a verified key and no plaintext fallback | `AppLoggerTest` passed |
| X25519 provider | `NoSuchAlgorithmException: AESWrap` during OpenPGP roundtrip | `MailChatX25519Provider` copies the complete BouncyCastle service set, including aliases/attributes and `Cipher.AESWrap`; ROM workaround remains | `OpenPgpX25519Test` passed; then 34/34 tests |
| SQLCipher | Room database was not encrypted | SQLCipher 4.22.0 through `SupportOpenHelperFactory`; random 256-bit key in Keystore-backed preferences; migration with `sqlcipher_export`; WAL checkpoint and atomic replacement | 34/34 tests; debug/release build successful |
| LiteRT-LM/ABI | LiteRT-LM was pinned to 0.19.1; 32-bit ARM remained in the ABI filter | LiteRT-LM 0.21.0 with LiteRT-GPU/YNNPACK 2.5.0; ABI filter only `arm64-v8a`; ML Kit GenAI Prompt remains `1.0.0-beta5` | 41/41 tests; debug/release/R8 and rerun builds successful; no D8/Kotlin metadata warnings; APKs without `armeabi-v7a` |
| Poll/appointment forwarding | New destinations used a synthetic chat with `id = 0`; `messages.chatId` violated the foreign key to `chats.id` (SQLite 787). The detail email view did not offer poll forwarding. | Normalize the destination, reuse an existing chat/alias or create a real Room chat before storing poll/message; fix in `createPoll` and `createAppointment`; shared flow also in the detail view edit menu | 41/41 tests; debug/release/AAB successful; SM-S948B test pending |
| TLS hardening | JavaMail does not verify hostnames by default; socket fallback possible | `checkserveridentity=true`; TLS 1.2 minimum, TLS 1.3 only with a supported `SSLContext`; IMAP/SMTP socket fallback disabled | `TlsSecurityTest` passed; device connections still require testing |
| Backup KDF | 100,000 PBKDF2 iterations and no format header | `BackupCrypto`: versioned magic-header format, AES-256-GCM, 600,000 iterations; legacy 100,000-iteration formats remain importable; streaming and GCM tag verification | `BackupCryptoTest`: current format, legacy, wrong password, truncated header |
| PDF/ZIP | PDF AES-128; ZIP optionally unencrypted | PDF `ENCRYPTION_AES_256_V3`; ZIP AES-256 with a password of at least 12 characters; plaintext branch removed | Debug/release/AAB successful; PDF/ZIP device test pending |
| OpenPGP/sending | Outdated RSA tags, legacy fallback, incomplete group encryption, subject fallback | New identities use `RSA_GENERAL`; legacy sending removed; missing recipient keys/certificates send plaintext without a warning; a present key with an actual failure requires confirmation; attachments encrypted by default | OpenPGP encryption, X25519 and signature roundtrips passed; same-name attachment test passed |
| S/MIME/business | Previously OpenPGP only; attachments had to remain in the same protected package | PKCS#12/X.509 import, private keys only in encrypted app storage; SHA-256 signature and AES-256-CMS for the complete MIME entity; recipient certificates and signature trust; “sign only” remains explicitly unencrypted and aborts on errors | `SmimeServiceTest`: 4/4 roundtrip, MIME, SMTP and signature tests; `SmimeTrustServiceTest`: 4/4 PKIX/pin tests passed |
| PIN/app lock | Single SHA-256 for PIN; API 26/27 no-op | PBKDF2-HMAC-SHA256 with 600,000 iterations and Keystore recovery; API 26/27 Device Credential dialog through `ActivityResultRegistry` | Compilation successful; API 26/27 device test pending |

## 4. Current cryptographic inventory

| Mechanism | Use | Current state / note |
|---|---|---|
| SQLCipher 4.22.0 | Room database | AES-256-CFB/HMAC with SQLCipher 4 defaults; random 256-bit key; migration and key verification on restore |
| OpenPGP / BouncyCastle 1.87 | Messages, attachments, signatures | New identities RSA-3072 with `RSA_GENERAL`; AES-256; SHA-256 signatures; X25519/X448 receive support; existing keys remain readable; attachments encrypted by default |
| S/MIME / BouncyCastle 1.87 | Business messages with attachments | PKCS#12/X.509 import; SHA-256 signature; AES-256-CMS `application/pkcs7-mime`; private keys only through `Secrets`/Android Keystore; subject remains readable |
| Legacy `MAILCHAT_ENC` / RSA-PEM | Existing messages only | **Decryption only**; no new sends |
| Backup `.enc` | Configuration/database backups | AES-256-GCM, PBKDF2-HMAC-SHA256 600,000 iterations; legacy 100,000-iteration import; GCM authentication |
| App secrets | Preferences, passphrases, database keys | Direct Android Keystore AES-256-GCM storage with a fresh IV; legacy EncryptedSharedPreferences values only through an isolated, non-destructive migration bridge |
| PDF | Exported PDFs | OpenPDF `ENCRYPTION_AES_256_V3` (AES-256/R6); unencrypted variant remains explicitly selectable |
| ZIP | Compressed attachments | zip4j AES-256; password at least 12 characters; unencrypted archive variant removed |
| IMAP/SMTP | Mail transport | JavaMail hostname verification, TLS 1.2 minimum, TLS 1.3 when supported, no socket fallback |
| Exchange ActiveSync | Optional email transport and direct push | HTTPS-only Basic Auth; WBXML provisioning, FolderSync, Sync, ItemOperations, SendMail and Ping; no full folder synchronization |
| HTTPS AI/autoconfig | API and autoconfig endpoints | `HttpsURLConnection`, system trust, cleartext disabled by default; local HTTP exception only when validated |
| HTTP response parser | Local HTTP interfaces | Repeated non-framing headers allowed; duplicate `Content-Length`/`Transfer-Encoding` rejected |
| Legacy PIN | PIN verification | PBKDF2-HMAC-SHA256 600,000 iterations; old hashes migrated only after Keystore recovery |
| App lock | Biometrics/Device Credential | BiometricPrompt from API 28; API 26/27 Device Credential activity |
| Contact photo filenames | Local photo storage | SHA-256 instead of email address in filename; canonical path checks |

**Note:** Post-quantum cryptography is not implemented. RSA-3072 remains for OpenPGP interoperability; a separate RFC 9580 Ed25519 migration is not part of this release.

## 5. Completion reports and artifacts

| Phase | Unit tests / build | APK/AAB and report | Device test |
|---|---|---|---|
| Security 4–6 | 29 tests: 28 passed, 1 known X25519 failure at that time; `assembleDebug` successful | `/media/homemarc/app-debug-security-4-5-6.apk`; `/media/homemarc/security-4-5-6-report.txt` | SM-S948B pending |
| Security 7–9 | Initially 33/34; after provider fix 34/34; `assembleDebug` successful | `/media/homemarc/app-debug-security-7-8-9.apk`; `/media/homemarc/security-7-8-9-report.txt` | SM-S948B pending |
| X25519 fix | 34/34 tests; `assembleDebug` successful | `/media/homemarc/app-debug-x25519-fix.apk`; `/media/homemarc/x25519-fix-report.txt` | Current APK on SM-S948B pending |
| SQLCipher | 34/34 tests; debug and release successful; then APK with arm64-v8a/armeabi-v7a | `/media/homemarc/app-debug-sqlcipher.apk`; `/media/homemarc/sqlcipher-report.txt` | Migration, restart and backup on SM-S948B pending |
| Current cryptography hardening | **41/41 tests**; debug and release with R8 successful | `/media/homemarc/app-debug-security-hardening.apk`; `/media/homemarc/security-hardening-report.txt` | SM-S948B pending |
| LiteRT-LM/ABI and release | LiteRT-LM 0.21.0; **41/41 tests**; debug, release/R8 and signed AAB successful | `/media/homemarc/app-debug-security-hardening.apk`; `/media/homemarc/app-release-security-hardening.apk`; `/media/homemarc/app-release-security-hardening.aab` | SM-S948B: LiteRT runtime and model inference still to test |
| Version 4.2 | **104/104 tests**; debug, release/R8 and signed AAB successful | `/media/homemarc/app-debug-4.2.apk`; `/media/homemarc/app-release-4.2.apk`; `/media/homemarc/app-release-4.2.aab` | SM-S948B: mail merge, AI actions, transcription, receipts and missing-key behavior to test |
| Version 4.1 | **79/79 tests**; debug, release/R8 and signed AAB successful | `/media/homemarc/app-debug-4.1.apk`; `/media/homemarc/app-release-4.1.apk`; `/media/homemarc/app-release-4.1.aab` | SM-S948B: new gestures, widget, PDF preview, duplicate grouping and reply-prohibition switch to test |
| Version 4.0 | **69/69 tests**; debug, release/R8 and signed AAB successful | `/media/homemarc/app-debug-4.0.apk`; `/media/homemarc/app-release-4.0.apk`; `/media/homemarc/app-release-4.0.aab` | SM-S948B: EAS account, send/receive, MIME attachments and Ping direct push to test |
| Version 3.13 | **69/69 tests**; debug, release/R8 and signed AAB successful | `/media/homemarc/app-debug-3.13.apk`; `/media/homemarc/app-release-3.13.apk`; `/media/homemarc/app-release-3.13.aab` | SM-S948B: S/MIME import/send/receive, OpenPGP attachments and “sign only” to test |

Historical release: release 3.11 (`versionCode 104`, commit `e6e20f7`) was already completed and pushed. The Security/KI/UI changes made since that commit are prepared for this commit.

### Current artifact checksums

The current hashes are in `cybersecurity-artifacts.md`.

## 6. Current verification

The following commands completed successfully:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease :app:bundleRelease
./gradlew :app:assembleDebug :app:assembleRelease --rerun-tasks
./gradlew :ai:dependencies --configuration debugRuntimeClasspath
git diff --check
```

Result:

- **104 tests, 104 passed, 0 failures, 0 skipped.**
- LiteRT-LM **0.21.0**; dependency tree confirms `litert-gpu` and `litert-ynnpack` **2.5.0**. ML Kit GenAI Prompt remains `1.0.0-beta5`.
- Debug and release APKs contain native libraries only under `lib/arm64-v8a`; **no `armeabi-v7a`**.
- The complete 4.2 build with tests, debug APK, release APK and AAB succeeded. The current log is `/media/homemarc/release-build-4.2.log`.
- Debug APK, release APK and signed release AAB were built; Google Play is at **versionCode 109**.
- New tests since 4.1: `AiMessageProcessorTest`, `AiReplyFormatterTest`, `EmailStatusTextTest`, `MailMergeUtilsTest` and `ReadReceiptTest`; `EncryptionHelperTest` and `MessageGroupingTest` were extended for the new missing-key and pending-send rules.
- `ComposeEmailScreen` and route `COMPOSE` are unchanged.
- Room DB version is **39** through the approved receipt/transcript migration 38→39; app version is **4.2/109**.
- Test files and results were copied to `/media/homemarc`.

Important new test files:

- `app/src/test/java/com/mailchat/util/BackupCryptoTest.kt`
- `app/src/test/java/com/mailchat/network/TlsSecurityTest.kt`
- `app/src/test/java/com/mailchat/OpenPgpKeyServiceTest.kt`
- `app/src/test/java/com/mailchat/SmimeServiceTest.kt`
- `app/src/test/java/com/mailchat/EncryptionHelperTest.kt`
- `app/src/test/java/com/mailchat/LucideIconsTest.kt`
- `app/src/test/java/com/mailchat/SignatureStatusTest.kt`
- `app/src/test/java/com/mailchat/ChatBubbleColorsTest.kt`
- `app/src/test/java/com/mailchat/WidgetColorsTest.kt`
- `app/src/test/java/com/mailchat/SmimeTrustServiceTest.kt`
- `app/src/test/java/com/mailchat/HttpTransportTest.kt`

## 7. Open points and residual risks

1. **Device testing pending:** The current APK and SQLCipher/security APKs must be tested on the **SM-S948B**. Unit tests and builds do not replace this acceptance.
2. **OpenPGP interoperability:** RSA-3072 remains intentionally. Ed25519/RFC 9580 and post-quantum algorithms have not been migrated.
3. **Security Crypto API:** `EncryptedSharedPreferences` and `MasterKey` are marked deprecated in version 1.1.0. Their use remains for migration compatibility; deprecation warnings remain.
4. **SQLCipher backup portability:** Encrypted backups require the same device key. A foreign key is rejected without replacing the current database. A separate secure key export/restore solution for other devices is not implemented.
5. **HTTPS pinning:** Certificate pinning is not implemented; system trust and hostname verification remain the basis.
6. **ZIP format:** WinZip AES compatibility and the format-specific password KDF remain; the password is now mandatory and was not replaced by the backup KDF.
7. **API compatibility:** The API 26/27 Device Credential fallback and the deprecated `createConfirmDeviceCredentialIntent` method require a device test.
8. **No penetration tests:** This document describes static code reviews, unit tests and builds, not a complete penetration-test acceptance.
9. **64-bit/LiteRT compatibility:** 32-bit ARM is no longer supported. LiteRT-LM 0.21.0 uses Java 25 class files; the current AGP/D8 build succeeds, but LiteRT runtime including GPU/NPU still needs testing on the SM-S948B.
10. **S/MIME trust model and migration:** PKIX chain validation, signing time/RFC 3161 and HTTPS CRL/OCSP are implemented. Plain-HTTP revocation endpoints are not fetched insecurely; missing or unreachable checks remain `VERIFIED`. The legacy EncryptedSharedPreferences reader remains only for one-time migration. Device/interoperability tests and penetration tests remain pending.

## 8. Recommended device tests on SM-S948B

- Migrate an existing plaintext Room DB on first start with the new APK; check accounts, chats, messages and drafts after restart.
- LiteRT-LM 0.21.0 on SM-S948B: model download, CPU/GPU/NPU selection, inference and fallback with an unsupported accelerator; the APK contains only 64-bit ARM native libraries.
- Scan a business card using camera/gallery, review detected fields and import a contact including photo.
- Forward a poll and appointment poll to a new address not yet in a chat – from both the selection menu and the detail email view; then check chat, local message and poll entry and confirm the flow has no SQLite foreign-key error.
- Export a SQLCipher backup and import it on the same device; a backup with a foreign key must be rejected.
- Import an old backup with 100,000-iteration KDF and a new backup with 600,000-iteration KDF.
- Test IMAP/SMTP connections with valid and invalid certificates; cleartext must be rejected.
- Set up EAS with your own Exchange Server and a test account; verify HTTPS-only Basic Auth, email send/receive, MIME attachments and Ping direct push, with no IMAP fallback.
- Create/open PDF AES-256 export and password-protected ZIP; ZIP without a password must no longer be creatable.
- Test OpenPGP sending, signature verification, groups with a missing recipient key, QuickReply and auto-reply; check `.gpg` encryption for attachments, including identical filenames.
- S/MIME: import PKCS#12 for the sending account and X.509 for the recipient; send S/MIME and decrypt text/attachments with a second client and verify the signature; open an incoming S/MIME message in JAEC.
- Test “sign only” with and without an attachment: text and attachments must remain unencrypted; a missing key or signing failure must prevent sending.
- In “Encryption-capable addresses & Verify”, test the Verify button for every known key and confirmation of the full fingerprint.
- If available, test the API 26/27 device for the Device Credential fallback.

## 9. Commit checklist

- [x] `git diff --check` without errors
- [x] Interactive ten-day XY chart with parameter selection/deselection and simultaneous multiple-series display implemented
- [x] Full unit-test suite: 104/104 passed
- [x] `HttpTransportTest`: 6/6 passed, including HTTP header regression tests
- [x] Verify button per stored OpenPGP key and renamed Settings section implemented
- [x] `assembleDebug` successful
- [x] `assembleRelease` with R8 successful
- [x] `bundleRelease` and release AAB signing successful
- [x] Complete 4.2 build with tests, debug/release APK and AAB successful
- [x] LiteRT-LM 0.21.0 and LiteRT 2.5.0 confirmed in the dependency tree
- [x] APK inspection: only `arm64-v8a`, no `armeabi-v7a`
- [x] DB version 39 through receipt/transcript migration 38→39; app/Google Play version set to 4.2/109
- [x] S/MIME roundtrip, MIME attachment, SMTP content type and signature trust covered by 4 new tests
- [x] PKIX chain validation, CA/pin handling and signing-time/RFC 3161/CRL/OCSP logic added; 4 trust tests passed
- [x] Secret storage migrated to direct Android Keystore AES-GCM; migration and backup exclusions added
- [x] OpenPGP and sign-only preparation refactored into `EncryptionHelper`
- [x] Shared `OutgoingMessage`/`prepare` pipeline for all send paths; settings encapsulated in `EncryptionSettings.kt`; 2 regression tests passed
- [x] OpenPGP attachment encryption centralized; same-name collision fixed
- [x] “Sign only” implemented fail-closed without encryption fallback and with unencrypted attachments
- [x] `ComposeEmailScreen` and route `COMPOSE` unchanged
- [x] Version history, bilingual `cybersecurity.md`, `FEATURES.md`/`FEATURES_DE.md`, `version.md`, `PLAY_STORE.md` and help texts/icons updated for 4.2
- [x] Completion reports and test artifacts copied to `/media/homemarc`
- [ ] Perform device test on SM-S948B
- [ ] Confirm residual risks in review

## 10. Key source files and reports

### Source files

- `app/build.gradle.kts`
- `ai/build.gradle.kts`
- `app/src/main/java/com/mailchat/data/database/SqlCipherDatabase.kt`
- `app/src/main/java/com/mailchat/data/database/MailchatDatabase.kt`
- `app/src/main/java/com/mailchat/util/BackupCrypto.kt`
- `app/src/main/java/com/mailchat/util/ConfigBackupUtils.kt`
- `app/src/main/java/com/mailchat/util/Secrets.kt`
- `app/src/main/java/com/mailchat/util/DeviceLock.kt`
- `app/src/main/java/com/mailchat/util/PdfExportHelper.kt`
- `app/src/main/java/com/mailchat/util/ZipSecurity.kt`
- `app/src/main/java/com/mailchat/util/InternalIntents.kt`
- `app/src/main/java/com/mailchat/network/TlsSecurity.kt`
- `app/src/main/java/com/mailchat/network/ImapService.kt`
- `app/src/main/java/com/mailchat/network/SmtpService.kt`
- `app/src/main/java/com/mailchat/network/eas/EasClient.kt`
- `app/src/main/java/com/mailchat/network/eas/EasMailService.kt`
- `app/src/main/java/com/mailchat/network/eas/EasService.kt`
- `app/src/main/java/com/mailchat/network/eas/Wbxml.kt`
- `app/src/main/java/com/mailchat/crypto/EncryptionHelper.kt`
- `app/src/main/java/com/mailchat/crypto/OutgoingMessage.kt`
- `app/src/main/java/com/mailchat/crypto/OpenPgpKeyService.kt`
- `app/src/main/java/com/mailchat/crypto/SmimeKeyService.kt`
- `app/src/main/java/com/mailchat/crypto/SmimeService.kt`
- `app/src/main/java/com/mailchat/crypto/SmimeTrustService.kt`
- `app/src/main/java/com/mailchat/util/LegacySecretsMigration.kt`
- `app/src/main/java/com/mailchat/network/MimeMessageFactory.kt`
- `app/src/main/java/com/mailchat/crypto/CryptoService.kt`
- `app/src/main/java/com/mailchat/crypto/MailChatX25519Provider.kt`
- `app/src/main/java/com/mailchat/ui/screen/HelpScreen.kt`
- `app/src/main/java/com/mailchat/ui/screen/SettingsScreen.kt`
- `app/src/main/java/com/mailchat/ui/screen/CybersecurityScreen.kt`
- `app/src/main/java/com/mailchat/data/repository/UsageStatsLoader.kt`
- `app/src/main/java/com/mailchat/ui/screen/UsageStatsScreen.kt`
- `app/src/main/java/com/mailchat/ui/screen/UsageXyChart.kt`
- `app/src/main/java/com/mailchat/data/dao/MessageDao.kt`
- `app/src/main/java/com/mailchat/ui/screen/EncryptionSettings.kt`
- `app/src/main/java/com/mailchat/ui/component/LucideIcons.kt`
- `app/src/main/java/com/mailchat/ui/component/LucideIcon.kt`
- `app/src/main/java/com/mailchat/ui/component/SignatureStatus.kt`
- `app/src/main/java/com/mailchat/ui/component/ChatTextStyle.kt`
- `app/src/main/java/com/mailchat/ui/theme/ChatBubbleColors.kt`
- `app/src/main/java/com/mailchat/ui/screen/ChatAppearanceSettings.kt`
- `app/src/main/java/com/mailchat/ui/screen/WidgetColorSettings.kt`
- `app/src/main/java/com/mailchat/widget/WidgetColors.kt`
- `app/src/main/java/com/mailchat/widget/WidgetColorResources.kt`
- `LICENSES/LUCIDE.txt`
- `cybersecurity-artifacts.md`
- `app/src/main/java/com/mailchat/ui/component/SecureConnectionDialog.kt`
- `ai/src/main/java/com/mailchat/ai/AiLogger.kt`
- `ai/src/main/java/com/mailchat/ai/NetworkSecurity.kt`
- `ai/src/main/java/com/mailchat/ai/HttpTransport.kt`

### External completion reports

- `/media/homemarc/security-4-5-6-report.txt`
- `/media/homemarc/security-7-8-9-report.txt`
- `/media/homemarc/x25519-fix-report.txt`
- `/media/homemarc/sqlcipher-report.txt`
- `/media/homemarc/security-hardening-report.txt`
- `/media/homemarc/litert-abi-build.log`
- `/media/homemarc/eas-final-build-4.0.log`
- `/media/homemarc/test-results-4.0/`
- `/media/homemarc/smime-final-build-3.13.log`
- `/media/homemarc/smime-tests-3.13.xml`
- `/media/homemarc/smime-trust-tests-3.13.xml`
- `/media/homemarc/encryption-helper-tests-3.13.xml`
- `/media/homemarc/lucircle-tests-3.13.xml`
- `/media/homemarc/signature-status-tests-3.13.xml`
- `/media/homemarc/chat-bubble-colors-tests-3.13.xml`
- `/media/homemarc/widget-color-tests-3.13.xml`
- `/media/homemarc/xy-chart-final-build-3.13.log`
- `/media/homemarc/encrypted-answers-final-build-3.13.log`
- `/media/homemarc/test-results-3.13/`
## Version 4.3 (2 January 2027)

Changes since version 4.2:

- **Checklists and polls:** checklist emails with items, per-item comments and audit logs, collapsible sections, general attachments and completion when all items are done. Poll interim results can be sent to recipients without closing the poll; images and PDFs are shown as a mosaic.
- **Appearance and editor:** background/text colors via a palette with HSV fine adjustment and freely selectable font size for polls, appointments and lists. New option and list-item fields automatically receive focus.
- **Recycle and external answers:** old emails, polls, appointments and lists can be reused as templates without old answers. External strikethrough lists are recognized even without markers and with HTML, CSS or Unicode formatting.
- **AI, mail merge and assistant:** AI reply length, separate address and tone; additional mail-merge recipients and assistant filters.
- **Security and documentation:** attachment paths, FileProvider and backup were corrected; Room migration 39→40. Privacy policy, disclaimer and open-source licenses were reviewed; no new dependencies were added since 4.2.

Verification: 130/130 unit tests, debug APK, release APK and signed AAB successful; app/Google Play 4.3/110. Artifacts: `/media/homemarc/app-debug-4.3.apk`, `/media/homemarc/app-release-4.3.apk`, `/media/homemarc/app-release-4.3.aab`. Device tests and live API/EAS interoperability remain pending.

## Version 4.2 (1 January 2027)

Changes since version 4.1:

- **Mail merge:** a separate sent message per chat/group with templates, HTML editor, attachments and the chat's own account; `$...` placeholders are clickable and inserted directly at the editor cursor. Formatting toolbar with AI reply, grammar, audio recording and AI subject.
- **AI reply:** tone selection and an acceptance dialog before applying the text; formal replies use the recipient's `$NACHNAME`, personal replies `$VORNAME`, and signatures use the sender account names. Duplicate greeting/signature/placeholder lines are cleaned up.
- **Voice messages and receipts:** on-device/API transcription with quoted text and pink microphone tag without an additional AI summary; read receipts and Room migration 38→39.
- **Security and UI:** missing keys/certificates now send plaintext without a warning; a present key with an actual encryption failure still requires confirmation. Details table, AI robot icon, signature badge, compose layout and delayed-send countdown were corrected.
- **Documentation and privacy:** version history, bilingual cybersecurity/feature documentation, Play Store texts and help texts/icons were updated. Privacy policy, disclaimer and open-source licenses were reviewed; ML Kit GenAI packages are correctly listed under ML Kit Terms of Service.

Verification: 104/104 unit tests, debug APK, release APK and signed AAB successful; app/Google Play 4.2/109. Device tests on SM-S948B and live API/EAS interoperability remain pending.

## Version 4.1 (30 December 2026)

Since version 4.0, the following changes were implemented:

- **Chat, names and navigation:** favorite/important rows with consistent contact names and vertical unpinning; exact duplicates are grouped with a count without deleting database rows. In the full email view, left-to-right opens older mail and right-to-left newer mail.
- **Widget, PDF and editor:** scrollable widget with open/done modes and message clicks; local first-page PDF preview; HTML templates with spell check, grammar, AI revision and translation.
- **Reliability and privacy:** poll/appointment answers and closing emails now retain respondent data; failed attachment lookups are skipped persistently. Logs are selectable/copyable and the recipient dialog includes the reply-prohibition switch. Privacy policy, disclaimer and open-source licenses were reviewed; the app remains GPLv3 open source, with no new external data flows from the local 4.1 features.

Verification: 79/79 unit tests, debug APK, release APK and signed AAB successful; app/Google Play 4.1/108. Device tests on SM-S948B and live EAS interoperability remain pending.

## Version 4.0 (28 December 2026)

Since the previous version 3.13, the following changes were implemented:

- **Optional Exchange ActiveSync:** Own Exchange Servers over HTTPS with Basic Auth; email send/receive, MIME attachments and direct push through EAS `Ping`. The IMAP/SMTP and IMAP IDLE paths remain unchanged; Room migration 37→38.
- **S/MIME business encryption:** PKCS#12/X.509 import, signatures and AES-256-CMS for the complete MIME entity including attachments; PKIX/CA, signing-time/RFC 3161 and HTTPS revocation checks.
- **OpenPGP:** Attachments are encrypted by default; complete public key rings including encryption subkeys are imported, and existing entries can be repaired.
- **Shared sending pipeline:** Replies, forwards, QuickReply, auto-reply and poll/appointment/rating responses use `OutgoingMessage` and `EncryptionHelper.prepare`; compose status errors are also logged.
- **Forwarding and newsletter:** Detail forwarding uses the explicitly selected recipient. Plaintext including attachments is allowed only for an explicit forward when no recipient has a public key; with a key, encryption failures remain warnings. `mailto:` newsletter unsubscribe is sent directly with the current account, while `https:` opens the browser.
- **Usage statistics and documentation:** Ten-day statistics with an interactive XY chart and contextual help; localized cybersecurity and feature HTML with GitHub as the primary source and offline fallback.
- **UI and settings:** Monochrome Lucide icons, chat/widget color selection, collapsible custom words, and expanded help/help icons for EAS, forwarding and unsubscribe.

Verification: 69/69 unit tests, debug APK, release APK and signed AAB successful; app/Google Play 4.0/107. Device testing on SM-S948B and live EAS interoperability remain pending.

## Version 3.13 (24 December 2026)

Since the last GitHub commit `0ac8f43`, the following security-relevant changes were implemented:

- **OpenPGP Keystore passphrase:** `AndroidKeyStore` requires `KeyGenParameterSpec`; the previous `kg.init(256)` threw an exception. The AES-256/GCM key is now generated with an alias and persisted. Passphrase migration is non-destructive; legacy `plain:` passphrases remain readable.
- **Recovery after passphrase errors:** If a stored passphrase was removed by the old migration, the private key can be exported, deleted and re-imported with the original passphrase.
- **Verified contacts:** The chat header shows “Verified contact”. Valid signature badges in incoming bubbles and the detail view are upgraded to `TRUSTED` after verification, but only for messages from the current key generation.
- **S/MIME business encryption:** PKCS#12/X.509 import per account and for recipients; signature plus AES-256-CMS for the complete MIME entity including attachments; decryption and signature verification on receipt. Private keys are stored only through `Secrets`/Android Keystore.
- **OpenPGP attachments:** Centralized for all recipients with collision protection for identical filenames. **“Sign only” remains explicitly unencrypted**, including attachments; signing errors or a missing key abort the send.
- **Encrypted answers and ratings:** Poll and appointment answers are registered after OpenPGP/S/MIME decryption from the Sent folder as well; creator self-votes stay in the original chat. Ratings use the same encryption pipeline and actual group recipients.
- **OpenPGP key import:** Imports now store the complete public key ring, including every encryption subkey. Existing entries are repaired from the secret key ring when read; sending no longer fails because an encryption key is missing.
- **Other changes:** Settings keyboard focus, load AI models, Hindi/Arabic, one-shot five-line “Zitat” quotes, HTML signature editor and alphabetically sorted AI languages.

Verification: 69/69 unit tests, debug APK, release APK and signed AAB successful; Room DB is version 38; app/Google Play 3.13/106. Device test on SM-S948B pending.

## 11. Test inventory (104 tests)

Current report: **104 tests, 0 failures, 0 errors, 0 skipped**.

- `com.mailchat.AppLoggerTest` (2): `sensitive values are redacted without losing log lines`; `control characters are removed from a log line`
- `com.mailchat.AssistantQueryTest` (7): `no intent for normal content question`; `default window is about 90 days`; `yesterday window is one day back`; `time window with explicit number`; `extract keywords removes stopwords and keeps content words`; `time window last week is about 7 days back`; `spam intent detected in german question`
- `com.mailchat.CidImageParsingTest` (1): `parse email and verify cid image extraction plus replacement`
- `com.mailchat.EmailAuthTest` (3): `legacy compact results are not treated as verified`; `message supplied authentication headers are not trusted`; `only explicit server status can be verified`
- `com.mailchat.EncryptionHelperTest` (6): `forceUnencryptedPreservesCompleteMessage`; `legacyWrapperDoesNotReportPlaintextSubjectAsEncrypted`; `legacyWrapperForceUnencryptedPreservesRatingHeaders`; `missingRecipientKeyUsesPlaintextWithoutWarning`; `missingRecipientKeyUsesPlaintextByDefault`; `explicitForwardWithoutRecipientKeySendsPlaintextWithAttachments`
- `com.mailchat.NewsletterUnsubscribeTest` (3): `parsesMailtoWithDefaultSubject`; `decodesSubjectAndBodyFromMailtoQuery`; `rejectsOtherSchemesMultipleRecipientsAndInjectedSubject`
- `com.mailchat.WbxmlTest` (3): `textAndPageSwitchRoundTrip`; `opaqueMimeDataRoundTrip`; `leavesExposesApplicationDataFields`
- `com.mailchat.EasClientTest` (4): `syncBootstrapsAndParsesAddedMessage`; `sendMailWrapsMimeAsOpaqueData`; `fetchItemParsesMimeBodyAndAttachmentMetadata`; `pingReturnsChangedFolder`
- `com.mailchat.LucideIconsTest` (1): `allLucideVectorsAreValidAndConsistent`
- `com.mailchat.SignatureStatusTest` (1): `signatureUpgradeIsFailClosed`
- `com.mailchat.ChatBubbleColorsTest` (1): `defaultKeepsThemeAndPresetsProvideBothModes`
- `com.mailchat.ChatPinningTest` (4): swipe cycle, legacy flag normalization, stable pinned order and limits
- `com.mailchat.PollProcessorTest` (3): early poll answers, quoted appointment answers and quoted numeric answers without a local poll
- `com.mailchat.MessageGroupingTest` (4): message-ID grouping, blank-ID content/timestamp matching, separation of different messages and pending-send separation
- `com.mailchat.WidgetColorsTest` (1): `everyWidgetColorHasAllTransparencyResources`
- `com.mailchat.HttpTransportTest` (6): `invalid content length is rejected`; `duplicate content length is rejected`; `local http transport reads content length response`; `public http is rejected before opening a connection`; `local http transport accepts repeated non framing headers`; `local http transport decodes chunked response`
- `com.mailchat.NetworkSecurityTest` (4): `unsafe url components are rejected`; `local http requires the explicit switch`; `endpoint validation rejects insecure stored values`; `https is allowed and public http is never allowed`
- `com.mailchat.OpenPgpCryptoTest` (1): `openpgp round trip generate encrypt decrypt`
- `com.mailchat.OpenPgpKeyServiceTest` (7): `encrypt and decrypt file round trip preserves content and name`; `attachments are encrypted by default with unique names`; `wrong passphrase fails to decrypt`; `new identity signs and verifies round trip`; `generate encrypt decrypt round trip via service`; `fetch key by email from openpgp org`; `multi recipient data decrypts with a later recipient packet`
- `com.mailchat.OpenPgpPoCTest` (1): `fetch key by email from openpgp org, parse and verify fingerprint`
- `com.mailchat.OpenPgpX25519Test` (1): `encrypt to x25519 key and decrypt round trip`
- `com.mailchat.SecurityHardeningTest` (3): `fingerprint is calculated from public key`; `editor sanitizer keeps basic formatting only`; `email sanitizer removes active content`
- `com.mailchat.SmimeServiceTest` (4): `outerSmtpMessageIsPkcs7MimeAndCanBeDecrypted`; `roundTripEncryptsTextAndAttachmentAndVerifiesSignature`; `signerEmailMismatchIsInvalid`; `signatureIsVerifiedButNotTrustedWithoutStoredCertificate`
- `com.mailchat.SmimeTrustServiceTest` (4): `validCaChainIsAccepted`; `unknownCaIsRejected`; `unpinnedSelfSignedCertificateIsNotTrusted`; `selfSignedPinCanBeTrustedWithoutRevocationEndpoints`
- `com.mailchat.ZipSecurityTest` (3): `backup entries are allowlisted`; `archive filenames cannot contain paths`; `zip slip and prefix siblings are rejected`
- `com.mailchat.network.TlsSecurityTest` (1): `protocolsAreModernAndNeverEmpty`
- `com.mailchat.util.BackupCryptoTest` (3): `legacyFormatRemainsReadable`; `truncatedHeaderIsRejected`; `currentFormatRoundTripAndWrongPassword`

### New tests since version 4.1

- `com.mailchat.AiMessageProcessorTest` (3): AI processing and short/long-text rules
- `com.mailchat.AiReplyFormatterTest` (5): SUBJECT/BODY parsing, formal/personal tones, sender signature and duplicate-placeholder cleanup
- `com.mailchat.EmailStatusTextTest` (6): status previews and quoted transcripts
- `com.mailchat.MailMergeUtilsTest` (4): recipient resolution for one-to-one chats, groups and empty participants
- `com.mailchat.ReadReceiptTest` (4): receipt headers, status and processing

</en-GB>
