# RSS IDE (`RSS IDE v1`)

**Developer:** IDE Labs  
**Website:** [https://veylo.fs.kg](https://veylo.fs.kg)  
**Application ID:** `kg.fs.veylo.rss`  
**Version:** `1.0.0` (`versionCode = 1`)  
**Platform:** Native Android (Kotlin, Jetpack Compose, Material You 3, minSdk 26 / Android 8.0, targetSdk 35 / Android 15)  
**Languages:** English (default) & Spanish (`es`)

**RSS IDE** is a fast, privacy-respecting, strictly **read-only** native Android client for the **S.EUS Community** (`https://s.eus`). Follow public S.EUS creators by their RSS feed (`https://s.eus/{username}/feed.xml`), discover users via the public MCP search endpoint, browse rich Material 3 Glassmorphism profiles and Threads-inspired publication timelines, and receive background post notifications—either as a **Guest** or signed in via **S.EUS OAuth 2.0 + PKCE + OpenID Connect**.

---

## Core Capabilities

- **Strictly Read-Only Client**: Never publishes, edits, or deletes posts, replies, likes, reposts, DMs, profile settings, or official S.EUS follow relationships. Local RSS subscriptions are stored privately on-device.
- **Guest Mode + S.EUS Account Mode**: Full discovery, public profile viewing, local RSS subscribing, offline reading, and notifications work immediately without signing in. Sign in anytime with **Continue with S.EUS** (Custom Tabs + PKCE S256 + App Links) with explicit keep-vs-import prompt for Guest subscriptions.
- **Material You 3 & Glassmorphism**:
  - System / Light / Dark / AMOLED themes, Android 12+ Dynamic Colors, configurable glass translucency & blur intensity (`Low` / `Medium` / `High`), Reduced Animations, Performance Mode, and Text Size presets (`Compact` / `Default` / `Large`).
  - Floating auto-hiding translucent glass bottom navigation bar across **Feed**, **Explore**, **Following**, and **Profile**.
- **Rich Profile & Content Rendering**:
  - Displays public avatars, covers, bios, growth level & badges, `namePerk` gradients, `avatarEffect` aura borders, managed boards/topics, and respects `stats.followersMasked` (never displays masked counts or private metadata such as `lastLoginAt`).
  - Parses RSS 2.0 items into sanitized structured Jetpack Compose blocks (no WebView runtime rendering): paragraphs, inline formatting & safe HTTPS links, headings, blockquotes, code blocks, lists, tables, images (loaded directly from `https://media.s.eus/...` without OAuth tokens), S.EUS `link-card` cards, and `reply-gated` notices.
- **Offline Caching & Background Sync**:
  - Room SQLite database with strict per-account isolation (`guest` vs `oauth:<sub_id>`).
  - Conditional HTTP polling (`ETag` / `Last-Modified` -> `304 Not Modified`), `429 Retry-After` handling, WorkManager periodic sync (`15m`, `30m`, `1h`, `3h`, or manual), and grouped Android notifications with read history.

---

## Project Directory Structure

```text
RSS-IDE/
├── .github/workflows/
│   └── android-build.yml            # CI: unit tests, Android Lint, Debug & Release APK artifacts
├── app/
│   ├── build.gradle.kts             # Android/Compose/Room/KSP build & signing config
│   ├── proguard-rules.pro           # R8 keep rules for Serialization, Nimbus JOSE+JWT, Jsoup
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml  # Minimal permissions & verified App Link intent-filter
│       │   ├── res/                 # Adaptive icons, Splash theme, EN + ES strings, backup rules
│       │   └── java/kg/fs/veylo/rss/
│       │       ├── core/            # NetworkConfig, OkHttp clients, KeystoreCipher, PKCE, LogRedactor
│       │       ├── domain/          # Immutable UI/domain models, ContentBlock AST, UserSettings
│       │       ├── data/
│       │       │   ├── local/       # Room entities, DAOs, TypeConverters, DataStore settings
│       │       │   ├── parser/      # XXE-safe RssParser & Jsoup DOM HtmlSanitizer
│       │       │   ├── remote/      # McpSearchClient, UserCardClient, RssClient, OAuthClient
│       │       │   └── repository/  # ProfileRepository, FeedRepository
│       │       ├── auth/            # OAuth 2.0 + PKCE state machine & session isolation
│       │       ├── notifications/   # Notification channels, permission checks, grouped alerts
│       │       ├── sync/            # WorkManager FeedSyncWorker & SyncScheduler
│       │       ├── navigation/      # AppRoutes & RssIdeNavHost
│       │       └── ui/              # Theme, GlassSurface, shared components, 9 Compose screens
│       ├── test/                    # 6 JVM unit test suites (MockWebServer, Roboletric, Room)
│       └── androidTest/             # Jetpack Compose instrumentation UI tests
├── fixtures/                        # Verified S.EUS sample API & RSS responses for offline tests
├── gradle/                          # Official Gradle 8.10.2 wrapper + libs.versions.toml
├── website-integration/             # Ready-to-deploy assetlinks.json & OAuth callback fallback page
├── README.md
├── API-INTEGRATION.md
├── OAUTH-SETUP.md
├── BUILD.md
├── SECURITY.md
└── TEST-REPORT.md
```

---

## Documentation Index

- **[API-INTEGRATION.md](API-INTEGRATION.md)**: Verified S.EUS MCP search, User Card, RSS feed, Media CDN, OAuth/OIDC contracts, tolerant parsing rules, and privacy boundaries.
- **[OAUTH-SETUP.md](OAUTH-SETUP.md)**: Exact S.EUS OAuth client settings, `https://veylo.fs.kg/oauth/callback` App Links setup, `assetlinks.json` SHA-256 fingerprint instructions, and verification steps.
- **[BUILD.md](BUILD.md)**: Building APKs locally in Android Studio / Gradle or automatically via GitHub Actions, release keystore setup, and `adb` installation.
- **[SECURITY.md](SECURITY.md)**: Keystore encryption, backup rules, OAuth PKCE/state/JWKS validation, XML/HTML sanitization, URL validation, and log redaction.
- **[TEST-REPORT.md](TEST-REPORT.md)**: Detailed inventory of implemented unit and UI tests and execution environment notes.

---

## Pre-Release External Setup Checklist

Before distributing builds to end users or testing live S.EUS OAuth login on physical devices, complete these steps outside the codebase:

1. **Deploy `assetlinks.json`**: Replace `REPLACE_WITH_REAL_SIGNING_CERTIFICATE_SHA256` in `website-integration/.well-known/assetlinks.json` with your debug and/or release keystore SHA-256 fingerprint(s) and publish at `https://veylo.fs.kg/.well-known/assetlinks.json`.
2. **Deploy OAuth Fallback Page**: Host `website-integration/oauth/callback/index.html` at `https://veylo.fs.kg/oauth/callback` and ensure server access logs strip `?code=` / `?state=` query strings.
3. **Configure GitHub Secrets (for CI Release Builds)** *(optional)*: Add `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` in GitHub repository secrets if you want CI to output signed release APKs in addition to debug APKs.
4. **Build & Verify on Device**: Run `./gradlew testDebugUnitTest lintDebug assembleDebug` (or trigger the GitHub Actions workflow) and verify live App Links (`adb shell pm get-app-links kg.fs.veylo.rss`), OAuth flow, and Android 13+ notification delivery on a real device.

---

*Built by IDE Labs (`https://veylo.fs.kg`). Privacy Policy: `https://terms.veylo.fs.kg/policyp` · Terms of Service: `https://terms.veylo.fs.kg/terms/`.*
