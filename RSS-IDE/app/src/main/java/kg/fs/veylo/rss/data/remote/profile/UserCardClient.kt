package kg.fs.veylo.rss.data.remote.profile

import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.domain.PublicProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.net.UnknownHostException
import javax.net.ssl.SSLException

class UserCardClient(
    private val client: OkHttpClient,
    private val baseOrigin: String = NetworkConfig.SEUS_ORIGIN
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    suspend fun fetchUserCard(username: String): AppResult<PublicProfile> =
        withContext(Dispatchers.IO) {
            val clean = username.trim().removePrefix("@").lowercase()
            if (clean.isEmpty()) {
                return@withContext AppResult.Failure(AppError.InvalidUsername)
            }
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val url = "$baseOrigin/api/users/$encoded/card"

            val request = Request.Builder()
                .url(url)
                .get()
                .header("Accept", "application/json")
                .build()

            try {
                client.newCall(request).execute().use { response ->
                    when (response.code) {
                        200 -> {
                            val raw = response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES)
                            parseUserCard(raw, clean)
                        }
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

    internal fun parseUserCard(
        rawJson: String,
        requestedUsername: String,
        nowMillis: Long = System.currentTimeMillis()
    ): AppResult<PublicProfile> {
        val dto = runCatching {
            json.decodeFromString<UserCardDto>(rawJson)
        }.getOrElse {
            return AppResult.Failure(AppError.InvalidMcpJson)
        }
        return AppResult.Success(dto.toDomain(requestedUsername, nowMillis))
    }
}
