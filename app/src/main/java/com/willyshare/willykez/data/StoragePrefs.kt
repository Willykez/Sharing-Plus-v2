package com.willyshare.willykez.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.storagePrefsDataStore by preferencesDataStore(name = "spark_storage_prefs")

class StoragePrefs(private val context: Context) {
    private object Keys {
        val RECEIVE_TREE_URI = stringPreferencesKey("receive_tree_uri")
        val BLE_FAST_DISCOVERY = booleanPreferencesKey("ble_fast_discovery")
        val DEVICE_ALIAS = stringPreferencesKey("device_alias")
        val AUTO_RESUME_ENABLED = booleanPreferencesKey("auto_resume_enabled")
        val VERIFY_CHECKSUM_ENABLED = booleanPreferencesKey("verify_checksum_enabled")
        val HIGH_SPEED_DEFAULT = booleanPreferencesKey("high_speed_default")
    }

    val receiveTreeUri: Flow<String?> =
        context.storagePrefsDataStore.data.map { it[Keys.RECEIVE_TREE_URI] }

    val bleFastDiscoveryEnabled: Flow<Boolean> =
        context.storagePrefsDataStore.data.map { it[Keys.BLE_FAST_DISCOVERY] ?: true }

    val deviceAlias: Flow<String> =
        context.storagePrefsDataStore.data.map { it[Keys.DEVICE_ALIAS].orEmpty() }

    val autoResumeEnabled: Flow<Boolean> =
        context.storagePrefsDataStore.data.map { it[Keys.AUTO_RESUME_ENABLED] ?: true }

    val verifyChecksumEnabled: Flow<Boolean> =
        context.storagePrefsDataStore.data.map { it[Keys.VERIFY_CHECKSUM_ENABLED] ?: true }

    val highSpeedDefaultEnabled: Flow<Boolean> =
        context.storagePrefsDataStore.data.map { it[Keys.HIGH_SPEED_DEFAULT] ?: true }

    suspend fun setReceiveTreeUri(uriString: String?) {
        context.storagePrefsDataStore.edit { prefs ->
            if (uriString == null) prefs.remove(Keys.RECEIVE_TREE_URI)
            else prefs[Keys.RECEIVE_TREE_URI] = uriString
        }
    }

    suspend fun setBleFastDiscoveryEnabled(enabled: Boolean) {
        context.storagePrefsDataStore.edit { it[Keys.BLE_FAST_DISCOVERY] = enabled }
    }

    suspend fun setDeviceAlias(alias: String) {
        context.storagePrefsDataStore.edit { prefs ->
            val trimmed = alias.trim().take(32)
            if (trimmed.isEmpty()) prefs.remove(Keys.DEVICE_ALIAS)
            else prefs[Keys.DEVICE_ALIAS] = trimmed
        }
    }

    suspend fun setAutoResumeEnabled(enabled: Boolean) {
        context.storagePrefsDataStore.edit { it[Keys.AUTO_RESUME_ENABLED] = enabled }
    }

    suspend fun setVerifyChecksumEnabled(enabled: Boolean) {
        context.storagePrefsDataStore.edit { it[Keys.VERIFY_CHECKSUM_ENABLED] = enabled }
    }

    suspend fun setHighSpeedDefaultEnabled(enabled: Boolean) {
        context.storagePrefsDataStore.edit { it[Keys.HIGH_SPEED_DEFAULT] = enabled }
    }
}
