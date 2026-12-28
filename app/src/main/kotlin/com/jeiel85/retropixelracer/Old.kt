package com.jeiel85.retropixelracer

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.util.Log

/**
 * What a player of the first game (1.5 and before) had. Its cars, upgrades and tracks are gone with it, so all of it is paid back in coins once:
 * what was left, what the upgrades had cost (a level n cost n × 250) and what the tracks had cost.
 */
object Old {
    private const val NAME = "retro_racing_db"
    private val TRACKS = mapOf("track_desert" to 300, "track_neon" to 800, "track_snow" to 1200, "track_volcano" to 1800, "track_space" to 2500)
    fun coins(context: Context): Int {
        val file = context.getDatabasePath(NAME); if (!file.exists()) return 0
        return try {
            SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                var sum = 0
                db.rawQuery("SELECT coins, engineLevel, handlingLevel, speedLevel FROM user_profile LIMIT 1", null).use { c -> if (c.moveToFirst()) sum += c.getInt(0).coerceAtLeast(0) + (1..3).sumOf { spent(c.getInt(it)) } }
                db.rawQuery("SELECT trackId FROM track_states WHERE unlocked = 1", null).use { c -> while (c.moveToNext()) sum += TRACKS[c.getString(0)] ?: 0 }
                sum.coerceAtMost(200_000)
            }
        } catch (e: SQLiteException) { Log.w("racer", "the old game's save cannot be read", e); 0 }
    }
    /** From level 1 to `level`. */
    internal fun spent(level: Int) = (1 until level.coerceIn(1, 10)).sumOf { it * 250 }
}
