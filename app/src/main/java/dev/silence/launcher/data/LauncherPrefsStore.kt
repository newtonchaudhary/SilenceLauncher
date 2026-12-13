package dev.silence.launcher.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.silence.launcher.core.PinnedAppItem
import dev.silence.launcher.tools.CachedRates
import dev.silence.launcher.ui.RetroThemeId
import dev.silence.launcher.weather.BundledCities
import dev.silence.launcher.weather.CachedWeather
import dev.silence.launcher.widgets.ChecklistItem
import dev.silence.launcher.widgets.HabitItem
import dev.silence.launcher.widgets.HomeBoxModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Context.silenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "silence_launcher_prefs"
)

data class LauncherPrefsState(
    val pinnedApps: List<PinnedAppItem> = emptyList(),
    val focusEnabled: Boolean = false,
    val focusHashRecord: String? = null,
    val unlockCounterEnabled: Boolean = false,
    val unlockCountToday: Int = 0,
    val unlockDayKey: String = "",
    val usageCounterEnabled: Boolean = false,
    val notificationCounterEnabled: Boolean = false,
    val activeHomeModules: List<HomeBoxModule> = listOf(HomeBoxModule.HABITS, HomeBoxModule.CHECKLIST),
    val habits: List<HabitItem> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val quickNote: String = "",
    val cachedRates: CachedRates? = null,
    val countdownTitle: String = "Target Date",
    val countdownTargetMillis: Long = 0L,
    val weatherEnabled: Boolean = false,
    val selectedCityId: String = BundledCities.cities.first().id,
    val cachedWeather: CachedWeather? = null,
    val healthEnabled: Boolean = false,
    val mediaEnabled: Boolean = false,
    val themeId: RetroThemeId = RetroThemeId.AMBER_LCD
)

class LauncherPrefsStore(private val context: Context) {

    private val pinnedJsonKey = stringPreferencesKey("pinned_apps_json")
    private val focusEnabledKey = booleanPreferencesKey("focus_mode_enabled")
    private val focusHashKey = stringPreferencesKey("focus_code_hash")
    private val unlockEnabledKey = booleanPreferencesKey("unlock_counter_enabled")
    private val unlockCountKey = intPreferencesKey("unlock_count_value")
    private val unlockDayKey = stringPreferencesKey("unlock_count_day")
    private val usageEnabledKey = booleanPreferencesKey("usage_counter_enabled")
    private val notifEnabledKey = booleanPreferencesKey("notification_counter_enabled")

    private val homeModulesKey = stringPreferencesKey("home_box_modules")
    private val habitsJsonKey = stringPreferencesKey("home_habits_json")
    private val checklistJsonKey = stringPreferencesKey("home_checklist_json")
    private val quickNoteKey = stringPreferencesKey("home_quick_note")
    private val currencyJsonKey = stringPreferencesKey("currency_cache_json")
    private val currencyFetchedAtKey = longPreferencesKey("currency_fetched_at")
    private val countdownTitleKey = stringPreferencesKey("countdown_title")
    private val countdownTargetKey = longPreferencesKey("countdown_target_ms")

    private val weatherEnabledKey = booleanPreferencesKey("weather_enabled")
    private val weatherCityIdKey = stringPreferencesKey("weather_city_id")
    private val weatherCityNameKey = stringPreferencesKey("weather_city_name")
    private val weatherTempCKey = doublePreferencesKey("weather_temp_c")
    private val weatherWindKmhKey = doublePreferencesKey("weather_wind_kmh")
    private val weatherCodeKey = intPreferencesKey("weather_code")
    private val weatherFetchedAtKey = longPreferencesKey("weather_fetched_at")

    private val healthEnabledKey = booleanPreferencesKey("health_enabled")
    private val mediaEnabledKey = booleanPreferencesKey("media_enabled")
    private val themeIdKey = stringPreferencesKey("retro_theme_id")

    fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    val stateFlow: Flow<LauncherPrefsState> = context.silenceDataStore.data
        .catch { cause ->
            if (cause is IOException) emit(emptyPreferences()) else throw cause
        }
        .map { prefs ->
            val currentDay = todayKey()
            val storedDay = prefs[unlockDayKey].orEmpty()
            val count = if (storedDay == currentDay) (prefs[unlockCountKey] ?: 0) else 0
            val cityId = prefs[weatherCityIdKey].orEmpty().ifBlank { BundledCities.cities.first().id }
            val wFetchedAt = prefs[weatherFetchedAtKey] ?: 0L
            val cachedWeather = if (wFetchedAt > 0L) {
                CachedWeather(
                    cityId = cityId,
                    cityName = prefs[weatherCityNameKey].orEmpty().ifBlank { BundledCities.byId(cityId).name },
                    temperatureC = prefs[weatherTempCKey] ?: 0.0,
                    windKmh = prefs[weatherWindKmhKey] ?: 0.0,
                    weatherCode = prefs[weatherCodeKey] ?: -1,
                    fetchedAtMillis = wFetchedAt
                )
            } else null

            val theme = prefs[themeIdKey]
                ?.let { raw -> runCatching { RetroThemeId.valueOf(raw) }.getOrNull() }
                ?: RetroThemeId.AMBER_LCD

            LauncherPrefsState(
                pinnedApps = decodePinnedList(prefs[pinnedJsonKey].orEmpty()),
                focusEnabled = prefs[focusEnabledKey] ?: false,
                focusHashRecord = prefs[focusHashKey]?.takeIf { it.isNotBlank() },
                unlockCounterEnabled = prefs[unlockEnabledKey] ?: false,
                unlockCountToday = count,
                unlockDayKey = currentDay,
                usageCounterEnabled = prefs[usageEnabledKey] ?: false,
                notificationCounterEnabled = prefs[notifEnabledKey] ?: false,
                activeHomeModules = decodeModules(prefs[homeModulesKey]),
                habits = decodeHabits(prefs[habitsJsonKey].orEmpty()),
                checklist = decodeChecklist(prefs[checklistJsonKey].orEmpty()),
                quickNote = prefs[quickNoteKey].orEmpty(),
                cachedRates = decodeRates(prefs[currencyJsonKey], prefs[currencyFetchedAtKey] ?: 0L),
                countdownTitle = prefs[countdownTitleKey].orEmpty().ifBlank { "Target Date" },
                countdownTargetMillis = prefs[countdownTargetKey] ?: 0L,
                weatherEnabled = prefs[weatherEnabledKey] ?: false,
                selectedCityId = cityId,
                cachedWeather = cachedWeather,
                healthEnabled = prefs[healthEnabledKey] ?: false,
                mediaEnabled = prefs[mediaEnabledKey] ?: false,
                themeId = theme
            )
        }

    suspend fun setThemeId(themeId: RetroThemeId) {
        context.silenceDataStore.edit { it[themeIdKey] = themeId.name }
    }

    suspend fun setPinnedApps(items: List<PinnedAppItem>) {
        context.silenceDataStore.edit { it[pinnedJsonKey] = encodePinnedList(items) }
    }

    suspend fun togglePin(uidKey: String, packageName: String, className: String?) {
        context.silenceDataStore.edit { prefs ->
            val current = decodePinnedList(prefs[pinnedJsonKey].orEmpty()).toMutableList()
            val index = current.indexOfFirst { it.uidKey == uidKey }
            if (index >= 0) current.removeAt(index)
            else current.add(PinnedAppItem(uidKey = uidKey, packageName = packageName, className = className))
            prefs[pinnedJsonKey] = encodePinnedList(current)
        }
    }

    suspend fun updateCustomization(uidKey: String, glyph: String, customLabel: String?) {
        context.silenceDataStore.edit { prefs ->
            val updated = decodePinnedList(prefs[pinnedJsonKey].orEmpty()).map { item ->
                if (item.uidKey == uidKey) {
                    item.copy(glyph = glyph, customLabel = customLabel?.trim()?.takeIf { it.isNotEmpty() })
                } else item
            }
            prefs[pinnedJsonKey] = encodePinnedList(updated)
        }
    }

    suspend fun setFocusCodeHash(hashRecord: String) {
        context.silenceDataStore.edit {
            it[focusHashKey] = hashRecord
            it[focusEnabledKey] = true
        }
    }

    suspend fun setFocusEnabled(enabled: Boolean) {
        context.silenceDataStore.edit {
            if (enabled && it[focusHashKey].isNullOrBlank()) return@edit
            it[focusEnabledKey] = enabled
        }
    }

    suspend fun resetFocusCode() {
        context.silenceDataStore.edit {
            it[focusEnabledKey] = false
            it.remove(focusHashKey)
        }
    }

    suspend fun setUnlockCounterEnabled(enabled: Boolean) {
        context.silenceDataStore.edit {
            it[unlockEnabledKey] = enabled
            it[unlockDayKey] = todayKey()
            if (!it.contains(unlockCountKey)) it[unlockCountKey] = 0
        }
    }

    suspend fun incrementUnlockCountIfEnabled() {
        context.silenceDataStore.edit { prefs ->
            if (prefs[unlockEnabledKey] != true) return@edit
            val currentDay = todayKey()
            val base = if (prefs[unlockDayKey] == currentDay) (prefs[unlockCountKey] ?: 0) else 0
            prefs[unlockDayKey] = currentDay
            prefs[unlockCountKey] = base + 1
        }
    }

    suspend fun setUsageCounterEnabled(enabled: Boolean) {
        context.silenceDataStore.edit { it[usageEnabledKey] = enabled }
    }

    suspend fun setNotificationCounterEnabled(enabled: Boolean) {
        context.silenceDataStore.edit { it[notifEnabledKey] = enabled }
    }

    suspend fun toggleHomeModule(module: HomeBoxModule) {
        context.silenceDataStore.edit { prefs ->
            val current = decodeModules(prefs[homeModulesKey]).toMutableList()
            if (module in current) {
                current.remove(module)
            } else {
                if (current.size >= 2) current.removeAt(0)
                current.add(module)
            }
            prefs[homeModulesKey] = current.joinToString(",") { it.name }
        }
    }

    suspend fun addHabit(title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        context.silenceDataStore.edit { prefs ->
            val list = decodeHabits(prefs[habitsJsonKey].orEmpty()).toMutableList()
            list.add(HabitItem(id = System.nanoTime().toString(), title = clean))
            prefs[habitsJsonKey] = encodeHabits(list)
        }
    }

    suspend fun toggleHabitToday(id: String) {
        val today = todayKey()
        context.silenceDataStore.edit { prefs ->
            val updated = decodeHabits(prefs[habitsJsonKey].orEmpty()).map { h ->
                if (h.id == id) {
                    h.copy(completedDayKey = if (h.completedDayKey == today) null else today)
                } else h
            }
            prefs[habitsJsonKey] = encodeHabits(updated)
        }
    }

    suspend fun deleteHabit(id: String) {
        context.silenceDataStore.edit { prefs ->
            val updated = decodeHabits(prefs[habitsJsonKey].orEmpty()).filterNot { it.id == id }
            prefs[habitsJsonKey] = encodeHabits(updated)
        }
    }

    suspend fun addChecklistItem(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        context.silenceDataStore.edit { prefs ->
            val list = decodeChecklist(prefs[checklistJsonKey].orEmpty()).toMutableList()
            list.add(ChecklistItem(id = System.nanoTime().toString(), text = clean, done = false))
            prefs[checklistJsonKey] = encodeChecklist(list)
        }
    }

    suspend fun toggleChecklistItem(id: String) {
        context.silenceDataStore.edit { prefs ->
            val updated = decodeChecklist(prefs[checklistJsonKey].orEmpty()).map { c ->
                if (c.id == id) c.copy(done = !c.done) else c
            }
            prefs[checklistJsonKey] = encodeChecklist(updated)
        }
    }

    suspend fun deleteChecklistItem(id: String) {
        context.silenceDataStore.edit { prefs ->
            val updated = decodeChecklist(prefs[checklistJsonKey].orEmpty()).filterNot { it.id == id }
            prefs[checklistJsonKey] = encodeChecklist(updated)
        }
    }

    suspend fun setQuickNote(note: String) {
        context.silenceDataStore.edit { it[quickNoteKey] = note }
    }

    suspend fun saveCachedRates(cached: CachedRates) {
        context.silenceDataStore.edit { prefs ->
            val obj = JSONObject()
            cached.rates.forEach { (k, v) -> obj.put(k, v) }
            prefs[currencyJsonKey] = obj.toString()
            prefs[currencyFetchedAtKey] = cached.fetchedAtMillis
        }
    }

    suspend fun saveCountdown(title: String, targetMillis: Long) {
        context.silenceDataStore.edit { prefs ->
            prefs[countdownTitleKey] = title.trim().ifBlank { "Target Date" }
            prefs[countdownTargetKey] = targetMillis
        }
    }

    suspend fun setWeatherEnabled(enabled: Boolean) {
        context.silenceDataStore.edit { it[weatherEnabledKey] = enabled }
    }

    suspend fun setWeatherCityId(cityId: String) {
        context.silenceDataStore.edit { it[weatherCityIdKey] = cityId }
    }

    suspend fun saveCachedWeather(w: CachedWeather) {
        context.silenceDataStore.edit { prefs ->
            prefs[weatherCityIdKey] = w.cityId
            prefs[weatherCityNameKey] = w.cityName
            prefs[weatherTempCKey] = w.temperatureC
            prefs[weatherWindKmhKey] = w.windKmh
            prefs[weatherCodeKey] = w.weatherCode
            prefs[weatherFetchedAtKey] = w.fetchedAtMillis
        }
    }

    suspend fun setHealthEnabled(enabled: Boolean) {
        context.silenceDataStore.edit { it[healthEnabledKey] = enabled }
    }

    suspend fun setMediaEnabled(enabled: Boolean) {
        context.silenceDataStore.edit { it[mediaEnabledKey] = enabled }
    }

    private fun decodeModules(raw: String?): List<HomeBoxModule> {
        if (raw == null) return listOf(HomeBoxModule.HABITS, HomeBoxModule.CHECKLIST)
        if (raw.isBlank()) return emptyList()
        return raw.split(",")
            .mapNotNull { name -> runCatching { HomeBoxModule.valueOf(name) }.getOrNull() }
            .take(2)
    }

    private fun encodeHabits(items: List<HabitItem>): String {
        val arr = JSONArray()
        items.forEach { h ->
            arr.put(JSONObject().apply {
                put("id", h.id)
                put("title", h.title)
                if (h.completedDayKey != null) put("day", h.completedDayKey)
            })
        }
        return arr.toString()
    }

    private fun decodeHabits(raw: String): List<HabitItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val title = o.optString("title").takeIf { it.isNotBlank() } ?: continue
                    val day = o.optString("day").takeIf { it.isNotBlank() }
                    add(HabitItem(id = id, title = title, completedDayKey = day))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeChecklist(items: List<ChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("text", c.text)
                put("done", c.done)
            })
        }
        return arr.toString()
    }

    private fun decodeChecklist(raw: String): List<ChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
                    val text = o.optString("text").takeIf { it.isNotBlank() } ?: continue
                    add(ChecklistItem(id = id, text = text, done = o.optBoolean("done", false)))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun decodeRates(raw: String?, fetchedAt: Long): CachedRates? {
        if (raw.isNullOrBlank() || fetchedAt <= 0L) return null
        return runCatching {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                map[k] = obj.getDouble(k)
            }
            CachedRates(base = "USD", rates = map, fetchedAtMillis = fetchedAt)
        }.getOrNull()
    }

    private fun encodePinnedList(items: List<PinnedAppItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject()
            obj.put("uidKey", item.uidKey)
            obj.put("pkg", item.packageName)
            if (item.className != null) obj.put("cls", item.className)
            obj.put("glyph", item.glyph)
            if (item.customLabel != null) obj.put("label", item.customLabel)
            array.put(obj)
        }
        return array.toString()
    }

    private fun decodePinnedList(raw: String): List<PinnedAppItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val pkg = obj.optString("pkg").takeIf { it.isNotBlank() } ?: continue
                    val cls = obj.optString("cls").takeIf { it.isNotBlank() }
                    val uidKey = obj.optString("uidKey").takeIf { it.isNotBlank() } ?: "$pkg:${cls.orEmpty()}:0"
                    val glyph = obj.optString("glyph").ifBlank { "[>]" }
                    val label = obj.optString("label").takeIf { it.isNotBlank() }
                    add(PinnedAppItem(uidKey = uidKey, packageName = pkg, className = cls, customLabel = label, glyph = glyph))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
