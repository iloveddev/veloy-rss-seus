# S.EUS API Integration Reference

All endpoints, payload conventions, and constraints below reflect verified S.EUS production behavior and the strict read-only contract of **RSS IDE**.

---

## 1. User Search — Public MCP Endpoint

- **Endpoint:** `POST https://s.eus/api/mcp-public`
- **Auth:** Unauthenticated (no `Authorization` header attached)
- **Request Body:** JSON-RPC 2.0 `tools/call`
  ```json
  {
    "jsonrpc": "2.0",
    "id": "rss-ide-search-1",
    "method": "tools/call",
    "params": {
      "name": "search_users",
      "arguments": {
        "query": "ilove",
        "limit": 10
      }
    }
  }
  ```
- **Query Constraints:**
  - Maximum `query` length: **80 characters** (enforced client-side in `McpSearchClient` & `ExploreController`).
  - Maximum `limit`: **10** (clamped to `1..10`).
- **Response Parsing (Two-Stage JSON):**
  - Stage 1 decodes the JSON-RPC envelope (`result.content[]` where `type == "text"`).
  - Stage 2 decodes the inner JSON string inside `text` (`{ "query", "count", "users": [ { "username", "displayName", "ghost" } ] }`).
  - Search items may return `displayName: null`; the client falls back cleanly to `username`.
  - If `ghost == true` (federated account), the Explore UI marks the row with a `Federated / Ghost` indicator and warns clearly if `/feed.xml` is unavailable on S.EUS.
- **Implementation:** `data/remote/mcp/McpSearchClient.kt` & `McpModels.kt`.

---

## 2. Public User Profile Card

- **Endpoint:** `GET https://s.eus/api/users/{username}/card`
- **Auth:** Unauthenticated (`unauthClient`)
- **Tolerant Parsing (`UserCardClient.kt`):**
  - Handles optional/nullable nested fields safely via Kotlinx Serialization (`ignoreUnknownKeys = true`, `coerceInputValues = true`) plus custom tolerant `JsonElement` extraction where schemas vary (`displayName` / `name` / `username`, `growth` / `growthInfo`, `publicStats` / `stats`, badges array with multiple possible key names).
  - Supports **relative media paths**: e.g. `avatar` / `avatarPath` / `coverPath` resolved via `MediaUrlResolver` to `https://media.s.eus/{path}` (without duplicating `media/` or attaching auth headers).
- **Privacy & Behavioral Guarantees:**
  - `followersMasked`: when `true`, follower counts are hidden/masked in UI as private (never guessed or exposed).
  - `lastLoginAt` / email / private flags: **never parsed for display or persisted**.
  - `following`, `isSelf`, `viewerSignedIn`: **never used to infer or override local RSS subscriptions**—RSS IDE keeps local follows strictly independent in Room SQLite.

---

## 3. Individual RSS Feeds (Primary Timeline Source)

- **Endpoint:** `GET https://s.eus/{username}/feed.xml`
- **Auth:** Unauthenticated (`rssClient`, strict HTTPS + verified same-origin S.EUS redirect guard).
- **HTTP Caching & Backoff:**
  - Sends `If-None-Match` (`ETag`) and `If-Modified-Since` (`Last-Modified`) headers when cached.
  - **`304 Not Modified`**: Updates `lastSyncAttempt` & `lastSuccessfulSync` without redundant DB writes or duplicate notifications.
  - **`429 Too Many Requests`**: Parses `Retry-After` (delta seconds) and applies client backoff (`AppError.RateLimited`), preventing WorkManager spam.
  - **`404` / non-RSS / HTML challenge**: Marks feed status `UNAVAILABLE` / `ERROR` gracefully in Room without crashing or deleting cached posts.
- **XML & Content Parsing (`RssParser.kt` & `HtmlSanitizer.kt`):**
  - Uses XXE-hardened `XmlPullParser` (doctype declarations disallowed).
  - Supports RSS 2.0 `<item>` (`title`, `link`, `guid`, `pubDate`, `description`, `content:encoded`, `category`, `enclosure`, `media:content`, `media:thumbnail`) and tolerant Atom `<entry>` fallback.
  - **Stable Publication ID:** Normalized canonical URL -> GUID -> SHA-256 hash of `(username, canonicalUrl, title, timestamp)`.
  - **Dates:** Supports RFC 1123 (`pubDate`), ISO-8601, and marks exact vs approximate (`lastBuildDate`) vs unavailable cleanly (`DateValidity`).
  - **Content Sanitization:** Jsoup DOM `Cleaner` with explicit safe `Safelist` converts HTML into strongly typed `ContentBlock` objects rendered natively in Jetpack Compose (no `WebView`).
  - **Verified S.EUS Markup Handling:**
    - `class="link-card"`: Extracted into native `ContentBlock.LinkCard` (host, title, thumbnail URL, verified external link).
    - `class="reply-gated"` / protected reply notices: Rendered natively as `ContentBlock.RestrictedNotice` with a clean *Open on S.EUS* action.

---

## 4. Media CDN

- **Base URL:** `https://media.s.eus/{path}`
- **Resolution (`MediaUrlResolver.kt`):**
  - Accepts relative storage paths (`avatars/...`, `/covers/...`) or full `https://media.s.eus/...` / `https://s.eus/...` URLs.
  - Rejects `http://`, `file://`, `javascript:`, `data:`, `content://`, IP literals, and untrusted hosts for profile/post asset resolution.
  - Uses a dedicated Coil `ImageLoader` backed by `mediaClient` (unauthenticated—**OAuth Bearer tokens are never sent to `media.s.eus`**).

---

## 5. OAuth 2.0 + PKCE + OpenID Connect

- **Authorization Endpoint:** `https://s.eus/oauth/authorize`
- **Token Endpoint:** `https://s.eus/api/oauth/token`
- **UserInfo Endpoint:** `https://s.eus/api/oauth/userinfo`
- **JWKS URI:** `https://s.eus/.well-known/jwks.json`
- **Revocation Endpoint:** `https://s.eus/api/oauth/revoke`
- **Expected Issuer (`iss`):** `https://s.eus`
- **Registered Public Client ID:** `nsc_sDCsJI-8twHSiW1gIJfvdRJH` (`client_type = "public"`, no `client_secret`)
- **Redirect URI:** `https://veylo.fs.kg/oauth/callback`
- **Scope:** `openid profile`
- **ID Token Verification (`OAuthClient.kt`):**
  - Uses Nimbus JOSE+JWT (`RS256`) fetching public keys dynamically from `https://s.eus/.well-known/jwks.json`.
  - Validates `iss` (`https://s.eus`), `aud` (`nsc_sDCsJI-8twHSiW1gIJfvdRJH`), `exp` (with small clock skew), and exact `nonce` match against ephemeral PKCE request state.
- **Sign-Out:** Attempts best-effort POST revocation to `https://s.eus/api/oauth/revoke` (`token` + `client_id`) and always clears local Keystore-encrypted tokens & account cache cleanly even if offline.
- **Device Authorization Grant:** Intentionally disabled in v1 (`DEVICE_FLOW_ENABLED = false` in `NetworkConfig`).

---

## 6. Endpoint Notes & Discrepancies

- **No global/authenticated timeline endpoint exists in public docs:** Aggregated timeline (`FeedScreen`) is constructed locally from individual followed `/{username}/feed.xml` feeds sorted newest-first (`COALESCE(publishedAt, firstDetectedAt) DESC`).
- **Tolerant profile stats & growth badges:** Public card payloads may include optional fields depending on user privacy settings (e.g., `followers: null` with `followersMasked: true`, optional `growthInfo`). `UserCardClient` tolerates missing keys without failing profile loading.
- **Unauthenticated vs Authenticated separation:** Public MCP search, User Cards, RSS feeds, and Media CDN never receive `Authorization: Bearer ...` headers; only `userinfo` and optional future profile endpoints use the token-bearing `oauthClient`.
