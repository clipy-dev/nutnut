package dev.clipy.nutnut.data.provider

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class ProviderStore(context: Context) {
    private val prefs: SharedPreferences = openPrefs(context)
    private val _providers = MutableStateFlow(read())
    val providers: StateFlow<List<Provider>> = _providers.asStateFlow()
    private val _activeId = MutableStateFlow(prefs.getString(KEY_ACTIVE, null))
    val activeId: StateFlow<String?> = _activeId.asStateFlow()

    fun active(): Provider? {
        val current = _providers.value
        val selected = current.firstOrNull { it.id == _activeId.value }
        return selected ?: current.firstOrNull()
    }

    fun byId(id: String): Provider? = _providers.value.firstOrNull { it.id == id }

    fun setActive(id: String) {
        prefs.edit().putString(KEY_ACTIVE, id).apply()
        _activeId.value = id
    }

    fun upsert(provider: Provider) {
        val next = _providers.value.filterNot { it.id == provider.id } + provider
        persist(next)
        if (_activeId.value == null) setActive(provider.id)
    }

    fun delete(id: String) {
        val next = _providers.value.filterNot { it.id == id }
        persist(next)
        if (_activeId.value == id) {
            val replacement = next.firstOrNull()?.id
            if (replacement == null) {
                prefs.edit().remove(KEY_ACTIVE).apply()
                _activeId.value = null
            } else {
                setActive(replacement)
            }
        }
    }

    private fun persist(next: List<Provider>) {
        prefs.edit().putString(KEY_PROVIDERS, encode(next)).apply()
        _providers.value = next
    }

    private fun read(): List<Provider> {
        val raw = prefs.getString(KEY_PROVIDERS, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.getJSONObject(index)
                    add(
                        Provider(
                            id = item.getString("id"),
                            name = item.getString("name"),
                            baseUrl = item.getString("baseUrl"),
                            apiKey = item.optString("apiKey"),
                            model = item.getString("model"),
                        ),
                    )
                }
            }
        } catch (error: Exception) {
            Log.e(TAG, "provider list unreadable", error)
            emptyList()
        }
    }

    private fun encode(list: List<Provider>): String {
        val array = JSONArray()
        list.forEach { provider ->
            array.put(
                JSONObject()
                    .put("id", provider.id)
                    .put("name", provider.name)
                    .put("baseUrl", provider.baseUrl)
                    .put("apiKey", provider.apiKey)
                    .put("model", provider.model),
            )
        }
        return array.toString()
    }

    companion object {
        private const val TAG = "NutNut"
        private const val FILE = "nutnut.secrets"
        private const val KEY_PROVIDERS = "providers"
        private const val KEY_ACTIVE = "active_provider_id"

        private fun openPrefs(context: Context): SharedPreferences {
            return try {
                val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
                EncryptedSharedPreferences.create(
                    FILE,
                    masterKeyAlias,
                    context,
                    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
                )
            } catch (error: Exception) {
                Log.e(TAG, "encrypted prefs failed", error)
                throw IllegalStateException("無法初始化加密儲存", error)
            }
        }
    }
}
