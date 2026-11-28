package kg.fs.veylo.rss.data.remote.rss

import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

sealed class RssFetchOutcome {
    data object NotModified : RssFetchOutcome()
    data class Content(
        val xml: String,
        val etag: String?,
        val lastModified: String?
    ) : RssFetchOutcome()
}

class RssClient(
    private val client: OkHttpClient
) {
    suspend fun fetchFeed(
        rssUrl: String,
        etag: String? = null,
        lastModified: String? = null
    ): AppResult<RssFetchOutcome> = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(rssUrl)
            .get()
            .header("Accept", "application/rss+xml, application/xml, text/xml;q=0.9")

        if (!etag.isNullOrBlank()) {
            builder.header("If-None-Match", etag)
        }
        if (!lastModified.isNullOrBlank()) {
            builder.header("If-Modified-Since", lastModified)
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val xml = response.readBodyLimited(NetworkConfig.MAX_RSS_BYTES)
                        AppResult.Success(
                            RssFetchOutcome.Content(
                                xml = xml,
                                etag = response.header("ETag"),
                                lastModified = response.header("Last-Modified")
                            )
                        )
                    }
                    304 -> AppResult.Success(RssFetchOutcome.NotModified)
                    403 -> AppResult.Failure(AppError.Forbidden)
                    404 -> AppResult.Failure(AppError.NotFound)
                    429 -> {
                        val retryAfter = response.header("Retry-After")?.toLongOrNull()
                        AppResult.Failure(AppError.RateLimited(retryAfter))
                    }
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
}
