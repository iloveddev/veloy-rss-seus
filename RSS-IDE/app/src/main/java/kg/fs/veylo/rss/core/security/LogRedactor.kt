package kg.fs.veylo.rss.core.security

object LogRedactor {

    private val SENSITIVE_PARAM_REGEX = Regex(
        """(?i)(access_token|refresh_token|id_token|code_verifier|code|client_secret|authorization)=([^&\s]+)"""
    )
    private val BEARER_REGEX = Regex("""(?i)Bearer\s+[A-Za-z0-9\-._~+/]+=*""")
    private val JWT_REGEX = Regex("""eyJ[A-Za-z0-9_-]+\.eyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")

    fun redact(input: String?): String {
        if (input.isNullOrBlank()) return ""
        return input
            .replace(SENSITIVE_PARAM_REGEX) { match -> "${match.groupValues[1]}=[REDACTED]" }
            .replace(BEARER_REGEX, "Bearer [REDACTED]")
            .replace(JWT_REGEX, "[JWT_REDACTED]")
            .take(500)
    }
}
