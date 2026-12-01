package com.spellquest.app.core.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.spellquest.app.core.game.GameConfig
import com.spellquest.app.core.game.Settings
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.spellPreferences by preferencesDataStore("learning_preferences")

internal class Preferences(context: Context) {
    private val store = context.applicationContext.spellPreferences
    private val selected = stringPreferencesKey("selected_player")
    private val general = stringPreferencesKey("general")
    private fun configKey(id: String) = stringPreferencesKey("game_$id")
    val settings = store.data.map { it[general]?.let(Codec::settings) ?: Settings() }
    suspend fun save(settings: Settings) { store.edit { it[general] = Codec.settings(settings) } }
    suspend fun player() = store.data.first()[selected]
    suspend fun select(id: String?) {
        store.edit { if (id == null) it.remove(selected) else it[selected] = id }
    }
    suspend fun config(id: String): GameConfig? = store.data.first()[configKey(id)]?.let { Codec.config(JSONObject(it)) }
    suspend fun config(id: String,value: GameConfig) { store.edit { it[configKey(id)] = Codec.config(value).toString() } }
    suspend fun forget(id: String) { store.edit { it.remove(configKey(id)); if (it[selected] == id) it.remove(selected) } }
}
