package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.TunnelMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gozarPrefsDataStore by preferencesDataStore(name = "gozar_dns_prefs")

class UserPreferences(private val context: Context) {

    val selectedDnsId: Flow<Long> = context.gozarPrefsDataStore.data.map { prefs ->
        prefs[KEY_SELECTED_DNS_ID] ?: -1L
    }

    val selectedTunnelId: Flow<Long> = context.gozarPrefsDataStore.data.map { prefs ->
        prefs[KEY_SELECTED_TUNNEL_ID] ?: -1L
    }

    val tunnelMode: Flow<TunnelMode> = context.gozarPrefsDataStore.data.map { prefs ->
        val raw = prefs[KEY_TUNNEL_MODE] ?: TunnelMode.DOH.name
        runCatching { TunnelMode.valueOf(raw) }.getOrDefault(TunnelMode.DOH)
    }

    suspend fun setSelectedDnsId(id: Long) {
        context.gozarPrefsDataStore.edit { it[KEY_SELECTED_DNS_ID] = id }
    }

    suspend fun setSelectedTunnelId(id: Long) {
        context.gozarPrefsDataStore.edit { it[KEY_SELECTED_TUNNEL_ID] = id }
    }

    suspend fun setTunnelMode(mode: TunnelMode) {
        context.gozarPrefsDataStore.edit { it[KEY_TUNNEL_MODE] = mode.name }
    }

    companion object {
        private val KEY_SELECTED_DNS_ID = longPreferencesKey("selected_dns_id")
        private val KEY_SELECTED_TUNNEL_ID = longPreferencesKey("selected_tunnel_id")
        private val KEY_TUNNEL_MODE = stringPreferencesKey("tunnel_mode")
    }
}
