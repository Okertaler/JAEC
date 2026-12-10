#!/bin/bash
# Build JAEC release APK and update the F-Droid repository.
# Usage: ./scripts/build-fdroid.sh
#
# Builds the SIGNED release APK (R8-minified, signed with the release key from
# signing.properties), copies it into docs/fdroid-repo/ and regenerates the
# F-Droid indexes via scripts/gen-fdroid-index.py:
#   - index-v1.json + code-signed index-v1.jar   (legacy / Droid-ify)
#   - index-v2.json + entry.json + code-signed entry.jar  (official F-Droid 2.x)

set -e

REPO_DIR="docs/fdroid-repo"
APK_SRC="app/build/outputs/apk/release/app-release.apk"
SDK="/home/marc/Android/Sdk/build-tools/35.0.0"

echo "=== JAEC F-Droid Build Script (release) ==="
echo ""

# 1. Build the release APK
echo "[1/3] Building release APK..."
./gradlew :app:assembleRelease

if [ ! -f "$APK_SRC" ]; then
    echo "ERROR: APK not found at $APK_SRC"
    exit 1
fi

# 2. Copy APK to repo directory, named with its versionCode
echo "[2/3] Copying APK to repository..."
VC=$("$SDK/aapt" dump badging "$APK_SRC" 2>/dev/null | sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p")
if [ -z "$VC" ]; then
    echo "ERROR: could not read versionCode from $APK_SRC"
    exit 1
fi
rm -f "$REPO_DIR"/de.florescu.mailchat_*.apk
APK_DEST="$REPO_DIR/de.florescu.mailchat_${VC}.apk"
cp "$APK_SRC" "$APK_DEST"
echo "APK: $(basename "$APK_DEST") ($(stat -c%s "$APK_DEST") bytes)"

# 3. Generate the F-Droid indexes (v1 + v2, both code-signed)
echo "[3/3] Generating index-v1.json/.jar and index-v2.json/entry.json/entry.jar..."
python3 scripts/gen-fdroid-index.py "$REPO_DIR"

echo ""
echo "=== Build complete! ==="
echo ""
echo "Repository address for F-Droid clients:"
echo "  https://okertaler.github.io/JAEC/fdroid-repo"
echo ""
echo "Next steps:"
echo "  1. Review: ls -la $REPO_DIR/"
echo "  2. Commit and push: git add $REPO_DIR scripts && git commit -m 'Update F-Droid repo' && git push"
