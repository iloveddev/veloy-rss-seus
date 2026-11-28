package kg.fs.veylo.rss.data.remote.oauth

import com.nimbusds.jose.JWSAlgorithm
import com.nimbusds.jose.JWSHeader
import com.nimbusds.jose.crypto.RSASSASigner
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jwt.JWTClaimsSet
import com.nimbusds.jwt.SignedJWT
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.security.PendingAuthTransaction
import kg.fs.veylo.rss.core.security.PkceGenerator
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date

class OAuthClientTest {

    private lateinit var server: MockWebServer
    private lateinit var client: OAuthClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = OAuthClient(
            client = OkHttpClient(),
            authorizationEndpoint = "https://s.eus/oauth/authorize",
            tokenEndpoint = server.url("/api/oauth/token").toString(),
            userInfoEndpoint = server.url("/api/oauth/userinfo").toString(),
            jwksUri = server.url("/.well-known/jwks.json").toString(),
            revocationEndpoint = server.url("/api/oauth/revoke").toString()
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `authorization request contains PKCE S256, state, nonce, and minimal scopes`() {
        val (url, tx) = client.createAuthorizationRequest(nowMillis = 1000L)
        assertTrue(url.startsWith("https://s.eus/oauth/authorize?"))
        assertTrue(url.contains("client_id=${NetworkConfig.OAUTH_CLIENT_ID}"))
        assertTrue(url.contains("response_type=code"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("scope=openid+profile"))
        assertTrue(url.contains("state=${tx.state}"))
        assertTrue(url.contains("nonce=${tx.nonce}"))
        assertEquals(
            PkceGenerator.generateCodeChallengeS256(tx.codeVerifier),
            Regex("code_challenge=([^&]+)").find(url)?.groupValues?.get(1)
        )
    }

    @Test
    fun `callback validation checks host, path, state, issuer, expiration, and denial`() {
        val tx = PendingAuthTransaction("state123", "nonce123", "verifier123", 1000L, 60_000L)

        val valid = client.validateCallbackUri(
            "https://veylo.fs.kg/oauth/callback?code=abc&state=state123&iss=https%3A%2F%2Fs.eus",
            tx,
            nowMillis = 5000L
        )
        assertTrue(valid is AppResult.Success && valid.value == "abc")

        val badHost = client.validateCallbackUri("https://evil.com/oauth/callback?code=abc&state=state123", tx, 5000L)
        assertEquals(AppError.OAuthCallbackMismatch, (badHost as AppResult.Failure).error)

        val badState = client.validateCallbackUri("https://veylo.fs.kg/oauth/callback?code=abc&state=wrong", tx, 5000L)
        assertEquals(AppError.OAuthInvalidState, (badState as AppResult.Failure).error)

        val badIssuer = client.validateCallbackUri("https://veylo.fs.kg/oauth/callback?code=abc&state=state123&iss=https://other", tx, 5000L)
        assertEquals(AppError.OAuthCallbackMismatch, (badIssuer as AppResult.Failure).error)

        val expired = client.validateCallbackUri("https://veylo.fs.kg/oauth/callback?code=abc&state=state123", tx, 70_000L)
        assertEquals(AppError.OAuthExpiredTransaction, (expired as AppResult.Failure).error)

        val denied = client.validateCallbackUri("https://veylo.fs.kg/oauth/callback?error=access_denied", tx, 5000L)
        assertEquals(AppError.OAuthDenied, (denied as AppResult.Failure).error)
    }

    @Test
    fun `token exchange handles missing refresh token and omits client_secret`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"access_token":"at_123","token_type":"Bearer","expires_in":3600}"""
            )
        )
        val res = client.exchangeAuthorizationCode("code_xyz", "verifier_abc")
        assertTrue(res is AppResult.Success)
        val token = (res as AppResult.Success).value
        assertEquals("at_123", token.accessToken)
        assertNull(token.refreshToken)

        val recorded = server.takeRequest().body.readUtf8()
        assertFalse(recorded.contains("client_secret"))
        assertTrue(recorded.contains("code_verifier=verifier_abc"))
    }

    @Test
    fun `id token validation verifies RS256 JWKS signature, issuer, audience, nonce, and exp`() {
        val rsaKey: RSAKey = RSAKeyGenerator(2048).keyID("test-kid-1").generate()
        val jwkSet = JWKSet(rsaKey.toPublicJWK())
        val now = 1_700_000_000_000L

        val validClaims = JWTClaimsSet.Builder()
            .issuer(NetworkConfig.OAUTH_ISSUER)
            .audience(NetworkConfig.OAUTH_CLIENT_ID)
            .subject("sub_999")
            .expirationTime(Date(now + 300_000L))
            .claim("nonce", "nonce_ok")
            .claim("preferred_username", "ilove")
            .build()
        val validJwt = SignedJWT(
            JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test-kid-1").build(),
            validClaims
        ).apply { sign(RSASSASigner(rsaKey)) }.serialize()

        val ok = client.verifyIdTokenAgainstJwkSet(validJwt, jwkSet, "nonce_ok", now)
        assertTrue(ok is AppResult.Success)
        assertEquals("sub_999", (ok as AppResult.Success).value.subject)

        val wrongNonce = client.verifyIdTokenAgainstJwkSet(validJwt, jwkSet, "wrong_nonce", now)
        assertTrue(wrongNonce is AppResult.Failure)

        val expired = client.verifyIdTokenAgainstJwkSet(validJwt, jwkSet, "nonce_ok", now + 900_000L)
        assertTrue(expired is AppResult.Failure)
    }

    @Test
    fun `userinfo request attaches bearer token and parses claims`() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"sub":"sub_1","name":"Ilov","preferred_username":"ilove","picture":"https://media.s.eus/a.webp"}"""
            )
        )
        val res = client.fetchUserInfo("my_access_token")
        assertTrue(res is AppResult.Success)
        val info = (res as AppResult.Success).value
        assertEquals("sub_1", info.sub)
        assertEquals("ilove", info.preferredUsername)

        val req = server.takeRequest()
        assertEquals("Bearer my_access_token", req.getHeader("Authorization"))
    }
}
