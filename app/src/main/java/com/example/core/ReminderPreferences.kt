package com.example.core

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.reminders.EcoReminderReceiver
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Calendar

private val Context.reminderDataStore by preferencesDataStore(name = "mitigrow_reminders")

data class ReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 8,
    val minute: Int = 0
)

class ReminderPreferences(private val context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val HOUR = intPreferencesKey("daily_reminder_hour")
        val MINUTE = intPreferencesKey("daily_reminder_minute")
    }

    val settingsFlow: Flow<ReminderSettings> = appContext.reminderDataStore.data.map { prefs ->
        ReminderSettings(
            enabled = prefs[Keys.ENABLED] ?: false,
            hour = prefs[Keys.HOUR] ?: 8,
            minute = prefs[Keys.MINUTE] ?: 0
        )
    }

    suspend fun updateReminder(enabled: Boolean, hour: Int, minute: Int) {
        appContext.reminderDataStore.edit { prefs ->
            prefs[Keys.ENABLED] = enabled
            prefs[Keys.HOUR] = hour.coerceIn(0, 23)
            prefs[Keys.MINUTE] = minute.coerceIn(0, 59)
        }
        if (enabled) {
            scheduleInexactDailyReminder(hour, minute)
        } else {
            cancelDailyReminder()
        }
    }

    private fun scheduleInexactDailyReminder(hour: Int, minute: Int) {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = buildPendingIntent()
        val triggerCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerCal.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }

    private fun cancelDailyReminder() {
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(buildPendingIntent())
    }

    private fun buildPendingIntent(): PendingIntent {
        val intent = Intent(appContext, EcoReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            appContext,
            REMINDER_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val REMINDER_REQUEST_CODE = 4401
    }
}
