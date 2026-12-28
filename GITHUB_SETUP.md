# GitHub Integration & Automated APK Releases Setup Guide

This repository is pre-configured with **two GitHub Actions workflows** and built-in **GitHub Releases auto-updating** inside the Android TV / Fire TV Stick / Android phone app—with **zero GitHub tokens or passwords stored in app source code**.

## Included Workflows
1. **`.github/workflows/build-apk.yml`** — Debug APK build on every push to `main` (and manual run), published under GitHub Releases and uploaded as the `app-debug-apk` artifact.
2. **`.github/workflows/release-apk.yml`** — Signed **Release APK** build on version tags (`v*`) or manual `workflow_dispatch`, generating:
   - `thop-tv-release.apk` (**permanent direct download link**)
   - `<repo>-v<versionName>-release.apk`
   - `version.json` (with `versionCode`, `versionName`, `releaseNotes`, `apkUrl`, `sha256`)

## 1. Connect & Push Your Repository Securely
1. Use the **GitHub** button in AI Studio to link your GitHub repository and push the complete Android Studio source code (do **not** commit `.env`, `debug.keystore`, or `*.jks`).
2. Keep `.gitignore` intact so local secrets and keystores stay excluded.

## 2. Create Your Upload Keystore & Add GitHub Actions Secrets (One-Time)
Generate a private release keystore locally (outside the repo):
```bash
keytool -genkeypair -v -keystore my-upload-key.jks -storetype PKCS12 \
  -alias upload -keyalg RSA -keysize 2048 -validity 10000
```
Encode it to Base64 (single line):
- **macOS:** `base64 -i my-upload-key.jks | tr -d '\n' | pbcopy`
- **Linux:** `base64 -w 0 my-upload-key.jks`
- **Windows PowerShell:** `[Convert]::ToBase64String([IO.File]::ReadAllBytes("my-upload-key.jks")) | Set-Clipboard`

In your GitHub repository go to **Settings → Secrets and variables → Actions → New repository secret** and add:

**For in-place debug APK updates (no uninstall / no package conflict):**
- `DEBUG_KEYSTORE_BASE64` — copy the contents of `debug.keystore.base64` from the AI Studio file explorer (never commit private keystores to the public repo)

**For automatic login on fresh APK installs (optional):**
- `STARSHARE_SERVER_URL` — your Xtream Codes / Starshare server URL
- `STARSHARE_USERNAME` — your provider username
- `STARSHARE_PASSWORD` — your provider password

**For signed Release APKs (`release-apk.yml`):**
- `RELEASE_KEYSTORE_BASE64` — the Base64 keystore string above
- `RELEASE_STORE_PASSWORD` — your keystore password
- `RELEASE_KEY_PASSWORD` — your key password

Never paste these values into Kotlin, Gradle, `.env.example`, or committed files.

## 3. Publish a New Release APK
1. Bump `versionCode` and `versionName` in `app/build.gradle.kts` (e.g., `versionCode = 2`, `versionName = "1.1"`).
2. Commit, tag, and push:
```bash
git add app/build.gradle.kts
git commit -m "Release v1.1"
git tag v1.1
git push origin main --tags
```
GitHub Actions builds the signed Release APK, computes its SHA-256 checksum, and publishes it to **GitHub Releases**.

## 4. Direct APK Download Link
After your first Release workflow succeeds, your permanent direct link (always points to the latest release) is:
```
https://github.com/OWNER/REPO/releases/latest/download/thop-tv-release.apk
```
And the auto-generated update manifest URL is:
```
https://github.com/OWNER/REPO/releases/latest/download/version.json
```

## 5. Enable In-App Auto-Updates & `DOWNLOAD APK` Button
- **Public repo (recommended — zero tokens required):**
  - Open the app → **Settings → App Updates**
  - Paste `https://github.com/OWNER/REPO` (or the `version.json` URL above) and tap **Save URL**
  - Or set `APP_UPDATE_JSON_URL` in the **AI Studio Secrets** panel before building so every fresh install checks automatically on launch, resume, and every hour.
- Tapping **DOWNLOAD APK** streams the APK in 16 KB chunks (low-memory safe for 1 GB Fire TV Stick Lite), verifies the SHA-256 digest & package name, and launches the Android / Fire OS installer.
