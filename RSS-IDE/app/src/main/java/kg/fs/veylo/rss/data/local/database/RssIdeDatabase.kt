package kg.fs.veylo.rss.data.local.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import kg.fs.veylo.rss.data.local.dao.AccountDao
import kg.fs.veylo.rss.data.local.dao.NotificationHistoryDao
import kg.fs.veylo.rss.data.local.dao.PublicProfileDao
import kg.fs.veylo.rss.data.local.dao.PublicationDao
import kg.fs.veylo.rss.data.local.dao.SearchHistoryDao
import kg.fs.veylo.rss.data.local.dao.SubscriptionDao
import kg.fs.veylo.rss.data.local.entity.AccountEntity
import kg.fs.veylo.rss.data.local.entity.AccountPublicationEntity
import kg.fs.veylo.rss.data.local.entity.NotificationHistoryEntity
import kg.fs.veylo.rss.data.local.entity.PublicProfileEntity
import kg.fs.veylo.rss.data.local.entity.PublicationEntity
import kg.fs.veylo.rss.data.local.entity.SearchHistoryEntity
import kg.fs.veylo.rss.data.local.entity.SubscriptionEntity

@Database(
    entities = [
        AccountEntity::class,
        PublicProfileEntity::class,
        SubscriptionEntity::class,
        PublicationEntity::class,
        AccountPublicationEntity::class,
        NotificationHistoryEntity::class,
        SearchHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(RoomConverters::class)
abstract class RssIdeDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun publicProfileDao(): PublicProfileDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun publicationDao(): PublicationDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        const val DATABASE_NAME = "rss_ide.db"

        fun create(context: Context): RssIdeDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                RssIdeDatabase::class.java,
                DATABASE_NAME
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        ensureGuestAccountRow(db)
                    }

                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        ensureGuestAccountRow(db)
                    }
                })
                .build()
        }

        private fun ensureGuestAccountRow(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                INSERT OR IGNORE INTO accounts (
                    localAccountId, oauthSubject, username, displayName,
                    avatarUrl, coverUrl, bio, website, profileUrl, locale,
                    lastProfileSync, guestAccount
                ) VALUES ('guest', NULL, NULL, 'Guest', NULL, NULL, NULL, NULL, NULL, NULL, NULL, 1)
                """.trimIndent()
            )
        }
    }
}
