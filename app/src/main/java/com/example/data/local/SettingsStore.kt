package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.GateDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "py_qr_settings")

data class AppSettings(
    val useDemoMode: Boolean = true,
    val serverUrl: String = DEFAULT_EMULATOR_URL,
    val publicKeySpkiB64: String = "",
    val publicKeyFingerprint: String = "",
    val scannerStationCode: String = "PY01",
    val scannerDirection: GateDirection = GateDirection.ENTRY,
) {
    val hasPublicKey: Boolean get() = publicKeySpkiB64.isNotBlank()

    companion object {
        const val DEFAULT_EMULATOR_URL = "http://10.0.2.2:5000"
    }
}

class SettingsStore(private val context: Context) {
    private object Keys {
        val USE_DEMO_MODE = booleanPreferencesKey("use_demo_mode")
        val SERVER_URL = stringPreferencesKey("server_url")
        val PUBLIC_KEY_SPKI = stringPreferencesKey("public_key_spki_b64")
        val PUBLIC_KEY_FP = stringPreferencesKey("public_key_fingerprint")
        val SCANNER_STATION = stringPreferencesKey("scanner_station_code")
        val SCANNER_DIRECTION = stringPreferencesKey("scanner_direction")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val directionRaw = prefs[Keys.SCANNER_DIRECTION] ?: GateDirection.ENTRY.name
        val direction = runCatching { GateDirection.valueOf(directionRaw) }
            .getOrDefault(GateDirection.ENTRY)
        AppSettings(
            useDemoMode = prefs[Keys.USE_DEMO_MODE] ?: true,
            serverUrl = prefs[Keys.SERVER_URL]?.takeIf { it.isNotBlank() }
                ?: AppSettings.DEFAULT_EMULATOR_URL,
            publicKeySpkiB64 = prefs[Keys.PUBLIC_KEY_SPKI].orEmpty(),
            publicKeyFingerprint = prefs[Keys.PUBLIC_KEY_FP].orEmpty(),
            scannerStationCode = prefs[Keys.SCANNER_STATION]?.takeIf { it.isNotBlank() } ?: "PY01",
            scannerDirection = direction,
        )
    }

    suspend fun setUseDemoMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.USE_DEMO_MODE] = enabled }
    }

    suspend fun setServerUrl(url: String) {
        val normalized = normalizeUrl(url)
        context.dataStore.edit { it[Keys.SERVER_URL] = normalized }
    }

    suspend fun savePublicKey(spkiB64: String, fingerprint: String) {
        context.dataStore.edit {
            it[Keys.PUBLIC_KEY_SPKI] = spkiB64
            it[Keys.PUBLIC_KEY_FP] = fingerprint
        }
    }

    suspend fun clearPublicKey() {
        context.dataStore.edit {
            it.remove(Keys.PUBLIC_KEY_SPKI)
            it.remove(Keys.PUBLIC_KEY_FP)
        }
    }

    suspend fun setScannerStation(stationCode: String) {
        context.dataStore.edit { it[Keys.SCANNER_STATION] = stationCode }
    }

    suspend fun setScannerDirection(direction: GateDirection) {
        context.dataStore.edit { it[Keys.SCANNER_DIRECTION] = direction.name }
    }

    companion object {
        fun normalizeUrl(raw: String): String {
            var trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return AppSettings.DEFAULT_EMULATOR_URL
            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                trimmed = "http://$trimmed"
            }
            return trimmed
        }
    }
}
