# OAuth 2.0, PKCE & App Links Setup Guide

**RSS IDE** authenticates with **S.EUS** as a public native Android OAuth 2.0 + OIDC client using **Chrome Custom Tabs**, **PKCE (`S256`)**, and **Android App Links** (`https://veylo.fs.kg/oauth/callback`).

---

## 1. Registered OAuth Client Parameters

Configured in `app/src/main/java/kg/fs/veylo/rss/core/network/NetworkConfig.kt`:

| Parameter | Value |
| :--- | :--- |
| `client_id` | `nsc_sDCsJI-8twHSiW1gIJfvdRJH` |
| `client_type` | `public` (no `client_secret` embedded in app) |
| `redirect_uri` | `https://veylo.fs.kg/oauth/callback` |
| `scope` | `openid profile` |
| `response_type` | `code` |
| `code_challenge_method` | `S256` |
| `authorization_endpoint` | `https://s.eus/oauth/authorize` |
| `token_endpoint` | `https://s.eus/api/oauth/token` |
| `userinfo_endpoint` | `https://s.eus/api/oauth/userinfo` |
| `jwks_uri` | `https://s.eus/.well-known/jwks.json` |
| `revocation_endpoint` | `https://s.eus/api/oauth/revoke` |
| `issuer` | `https://s.eus` |
| `DEVICE_FLOW_ENABLED` | `false` (disabled in v1) |

---

## 2. How the Native OAuth Flow Works

1. `AuthRepository.startOAuthAuthorization()` generates:
   - Cryptographically random 256-bit `state`
   - Random `nonce`
   - 64-byte `code_verifier` + SHA-256 Base64URL `code_challenge` (`PkceGenerator.kt`)
2. Ephemeral `PendingOAuthRequest` state is held in memory and persisted encrypted via `SecureTokenStorage` so process death during Chrome Custom Tabs switching does not break callback verification.
3. `BrowserHelper.openOAuthAuthorization()` launches the S.EUS login page inside Chrome Custom Tabs (never an embedded WebView).
4. After user approval, S.EUS redirects to `https://veylo.fs.kg/oauth/callback?code=...&state=...`.
5. **Android App Links** intercepts the HTTPS redirect directly into `MainActivity` (`launchMode="singleTask"`, `android:autoVerify="true"`).
6. `AuthRepository.handleOAuthCallback()` validates:
   - Exact `state` match (single-use; immediately cleared).
   - Exchanges authorization `code` + `code_verifier` at `https://s.eus/api/oauth/token`.
   - Verifies the returned `id_token` signature (RS256) against `https://s.eus/.well-known/jwks.json`, plus `iss`, `aud`, `exp`, and `nonce`.
   - Fetches `/api/oauth/userinfo` and enriches the public profile card.
   - Encrypts tokens using Android Keystore AES-256-GCM (`KeystoreCipher` -> `EncryptedSharedPreferences`-equivalent binary DataStore).

---

## 3. Deploying Android App Links on `veylo.fs.kg`

Ready-to-deploy template files are provided in `RSS-IDE/website-integration/`:

### Step A — Extract Signing Certificate SHA-256 Fingerprint(s)

- **Debug keystore** (default Android Studio / CI runner):
  ```bash
  keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android | grep SHA256
  ```
  Or via Gradle (also printed automatically by the GitHub Actions workflow):
  ```bash
  ./gradlew signingReport
  ```
- **Release keystore**:
  ```bash
  keytool -list -v -keystore /path/to/your-release.jks -alias your-key-alias | grep SHA256
  ```
  You can include **both** debug and release SHA-256 fingerprints in `sha256_cert_fingerprints`.

### Step B — Publish `assetlinks.json`

Edit `website-integration/.well-known/assetlinks.json`:

```json
[
  {
    "relation": [
      "delegate_permission/common.handle_all_urls"
    ],
    "target": {
      "namespace": "android_app",
      "package_name": "kg.fs.veylo.rss",
      "sha256_cert_fingerprints": [
        "AA:BB:CC:...:ZZ"
      ]
    }
  }
]
```

Deploy it so it is reachable with **HTTP 200** and **`Content-Type: application/json`** (no redirects, no auth walls, valid HTTPS) at:
- `https://veylo.fs.kg/.well-known/assetlinks.json`

Verify locally with `curl`:
```bash
curl -i https://veylo.fs.kg/.well-known/assetlinks.json
```

### Step C — Publish the Fallback Callback Page

Deploy `website-integration/oauth/callback/index.html` to:
- `https://veylo.fs.kg/oauth/callback`

Wait-note: The static page contains **zero tracking scripts** and never forwards OAuth `code` or `state` values to third-party servers. If App Links fails verification (for example, on an emulator or sideloaded debug build with an unlisted signature), the fallback page explains how to return to **RSS IDE** and offers a clean *Return to RSS IDE* deep-link button (`intent://...` / link trigger) without leaking parameters.

**Web Server Logging Privacy:** Configure your reverse proxy (Nginx / Cloudflare / Caddy) on `veylo.fs.kg` **not to log query parameters** on `/oauth/callback` so temporary `code` and `state` values never appear in HTTP access logs.

---

## 4. Verifying App Links on an Android Device

After installing the APK whose SHA-256 matches `assetlinks.json`:

1. Trigger re-verification or inspect domain verification status:
   ```bash
   adb shell pm verify-app-links --re-verify kg.fs.veylo.rss
   adb shell pm get-app-links kg.fs.veylo.rss
   ```
   Confirm `veylo.fs.kg: verified` appears in the output.
2. You can also check the status live inside the app at **Settings → Local Diagnostics → App Link Verification**.
3. If `Unverified` appears:
   - Double-check that the SHA-256 in `assetlinks.json` matches the APK's exact signing certificate (`apksigner verify --print-certs app-debug.apk`).
   - Confirm `https://veylo.fs.kg/.well-known/assetlinks.json` returns `200 OK` without HTTP redirects.
