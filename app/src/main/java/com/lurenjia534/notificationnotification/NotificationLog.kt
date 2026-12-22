package com.lurenjia534.notificationnotification

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val logTimeFormatter = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss XXX", Locale.ROOT)

internal fun formatNotificationLogTime(time: ZonedDateTime): String = logTimeFormatter.format(time)

internal data class NotificationLogEntry(val time: String, val message: String)

internal class NotificationLog(context: Context) {
    private val preferences = context.getSharedPreferences("NotificationLog", Context.MODE_PRIVATE)

    fun record(message: String) {
        val time = formatNotificationLogTime(ZonedDateTime.now())
        synchronized(lock) {
            val entries = storedEntries()
            entries.put(JSONObject().put("time", time).put("message", message))
            while (entries.length() > MAX_ENTRIES) {
                entries.remove(0)
            }
            preferences.edit { putString(ENTRIES_KEY, entries.toString()) }
        }
        Log.i(TAG, message)
    }

    fun clear() = synchronized(lock) {
        preferences.edit { remove(ENTRIES_KEY) }
    }

    fun observe(onChange: (List<NotificationLogEntry>) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == ENTRIES_KEY) onChange(read())
        }
        preferences.registerOnSharedPreferenceChangeListener(listener)
        onChange(read())
        return { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    private fun read(): List<NotificationLogEntry> {
        val entries = storedEntries()
        return buildList {
            for (index in entries.length() - 1 downTo 0) {
                val entry = entries.optJSONObject(index) ?: continue
                add(NotificationLogEntry(entry.optString("time"), entry.optString("message")))
            }
        }
    }

    private fun storedEntries(): JSONArray = try {
        JSONArray(preferences.getString(ENTRIES_KEY, "[]"))
    } catch (_: JSONException) {
        JSONArray()
    }

    private companion object {
        const val TAG = "NotificationLog"
        const val ENTRIES_KEY = "entries"
        const val MAX_ENTRIES = 100
        val lock = Any()
    }
}
