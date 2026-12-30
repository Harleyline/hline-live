package com.hlinetv.iptv.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private val Context.dataStore by preferencesDataStore(name = "hline_iptv")

object Prefs {
    val EPG_URL = stringPreferencesKey("epg_url")
    val AUTOPLAY_LAST = booleanPreferencesKey("autoplay_last")
    val FAVORITES = stringSetPreferencesKey("favorites")
    val LAST_CHANNEL = stringPreferencesKey("last_channel")
    val RECENT = stringPreferencesKey("recent")
    val SHOW_EPG_TIMELINE = booleanPreferencesKey("show_epg_timeline")
    val DEFAULT_SOURCE_SEEDED = booleanPreferencesKey("default_source_seeded")
}

data class AppPrefs(
    val epgUrl: String = "",
    val autoplayLast: Boolean = true,
    val showEpgTimeline: Boolean = false,
    val favorites: Set<String> = emptySet(),
    val lastChannel: String? = null,
    val recentUrls: List<String> = emptyList(),
)

class PrefsStore(private val context: Context) {

    val flow: Flow<AppPrefs> = context.dataStore.data.map { p ->
        AppPrefs(
            epgUrl = p[Prefs.EPG_URL] ?: "",
            autoplayLast = p[Prefs.AUTOPLAY_LAST] ?: true,
            showEpgTimeline = p[Prefs.SHOW_EPG_TIMELINE] ?: false,
            favorites = p[Prefs.FAVORITES] ?: emptySet(),
            lastChannel = p[Prefs.LAST_CHANNEL],
            recentUrls = p[Prefs.RECENT]?.split("\n")?.filter { it.isNotBlank() } ?: emptyList(),
        )
    }

    suspend fun setEpgUrl(url: String) = context.dataStore.edit { it[Prefs.EPG_URL] = url }
    suspend fun setAutoplayLast(v: Boolean) = context.dataStore.edit { it[Prefs.AUTOPLAY_LAST] = v }
    suspend fun setShowEpgTimeline(v: Boolean) = context.dataStore.edit { it[Prefs.SHOW_EPG_TIMELINE] = v }
    suspend fun setFavorites(v: Set<String>) = context.dataStore.edit { it[Prefs.FAVORITES] = v }
    suspend fun setLastChannel(url: String?) = context.dataStore.edit {
        if (url == null) it.remove(Prefs.LAST_CHANNEL) else it[Prefs.LAST_CHANNEL] = url
    }

    suspend fun setRecentUrls(urls: List<String>) = context.dataStore.edit {
        it[Prefs.RECENT] = urls.take(20).joinToString("\n")
    }

    suspend fun isDefaultSourceSeeded(): Boolean =
        context.dataStore.data.first()[Prefs.DEFAULT_SOURCE_SEEDED] ?: false

    suspend fun markDefaultSourceSeeded() {
        context.dataStore.edit { it[Prefs.DEFAULT_SOURCE_SEEDED] = true }
    }
}

/** JSON file persistence for sources and parsed channels. */
class FileStore(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun file(name: String) = File(context.filesDir, name)

    fun loadSources(): List<PlaylistSource> = readJson<List<PlaylistSource>>("sources.json") ?: emptyList()

    fun saveSources(sources: List<PlaylistSource>) = writeJson("sources.json", sources)

    fun loadChannels(sourceId: String): List<Channel> = readJson<List<Channel>>("channels_$sourceId.json") ?: emptyList()

    fun saveChannels(sourceId: String, channels: List<Channel>) =
        writeJson("channels_$sourceId.json", channels)

    fun deleteChannels(sourceId: String) {
        file("channels_$sourceId.json").delete()
    }

    fun saveEpgCache(text: String) {
        try {
            file("epg_cache.xml").writeText(text)
        } catch (_: Exception) {
        }
    }

    fun loadEpgCache(): String? = try {
        file("epg_cache.xml").takeIf { it.exists() }?.readText()
    } catch (_: Exception) {
        null
    }

    private inline fun <reified T> readJson(name: String): T? = try {
        val f = file(name)
        if (f.exists()) json.decodeFromString(f.readText()) else null
    } catch (_: Exception) {
        null
    }

    private inline fun <reified T> writeJson(name: String, value: T) = try {
        file(name).writeText(json.encodeToString(value))
    } catch (_: Exception) {
    }
}
