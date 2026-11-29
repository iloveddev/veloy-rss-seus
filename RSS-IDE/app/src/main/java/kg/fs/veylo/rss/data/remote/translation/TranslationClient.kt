package kg.fs.veylo.rss.data.remote.translation

import android.content.Context
import kg.fs.veylo.rss.core.network.NetworkConfig
import kg.fs.veylo.rss.core.network.readBodyLimited
import kg.fs.veylo.rss.core.utils.AppError
import kg.fs.veylo.rss.core.utils.AppResult
import kg.fs.veylo.rss.domain.AppLanguage
import kg.fs.veylo.rss.domain.ContentBlock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.security.MessageDigest
import javax.net.ssl.SSLException

@Serializable
private data class MyMemoryResponseDto(
    val responseStatus: Int? = null,
    val responseDetails: String? = null,
    val responseData: MyMemoryResponseDataDto? = null
)

@Serializable
private data class MyMemoryResponseDataDto(
    val translatedText: String? = null,
    val detectedLanguage: String? = null
)

@Serializable
private data class TranslationCacheEntry(
    val key: String,
    val translatedText: String,
    val detectedSourceLanguage: String? = null,
    val cachedAtMillis: Long
)

@Serializable
private data class TranslationCacheEnvelope(
    val entries: List<TranslationCacheEntry> = emptyList()
)

data class TranslatedPublicationState(
    val title: String,
    val summary: String,
    val blocks: List<ContentBlock>,
    val detectedSourceLanguage: String? = null
)

/**
 * Unauthenticated on-demand translation client backed by MyMemory public API.
 * Strictly sends only selected public post/comment/bio text — never OAuth tokens,
 * cookies, or account credentials — and preserves links, @mentions, #hashtags,
 * and non-textual structural ContentBlocks.
 */
class TranslationClient(
    private val client: OkHttpClient,
    context: Context? = null,
    private val endpointUrl: String = NetworkConfig.MYMEMORY_TRANSLATE_ENDPOINT
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val cacheFile: File? = context?.applicationContext?.cacheDir?.let {
        File(it, "veylo_translations_v1.json")
    }
    private val cacheMutex = Mutex()
    private val memoryCache = LinkedHashMap<String, TranslationCacheEntry>(MAX_CACHE_ENTRIES, 0.75f, true)
    private var cacheLoaded = false

    suspend fun translateText(
        rawText: String,
        targetLanguage: AppLanguage
    ): AppResult<String> = withContext(Dispatchers.IO) {
        val text = rawText.trim()
        if (text.isEmpty()) return@withContext AppResult.Success("")

        val cacheKey = "${targetLanguage.myMemoryCode}::${sha256(text)}"
        getCachedTranslation(cacheKey)?.let {
            return@withContext AppResult.Success(it.translatedText)
        }

        // Protect URLs, @mentions, and #hashtags so machine translation never mutates handles or URLs
        val protected = protectTokens(text)
        val chunks = splitIntoSafeChunks(protected.maskedText, MAX_CHUNK_CHARS)
        val translatedChunks = mutableListOf<String>()

        for (chunk in chunks) {
            if (chunk.isBlank()) {
                translatedChunks += chunk
                continue
            }
            when (val res = translateChunk(chunk, targetLanguage.myMemoryCode)) {
                is AppResult.Failure -> return@withContext res
                is AppResult.Success -> translatedChunks += res.value
            }
        }

        val combined = restoreTokens(
            text = translatedChunks.joinToString("\n"),
            tokens = protected.tokens
        ).trim()

        putCachedTranslation(
            TranslationCacheEntry(
                key = cacheKey,
                translatedText = combined,
                cachedAtMillis = System.currentTimeMillis()
            )
        )
        AppResult.Success(combined)
    }

    suspend fun translatePublicationContent(
        title: String,
        summary: String,
        blocks: List<ContentBlock>,
        targetLanguage: AppLanguage
    ): AppResult<TranslatedPublicationState> = withContext(Dispatchers.IO) {
        val translatedTitle = when (val t = translateText(title, targetLanguage)) {
            is AppResult.Failure -> return@withContext t
            is AppResult.Success -> t.value
        }

        val translatedSummary = if (summary.isBlank()) {
            ""
        } else {
            when (val s = translateText(summary, targetLanguage)) {
                is AppResult.Failure -> summary
                is AppResult.Success -> s.value
            }
        }

        val translatedBlocks = mutableListOf<ContentBlock>()
        for (block in blocks) {
            translatedBlocks += when (block) {
                is ContentBlock.Paragraph -> {
                    val tr = (translateText(block.text, targetLanguage) as? AppResult.Success)?.value
                    if (tr != null) {
                        ContentBlock.Paragraph(
                            text = tr,
                            styles = emptyList(),
                            links = findPreservedLinks(tr, block.links.map { it.url })
                        )
                    } else {
                        block
                    }
                }
                is ContentBlock.Heading -> {
                    val tr = (translateText(block.text, targetLanguage) as? AppResult.Success)?.value
                    if (tr != null) block.copy(text = tr) else block
                }
                is ContentBlock.Blockquote -> {
                    val tr = (translateText(block.text, targetLanguage) as? AppResult.Success)?.value
                    if (tr != null) {
                        ContentBlock.Blockquote(
                            text = tr,
                            styles = emptyList(),
                            links = findPreservedLinks(tr, block.links.map { it.url })
                        )
                    } else {
                        block
                    }
                }
                is ContentBlock.ListBlock -> {
                    val mappedItems = block.items.map { item ->
                        val tr = (translateText(item.text, targetLanguage) as? AppResult.Success)?.value
                        if (tr != null) {
                            ContentBlock.Paragraph(
                                text = tr,
                                styles = emptyList(),
                                links = findPreservedLinks(tr, item.links.map { it.url })
                            )
                        } else {
                            item
                        }
                    }
                    block.copy(items = mappedItems)
                }
                is ContentBlock.CodeBlock,
                is ContentBlock.ImageBlock,
                is ContentBlock.TableBlock,
                is ContentBlock.LinkCard,
                is ContentBlock.RestrictedNotice,
                ContentBlock.Divider -> block
            }
        }

        AppResult.Success(
            TranslatedPublicationState(
                title = translatedTitle,
                summary = translatedSummary,
                blocks = translatedBlocks
            )
        )
    }

    private fun findPreservedLinks(
        translatedText: String,
        originalUrls: List<String>
    ): List<kg.fs.veylo.rss.domain.InlineLinkSpan> {
        if (originalUrls.isEmpty()) return emptyList()
        val spans = mutableListOf<kg.fs.veylo.rss.domain.InlineLinkSpan>()
        val urlRegex = Regex("""https?://[^\s<>"')\]]+""")
        for (m in urlRegex.findAll(translatedText)) {
            val cleaned = m.value.trimEnd('.', ',', ';', ')', ']')
            spans += kg.fs.veylo.rss.domain.InlineLinkSpan(
                start = m.range.first,
                end = m.range.first + cleaned.length,
                url = cleaned
            )
        }
        return spans
    }

    private fun translateChunk(chunk: String, targetCode: String): AppResult<String> {
        val url = endpointUrl.toHttpUrl().newBuilder()
            .addQueryParameter("q", chunk)
            .addQueryParameter("langpair", "Autodetect|$targetCode")
            .build()

        val request = Request.Builder()
            .url(url)
            .get()
            .header("Accept", "application/json")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val raw = response.readBodyLimited(NetworkConfig.MAX_JSON_BYTES)
                        val dto = runCatching {
                            json.decodeFromString<MyMemoryResponseDto>(raw)
                        }.getOrElse {
                            return AppResult.Failure(AppError.InvalidMcpJson)
                        }
                        if (dto.responseStatus != null && dto.responseStatus != 200) {
                            return if (dto.responseStatus == 429) {
                                AppResult.Failure(AppError.RateLimited(null))
                            } else {
                                AppResult.Failure(AppError.ServerError(dto.responseStatus))
                            }
                        }
                        val translated = dto.responseData?.translatedText?.trim()
                        if (translated.isNullOrBlank()) {
                            AppResult.Failure(AppError.Unknown("EMPTY_TRANSLATION"))
                        } else {
                            AppResult.Success(translated)
                        }
                    }
                    429 -> AppResult.Failure(AppError.RateLimited(response.header("Retry-After")?.toLongOrNull()))
                    in 500..599 -> AppResult.Failure(AppError.ServerError(response.code))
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

    private suspend fun getCachedTranslation(key: String): TranslationCacheEntry? = cacheMutex.withLock {
        ensureCacheLoadedLocked()
        val entry = memoryCache[key] ?: return@withLock null
        if (System.currentTimeMillis() - entry.cachedAtMillis > CACHE_TTL_MS) {
            memoryCache.remove(key)
            return@withLock null
        }
        entry
    }

    private suspend fun putCachedTranslation(entry: TranslationCacheEntry) = cacheMutex.withLock {
        ensureCacheLoadedLocked()
        memoryCache[entry.key] = entry
        while (memoryCache.size > MAX_CACHE_ENTRIES) {
            val eldestKey = memoryCache.keys.firstOrNull() ?: break
            memoryCache.remove(eldestKey)
        }
        persistCacheLocked()
    }

    private fun ensureCacheLoadedLocked() {
        if (cacheLoaded) return
        cacheLoaded = true
        val file = cacheFile ?: return
        if (!file.exists()) return
        runCatching {
            val env = json.decodeFromString<TranslationCacheEnvelope>(file.readText(Charsets.UTF_8))
            val now = System.currentTimeMillis()
            env.entries
                .filter { now - it.cachedAtMillis <= CACHE_TTL_MS }
                .forEach { memoryCache[it.key] = it }
        }
    }

    private fun persistCacheLocked() {
        val file = cacheFile ?: return
        runCatching {
            val env = TranslationCacheEnvelope(entries = memoryCache.values.toList())
            file.writeText(json.encodeToString(env), Charsets.UTF_8)
        }
    }

    private data class ProtectedText(
        val maskedText: String,
        val tokens: List<Pair<String, String>>
    )

    private fun protectTokens(text: String): ProtectedText {
        val tokens = mutableListOf<Pair<String, String>>()
        val pattern = Regex("""https?://[^\s<>"')\]]+|(?<!\S)@[a-zA-Z0-9._-]{2,64}|(?<!\S)#[^\s#.,;:!?()\[\]]{1,64}""")
        var idx = 0
        val replaced = pattern.replace(text) { m ->
            val placeholder = "__VT${idx++}__"
            tokens += placeholder to m.value
            placeholder
        }
        return ProtectedText(replaced, tokens)
    }

    private fun restoreTokens(text: String, tokens: List<Pair<String, String>>): String {
        var result = text
        tokens.forEach { (placeholder, original) ->
            // Handle occasional spacing injected by translators around underscores/tokens
            val looseRegex = Regex("""_*\s*VT\s*${placeholder.removePrefix("__VT").removeSuffix("__")}\s*_*""", RegexOption.IGNORE_CASE)
            result = if (result.contains(placeholder)) {
                result.replace(placeholder, original)
            } else {
                result.replace(looseRegex, original)
            }
        }
        return result
    }

    internal fun splitIntoSafeChunks(text: String, maxChars: Int = MAX_CHUNK_CHARS): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val out = mutableListOf<String>()
        val paragraphs = text.split('\n')
        val current = StringBuilder()

        fun flushCurrent() {
            if (current.isNotEmpty()) {
                out += current.toString().trim()
                current.clear()
            }
        }

        for (para in paragraphs) {
            if (para.length > maxChars) {
                flushCurrent()
                var start = 0
                while (start < para.length) {
                    val hardEnd = (start + maxChars).coerceAtMost(para.length)
                    var splitAt = hardEnd
                    if (hardEnd < para.length) {
                        val lastSpace = para.lastIndexOf(' ', hardEnd - 1)
                        if (lastSpace > start + maxChars / 2) {
                            splitAt = lastSpace + 1
                        }
                    }
                    out += para.substring(start, splitAt).trim()
                    start = splitAt
                }
            } else if (current.length + para.length + 1 > maxChars) {
                flushCurrent()
                current.append(para)
            } else {
                if (current.isNotEmpty()) current.append('\n')
                current.append(para)
            }
        }
        flushCurrent()
        return out.ifEmpty { listOf(text) }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAX_CHUNK_CHARS = 420
        private const val MAX_CACHE_ENTRIES = 250
        private const val CACHE_TTL_MS = 7L * 24L * 60L * 60L * 1000L

        private val HIRAGANA_KATAKANA = Regex("""[\u3040-\u309F\u30A0-\u30FF]""")
        private val HAN_REGEX = Regex("""[\u4E00-\u9FFF]""")
        private val HANGUL_REGEX = Regex("""[\uAC00-\uD7AF\u1100-\u11FF]""")

        private val ES_CUES = Regex("""\b(el|la|los|las|de|que|por|para|con|una|como|pero|más|esta|este|muy)\b|[áéíóúñ¿¡]""", RegexOption.IGNORE_CASE)
        private val EN_CUES = Regex("""\b(the|and|for|with|that|this|from|your|are|was|have|will|into|about)\b""", RegexOption.IGNORE_CASE)
        private val IT_CUES = Regex("""\b(il|lo|gli|della|degli|che|per|con|una|sono|come|anche|questo|questa)\b|[àèéìòù]""", RegexOption.IGNORE_CASE)

        /**
         * Heuristic used to highlight when a post/bio/comment appears to be in a different language
         * from the active app UI language. Users can also trigger translation explicitly anytime.
         */
        fun isLikelyDifferentLanguage(text: String?, targetLanguage: AppLanguage): Boolean {
            val clean = text?.trim().orEmpty()
            if (clean.length < 4) return false

            val hasKana = HIRAGANA_KATAKANA.containsMatchIn(clean)
            val hasHan = HAN_REGEX.containsMatchIn(clean)
            val hasHangul = HANGUL_REGEX.containsMatchIn(clean)

            return when (targetLanguage) {
                AppLanguage.JA -> !(hasKana || hasHan)
                AppLanguage.ZH_HANS -> !(hasHan && !hasKana)
                AppLanguage.KO -> !hasHangul
                AppLanguage.ES -> {
                    if (hasKana || hasHan || hasHangul) return true
                    val esHits = ES_CUES.findAll(clean).count()
                    val enHits = EN_CUES.findAll(clean).count()
                    val itHits = IT_CUES.findAll(clean).count()
                    enHits >= 2 && esHits == 0 || itHits >= 2 && esHits == 0
                }
                AppLanguage.EN -> {
                    if (hasKana || hasHan || hasHangul) return true
                    val enHits = EN_CUES.findAll(clean).count()
                    val esHits = ES_CUES.findAll(clean).count()
                    val itHits = IT_CUES.findAll(clean).count()
                    (esHits >= 2 || itHits >= 2) && enHits == 0
                }
                AppLanguage.IT -> {
                    if (hasKana || hasHan || hasHangul) return true
                    val itHits = IT_CUES.findAll(clean).count()
                    val enHits = EN_CUES.findAll(clean).count()
                    val esHits = ES_CUES.findAll(clean).count()
                    (enHits >= 2 || esHits >= 2) && itHits == 0
                }
            }
        }
    }
}
