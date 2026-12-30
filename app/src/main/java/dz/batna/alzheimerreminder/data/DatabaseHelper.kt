package dz.batna.alzheimerreminder.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, "alzheimer_reminder.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE activities (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                photo_path TEXT,
                audio_path TEXT,
                hour INTEGER NOT NULL,
                minute INTEGER NOT NULL,
                days_mask INTEGER NOT NULL DEFAULT 127,
                category INTEGER NOT NULL DEFAULT 0,
                repeat_interval INTEGER NOT NULL DEFAULT 5,
                max_repeats INTEGER NOT NULL DEFAULT 3,
                snooze_min INTEGER NOT NULL DEFAULT 10,
                enabled INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE logs (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                activity_id INTEGER NOT NULL,
                activity_title TEXT NOT NULL,
                scheduled_at INTEGER NOT NULL,
                responded_at INTEGER,
                outcome TEXT NOT NULL,
                attempt INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun insertActivity(item: ActivityItem): Long {
        val cv = ContentValues().apply {
            put("title", item.title)
            put("photo_path", item.photoPath)
            put("audio_path", item.audioPath)
            put("hour", item.hour)
            put("minute", item.minute)
            put("days_mask", item.daysMask)
            put("category", item.category)
            put("repeat_interval", item.repeatIntervalMin)
            put("max_repeats", item.maxRepeats)
            put("snooze_min", item.snoozeMin)
            put("enabled", if (item.enabled) 1 else 0)
        }
        return writableDatabase.insert("activities", null, cv)
    }

    fun updateActivity(item: ActivityItem): Int {
        val cv = ContentValues().apply {
            put("title", item.title)
            put("photo_path", item.photoPath)
            put("audio_path", item.audioPath)
            put("hour", item.hour)
            put("minute", item.minute)
            put("days_mask", item.daysMask)
            put("category", item.category)
            put("repeat_interval", item.repeatIntervalMin)
            put("max_repeats", item.maxRepeats)
            put("snooze_min", item.snoozeMin)
            put("enabled", if (item.enabled) 1 else 0)
        }
        return writableDatabase.update("activities", cv, "id=?", arrayOf(item.id.toString()))
    }

    fun deleteActivity(id: Long): Int =
        writableDatabase.delete("activities", "id=?", arrayOf(id.toString()))

    fun getActivity(id: Long): ActivityItem? {
        readableDatabase.rawQuery("SELECT * FROM activities WHERE id=?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) readActivity(c) else null
        }
    }

    fun getAllActivities(): List<ActivityItem> {
        val list = mutableListOf<ActivityItem>()
        readableDatabase.rawQuery("SELECT * FROM activities ORDER BY hour ASC, minute ASC", null).use { c ->
            while (c.moveToNext()) list.add(readActivity(c))
        }
        return list
    }

    private fun readActivity(c: android.database.Cursor) = ActivityItem(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        title = c.getString(c.getColumnIndexOrThrow("title")),
        photoPath = c.getString(c.getColumnIndexOrThrow("photo_path")),
        audioPath = c.getString(c.getColumnIndexOrThrow("audio_path")),
        hour = c.getInt(c.getColumnIndexOrThrow("hour")),
        minute = c.getInt(c.getColumnIndexOrThrow("minute")),
        daysMask = c.getInt(c.getColumnIndexOrThrow("days_mask")),
        category = c.getInt(c.getColumnIndexOrThrow("category")),
        repeatIntervalMin = c.getInt(c.getColumnIndexOrThrow("repeat_interval")),
        maxRepeats = c.getInt(c.getColumnIndexOrThrow("max_repeats")),
        snoozeMin = c.getInt(c.getColumnIndexOrThrow("snooze_min")),
        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1
    )

    fun insertLog(log: LogItem): Long {
        val cv = ContentValues().apply {
            put("activity_id", log.activityId)
            put("activity_title", log.activityTitle)
            put("scheduled_at", log.scheduledAt)
            if (log.respondedAt != null) put("responded_at", log.respondedAt) else putNull("responded_at")
            put("outcome", log.outcome)
            put("attempt", log.attempt)
        }
        return writableDatabase.insert("logs", null, cv)
    }

    fun getAllLogs(): List<LogItem> {
        val list = mutableListOf<LogItem>()
        readableDatabase.rawQuery("SELECT * FROM logs ORDER BY scheduled_at DESC", null).use { c ->
            while (c.moveToNext()) {
                val respIdx = c.getColumnIndexOrThrow("responded_at")
                list.add(
                    LogItem(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        activityId = c.getLong(c.getColumnIndexOrThrow("activity_id")),
                        activityTitle = c.getString(c.getColumnIndexOrThrow("activity_title")),
                        scheduledAt = c.getLong(c.getColumnIndexOrThrow("scheduled_at")),
                        respondedAt = if (c.isNull(respIdx)) null else c.getLong(respIdx),
                        outcome = c.getString(c.getColumnIndexOrThrow("outcome")),
                        attempt = c.getInt(c.getColumnIndexOrThrow("attempt"))
                    )
                )
            }
        }
        return list
    }
}
