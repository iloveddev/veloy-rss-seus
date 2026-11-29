package kg.fs.veylo.rss.core.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Provides isolated OkHttpClient instances per logical API surface so OAuth credentials
 * can never leak to public MCP search, User Card, RSS feeds, or media CDN requests.
 */
class HttpClients {

    private val httpsOnlyInterceptor = Interceptor { chain ->
        val request = chain.request()
        if (!request.url.isHttps) {
            throw IOException("Blocked non-HTTPS request to ${request.url.host}")
        }
        val withUa = request.newBuilder()
            .header("User-Agent", NetworkConfig.USER_AGENT)
            .build()
        chain.proceed(withUa)
    }

    private val sameOriginSeusRedirectGuard = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.isRedirect) {
            val location = response.header("Location")
            if (location != null) {
                val resolved = request.url.resolve(location)
                if (resolved == null || !resolved.isHttps || resolved.host != NetworkConfig.SEUS_HOST) {
                    response.close()
                    throw IOException("Blocked unsafe cross-origin redirect from ${request.url.host}")
                }
            }
        }
        response
    }

    private fun baseBuilder(followRedirects: Boolean = true): OkHttpClient.Builder {
        return OkHttpClient.Builder()
            .connectTimeout(NetworkConfig.CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(NetworkConfig.READ_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .callTimeout(NetworkConfig.CALL_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .followRedirects(followRedirects)
            .followSslRedirects(followRedirects)
            .retryOnConnectionFailure(true)
            .addInterceptor(httpsOnlyInterceptor)
    }

    val oauthClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = false).build()
    }

    val mcpClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = false).build()
    }

    val userCardClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = true)
            .addNetworkInterceptor(sameOriginSeusRedirectGuard)
            .build()
    }

    val rssClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = true)
            .addNetworkInterceptor(sameOriginSeusRedirectGuard)
            .build()
    }

    val mediaClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = true).build()
    }

    private val githubRedirectGuard = Interceptor { chain ->
        val request = chain.request()
        val response = chain.proceed(request)
        if (response.isRedirect) {
            val location = response.header("Location")
            if (location != null) {
                val resolved = request.url.resolve(location)
                val host = resolved?.host?.lowercase()
                val allowed = resolved != null && resolved.isHttps && host != null && (
                    host in NetworkConfig.ALLOWED_GITHUB_HOSTS ||
                        host.endsWith(".githubusercontent.com") ||
                        host.endsWith(".github.com")
                    )
                if (!allowed) {
                    response.close()
                    throw IOException("Blocked unsafe redirect from ${request.url.host}")
                }
            }
        }
        response
    }

    val translationClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = false).build()
    }

    val githubClient: OkHttpClient by lazy {
        baseBuilder(followRedirects = true)
            .readTimeout(60L, TimeUnit.SECONDS)
            .callTimeout(180L, TimeUnit.SECONDS)
            .addNetworkInterceptor(githubRedirectGuard)
            .build()
    }
}

fun Response.readBodyLimited(maxBytes: Long): String {
    val body = this.body ?: return ""
    val source = body.source()
    source.request(maxBytes + 1)
    if (source.buffer.size > maxBytes) {
        throw IOException("Response exceeded maximum allowed size ($maxBytes bytes)")
    }
    return source.buffer.clone().readUtf8()
}
