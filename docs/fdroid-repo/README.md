# JAEC F-Droid Repository

Dieses Verzeichnis (`docs/fdroid-repo/`) enthält das F-Droid-Repositorium für JAEC.

> **Wichtig:** GitHub Pages liefert nur den Ordner `docs/` (oder die Root) aus.
> Deshalb liegt das F-Droid-Repo **unter `docs/`** und ist so unter
> `https://okertaler.github.io/JAEC/fdroid-repo/repo.json` erreichbar.

## Struktur

```
docs/fdroid-repo/
├── repo.json                          # Repository-Index (App-Metadaten)
├── de.florescu.mailchat_95.apk        # APK-Datei (wird vom Build-Skript erstellt)
├── icon/
│   └── de.florescu.mailchat.png       # App-Icon
└── screenshots/
    └── en-US/
        └── phone/
            ├── 1.png
            ├── 2.png
            └── 3.png
```

## Build ausführen

```bash
./scripts/build-fdroid.sh
```

Das Skript:
1. Baut die Debug-APK
2. Kopiert sie in dieses Verzeichnis
3. Berechnet den SHA256-Hash
4. Aktualisiert `repo.json`

## Deployment zu GitHub Pages

### Option 1: GitHub Pages (empfohlen)

1. **GitHub Pages für das Repo aktivieren:**
   - Gehe zu https://github.com/Okertaler/JAEC/settings/pages
   - Under "Source", wähle "Deploy from a branch"
   - Branch: `main`, Ordner: **`/docs`**  ← *nicht* `/fdroid-repo` (das gibt es als Option nicht!)
   - Klicke "Save"

   > Hinweis: GitHub Pages bietet beim Branch-Deploy nur die Ordner **root** und **/docs** an.
   > Deshalb liegt das F-Droid-Repo im `docs/`-Ordner.

2. **Die Repository-URL lautet dann:**
   ```
   https://okertaler.github.io/JAEC/fdroid-repo/repo.json
   ```

3. **In F-Droid hinzufügen:**
   - F-Droid öffnen
   - Einstellungen → Repositorien
   - Auf "+" tippen
   - URL eingeben: `https://okertaler.github.io/JAEC/fdroid-repo/repo.json`
   - F-Droid fragt nach Bestätigung → bestätigen

### Option 2: Eigener Server

Falls du einen eigenen Server hast:
1. Lade das gesamte `docs/fdroid-repo/` Verzeichnis auf deinen Server hoch
2. Stelle sicher, dass `repo.json` und alle APKs über HTTPS erreichbar sind
3. Nutze die URL: `https://deine-domain.de/fdroid-repo/repo.json`

## Updates veröffentlichen

1. **Code-Änderungen machen und committen**
2. **F-Droid-Repo aktualisieren:**
   ```bash
   ./scripts/build-fdroid.sh
   git add docs/fdroid-repo/
   git commit -m "Update F-Droid repository to version X.Y"
   git push
   ```
3. **GitHub Pages aktualisiert sich automatisch** (nach ein paar Minuten)

## Icon und Screenshots

**Icon:**
- Erstelle ein `icon/de.florescu.mailchat.png` (512x512 PNG)
- Oder nutze das App-Icon aus `app/src/main/res/mipmap-xxxhdpi/ic_launcher.png`

**Screenshots:**
- Erstelle `screenshots/en-US/phone/1.png`, `2.png`, `3.png`
- Empfohlene Größe: 1080x1920 (Phone-Screenshots)
- Zeige die wichtigsten Features der App

## Wichtige Hinweise

- **Debug vs. Release:** Das Skript baut die Debug-APK. Für F-Droid wäre eine Release-APK besser (signiert mit deinem Release-Key).
- **Signierung:** F-Droid akzeptiert Apps, die mit deinem eigenen Key signiert sind. Der Key muss consistent bleiben über alle Updates.
- **Versionierung:** Bei jedem Update musst du `versionCode` und `versionName` in `app/build.gradle.kts` erhöhen.

## Troubleshooting

**"Repository could not be added" in F-Droid:**
- Prüfe, ob `repo.json` über HTTPS erreichbar ist
- Prüfe, ob die URL korrekt ist (mit `/repo.json` am Ende)
- Prüfe, ob das Zertifikat gültig ist (self-signed Zertifikate werden abgelehnt)

**"App not found" nach dem Hinzufügen:**
- Prüfe, ob die APK-Datei im Verzeichnis ist
- Prüfe, ob `repo.json` den richtigen Hash und die richtige Größe hat
- Warte ein paar Minuten (GitHub Pages Cache)

**"Installation failed":**
- Prüfe, ob die App bereits von einer anderen Quelle installiert ist (mit anderer Signatur)
- Deinstalliere die alte Version zuerst