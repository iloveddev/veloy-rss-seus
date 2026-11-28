package kg.fs.veylo.rss.data.local.database

import androidx.room.TypeConverter
import kg.fs.veylo.rss.domain.AvatarEffect
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedStatus
import kg.fs.veylo.rss.domain.NamePerk
import kg.fs.veylo.rss.domain.ProfileBadge
import kg.fs.veylo.rss.domain.PublicStats
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class RoomConverters {

    @TypeConverter
    fun fromDateValidity(value: DateValidity): String = value.name

    @TypeConverter
    fun toDateValidity(raw: String): DateValidity =
        runCatching { DateValidity.valueOf(raw) }.getOrDefault(DateValidity.UNAVAILABLE)

    @TypeConverter
    fun fromFeedStatus(value: FeedStatus): String = value.name

    @TypeConverter
    fun toFeedStatus(raw: String): FeedStatus =
        runCatching { FeedStatus.valueOf(raw) }.getOrDefault(FeedStatus.HEALTHY)

    companion object {
        val json = Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
        }

        fun serializeBlocks(blocks: List<ContentBlock>): String = json.encodeToString(blocks)

        fun deserializeBlocks(raw: String): List<ContentBlock> =
            runCatching { json.decodeFromString<List<ContentBlock>>(raw) }.getOrDefault(emptyList())

        fun serializeStringList(items: List<String>): String = json.encodeToString(items)

        fun deserializeStringList(raw: String?): List<String> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching { json.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())
        }

        fun serializeNamePerk(perk: NamePerk?): String? = perk?.let { json.encodeToString(it) }
        fun deserializeNamePerk(raw: String?): NamePerk? =
            raw?.let { runCatching { json.decodeFromString<NamePerk>(it) }.getOrNull() }

        fun serializeAvatarEffect(effect: AvatarEffect?): String? = effect?.let { json.encodeToString(it) }
        fun deserializeAvatarEffect(raw: String?): AvatarEffect? =
            raw?.let { runCatching { json.decodeFromString<AvatarEffect>(it) }.getOrNull() }

        fun serializeBadges(badges: List<ProfileBadge>): String = json.encodeToString(badges)
        fun deserializeBadges(raw: String?): List<ProfileBadge> {
            if (raw.isNullOrBlank()) return emptyList()
            return runCatching { json.decodeFromString<List<ProfileBadge>>(raw) }.getOrDefault(emptyList())
        }

        fun serializeStats(stats: PublicStats?): String? = stats?.let { json.encodeToString(it) }
        fun deserializeStats(raw: String?): PublicStats? =
            raw?.let { runCatching { json.decodeFromString<PublicStats>(it) }.getOrNull() }
    }
}
