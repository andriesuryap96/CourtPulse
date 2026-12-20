package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MatchEntity::class,
        PointEventEntity::class,
        PlayerEntity::class,
        RatingHistoryEntity::class,
        EventEntity::class,
        EventParticipantEntity::class,
        EventFixtureEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class CourtPulseDatabase : RoomDatabase() {
    abstract fun matchDao(): MatchDao
    abstract fun playerDao(): PlayerDao
    abstract fun eventDao(): EventDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `players` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `remoteId` TEXT,
                        `displayName` TEXT NOT NULL,
                        `nickname` TEXT NOT NULL,
                        `gender` TEXT NOT NULL,
                        `preferredSport` TEXT NOT NULL,
                        `eloTennis` INTEGER NOT NULL,
                        `eloPadel` INTEGER NOT NULL,
                        `matchesPlayed` INTEGER NOT NULL,
                        `wins` INTEGER NOT NULL,
                        `losses` INTEGER NOT NULL,
                        `draws` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rating_history` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `playerId` INTEGER NOT NULL,
                        `matchId` INTEGER,
                        `sport` TEXT NOT NULL,
                        `ratingBefore` INTEGER NOT NULL,
                        `ratingAfter` INTEGER NOT NULL,
                        `delta` INTEGER NOT NULL,
                        `timestampMs` INTEGER NOT NULL,
                        FOREIGN KEY(`playerId`) REFERENCES `players`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_rating_history_playerId` ON `rating_history` (`playerId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `events` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `remoteId` TEXT,
                        `roomCode` TEXT,
                        `title` TEXT NOT NULL,
                        `sport` TEXT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `partnerMode` TEXT NOT NULL,
                        `courtsCount` INTEGER NOT NULL,
                        `groupCount` INTEGER NOT NULL,
                        `advancePerGroup` INTEGER NOT NULL,
                        `includeThirdPlace` INTEGER NOT NULL,
                        `byeCompensation` INTEGER NOT NULL,
                        `totalRounds` INTEGER NOT NULL,
                        `currentRound` INTEGER NOT NULL,
                        `fixtureConfigJson` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAtMs` INTEGER NOT NULL,
                        `updatedAtMs` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `event_participants` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventId` INTEGER NOT NULL,
                        `seed` INTEGER NOT NULL,
                        `groupIndex` INTEGER,
                        `teamLabel` TEXT NOT NULL,
                        `player1Id` INTEGER,
                        `player2Id` INTEGER,
                        `player1Name` TEXT NOT NULL,
                        `player2Name` TEXT NOT NULL,
                        `player1Gender` TEXT NOT NULL,
                        `player2Gender` TEXT NOT NULL,
                        `byesCount` INTEGER NOT NULL,
                        `bonusCompPoints` INTEGER NOT NULL,
                        FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_event_participants_eventId` ON `event_participants` (`eventId`)")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `event_fixtures` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventId` INTEGER NOT NULL,
                        `stage` TEXT NOT NULL,
                        `roundNumber` INTEGER NOT NULL,
                        `courtNumber` INTEGER NOT NULL,
                        `groupIndex` INTEGER,
                        `bracketSlot` INTEGER NOT NULL,
                        `nextFixtureId` INTEGER,
                        `nextSlotIsTeamA` INTEGER NOT NULL,
                        `sideAParticipantIdsJson` TEXT NOT NULL,
                        `sideBParticipantIdsJson` TEXT NOT NULL,
                        `sideALabel` TEXT NOT NULL,
                        `sideBLabel` TEXT NOT NULL,
                        `linkedMatchId` INTEGER,
                        `scoreA` INTEGER,
                        `scoreB` INTEGER,
                        `winnerSide` TEXT,
                        `isDraw` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        FOREIGN KEY(`eventId`) REFERENCES `events`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_event_fixtures_eventId` ON `event_fixtures` (`eventId`)")
            }
        }

        @Volatile
        private var INSTANCE: CourtPulseDatabase? = null

        fun getInstance(context: Context): CourtPulseDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    CourtPulseDatabase::class.java,
                    "courtpulse.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
