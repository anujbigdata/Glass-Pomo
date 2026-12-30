package com.glasspomo.core.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

val Context.prefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "glasspomo_prefs")
