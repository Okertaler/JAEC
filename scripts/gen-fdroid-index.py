#!/usr/bin/env python3
"""Generate standard F-Droid index-v1.json / index-v2.json for the JAEC repo."""
import json, time, hashlib, os, subprocess, sys, re, binascii

REPO_DIR = sys.argv[1] if len(sys.argv) > 1 else '/home/marc/mailchat/docs/fdroid-repo'
SDK = '/home/marc/Android/Sdk/build-tools/35.0.0'
APKSIGNER = os.path.join(SDK, 'apksigner')
AAPT = os.path.join(SDK, 'aapt')
PKG = 'de.florescu.mailchat'
ADDRESS = 'https://okertaler.github.io/JAEC/fdroid-repo'
REPO_NAME = 'JAEC F-Droid Repository'
REPO_DESC = ("JAEC - Just Another Email Client - but it's a chat client. "
             "A chat-dialog based IMAP/SMTP email client with local AI integration, "
             "PGP-compatible encryption, phishing recognition and a tagging system.")
APP_SUMMARY = 'Chat-style email client with local AI and PGP encryption'
APP_DESC = ("JAEC transforms your emails into private, chat-like conversations - with "
            "encryption that anyone can set up easily and AI that runs entirely on your device.\n\n"
            "Features:\n"
            "- Chat-dialog interface for your emails\n"
            "- Local AI (on-device, no cloud)\n"
            "- PGP/OpenPGP encryption (per-account keys)\n"
            "- Phishing recognition\n"
            "- Tagging system\n"
            "- Multi-account support\n"
            "- Delayed send, auto-replies, sticky notes\n"
            "- Home-screen widget\n"
            "- And much more!")
LICENSE = 'GPL-3.0-only'
SOURCE = 'https://github.com/Okertaler/JAEC'
ISSUES = 'https://github.com/Okertaler/JAEC/issues'
AUTHOR = 'Marc Florescu'
ICON = 'icon/de.florescu.mailchat.png'

# --- locate APK ---
apks = [f for f in os.listdir(REPO_DIR) if f.endswith('.apk')]
assert len(apks) == 1, f'expected exactly one APK, got {apks}'
apk_path = os.path.join(REPO_DIR, apks[0])
apk_data = open(apk_path, 'rb').read()
apk_hash = hashlib.sha256(apk_data).hexdigest()
apk_size = len(apk_data)
print(f'APK: {apks[0]} size={apk_size} sha256={apk_hash}')

# --- signing cert: fingerprint via apksigner, then find DER in signing block ---
out = subprocess.run([APKSIGNER, 'verify', '--print-certs', apk_path],
                     capture_output=True, text=True).stdout
m = re.search(r'SHA-256 digest: ([0-9a-f]{64})', out)
assert m, 'apksigner gave no SHA-256 digest'
target = m.group(1)
print('cert sha256 (apksigner):', target)

lo = apk_data.rfind(b'PK\x05\x06')
import struct
cd_off = struct.unpack('<I', apk_data[lo+16:lo+20])[0]
region = apk_data[:cd_off]
cert = None
for i in range(len(region) - 4):
    if region[i] == 0x30 and region[i+1] == 0x82:
        ln = int.from_bytes(region[i+2:i+4], 'big')
        total = 4 + ln
        if 200 <= ln <= 3000 and i + total <= len(region):
            cand = region[i:i+total]
            if hashlib.sha256(cand).hexdigest() == target:
                cert = cand
                break
assert cert, 'cert DER not found in signing block'
sig = hashlib.md5(binascii.hexlify(cert)).hexdigest()
signer = hashlib.sha256(cert).hexdigest()
print(f'sig={sig} signer={signer} cert_len={len(cert)}')

# --- aapt: version, sdk, permissions ---
badging = subprocess.run([AAPT, 'dump', 'badging', apk_path],
                         capture_output=True, text=True).stdout
vc = re.search(r"versionCode='(\d+)'", badging).group(1)
vn = re.search(r"versionName='([^']*)'", badging).group(1)
mins = re.search(r"sdkVersion:'(\d+)'", badging).group(1)
targs = re.search(r"targetSdkVersion:'(\d+)'", badging).group(1)
perms = []
for pm in re.finditer(r"uses-permission: name='([^']+)'(?: maxSdkVersion='(\d+)')?", badging):
    perms.append([pm.group(1), int(pm.group(2)) if pm.group(2) else None])
print(f'versionCode={vc} versionName={vn} minSdk={mins} targetSdk={targs} perms={len(perms)}')

# --- build index-v1.json ---
now = int(time.time())
repo = {
    'name': REPO_NAME,
    'icon': ICON,
    'address': ADDRESS,
    'description': REPO_DESC,
    'timestamp': now * 1000,
    'version': 20002,
}
app = {
    'packageName': PKG,
    'name': 'JAEC',
    'summary': APP_SUMMARY,
    'icon': ICON,
    'added': now,
    'lastUpdated': now,
    'categories': ['Internet'],
    'license': LICENSE,
    'sourceCode': SOURCE,
    'issueTracker': ISSUES,
    'webSite': SOURCE,
    'authorName': AUTHOR,
    'authorWebSite': SOURCE,
    'suggestedVersionName': vn,
    'suggestedVersionCode': vc,
    'localized': {'en-US': {'name': 'JAEC', 'summary': APP_SUMMARY, 'description': APP_DESC}},
}
pkg = {
    'packageName': PKG,
    'versionName': vn,
    'versionCode': int(vc),
    'apkName': apks[0],
    'hash': apk_hash,
    'hashType': 'sha256',
    'size': apk_size,
    'sig': sig,
    'signer': signer,
    'minSdkVersion': int(mins),
    'targetSdkVersion': int(targs),
    'uses-permission': perms,
    'added': now,
}
index = {'repo': repo, 'requests': {'install': [], 'uninstall': []},
         'apps': [app], 'packages': {PKG: [pkg]}}
out_path = os.path.join(REPO_DIR, 'index-v1.json')
with open(out_path, 'w', encoding='utf-8') as f:
    json.dump(index, f, indent=2, ensure_ascii=False)
print('wrote', out_path)
