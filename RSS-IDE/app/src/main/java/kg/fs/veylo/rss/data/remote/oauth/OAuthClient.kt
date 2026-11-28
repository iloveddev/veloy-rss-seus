package kg.fs.veylo.rss.data.remote.oauth

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.crypto.RSASSAVerifier
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jwt.SignedJWT
import kg.fs.veylo.rss.core.network.MediaUrlResolver
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.security.PendingAuthTransaction
import kg.fs.veylo.rss.core.security.PkceGenerator
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.URLEncoder
import java.net.UnknownHostException
import java.util.Date
import javax.net.ssl.SSLException

data class ValidatedIdTokenClaims(
    val subject: String,
    val name: String? = null,
    val preferredUsername: String? = null
)

class OAuthClient(
    private val client: OkHttpClient,
    private val authorizationEndpoint: String = NetworkConfig.OAUTH_AUTHORIZATION_ENDPOINT,
    private val tokenEndpoint: String = NetworkConfig.OAUTH_TOKEN_ENDPOINT,
    private val userInfoEndpoint: String = NetworkConfig.OAUTH_USERINFO_ENDPOINT,
    private val jwksUri: String = NetworkConfig.OAUTH_JWKS_URI,
    private val revocationEndpoint: String = NetworkConfig.OAUTH_REVOCATION_ENDPOINT,
    private val issuer: String = NetworkConfig.OAUTH_ISSUER,
    private val clientId: String = NetworkConfig.OAUTH_CLIENT_ID,
    private val redirectUri: String = NetworkConfig.OAUTH_REDIRECT_URI
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun createAuthorizationRequest(nowMillis: Long = System.currentTimeMillis()): Pair<String, PendingAuthTransaction> {
        val codeVerifier = PkceGenerator.generateCodeVerifier()
        val codeChallenge = PkceGenerator.generateCodeChallengeS256(codeVerifier)
        val state = PkceGenerator.generateRandomToken(24)
        val nonce = PkceGenerator.generateRandomToken(24)

        val transaction = PendingAuthTransaction(
            state = state,
            nonce = nonce,
            codeVerifier = codeVerifier,
            createdAtEpochMillis = nowMillis,
            expiresAtEpochMillis = nowMillis + TRANSACTION_TTL_MILLIS
        )

        val url = buildString {
            append(authorizationEndpoint)
            append("?client_id=").append(encode(clientId))
            append("&redirect_uri=").append(encode(redirectUri))
            append("&response_type=code")
            append("&scope=").append(encode(NetworkConfig.OAUTH_SCOPE))
            append("&state=").append(encode(state))
            append("&code_challenge=").append(encode(codeChallenge))
            append("&code_challenge_method=S256")
            append("&nonce=").append(encode(nonce))
        }
        return url to transaction
    }

    fun validateCallbackUri(
        callbackUrl: String,
        pending: PendingAuthTransaction?,
        nowMillis: Long = System.currentTimeMillis()
    ): AppResult<String> {
        val uri = runCatching { URI(callbackUrl) }.getOrNull()
            ?: return AppResult.Failure(AppError.OAuthCallbackMismatch)

        if (!uri.scheme.equals("https", ignoreCase = true) ||
            !uri.host.equals(NetworkConfig.OAUTH_REDIRECT_HOST, ignoreCase = true) ||
            uri.path != NetworkConfig.OAUTH_REDIRECT_PATH
        ) {
            return AppResult.Failure(AppError.OAuthCallbackMismatch)
        }

        val params = parseQueryParams(uri.rawQuery)
        val error = params["error"]
        if (!error.isNullOrBlank()) {
            return AppResult.Failure(AppError.OAuthDenied)
        }

        val tx = pending ?: return AppResult.Failure(AppError.OAuthInvalidState)
        if (nowMillis > tx.expiresAtEpochMillis) {
            return AppResult.Failure(AppError.OAuthExpiredTransaction)
        }

        val returnedState = params["state"]
        if (returnedState.isNullOrBlank() || !constantTimeEquals(returnedState, tx.state)) {
            return AppResult.Failure(AppError.OAuthInvalidState)
        }

        val returnedIssuer = params["iss"]
        if (!returnedIssuer.isNullOrBlank() && returnedIssuer != issuer) {
            return AppResult.Failure(AppError.OAuthCallbackMismatch)
        }

        val code = params["code"]?.takeIf { it.isNotBlank() }
            ?: return AppResult.Failure(AppError.OAuthTokenExchangeFailed)

        return AppResult.Success(code)
    }

    suspend fun exchangeAuthorizationCode(
        code: String,
        codeVerifier: String
    ): AppResult<OAuthTokenResponse> = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("grant_type", "authorization_code")
            .add("client_id", clientId)
            .add("code", code)
            .add("redirect_uri", redirectUri)
            .add("code_verifier", codeVerifier)
            .build()

        executeTokenRequest(formBody)
    }

    suspend fun refreshAccessToken(refreshToken: String): AppResult<OAuthTokenResponse> =
        withContext(Dispatchers.IO) {
            val formBody = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("client_id", clientId)
                .add("refresh_token", refreshToken)
                .build()

            executeTokenRequest(formBody)
        }

    suspend fun validateIdTokenWithJwks(
        idToken: String,
        expectedNonce: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): AppResult<ValidatedIdTokenClaims> = withContext(Dispatchers.IO) {
        val jwkSet = fetchJwkSet() ?: return@withContext AppResult.Failure(AppError.OAuthInvalidIdToken)
        verifyIdTokenAgainstJwkSet(idToken, jwkSet, expectedNonce, nowMillis)
    }

    internal fun verifyIdTokenAgainstJwkSet(
        idToken: String,
        jwkSet: JWKSet,
        expectedNonce: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): AppResult<ValidatedIdTokenClaims> {
        return runCatching {
            val signedJwt = SignedJWT.parse(idToken)
            if (signedJwt.header.algorithm != JWSAlgorithm.RS256) {
                return AppResult.Failure(AppError.OAuthInvalidIdToken)
            }

            val kid = signedJwt.header.keyID
            val candidateKeys = if (!kid.isNullOrBlank()) {
                listOfNotNull(jwkSet.getKeyByKeyId(kid) as? RSAKey)
            } else {
                jwkSet.keys.filterIsInstance<RSAKey>()
            }
            if (candidateKeys.isEmpty()) {
                return AppResult.Failure(AppError.OAuthInvalidIdToken)
            }

            val signatureVerified = candidateKeys.any { rsaKey ->
                runCatching { signedJwt.verify(RSASSAVerifier(rsaKey.toRSAPublicKey())) }.getOrDefault(false)
            }
            if (!signatureVerified) {
                return AppResult.Failure(AppError.OAuthInvalidIdToken)
            }

            val claims = signedJwt.jwtClaimsSet
            if (claims.issuer != issuer) {
                return AppResult.Failure(AppError.OAuthInvalidIdToken)
            }
            if (!claims.audience.contains(clientId)) {
                return AppResult.Failure(AppError.OAuthInvalidIdToken)
            }
            val exp = claims.expirationTime ?: return AppResult.Failure(AppError.OAuthInvalidIdToken)
            val skewDeadline = Date(nowMillis - CLOCK_SKEW_MILLIS)
            if (exp.before(skewDeadline)) {
                return AppResult.Failure(AppError.OAuthInvalidIdToken)
            }
            val subject = claims.subject?.takeIf { it.isNotBlank() }
                ?: return AppResult.Failure(AppError.OAuthInvalidIdToken)

            if (!expectedNonce.isNullOrBlank()) {
                val claimNonce = claims.getStringClaim("nonce")
                if (claimNonce != expectedNonce) {
                    return AppResult.Failure(AppError.OAuthInvalidIdToken)
                }
            }

            AppResult.Success(
                ValidatedIdTokenClaims(
                    subject = subject,
                    name = claims.getStringClaim("name"),
                    preferredUsername = claims.getStringClaim("preferred_username")
                )
            )
        }.getOrElse {
            AppResult.Failure(AppError.OAuthInvalidIdToken)
        }
    }

    suspend fun fetchUserInfo(accessToken: String): AppResult<OidcUserInfoDto> =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(userInfoEndpoint)
                .get()
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    when (response.code) {
                        200 -> {
                            val raw = response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES)
                            val dto = runCatching { json.decodeFromString<OidcUserInfoDto>(raw) }.getOrNull()
                                ?: return@use AppResult.Failure(AppError.InvalidMcpJson)
                            val sanitized = dto.copy(
                                picture = MediaUrlResolver.resolveSeusWebUrl(dto.picture),
                                website = MediaUrlResolver.resolveSeusWebUrl(dto.website),
                                profile = MediaUrlResolver.resolveSeusWebUrl(dto.profile)
                            )
                            AppResult.Success(sanitized)
                        }
                        401, 403 -> AppResult.Failure(AppError.Forbidden)
                        429 -> AppResult.Failure(AppError.RateLimited(response.header("Retry-After")?.toLongOrNull()))
                        else -> AppResult.Failure(AppError.ServerError(response.code))
                    }
                }
            } catch (_: UnknownHostException) {
                AppResult.Failure(AppError.DnsFailure)
            } catch (_: SSLException) {
                AppResult.Failure(AppError.TlsFailure)
            } catch (_: SocketTimeoutException) {
                AppResult.Failure(AppError.Timeout)
            } catch (e: IOException) {
                AppResult.Failure(AppError.Unknown(e.message))
            }
        }

    suspend fun revokeToken(token: String) = withContext(Dispatchers.IO) {
        val formBody = FormBody.Builder()
            .add("token", token)
            .add("client_id", clientId)
            .build()
        val request = Request.Builder()
            .url(revocationEndpoint)
            .post(formBody)
            .build()
        runCatching {
            client.newCall(request).execute().close()
        }
    }

    private fun executeTokenRequest(formBody: FormBody): AppResult<OAuthTokenResponse> {
        val request = Request.Builder()
            .url(tokenEndpoint)
            .post(formBody)
            .header("Accept", "application/json")
            .build()
        return try {
            client.newCall(request).execute().use { response ->
                val raw = response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES)
                if (response.code == 200) {
                    val parsed = runCatching { json.decodeFromString<OAuthTokenResponse>(raw) }.getOrNull()
                        ?: return AppResult.Failure(AppError.OAuthTokenExchangeFailed)
                    AppResult.Success(parsed)
                } else {
                    AppResult.Failure(AppError.OAuthTokenExchangeFailed)
                }
            }
        } catch (_: UnknownHostException) {
            AppResult.Failure(AppError.DnsFailure)
        } catch (_: SSLException) {
            AppResult.Failure(AppError.TlsFailure)
        } catch (_: SocketTimeoutException) {
            AppResult.Failure(AppError.Timeout)
        } catch (_: IOException) {
            AppResult.Failure(AppError.OAuthTokenExchangeFailed)
        }
    }

    private fun fetchJwkSet(): JWKSet? {
        val request = Request.Builder()
            .url(jwksUri)
            .get()
            .header("Accept", "application/json")
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                if (response.code != 200) return null
                val raw = response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES)
                JWKSet.parse(raw)
            }
        }.getOrNull()
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        return rawQuery.split('&').mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else {
                val k = java.net.URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var diff = 0
        for (i in a.indices) {
            diff = diff or (a[i].code xor b[i].code)
        }
        return diff == 0
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    companion object {
        private const val TRANSACTION_TTL_MILLIS = 10 * 60 * 1000L
        private const val CLOCK_SKEW_MILLIS = 60 * 1000L
    }
}
