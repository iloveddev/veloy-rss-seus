package kg.fs.veylo.rss.core.network

object NetworkConfig {
    const val SEUS_ORIGIN = "https://s.eus"
    const val SEUS_HOST = "s.eus"
    const val MEDIA_CDN_ORIGIN = "https://media.s.eus/"

    // Verified public endpoints
    const val MCP_PUBLIC_ENDPOINT = "https://s.eus/api/mcp-public"
    const val USER_CARD_ENDPOINT_TEMPLATE = "https://s.eus/api/users/%s/card"

    // Verified OAuth 2.0 + OIDC endpoints & registered public client configuration
    const val OAUTH_CLIENT_ID = "nsc_sDCsJI-8twHSiW1gIJfvdRJH"
    const val OAUTH_ISSUER = "https://s.eus"
    const val OAUTH_REDIRECT_URI = "https://veylo.fs.kg/oauth/callback"
    const val OAUTH_REDIRECT_HOST = "veylo.fs.kg"
    const val OAUTH_REDIRECT_PATH = "/oauth/callback"
    const val OAUTH_AUTHORIZATION_ENDPOINT = "https://s.eus/oauth/authorize"
    const val OAUTH_TOKEN_ENDPOINT = "https://s.eus/api/oauth/token"
    const val OAUTH_USERINFO_ENDPOINT = "https://s.eus/api/oauth/userinfo"
    const val OAUTH_JWKS_URI = "https://s.eus/.well-known/jwks.json"
    const val OAUTH_REVOCATION_ENDPOINT = "https://s.eus/api/oauth/revoke"
    const val OAUTH_DISCOVERY_ENDPOINT = "https://s.eus/.well-known/openid-configuration"
    const val OAUTH_DEVICE_AUTHORIZATION_ENDPOINT = "https://s.eus/api/oauth/device/authorize"
    const val OAUTH_SCOPE = "openid profile"

    // Device Authorization grant remains disabled in v1 until client compatibility is confirmed
    const val DEVICE_FLOW_ENABLED = false

    // Legal & project links
    const val WEBSITE_URL = "https://veylo.fs.kg"
    const val PRIVACY_POLICY_URL = "https://terms.veylo.fs.kg/policyp"
    const val TERMS_OF_SERVICE_URL = "https://terms.veylo.fs.kg/terms/"

    // Networking safeguards
    const val USER_AGENT = "RSS-IDE/1.0.0 (Android; IDE Labs; +https://veylo.fs.kg)"
    const val CONNECT_TIMEOUT_SECONDS = 15L
    const val READ_TIMEOUT_SECONDS = 20L
    const val CALL_TIMEOUT_SECONDS = 30L
    const val MAX_RSS_BYTES = 2 * 1024 * 1024L // 2 MB
    const val MAX_JSON_BYTES = 1 * 1024 * 1024L // 1 MB
    const val MAX_IMAGE_BYTES = 10 * 1024 * 1024L // 10 MB
}
