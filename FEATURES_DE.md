# JAEC - Feature-Liste

Vollständige Funktionsübersicht nach Funktionsbereich sortiert.

**Aktuelle App-Version:** 4.3 (`versionCode 110`).

## Highlights der Version 4.3

- Checklisten als E-Mail mit Listenpunkten, Durchstreichung, Kommentaren und Protokoll pro Punkt; ein-/ausklappbare Bereiche, allgemeine Anhänge und Abschluss bei erledigten Punkten.
- Umfragen mit Zwischenergebnissen für Empfänger, ohne die Umfrage zu schließen; Bilder und PDFs als Mosaik.
- Hintergrund-/Textfarbe per Palette mit HSV-Feinjustierung und frei wählbare Schriftgröße für Umfragen, Termine und Listen.
- Recyceln alter E-Mails, Umfragen, Termine und Listen als Vorlage ohne alte Antworten; neuer Options-/Listenpunkt erhält automatisch Fokus.
- Externe Streichlisten, auch ohne Marker oder mit Unicode/HTML formatiert, werden zuverlässig zugeordnet.
- KI-Antwort mit Länge, getrennter Ansprache und Ton; zusätzliche Serienbrief-Empfänger und Assistenten-Filter.
- Room-Datenbank Version 40 und Google Play versionCode 110.

## Highlights der Version 4.2

- Serienbrief für ausgewählte Chats/Gruppen mit Vorlagen, HTML-Editor, Anhängen, gesendeten Kopien und direkt an der Cursorposition eingefügten Platzhaltern.
- Serienbrief-Formatierungsleiste mit KI-Antwort, Grammatik und Audioaufzeichnung; KI-Betreff-Vorschlag in der Betreffzeile.
- KI-Antworten mit Ton-Auswahl und Annehmen-Vorschau; formell verwendet `$NACHNAME` des Empfängers, persönlich `$VORNAME`, Signatur die Namen des Absenderkontos.
- Sprachnachrichten-Transkript on-device oder per API, zitierter Text und pinkes Mikrofon-Tag ohne zusätzliches KI-Zusammenfassen.
- Lesebestätigungen und Room-Datenbank Version 39; übersichtliche zweispaltige Detailtabelle.
- Fehlende Schlüssel/Zertifikate senden Klartext ohne Warnung; bei vorhandenem Schlüssel und tatsächlichem Verschlüsselungsfehler weiterhin Bestätigung.
- Countdown beim verzögerten Senden, Compose-Layout, Quick-Reply-Anhänge und Chat-Navigation verbessert.

## E-Mail & Synchronisation

- IMAP-E-Mail-Synchronisation (mehrere Konten)
- Hintergrund-Synchronisation (WorkManager) + Vordergrund-Synchronisation
- Konfigurierbarer Synchronisationszeitraum (Tage)
- „E-Mails erneuern“ – vollständige erneute Synchronisation aller E-Mails
- Inkrementelle Synchronisation mit UID-Verfolgung
- Synchronisation mehrerer Ordner (Inbox, Gesendet, benutzerdefinierte Ordner)
- SMTP-Versand (SSL 465, STARTTLS 587)
- Optionale Exchange-ActiveSync-(EAS)-Konten für eigene Exchange Server
- EAS Basic Auth nur über HTTPS; E-Mail-Versand/Empfang mit MIME-Anhängen (keine vollständige Ordnersynchronisation)
- EAS `Ping` für Direct Push; IMAP IDLE bleibt für IMAP/SMTP-Konten unverändert
- Automatische Erkennung von GMX/Google/anderen Providern
- Verbindungstest (IMAP + SMTP)
- Synchronisationsstatus pro Ordner
- Erneuter Abruf nach Verlängerung des Zeitraums
- Die Chat-Liste zeigt unter dem Kontaktnamen immer den neuesten Betreff (einmaliger Backfill für bestehende Chats nach dem Update)

## Chat-Oberfläche

- Chatblasen im WhatsApp-Stil
- Chatliste mit Avatar, Name, letztem Betreff und Nachrichtenvorschau
- Gruppenchats (umschaltbar, eigener Name, Umbenennen)
- Zusammengeführte Chats wieder aufteilen (eingehende Nachrichten eines Teilnehmers in einen neuen Chat verschieben)
- Zweispaltige Ansicht (Tablet)
- Dark Mode (Hell/Dunkel/Automatisch)
- 12 Kontofarben
- Kontaktfoto und Namensanzeige
- Absendername in Gruppenchats
- Ungelesen-Zähler
- Favoriten-/Wichtig-Sterne
- No-Reply-Symbol am Avatar
- Sperrsymbol für verschlüsselte Nachrichten
- Eigenes Tag-Symbol am Avatar
- Standort-Symbol (links unten) und Wetter-Symbol (rechts unten) auf dem Kontaktfoto, wenn die Auto-Reply aktiviert ist
- Wischgesten auf normalen Chat-Zeilen (rechts: Wichtig → Favorit → neutral, links: löschen); Favoriten-/Wichtig-Leisten nur vertikales Auspinnen
- Langer Druck für den Auswahlmodus
- Auswahlmodus mit Massenaktionen
- In Auswahlmodus zum Auswählen/Abwählen wischen
- „Ganze E-Mail“-Ansicht mit Roh-Headern und Spam-Klassifizierungsmenü in der oberen Leiste

## Filter & Suche

- Filter-Dropdown-Menü (von oben nach unten)
- Favoritenfilter
- Ungelesen-Filter
- Erledigt-Filter
- Offen-Filter
- Versteckt-Filter
- Phishing-Filter
- Unerwünschte-Werbung-Filter
- Newsletter-Filter
- Eigene-Tags-Filter
- Filterabzeichen mit aktiver Anzahl (einschließlich eigener Tags)
- Volltextsuche (Name, E-Mail, Text)
- Suchleiste umschaltbar

## Nachrichtenaktionen

- Antworten mit 5-Zeilen-Zitat
- Weiterleiten mit 5-Zeilen-Zitat
- Detail-Weiterleitung verwendet den ausdrücklich gewählten Empfänger; eine ausdrückliche Weiterleitung ohne Empfänger-Schlüssel darf Klartext inklusive Anhängen senden
- Newsletter-`mailto:`-Abbestellung wird direkt mit dem aktuellen Konto gesendet; `https:` öffnet den Browser
- 5-Zeilen-Auszug kopieren
- Als gelesen markieren
- Als erledigt markieren
- Als offen markieren
- Nachrichten löschen
- Spam-Kategorie festlegen (Phishing/Unerwünscht/Newsletter/Ham)
- Spam-Kategorie-Menü im Chat-Header (gesamter Verlauf) und in der Volltextansicht (einzelne Nachricht)
- Eigenes Tag festlegen
- Chat ausblenden
- No-Reply umschalten
- Chats zusammenführen
- Alle auswählen / Alle abwählen
- Auswahl umkehren
- Nur eingehende auswählen
- Nur ausgehende auswählen

## Rich-Text-Formatierung (Antworten)

- Formatierungswerkzeugleiste im Compose-Overlay (oben, zweite Reihe) mit Komprimieren-/Mikrofon-/KI-Antwort-Symbolen am Anfang
- Serienbrief-Formatierungsleiste zusätzlich mit KI-Antwort, Grammatik und Audioaufzeichnung; KI-Betreff in der Betreffzeile
- Serienbrief-Platzhalter-Chips fügen den exakten `$...`-Token direkt an der Editor-Cursorposition ein
- Fett, kursiv, unterstrichen
- Textfarben- und Hervorhebungsfarbpaletten (Hintergrund)
- Ausrichtung (links/zentriert/rechts)
- Schriftgröße (A− / A+, Browsergrößen 2–5)
- Schriftartenauswahl (Arial, Verdana, Georgia, Times New Roman, Courier New, Tahoma)
- Aufzählungs- und nummerierte Listen
- Ohne Textauswahl gilt die Formatierung für den gesamten Text
- Hervorhebungsfarbe ohne Auswahl setzt den Hintergrund des Nachrichtenfelds (nur visuell, nicht Teil des E-Mail-Inhalts)
- Das Nachrichtenfeld wächst mit dem Text (dehnbare WebView) und scrollt mit dem umgebenden Layout
- E-Mails werden als HTML mit sauberer Formatierung gesendet

## KI-Funktionen

### Provider

- **Auf dem Gerät (Standard):** Gemma-Modelle über Google LiteRT (GPU-beschleunigt). Das Modell läuft vollständig lokal – keine E-Mail-Inhalte verlassen das Telefon und nach dem einmaligen Modell-Download (0,5–3 GB) ist kein Internet nötig. Einschränkungen: Die kleinen Modelle (2–4B-Parameter) sind langsamer, weniger genau und verbrauchen mehr Akku als Cloud-Modelle.
- **OpenAI API (OpenAI-kompatibel):** Eigener Endpunkt, API-Schlüssel und Modell konfigurieren. Das liefert meist bessere Qualität und schnellere Antworten, aber E-Mail-Inhalte werden an diesen externen Server gesendet.
- Alle KI-Funktionen funktionieren mit beiden Providern – nur die Engine dahinter ändert sich.

### Funktionen

- KI-Spamerkennung (heuristisch + KI-Klassifikation)
- Phishing-Wahrscheinlichkeit (Mindestschwelle 40 %)
- KI-Zusammenfassung pro Nachricht (5 Zeilen, in deiner Sprache)
- KI-Antwort (formeller/lockerer Ton, eigener Betreff, folgt der Richtung/Absicht des bereits im Nachrichtenfeld vorhandenen Texts, z. B. bleibt eine Absage eine Absage)
- KI-Antwort-Vorschau und ausdrückliche Übernahme; formell `$NACHNAME`, persönlich `$VORNAME`, Signatur mit den Namen des Absenderkontos
- Sprachnachrichten-Transkript on-device oder per API, zitierter Text und pinkes Mikrofon-Tag; kein zusätzliches KI-Zusammenfassen
- KI-Echtnamenextraktion
- KI-Klassifikation eigener Tags (mit Absender-/Betreffkontext)
- KI-Terminerfassung
- Mit deinen Daten chaten (Assistent)
- Gemeinsame KI-Pipeline (AiMessageProcessor): Spam-Klassifikation, eigene Tags und Zusammenfassungen laufen auf allen Synchronisations-/Verarbeitungspfaden identisch (Hintergrund-Sync, Vordergrund-Sync, Chat-Detail, Stapelverarbeitung)
- KI-Stapelverarbeitung (alle oder ausgewählte Chats)
- KI-Zusammenfassen im Bearbeiten-Menü (mit Akkuwarnung)
- Konfigurierbare Kontextgröße (Standard 100.000 Tokens)
- KI ein-/ausschalten
- Grammatikprüfung, KI-Überarbeitung und Übersetzung sind im Editor und in Vorlagen verfügbar; Streaming-/Echtzeitantworten sind noch nicht verfügbar

## Sicherheit & Verschlüsselung

- OpenPGP (RFC 4880) über BouncyCastle – Standard-PGP, kompatibel mit anderen OpenPGP-Clients
- Schlüsselerzeugung (OpenPGP-Identität)
- Schlüsselaustausch per QR-Code, QR-Scan, NFC (Telefon zu Telefon) und E-Mail
- Automatische Schlüsselsuche auf keys.openpgp.org (Aktualitätsprüfung vor jedem Versand, gespeicherter Schlüssel als Fallback)
- Verifizierung per Fingerabdruck (ersetzt PIN)
- Fingerabdruck-Vergleich nebeneinander
- Kontakte-Dialog mit Verifizierungs-Schaltfläche
- PGP/MIME-Unterstützung (inline verschlüsselte Teile + .gpg-Anhänge)
- PGP/MIME-Reparatur: lädt und analysiert Nachrichten erneut, die vor der PGP/MIME-Unterstützung zwischengespeichert wurden
- Vollständiger OpenPGP-Public-Key-Ring-Import einschließlich Verschlüsselungs-Subkeys; vorhandene Einträge können repariert werden
- Legacy-Format MAILCHAT_ENC: nur Entschlüsselung für ältere App-Versionen; keine neuen Legacy-Versände
- OpenPGP-Anhänge werden standardmäßig für jeden Empfänger verschlüsselt
- S/MIME mit PKCS#12-/X.509-Import, Signaturen und AES-256-CMS für das vollständige MIME-Paket einschließlich Anhängen
- „Nur signieren" bleibt vollständig unverschlüsselt, einschließlich Anhängen, und scheitert ohne Verschlüsselungs-Fallback
- Fehlende Empfänger-Schlüssel/Zertifikate senden Klartext ohne Unverschlüsselt-Warnung; bei vorhandenem Schlüssel und tatsächlichem Verschlüsselungsfehler ist eine Bestätigung erforderlich
- Lesebestätigungen (Anfrage und automatisches Senden) mit Room-Datenbank Version 39
- Private Schlüssel und Secrets sind mit Android Keystore AES-256-GCM geschützt
- SQLCipher 4.22.0 schützt die Room-Datenbank; bestehende Datenbanken werden ohne destruktiven Datenverlust migriert
- Verschlüsseltes Konfigurations-Backup (AES-256-GCM + PBKDF2)
- Konfigurations-Export/Import mit Passwort
- Mindestpasswortlänge 12
- Phishing-Antwort-Sperre
- Bildblockierung für Spam/Phishing

## Auto-Reply („Wo bist Du?“)

- Automatische Antwort auf „wo bist du / wo bist ihr / wo seid ihr / where are you“
- Pro Kontakt, in dem Empfänger-Dialog aktiviert (Chat-Header antippen)
- Sendet den aktuellen Standort als OpenStreetMap-/Google-Maps-/Apple-Maps-Links
- Optionales Wetter für die nächsten 4 Stunden (open-meteo.com, kein API-Schlüssel)
- GPS-Fallback: Wenn keine letzte bekannte Position vorhanden ist, wird eine neue GPS-/Netzwerk-Position angefordert (bis zu etwa 20 s)
- Wird mit der ausgewählten OpenPGP- oder S/MIME-Verschlüsselung wie eine normale E-Mail gesendet, ohne stillen Klartext-Fallback – erscheint mit Sperrsymbol in deinem eigenen Chat
- Deduplizierung per Message-ID (keine doppelten Antworten bei erneutem Sync)
- Wetter-Warnungsdialog vor dem Aktivieren
- „Where are you?“-Eintrag im Compose-(+)-Menü

## Anhänge & Medien

- Anhang-Download und -Speicherung
- Inline-CID-Bildanzeige (korrigierte MIME-Typ-Behandlung)
- Lokale PDF-Vorschau der ersten Seite für nicht als Spam erkannte PDFs; Original-PDF per Tipp öffnen
- Erstes CID-Bild in der Chatblase angezeigt
- Anhang-Symbole mit Dateisuffix
- Dateigrößenanzeige
- Anhänge öffnen (Office, PDF, Bilder usw.)
- Kameraaufnahme (auf 800 px komprimiert)
- Audioaufzeichnung in normalem Compose und Serienbrief, mit On-Device-/API-Transkriptionsoptionen
- Kontakt als .vcf anhängen
- Mein Standort (OSM-/Google-/Apple-Maps-Links)
- Bildkomprimierung beim Versand
- Pinch-to-Zoom in der Detailansicht
- Externe Bilder standardmäßig blockiert (per Symbol laden)

## Einstellungen & Konfiguration

- Kontenverwaltung (hinzufügen/bearbeiten/löschen)
- IMAP-/SMTP-Serverkonfiguration
- EAS-Endpunkt und optionale Domain konfigurieren; Room-Datenbankmigration 37→38
- Synchronisationszeitraum konfigurieren
- Sprachauswahl
- Dark Mode (Hell/Dunkel/Automatisch)
- KI-Einstellungen (aktivieren, Provider, Kontextgröße)
- KI-Provider-Konfiguration (OpenAI-Endpunkt, API-Schlüssel, Modell)
- Verwaltung eigener Tags
- App-Log-Anzeige mit Textauswahl und Kopierfunktion
- Backup und Wiederherstellung
- Konfigurations-Export/Import
- Versionshistorie
- Hilfebildschirm mit neuen Abschnitten zu Serienbrief, Transkript, Lesebestätigungen und Missing-Key sowie kontextbezogenen Hilfe-Icons
- Aktive Chat-Auswahl

## UI & UX

- Material-3-Design
- Compose-UI
- Dropdown-Menüs (Filter, Bearbeiten)
- Bottom Sheets (Kontextmenü der Nachricht)
- Dialoge (Bestätigen, Warnen, Eingabe)
- Snackbar-Benachrichtigungen
- Ladeanzeigen (Sync, KI-Verarbeitung)
- Leerzustands-Meldungen
- Hilfe-Symbole (?) in wichtigen Abschnitten, einschließlich Kontoeinrichtung/EAS und Nutzungsstatistik
- Vollbild-Nutzungsstatistik mit interaktivem Zehn-Tage-XY-Diagramm; Parameter können unabhängig ein-/ausgeblendet und gleichzeitig angezeigt werden
- Separate umschaltbare Speicherbalken für Bytewerte, damit Einheiten von Nachrichtenzählern getrennt bleiben
- Kontextbezogener Hilfe-Symbol in der App-Leiste der Nutzungsstatistik
- Vollbild, scrollbare Cybersecurity-Dokumentation
- Horizontale Trennlinien in Menüs
- Filterabzeichen auf Symbol
- Drehender Aktualisieren-Button
- Haptisches Feedback

## Daten & Speicher

- Room-Datenbank (Nachrichten, Chats, Konten, Anhänge), durch SQLCipher geschützt
- Lokale Dateispeicherung (Anhänge, Bilder)
- SharedPreferences (Einstellungen, aktiver Chat)
- Verschlüsselte Backup-Dateien
- Konfigurations-Backup enthält PGP-Schlüssel und Kontakte
