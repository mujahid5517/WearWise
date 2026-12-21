package com.example.data.notification

import android.content.Context
import com.example.domain.model.WeeklyScheduleItem

class OutfitReminderScheduler(private val context: Context) {
    fun schedule(item: WeeklyScheduleItem) {}

    fun schedule(scheduleId: Long, timeMinutes: Int, dateIso: String) {}

    fun cancel(scheduleId: Long) {}

    fun cancel(dateIso: String) {}

    companion object {
        const val PREFERENCES_NAME = "outfit_reminders_prefs"
        const val KEY_OUTFIT_REMINDERS = "outfit_reminders_enabled"
        private const val LEGACY_PREFERENCES_NAME = "wearwise_notifications"

        fun notificationsEnabled(context: Context): Boolean {
            val currentPreferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            if (currentPreferences.contains(KEY_OUTFIT_REMINDERS)) {
                return currentPreferences.getBoolean(KEY_OUTFIT_REMINDERS, true)
            }
            return context.getSharedPreferences(LEGACY_PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_OUTFIT_REMINDERS, true)
        }

        fun schedule(context: Context) {}

        fun cancel(context: Context) {}
    }
}
