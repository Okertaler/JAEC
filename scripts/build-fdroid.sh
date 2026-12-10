#!/bin/bash
# Build JAEC release APK and update F-Droid repository
# Usage: ./scripts/build-fdroid.sh
#
# Builds the SIGNED release APK (R8-minified, signed with the release key from
# signing.properties) — smaller and properly signed, as required for F-Droid.

set -e

REPO_DIR="docs/fdroid-repo"
APK_SRC="app/build/outputs/apk/release/app-release.apk"
APK_DEST="$REPO_DIR/de.florescu.mailchat_95.apk"
REPO_JSON="$REPO_DIR/repo.json"

echo "=== JAEC F-Droid Build Script (release) ==="
echo ""

# 1. Build the release APK
echo "[1/4] Building release APK..."
./gradlew :app:assembleRelease

if [ ! -f "$APK_SRC" ]; then
    echo "ERROR: APK not found at $APK_SRC"
    exit 1
fi

# 2. Copy APK to repo directory
echo "[2/4] Copying APK to repository..."
cp "$APK_SRC" "$APK_DEST"

# 3. Calculate SHA256 hash
echo "[3/4] Calculating SHA256 hash..."
HASH=$(sha256sum "$APK_DEST" | cut -d' ' -f1)
SIZE=$(stat -c%s "$APK_DEST")
echo "Hash: sha256:$HASH"
echo "Size: $SIZE bytes"

# 4. Update repo.json with hash and size
echo "[4/4] Updating repo.json..."
# Use Python to update JSON (more reliable than sed)
python3 <<PYEOF
import json

with open("$REPO_JSON", "r") as f:
    repo = json.load(f)

# Update the APK entry
repo["apps"][0]["apks"][0]["hash"] = "sha256:$HASH"
repo["apps"][0]["apks"][0]["size"] = $SIZE

# Update lastUpdated timestamp (current time in milliseconds)
import time
repo["apps"][0]["lastUpdated"] = str(int(time.time() * 1000))

with open("$REPO_JSON", "w") as f:
    json.dump(repo, f, indent=2, ensure_ascii=False)

print("repo.json updated successfully")
PYEOF

echo ""
echo "=== Build complete! ==="
echo ""
echo "Repository structure:"
echo "  $REPO_DIR/"
echo "  ├── repo.json"
ls -lh "$REPO_DIR"/*.apk 2>/dev/null || echo "  (no APKs yet)"
echo ""
echo "Next steps:"
echo "  1. Review the repository: ls -la $REPO_DIR/"
echo "  2. Commit and push: git add $REPO_DIR && git commit -m 'Update F-Droid repo' && git push"
echo "  3. Deploy to GitHub Pages (see docs/fdroid-repo/README.md)"