package com.example.seisrttv.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.seisrttv.data.model.AppLanguage
import com.example.seisrttv.data.model.ChannelCatalogEntry
import com.example.seisrttv.data.model.FilterPreset
import com.example.seisrttv.data.model.GainMode
import com.example.seisrttv.data.model.StationCatalogEntry
import com.example.seisrttv.data.model.StreamKey
import com.example.seisrttv.data.model.TimeWindowOption
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private val Context.seedLinkDataStore: DataStore<Preferences> by preferencesDataStore(name = "scrttv_prefs")

data class UserMonitorSettings(
    val serverHost: String,
    val serverPort: Int?,
    val streams: List<StreamKey>,
    val importedInventory: List<StationCatalogEntry>,
    val filterPreset: FilterPreset,
    val gainMode: GainMode,
    val timeWindow: TimeWindowOption,
    val isDarkTheme: Boolean,
    val appLanguage: AppLanguage,
    val backgroundEnabled: Boolean,
    val foregroundEnabled: Boolean,
    val notificationEnabled: Boolean,
    val batteryOptimizationAllowed: Boolean
)

class SeedLinkPreferencesRepository(private val context: Context) {

    private val writeMutex = Mutex()

    private object Keys {
        val HOST = stringPreferencesKey("seedlink_host")
        val PORT = stringPreferencesKey("seedlink_port_str")
        val STREAMS_JSON = stringPreferencesKey("seedlink_streams_json")
        val INVENTORY_JSON = stringPreferencesKey("imported_inventory_json")
        val FILTER_PRESET = stringPreferencesKey("filter_preset")
        val GAIN_MODE = stringPreferencesKey("gain_mode")
        val TIME_WINDOW = stringPreferencesKey("time_window")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val BACKGROUND_ENABLED = booleanPreferencesKey("background_enabled")
        val FOREGROUND_ENABLED = booleanPreferencesKey("foreground_enabled")
        val NOTIFICATION_ENABLED = booleanPreferencesKey("notification_enabled")
        val BATTERY_OPTIMIZATION_ALLOWED = booleanPreferencesKey("battery_optimization_allowed")
    }

    val settingsFlow: Flow<UserMonitorSettings> = context.seedLinkDataStore.data.map { prefs ->
        val host = prefs[Keys.HOST] ?: ""
        val port = prefs[Keys.PORT]?.toIntOrNull()?.takeIf { it in 1..65535 }
        val streams = prefs[Keys.STREAMS_JSON]?.let { decodeStreams(it) } ?: emptyList()
        val inventory = prefs[Keys.INVENTORY_JSON]?.let { decodeInventory(it) } ?: emptyList()
        val filter = prefs[Keys.FILTER_PRESET]?.let { raw ->
            when (raw) {
                "RAW_DEMEAN" -> FilterPreset.NO_FILTER
                "BW_P_WAVE", "BW_REGIONAL" -> FilterPreset.RMHP_BW_BP
                "HP_HIGH_FREQ" -> FilterPreset.RMHP_BW_HP
                else -> runCatching { FilterPreset.valueOf(raw) }.getOrNull()
            }
        } ?: FilterPreset.NO_FILTER
        val gain = prefs[Keys.GAIN_MODE]?.let {
            runCatching { GainMode.valueOf(it) }.getOrNull()
        } ?: GainMode.AUTO
        val window = prefs[Keys.TIME_WINDOW]?.let {
            runCatching { TimeWindowOption.valueOf(it) }.getOrNull()
        } ?: TimeWindowOption.DEFAULT
        val darkTheme = prefs[Keys.IS_DARK_THEME] ?: true
        val appLanguage = prefs[Keys.APP_LANGUAGE]?.let {
            runCatching { AppLanguage.valueOf(it) }.getOrNull()
        } ?: AppLanguage.DEFAULT
        val bgEnabled = prefs[Keys.BACKGROUND_ENABLED] ?: true
        val fgEnabled = prefs[Keys.FOREGROUND_ENABLED] ?: true
        val notifEnabled = prefs[Keys.NOTIFICATION_ENABLED] ?: true
        val batteryAllowed = prefs[Keys.BATTERY_OPTIMIZATION_ALLOWED] ?: false

        UserMonitorSettings(
            serverHost = host,
            serverPort = port,
            streams = streams,
            importedInventory = inventory,
            filterPreset = filter,
            gainMode = gain,
            timeWindow = window,
            isDarkTheme = darkTheme,
            appLanguage = appLanguage,
            backgroundEnabled = bgEnabled,
            foregroundEnabled = fgEnabled,
            notificationEnabled = notifEnabled,
            batteryOptimizationAllowed = batteryAllowed
        )
    }

    suspend fun saveServerAndStreams(
        host: String,
        port: Int?,
        streams: List<StreamKey>
    ) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { prefs ->
                    prefs[Keys.HOST] = host.trim()
                    prefs[Keys.PORT] = port?.toString() ?: ""
                    prefs[Keys.STREAMS_JSON] = encodeStreams(streams)
                }
            }
        }
    }

    suspend fun saveImportedInventory(stations: List<StationCatalogEntry>) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { prefs ->
                    prefs[Keys.INVENTORY_JSON] = encodeInventory(stations)
                }
            }
        }
    }

    suspend fun saveFilterPreset(preset: FilterPreset) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { it[Keys.FILTER_PRESET] = preset.name }
            }
        }
    }

    suspend fun saveGainMode(gainMode: GainMode) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { it[Keys.GAIN_MODE] = gainMode.name }
            }
        }
    }

    suspend fun saveTimeWindow(window: TimeWindowOption) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { it[Keys.TIME_WINDOW] = window.name }
            }
        }
    }

    suspend fun saveDarkTheme(isDark: Boolean) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { it[Keys.IS_DARK_THEME] = isDark }
            }
        }
    }

    suspend fun saveAppLanguage(language: AppLanguage) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
            }
        }
    }

    suspend fun saveBackgroundConfig(
        background: Boolean,
        foreground: Boolean,
        notification: Boolean,
        batteryAllowed: Boolean
    ) {
        withContext(NonCancellable) {
            writeMutex.withLock {
                context.seedLinkDataStore.edit { prefs ->
                    prefs[Keys.BACKGROUND_ENABLED] = background
                    prefs[Keys.FOREGROUND_ENABLED] = foreground
                    prefs[Keys.NOTIFICATION_ENABLED] = notification
                    prefs[Keys.BATTERY_OPTIMIZATION_ALLOWED] = batteryAllowed
                }
            }
        }
    }

    private fun encodeStreams(streams: List<StreamKey>): String {
        val arr = JSONArray()
        for (s in streams) {
            arr.put(
                JSONObject().apply {
                    put("net", s.network)
                    put("sta", s.station)
                    put("loc", s.location)
                    put("cha", s.channel)
                    put("sr", s.sampleRateHz)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeStreams(json: String): List<StreamKey> {
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        StreamKey(
                            network = obj.optString("net", ""),
                            station = obj.optString("sta", ""),
                            location = obj.optString("loc", ""),
                            channel = obj.optString("cha", "BHZ"),
                            sampleRateHz = obj.optDouble("sr", 0.0)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    private fun encodeInventory(stations: List<StationCatalogEntry>): String {
        val arr = JSONArray()
        for (st in stations) {
            val chArr = JSONArray()
            for (ch in st.channels) {
                chArr.put(
                    JSONObject().apply {
                        put("loc", ch.location)
                        put("cha", ch.channel)
                        put("type", ch.type)
                        put("sr", ch.sampleRateHz)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("net", st.network)
                    put("sta", st.station)
                    put("desc", st.description)
                    put("channels", chArr)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeInventory(json: String): List<StationCatalogEntry> {
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val chArr = obj.optJSONArray("channels") ?: JSONArray()
                    val channels = buildList {
                        for (j in 0 until chArr.length()) {
                            val chObj = chArr.getJSONObject(j)
                            add(
                                ChannelCatalogEntry(
                                    location = chObj.optString("loc", ""),
                                    channel = chObj.optString("cha", ""),
                                    type = chObj.optString("type", "D"),
                                    sampleRateHz = chObj.optDouble("sr", 0.0)
                                )
                            )
                        }
                    }
                    add(
                        StationCatalogEntry(
                            network = obj.optString("net", ""),
                            station = obj.optString("sta", ""),
                            description = obj.optString("desc", ""),
                            channels = channels
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }
}
