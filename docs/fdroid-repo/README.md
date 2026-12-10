# JAEC F-Droid Repository

Dieses Verzeichnis (`docs/fdroid-repo/`) enthält das F-Droid-Repositorium für JAEC
im **Standardformat** (`index-v1.json`, wie es fdroidserver erzeugt).

> **Wichtig:** GitHub Pages liefert nur den Ordner `docs/` (oder die Root) aus.
> Deshalb liegt das F-Droid-Repo **unter `docs/`** und ist so unter
> `https://okertaler.github.io/JAEC/fdroid-repo/` erreichbar.

## Struktur

```
docs/fdroid-repo/
├── index-v1.json                      # Repository-Index (Standardformat)
├── de.florescu.mailchat_<code>.apk    # Release-APK (wird vom Build-Skript erstellt)
├── icon/
│   └── de.florescu.mailchat.png       # App-Icon (512x512 PNG)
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
1. Baut die signierte **Release**-APK (R8, Release-Key aus `signing.properties`)
2. Kopiert sie in dieses Verzeichnis (Name mit `versionCode`)
3. Erzeugt `index-v1.json` über `scripts/gen-fdroid-index.py`
   (Hash, Größe, Signatur-`sig`/`signer`, min/targetSdk und Berechtigungen
   werden dabei direkt aus der APK berechnet)

## In F-Droid hinzufügen

**Repository-Adresse** (in den F-Droid-Einstellungen → Repositorien → „+"):

```
https://okertaler.github.io/JAEC/fdroid-repo
```

> **Nicht** die `index-v1.json`-URL eintragen — der F-Droid-Client hängt
> `index-v1.json` selbst an die Verzeichnis-Adresse an.

## Deployment zu GitHub Pages

1. **GitHub Pages aktivieren:** https://github.com/Okertaler/JAEC/settings/pages
   - Source: "Deploy from a branch"
   - Branch: `main`, Ordner: **`/docs`**
2. Nach dem Push aktualisiert sich die Seite automatisch (ein paar Minuten).

## Updates veröffentlichen

1. `versionCode`/`versionName` in `app/build.gradle.kts` erhöhen
2. ```bash
   ./scripts/build-fdroid.sh
   git add docs/fdroid-repo scripts
   git commit -m "Update F-Droid repository to version X.Y"
   git push
   ```

## Troubleshooting

**"not enough data available, required 10 bytes but only 0 available":**
- Der Client konnte `index-v1.json` nicht laden oder parsen.
- Prüfe, ob die Adresse **ohne** `/index-v1.json` und **ohne** `/repo.json`
  lautet: `https://okertaler.github.io/JAEC/fdroid-repo`
- Prüfe im Browser, ob `https://okertaler.github.io/JAEC/fdroid-repo/index-v1.json`
  mit HTTP 200 und JSON-Inhalt antwortet.
- Warte ein paar Minuten nach dem Push (GitHub-Pages-Cache).

**"Installation failed":**
- Die App ist vielleicht schon von einer anderen Quelle installiert
  (andere Signatur) → alte Version deinstallieren.
