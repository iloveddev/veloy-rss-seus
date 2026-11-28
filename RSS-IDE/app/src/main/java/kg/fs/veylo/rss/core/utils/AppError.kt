package kg.fs.veylo.rss.core.utils

import kg.fs.veylo.rss.core.security.LogRedactor

sealed class AppError(val code: String, val safeDetail: String? = null) {
    data object NoInternet : AppError("NO_INTERNET")
    data object DnsFailure : AppError("DNS_FAILURE")
    data object TlsFailure : AppError("TLS_FAILURE")
    data object Timeout : AppError("TIMEOUT")
    data object InvalidUsername : AppError("INVALID_USERNAME")
    data object EmptySearchQuery : AppError("EMPTY_QUERY")
    data object QueryTooLong : AppError("QUERY_TOO_LONG")
    data object NotFound : AppError("HTTP_404")
    data object Forbidden : AppError("HTTP_403")
    data class RateLimited(val retryAfterSeconds: Long? = null) : AppError("HTTP_429")
    data class ServerError(val statusCode: Int) : AppError("HTTP_$statusCode")
    data object InvalidRss : AppError("INVALID_RSS")
    data object MalformedXml : AppError("MALFORMED_XML")
    data object InvalidMcpJson : AppError("INVALID_MCP_JSON")
    data class JsonRpcError(val message: String) : AppError("JSON_RPC_ERROR", LogRedactor.redact(message))
    data object OAuthDenied : AppError("OAUTH_DENIED")
    data object OAuthCallbackMismatch : AppError("OAUTH_CALLBACK_MISMATCH")
    data object OAuthInvalidState : AppError("OAUTH_INVALID_STATE")
    data object OAuthExpiredTransaction : AppError("OAUTH_EXPIRED_TX")
    data object OAuthInvalidIdToken : AppError("OAUTH_INVALID_ID_TOKEN")
    data object OAuthTokenExchangeFailed : AppError("OAUTH_TOKEN_FAILED")
    data class Unknown(val detail: String? = null) : AppError("UNKNOWN", LogRedactor.redact(detail))
}

sealed class AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>()
    data class Failure(val error: AppError) : AppResult<Nothing>()
}
