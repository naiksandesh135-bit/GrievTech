package com.grievtech.app.util

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "notification_prefs")

@Singleton
open class NotificationPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val keyNotificationsEnabled = booleanPreferencesKey("notifications_enabled")

    open val notificationsEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[keyNotificationsEnabled] ?: true
    }

    open suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[keyNotificationsEnabled] = enabled
        }
    }
}
