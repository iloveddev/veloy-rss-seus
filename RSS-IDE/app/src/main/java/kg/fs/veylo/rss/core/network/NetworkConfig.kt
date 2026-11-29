package kg.fs.veylo.rss.core.network

import kg.fs.veylo.rss.BuildConfig
import kg.fs.veylo.rss.domain.AppLanguage

object NetworkConfig {
    const val SEUS_ORIGIN = "https://s.eus"
    const val SEUS_HOST = "s.eus"
    const val MEDIA_CDN_ORIGIN = "https://media.s.eus/"

    // Verified public endpoints
    const val MCP_PUBLIC_ENDPOINT = "https://s.eus/api/mcp-public"
    const val USER_CARD_ENDPOINT_TEMPLATE = "https://s.eus/api/users/%s/card"
    const val EXPLORE_FEED_ENDPOINT = "https://s.eus/api/feed"
    const val EXPLORE_BOARDS_ENDPOINT = "https://s.eus/api/boards"
    const val POST_DETAIL_ENDPOINT_TEMPLATE = "https://s.eus/api/posts/%s"

    // Public on-demand translation endpoint (unauthenticated, no OAuth tokens attached)
    const val MYMEMORY_TRANSLATE_ENDPOINT = "https://api.mymemory.translated.net/get"
    const val MYMEMORY_HOST = "api.mymemory.translated.net"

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

    // Device Authorization grant remains disabled until client compatibility is confirmed
    const val DEVICE_FLOW_ENABLED = false

    // Legal & project links
    const val WEBSITE_URL = "https://veylo.fs.kg"
    const val LEGAL_BASE_URL = "https://terms.veylo.fs.kg"
    const val PRIVACY_POLICY_URL = "https://terms.veylo.fs.kg/policyp/es/"
    const val TERMS_OF_SERVICE_URL = "https://terms.veylo.fs.kg/terms/es/"
    const val CONDITIONS_OF_USE_URL = "https://terms.veylo.fs.kg/conditions/es/"

    fun legalPrivacyUrl(language: AppLanguage): String =
        "$LEGAL_BASE_URL/policyp/${language.legalCode}/"

    fun legalTermsUrl(language: AppLanguage): String =
        "$LEGAL_BASE_URL/terms/${language.legalCode}/"

    fun legalConditionsUrl(language: AppLanguage): String =
        "$LEGAL_BASE_URL/conditions/${language.legalCode}/"

    // GitHub direct distribution & obsolete-version policy endpoints (public, zero secrets)
    const val GITHUB_SOURCE_REPO = "iloveddev/veloy-rss-seus"
    const val GITHUB_RELEASES_REPO = "iloveddev/veylo-releases"
    const val GITHUB_LATEST_RELEASE_URL =
        "https://api.github.com/repos/iloveddev/veylo-releases/releases/latest"
    const val GITHUB_UNVERSIONED_POLICY_URL =
        "https://raw.githubusercontent.com/iloveddev/veylo-releases/main/unversioned.json"
    const val GITHUB_RELEASES_HTML_URL =
        "https://github.com/iloveddev/veylo-releases/releases"
    const val SUPPORT_URL = "https://github.com/iloveddev/veylo-releases/releases"

    val ALLOWED_GITHUB_HOSTS = setOf(
        "api.github.com",
        "raw.githubusercontent.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "codeload.github.com"
    )

    // Networking safeguards
    val USER_AGENT: String
        get() = "Veylo/${BuildConfig.VERSION_NAME} (Android; IDE Labs; +https://veylo.fs.kg)"
    const val CONNECT_TIMEOUT_SECONDS = 15L
    const val READ_TIMEOUT_SECONDS = 20L
    const val CALL_TIMEOUT_SECONDS = 30L
    const val MAX_RSS_BYTES = 2 * 1024 * 1024L // 2 MB
    const val MAX_JSON_BYTES = 1 * 1024 * 1024L // 1 MB
    const val MAX_IMAGE_BYTES = 10 * 1024 * 1024L // 10 MB
}
