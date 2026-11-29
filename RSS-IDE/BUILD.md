# Build & APK Generation Guide

This project is a standalone native Android Gradle project (`RSS-IDE/`). You can build debug or release APKs locally in **Android Studio / Gradle** or automatically in **GitHub Actions** without installing Android SDK tooling manually.

---

## 1. Automated Cloud Build via GitHub Actions (Recommended for Zero Local Setup)

A complete CI workflow is already included at `.github/workflows/android-build.yml`.

### Workflow Steps Executed Automatically
1. Checks out repository, installs **JDK 17 (Temurin)** and **Android SDK (API 35)**, validates Gradle Wrapper (`gradle/actions/wrapper-validation`).
2. Runs unit tests: `./gradlew testDebugUnitTest --stacktrace`
3. Runs static lint checks (`abortOnError = true`): `./gradlew lintDebug --stacktrace`
4. Verifies `version.properties` and builds installable Debug APK (`./gradlew assembleDebug --stacktrace`), checking APK metadata with `aapt2 dump badging`.
5. Logs the runner's debug keystore SHA-256 fingerprint (useful for `assetlinks.json`).
6. Uploads downloadable artifacts:
   - `Veylo-v<VERSION_NAME>.apk` -> `dist/Veylo-v<VERSION_NAME>.apk` + `.sha256`
   - `veylo-reports` -> Unit test HTML/XML reports & `lint-results-debug.html`
7. *(Optional)* If release keystore secrets are configured, also builds and uploads `veylo-release-Veylo-v<VERSION_NAME>.apk`.

> Before producing a new APK build, increment `version.properties` via `./gradlew bumpVersion` or `python3 scripts/bump_version.py` (see `VERSIONING-POLICY.md`).

### How to Trigger & Download the APK
1. Initialize a Git repository inside `RSS-IDE/` (so `.github/workflows/android-build.yml` sits at the repository root `.github/workflows/android-build.yml`) and push to `main` or `master` on GitHub.
2. Open your repository on GitHub → **Actions** tab → select the latest **Android APK Build & Verification** run (or click **Run workflow** manually via `workflow_dispatch`).
3. Once green, scroll down to **Artifacts** and download **`Veylo-v<VERSION_NAME>.apk`** (or **`veylo-release-Veylo-v<VERSION_NAME>.apk`**).
4. Unzip the downloaded artifact to get `Veylo-v<VERSION_NAME>.apk` and its `.sha256` checksum.

---

## 2. Creating a Persistent Signing Keystore (for Release Builds & App Links)

Because Android App Links (`https://veylo.fs.kg/.well-known/assetlinks.json`) and seamless app updates require a consistent signing certificate, generate your own keystore once and keep it private:

```bash
keytool -genkeypair -v \
  -keystore rss-ide-release.jks \
  -alias rss-ide \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000
```

Print its SHA-256 fingerprint (for `assetlinks.json`):
```bash
keytool -list -v -keystore rss-ide-release.jks -alias rss-ide | grep SHA256
```

### Configuring GitHub Actions for Signed Release APKs
Encode the `.jks` file to base64:
```bash
base64 -w 0 rss-ide-release.jks   # Linux
base64 -i rss-ide-release.jks     # macOS
```
Add these 4 repository secrets under **GitHub → Settings → Secrets and variables → Actions**:
- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS` (`rss-ide`)
- `ANDROID_KEY_PASSWORD`

*(Never commit `rss-ide-release.jks` or `keystore.properties` to Git—both are ignored in `.gitignore`.)*

---

## 3. Local Build with Android Studio or Command Line

### Prerequisites
- **JDK 17**
- **Android Studio Ladybug (2024.2+)** or Android SDK Command-Line Tools
- Android **Platform SDK 35**, **Build-Tools 35.0.0**, Android SDK Platform-Tools (`adb`)

### Build Commands (from `RSS-IDE/`)
```bash
chmod +x gradlew

# Run unit tests
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug

# Build Debug APK
./gradlew assembleDebug
# Output: app/build/outputs/apk/debug/app-debug.apk
```

### Building a Signed Release APK Locally
Create `RSS-IDE/keystore.properties` (untracked by Git):
```properties
storeFile=/absolute/path/to/rss-ide-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=rss-ide
keyPassword=YOUR_KEY_PASSWORD
```
Then run:
```bash
./gradlew assembleRelease
# Output: app/build/outputs/apk/release/app-release.apk
```

---

## 4. Installing onto an Android Device

1. Enable **USB Debugging** on Android (or copy the APK to your device's Downloads folder and tap to install from trusted sources).
2. Install via `adb`:
   ```bash
   adb install -r app/build/outputs/apk/debug/app-debug.apk
   ```
   *(If upgrading from a different signing key, uninstall the old build first with `adb uninstall kg.fs.veylo.rss`.)*

---

## 5. Common Troubleshooting

- **Gradle JDK version mismatch**: Ensure Gradle uses **JDK 17** (in Android Studio: *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK*).
- **SDK license not accepted**: Run `sdkmanager --licenses` in your Android SDK `cmdline-tools/latest/bin` folder.
- **WorkManager / Robolectric memory in CI**: `gradle.properties` already allocates `-Xmx2048m` and configures parallel builds cleanly.
- **App Link shows Unverified**: Make sure the exact SHA-256 fingerprint of the APK you installed (`apksigner verify --print-certs <apk>`) is included in `https://veylo.fs.kg/.well-known/assetlinks.json`.
