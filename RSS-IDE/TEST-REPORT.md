# Test & Verification Report

## Execution Environment Notice

> **Important Transparency Note:** Local command-line builds (`./gradlew testDebugUnitTest`, `./gradlew lintDebug`, `./gradlew assembleDebug`) **were not executed in this workspace container** because `java`, `gradle`, and the Android SDK are not installed on this container image.
>
> All unit tests, Android Lint (`abortOnError = true`), and Debug APK builds are pre-configured to execute automatically in GitHub Actions via `.github/workflows/android-build.yml`, and can also be run directly in Android Studio (JDK 17 + Android SDK 35).

---

## Static Pre-Flight Verification Performed Here

During project generation, automated Python checks verified:
1. All **13 XML resource and manifest files** (`AndroidManifest.xml`, adaptive icons, themes, colors, backup rules, English & Spanish `strings.xml`) parse as valid well-formed XML.
2. **100% translation parity** between `app/src/main/res/values/strings.xml` and `app/src/main/res/values-es/strings.xml` (zero missing or extra string keys).
3. All **JSON fixtures and App Link templates** (`fixtures/mcp-search-users.json`, `fixtures/public-user-card.json`, `website-integration/.well-known/assetlinks.json`) validate cleanly.
4. Official **Gradle 8.10.2** wrapper scripts (`gradlew`, `gradlew.bat`) and `gradle/wrapper/gradle-wrapper.jar` are bundled in the repository.

---

## Implemented Test Suites

### 1. JVM Unit Tests (`app/src/test/java/kg/fs/veylo/rss/`)

| Test File | Scope & Verified Behaviors |
| :--- | :--- |
| `data/remote/mcp/McpSearchClientTest.kt` | MockWebServer tests verifying JSON-RPC 2.0 `search_users` payload, two-stage JSON unwrapping, `limit=10` clamping, `>80` char query validation (`AppError.QueryTooLong`), null `displayName` fallback, `ghost=true` preservation, and confirmation that **no `Authorization` header** is sent. |
| `data/remote/profile/UserCardClientTest.kt` | MockWebServer tests verifying tolerant parsing of partial/nullable `public-user-card.json` responses, relative avatar/cover path resolution to `https://media.s.eus/...`, `followersMasked=true` privacy enforcement, exclusion of private metadata, and confirmation that **no `Authorization` header** is sent. |
| `data/parser/RssParserTest.kt` | Verified RSS 2.0 fixture parsing (`fixtures/sample-feed.xml`), stable `publicationId` generation across identical sync runs, RFC 1123 `pubDate` parsing, `DateValidity.UNAVAILABLE` fallback when timestamps are missing, enclosure/media extraction, XXE/DOCTYPE rejection, and conditional `304 Not Modified` + `429 Retry-After` handling in `RssClient`. |
| `data/parser/HtmlSanitizerTest.kt` | Stripping `<script>`, `<iframe>`, `onload`/`onclick` handlers, `javascript:` / `data:` URLs, `mailto:` scheme filtering, clean parsing of S.EUS `link-card` & `reply-gated` notices, and block rendering safety. |
| `data/remote/oauth/OAuthClientTest.kt` | PKCE `S256` challenge determinism, dynamic RSA keypair + Nimbus JOSE+JWT RS256 ID token verification via MockWebServer JWKS endpoint, rejection of mismatched `iss` / `aud` / `nonce` / invalid signature, and `LogRedactor` token/verifier scrubbing. |
| `data/repository/DatabaseAndSyncTest.kt` | Robolectric + in-memory Room DB tests verifying strict **Guest (`guest`) vs OAuth (`oauth:<sub_id>`) isolation**, explicit guest subscription import preserving `notificationsEnabled`, deduplication of repeated RSS syncs, baseline initial sync suppression of historical notifications, and subsequent new-post notification detection + history insertion. |

### 2. Android Instrumentation & Compose UI Tests (`app/src/androidTest/java/kg/fs/veylo/rss/`)

| Test File | Scope & Verified Behaviors |
| :--- | :--- |
| `RssIdeUiTest.kt` | Verifies Onboarding screen Guest vs S.EUS OAuth controls, Feed empty & populated timeline rendering, Explore debounced query UI & ghost badges, Following list & unfollow archive/delete dialog choices, masked follower stat rendering (`followersMasked`), and Diagnostics safety note rendering. |

---

## CI Commands Covered in `.github/workflows/android-build.yml`

```bash
./gradlew testDebugUnitTest --stacktrace
./gradlew lintDebug --stacktrace
./gradlew assembleDebug --stacktrace
```
