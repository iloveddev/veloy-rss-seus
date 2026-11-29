package kg.fs.veylo.rss.update.data

import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.coroutines.coroutineContext

sealed interface RemoteFetchOutcome {
    data class Ok(val body: String, val etag: String?) : RemoteFetchOutcome
    data object NotModified : RemoteFetchOutcome
    data object NotFound : RemoteFetchOutcome
    data class RateLimited(val detail: String) : RemoteFetchOutcome
    data class Failure(val detail: String) : RemoteFetchOutcome
}

class GitHubUpdateClient(
    private val client: OkHttpClient,
    private val latestReleaseUrl: String = NetworkConfig.GITHUB_LATEST_RELEASE_URL,
    private val unversionedPolicyUrl: String = NetworkConfig.GITHUB_UNVERSIONED_POLICY_URL,
    private val enforceGitHubHostForDownloads: Boolean = true
) {

    suspend fun fetchLatestReleaseRaw(ifNoneMatchEtag: String? = null): RemoteFetchOutcome =
        fetchText(
            url = latestReleaseUrl,
            ifNoneMatchEtag = ifNoneMatchEtag,
            isGitHubApi = true,
            maxBytes = MAX_RELEASE_JSON_BYTES
        )

    suspend fun fetchUnversionedPolicyRaw(ifNoneMatchEtag: String? = null): RemoteFetchOutcome =
        fetchText(
            url = unversionedPolicyUrl,
            ifNoneMatchEtag = ifNoneMatchEtag,
            isGitHubApi = false,
            maxBytes = MAX_POLICY_JSON_BYTES
        )

    suspend fun fetchSmallTextAsset(url: String): String? = withContext(Dispatchers.IO) {
        if (!isAllowedDownloadUrl(url)) return@withContext null
        val request = Request.Builder()
            .url(url)
            .get()
            .build()
        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.readBodyLimited(64 * 1024L)
            }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun downloadApkToFile(
        downloadUrl: String,
        targetFile: File,
        expectedSizeHint: Long,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onActiveCall: (Call?) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!isAllowedDownloadUrl(downloadUrl)) {
            return@withContext Result.failure(IOException("Disallowed APK download URL"))
        }

        targetFile.parentFile?.mkdirs()
        val tempFile = File(targetFile.parentFile, "${targetFile.name}.part")
        if (tempFile.exists()) tempFile.delete()

        val request = Request.Builder()
            .url(downloadUrl)
            .header("Accept", "application/octet-stream")
            .get()
            .build()

        val call = client.newCall(request)
        onActiveCall(call)

        try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IOException("HTTP ${response.code} downloading APK")
                    )
                }
                val body = response.body ?: return@withContext Result.failure(
                    IOException("Empty APK response body")
                )
                val contentLength = body.contentLength().takeIf { it > 0L } ?: expectedSizeHint
                val totalBytes = if (contentLength > 0L) contentLength else -1L
                if (totalBytes > MAX_APK_BYTES) {
                    return@withContext Result.failure(IOException("APK exceeds maximum size limit"))
                }

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastProgressEmit = 0L
                        onProgress(0L, totalBytes)

                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) {
                                throw IOException("APK exceeded 150 MB safety cap")
                            }
                            output.write(buffer, 0, read)

                            val now = System.currentTimeMillis()
                            if (now - lastProgressEmit >= 80L || (totalBytes > 0L && downloaded >= totalBytes)) {
                                lastProgressEmit = now
                                onProgress(downloaded, totalBytes)
                            }
                        }
                        output.fd.sync()
                        onProgress(downloaded, if (totalBytes > 0L) totalBytes else downloaded)
                    }
                }
            }

            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            Result.success(targetFile)
        } catch (ce: CancellationException) {
            call.cancel()
            tempFile.delete()
            throw ce
        } catch (t: Throwable) {
            tempFile.delete()
            Result.failure(t)
        } finally {
            onActiveCall(null)
        }
    }

    private suspend fun fetchText(
        url: String,
        ifNoneMatchEtag: String?,
        isGitHubApi: Boolean,
        maxBytes: Long
    ): RemoteFetchOutcome = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(url)
            .get()
        if (isGitHubApi) {
            builder.header("Accept", "application/vnd.github+json")
            builder.header("X-GitHub-Api-Version", "2022-11-28")
        } else {
            builder.header("Accept", "application/json")
        }
        if (!ifNoneMatchEtag.isNullOrBlank()) {
            builder.header("If-None-Match", ifNoneMatchEtag)
        }

        try {
            client.newCall(builder.build()).execute().use { response ->
                when (response.code) {
                    304 -> RemoteFetchOutcome.NotModified
                    404 -> RemoteFetchOutcome.NotFound
                    403, 429 -> RemoteFetchOutcome.RateLimited("HTTP ${response.code}")
                    in 200..299 -> {
                        val text = response.readBodyLimited(maxBytes)
                        val etag = response.header("ETag")
                        RemoteFetchOutcome.Ok(text, etag)
                    }
                    else -> RemoteFetchOutcome.Failure("HTTP ${response.code}")
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            RemoteFetchOutcome.Failure(t.message ?: t::class.java.simpleName)
        }
    }

    private fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        val parsed = rawUrl.toHttpUrlOrNull() ?: return false
        if (!enforceGitHubHostForDownloads) return true
        if (!parsed.isHttps) return false
        val host = parsed.host.lowercase()
        return host in NetworkConfig.ALLOWED_GITHUB_HOSTS ||
            host.endsWith(".githubusercontent.com") ||
            host.endsWith(".github.com")
    }

    companion object {
        private const val MAX_RELEASE_JSON_BYTES = 1024L * 1024L
        private const val MAX_POLICY_JSON_BYTES = 256L * 1024L
        private const val MAX_APK_BYTES = 150L * 1024L * 1024L
    }
}
