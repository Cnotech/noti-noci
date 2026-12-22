package com.lurenjia534.notificationnotification

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime

// The activity and broadcast receivers serialize all changes on the main thread.
internal class ReminderStore(context: Context) {
    private val prefs = context.getSharedPreferences("PeriodicReminders", Context.MODE_PRIVATE)

    fun observe(onChange: (List<PeriodicReminder>) -> Unit): () -> Unit {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange(read()) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onChange(read())
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun read(): List<PeriodicReminder> {
        val items = JSONArray(prefs.getString("reminders", "[]"))
        return List(items.length()) { index ->
            val item = items.getJSONObject(index)
            PeriodicReminder(
                id = item.getString("id"),
                title = item.getString("title"),
                content = item.getString("content"),
                interval = item.getInt("interval"),
                unit = RepeatUnit.valueOf(item.getString("unit")),
                at = LocalDateTime.parse(item.getString("at")),
                anchorDay = item.getInt("anchorDay"),
                enabled = item.getBoolean("enabled"),
                fromCompletion = item.getBoolean("fromCompletion"),
                refreshAt = item.optLong("refreshAt").takeIf { it > 0 },
                occurrence = item.getString("occurrence"),
            )
        }
    }

    fun write(reminders: List<PeriodicReminder>) {
        val items = JSONArray()
        for (r in reminders) {
            items.put(JSONObject().apply {
                put("id", r.id)
                put("title", r.title)
                put("content", r.content)
                put("interval", r.interval)
                put("unit", r.unit.name)
                put("at", r.at.toString())
                put("anchorDay", r.anchorDay)
                put("enabled", r.enabled)
                put("fromCompletion", r.fromCompletion)
                put("refreshAt", r.refreshAt)
                put("occurrence", r.occurrence)
            })
        }
        prefs.edit { putString("reminders", items.toString()) }
    }
}
