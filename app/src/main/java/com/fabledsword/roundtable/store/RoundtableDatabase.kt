package com.fabledsword.roundtable.store

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/**
 * The on-device store.
 *
 * One entity today. It is a database rather than a file because the transcript
 * query, the outbox sweep and the eviction pass are all queries, and doing them
 * over a serialized blob would mean loading every message to answer any of them.
 */
@Database(entities = [MessageEntity::class], version = 4, exportSchema = true)
abstract class RoundtableDatabase : RoomDatabase() {
    abstract fun messages(): MessageDao

    companion object {
        const val NAME = "roundtable.db"

        /**
         * Queued images (v2).
         *
         * Written as a real migration rather than left to the destructive
         * fallback, which is fine for the cache half and not for this one: the
         * fallback would drop the outbox, and an unsent message is the one thing
         * in this database that cannot be fetched again.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE messages ADD COLUMN localImage TEXT")
                connection.execSQL("ALTER TABLE messages ADD COLUMN mediaId TEXT")
            }
        }

        /**
         * Queued files (v3).
         *
         * A real migration for the same reason as v2: the destructive fallback
         * would drop the outbox, and an unsent message is the one thing in this
         * database that cannot be fetched again.
         *
         * Only the name is new. A queued file reuses `localImage` for the copy
         * and `mediaId` for the uploaded asset — this column is what tells the
         * two apart, and what the upload has to be named to be accepted.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE messages ADD COLUMN localFileName TEXT")
            }
        }

        /**
         * Queued mentions (v4).
         *
         * A real migration for the third time and the same reason: the
         * destructive fallback would drop the outbox, and an unsent message is
         * the one thing here that cannot be fetched again.
         *
         * The doc is built when the message is SENT, which can be a reboot
         * after it was typed — so who it mentions has to survive on the row
         * rather than in the composer's memory.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE messages ADD COLUMN mentionsJson TEXT")
            }
        }
    }
}
