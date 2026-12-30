# Rechtliche Dokumente für den Play Store

JAEC ist **Open Source unter GPLv3**. Die Lizenzübersicht liegt unter `docs/lizenzen.html` (DE) und `docs/licenses.html` (EN).

Fünf HTML-Seiten (einfaches, responsives Design, keine Abhängigkeiten), einschließlich deutscher und englischer Datenschutzfassung:

| Datei | Inhalt |
|---|---|
| `impressum.html` | Impressum (private, nicht-gewerbliche Veröffentlichung) |
| `datenschutz.html` | Datenschutzerklärung (DSGVO, auf die App zugeschnitten) |
| `../docs/privacy.html` | Englische Privacy Policy; die App-Asset-Kopie liegt unter `app/src/main/assets/legal/en/privacy.html` |
| `hinweise.html` | Hinweise & Disclaimer (KI-Funktionen, Haftung) |

## Veröffentlichen (eine öffentliche URL wird für die Play Console benötigt)

**Option A – GitHub Pages (empfohlen, kostenlos):**
1. Repo anlegen, z. B. `mailchat-legal`
2. Die HTML-Dateien hochladen
3. Settings → Pages → Branch `main` auswählen
4. URLs:
   - `https://<benutzer>.github.io/mailchat-legal/datenschutz.html`
   - `https://<benutzer>.github.io/mailchat-legal/privacy.html` (englisch; im JAEC-Repository unter `docs/privacy.html`)
   - `https://<benutzer>.github.io/mailchat-legal/impressum.html`
   - `https://<benutzer>.github.io/mailchat-legal/hinweise.html`

**Option B – beliebiger Webhosting-Anbieter:** Dateien einfach in das Web-Verzeichnis kopieren.

## In der Play Console eintragen
- **Datenschutz-URL:** `datenschutz.html` (Deutsch) und `privacy.html` (Englisch), jeweils als öffentlicher Link im Store-Listing
- **Website:** z. B. `impressum.html` oder die Hauptseite
- Impressum-Link zusätzlich in die Langbeschreibung aufnehmen (gute Praxis)

## Vor dem Hochladen prüfen
- [ ] E-Mail-Adresse in allen Rechtsdateien korrekt (`florescu@web.de`)?
- [ ] App-Name in den Titeln passt?
- [x] targetSdk auf 36 gesetzt (Android 16)
- [x] Release-Keystore erstellt und AAB gebaut (`./gradlew :app:bundleRelease`)

## WICHTIG – Signing-Daten sicher aufbewahren
- Keystore: `release/mailchat-release.keystore`
- Passwort + Alias: `signing.properties` (Projekt-Root, chmod 600)
- **Ohne Keystore + Passwort sind keine Updates im Play Store möglich!**
  Beides an einem sicheren Ort sichern (Passwort-Manager, externer Speicher).
  `signing.properties` niemals in eine Versionskontrolle einchecken.
