package com.amarpomo.app.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * One DataStore file for the live stopwatch state and user settings. Live stopwatch
 * timing is monotonic, but the state itself survives rotation, process death and reboot.
 */
val Context.prefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "amarpomo_prefs")
