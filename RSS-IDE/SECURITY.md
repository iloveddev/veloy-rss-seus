# Security Architecture & Hardening

**RSS IDE** is built with defense-in-depth protections tailored for a read-only Android RSS & OAuth client.

---

## 1. Local Credential & Data Protection

- **Hardware-Backed Keystore Encryption (`KeystoreCipher.kt` & `SecureTokenStorage.kt`)**:
  - Access tokens, refresh tokens, verified ID token subjects, and pending PKCE state (`code_verifier`, `state`, `nonce`) are serialized and encrypted using **AES-256-GCM** with an Android Keystore master key (`rss_ide_token_master_v1`, backed by StrongBox when available on device).
  - Encrypted blobs are stored in `DataStore` with per-record random 12-byte IVs and GCM authentication tags. Tokens are never written to plaintext preferences, Room SQLite, or logs.
- **Backup & Device Extraction Disabled**:
  - `AndroidManifest.xml` enforces `android:allowBackup="false"` and excludes token stores and Room databases in `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` so credentials cannot be extracted via ADB backup or unencrypted cloud snapshots.
- **Strict Account Data Isolation**:
  - Guest subscriptions, publications, notification history, and search history use `ownerAccountId = "guest"`.
  - Authenticated S.EUS sessions use `ownerAccountId = "oauth:<sub_id>"`.
  - Switching accounts or signing out never merges records implicitly without explicit user confirmation, and *Sign Out & Delete Local Data* wipes all account rows and encrypted tokens.

---

## 2. OAuth 2.0 & OIDC Hardening

- **PKCE (`S256`) & Single-Use State (`PkceGenerator.kt`, `AuthRepository.kt`)**:
  - Uses 256-bit `SecureRandom` `state`, `nonce`, and 64-byte `code_verifier` (`S256` challenge).
  - Callback URIs must strictly match `https://veylo.fs.kg/oauth/callback`, and `state` is verified and immediately invalidated on first handling to prevent replay/CSRF login injection.
- **Cryptographic ID Token Verification (`OAuthClient.kt`)**:
  - Uses **Nimbus JOSE+JWT** (`RS256`) validating against live keys from `https://s.eus/.well-known/jwks.json`.
  - Verifies exact `iss` (`https://s.eus`), `aud` (`nsc_sDCsJI-8twHSiW1gIJfvdRJH`), token expiration (`exp`), and `nonce` match.
- **No Embedded WebViews or Client Secrets**:
  - Login runs exclusively in Android Chrome Custom Tabs (`androidx.browser.customtabs.CustomTabsIntent`) and returns via verified Android App Links (`autoVerify="true"`). As a public native client, no `client_secret` exists in the binary.

---

## 3. Network, Transport & Token Isolation

- **Cleartext Traffic Blocked**:
  - `android:usesCleartextTraffic="false"` in `AndroidManifest.xml`, backed by explicit scheme enforcement in `UrlValidator.kt` and `MediaUrlResolver.kt`.
- **Distinct OkHttp Client Pools (`HttpClients.kt`)**:
  - **`unauthClient`**: Used for `POST /api/mcp-public` and `GET /api/users/{username}/card`. Never attaches `Authorization` headers.
  - **`rssClient`**: Used exclusively for `https://s.eus/{username}/feed.xml` with strict redirect verification (rejecting downgrades to `http://` or redirects off `s.eus`). Never attaches `Authorization` headers.
  - **`mediaClient`**: Used by Coil for `https://media.s.eus/...` and trusted S.EUS media assets. Never attaches OAuth tokens.
  - **`oauthClient`**: Used exclusively for S.EUS OAuth token/userinfo/JWKS/revocation calls over TLS.
- **Safe External Navigation (`BrowserHelper.kt`, `UrlValidator.kt`)**:
  - External links clicked in publications or profiles are validated (`https://` or user-triggered `http://` only after blocking `javascript:`, `data:`, `file:`, `content:`, `intent://`, and local/loopback IP literals).
- **Privacy Respect**:
  - Zero analytics SDKs, zero ad networks, zero crash telemetry uploads.
  - `LogRedactor.kt` scrubs Bearer tokens, Authorization headers, access/refresh/ID tokens, PKCE `code_verifier`, and `?code=` / `?state=` parameters from any error strings persisted in local diagnostics.

---

## 4. Untrusted Feed & Markup Defense

- **XXE-Hardened XML Parsing (`RssParser.kt`)**:
  - `XmlPullParserFactory` disables DOCTYPE declarations and external entity expansion, protecting against entity-expansion or external DTD reads from malformed feeds.
- **DOM HTML Sanitization (`HtmlSanitizer.kt`)**:
  - Uses **Jsoup** `Cleaner` with an explicit narrow allowlist (`p`, `br`, `strong`, `b`, `em`, `i`, `u`, `s`, `code`, `pre`, `blockquote`, `ul`, `ol`, `li`, `h1`–`h4`, `a[href]`, `img[src,alt]`, `table`, `hr`, plus verified S.EUS `div.link-card` / `div.reply-gated` structure) stripping `<script>`, `<iframe>`, `<object>`, event handlers (`on*`), `style`, and unsafe URI schemes (`javascript:`, `data:`, `file:`).
  - Sanitized output renders through native Jetpack Compose `Text` / `AnnotatedString` / `Card` components—never via WebView HTML execution.

---

## 5. Minimal Android Permissions

Declared in `app/src/main/AndroidManifest.xml`:
- `android.permission.INTERNET`
- `android.permission.ACCESS_NETWORK_STATE`
- `android.permission.POST_NOTIFICATIONS` (contextual runtime prompt on Android 13+ only when the user enables notifications)

No location, contacts, camera, microphone, storage, or SMS permissions are requested.
