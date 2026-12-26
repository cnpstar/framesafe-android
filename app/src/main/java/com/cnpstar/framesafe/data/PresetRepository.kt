package com.cnpstar.framesafe.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.SafeZoneProfile
import com.cnpstar.framesafe.model.SafeZoneProfiles
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.presetDataStore: DataStore<Preferences> by preferencesDataStore(name = "framesafe_presets_store")

data class CustomSafePreset(
    val id: String,
    val name: String,
    val topPct: Float,
    val bottomPct: Float,
    val leftPct: Float,
    val rightPct: Float,
    val showSplit5050: Boolean = false,
) {
    fun toSafeZoneProfile(): SafeZoneProfile {
        val left = leftPct.coerceIn(0f, 0.40f)
        val rightEdge = (1f - rightPct.coerceIn(0f, 0.45f)).coerceAtLeast(left + 0.15f)
        val top = topPct.coerceIn(0f, 0.40f)
        val bottomEdge = (1f - bottomPct.coerceIn(0f, 0.50f)).coerceAtLeast(top + 0.15f)

        return SafeZoneProfile(
            mode = PlatformMode.CUSTOM_PRESET,
            safeRect = NormalizedRect(left = left, top = top, right = rightEdge, bottom = bottomEdge),
            topDangerBottom = top,
            bottomDangerTop = bottomEdge,
            rightDangerLeft = rightEdge,
            rightColumnTop = top,
            rightColumnBottom = bottomEdge,
            leftMarginRight = left,
            hasSponsoredCta = false,
            chromeElements = emptyList(),
        )
    }

    fun fileSlug(): String =
        name.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(24)
            .ifBlank { "custom" }
}

/**
 * Stores user-defined custom safe-zone presets locally in Jetpack DataStore
 * using standard Android org.json (zero extra serialization library, R8-safe).
 */
class PresetRepository(private val context: Context) {

    private object Keys {
        val PRESETS_JSON = stringPreferencesKey("custom_presets_json")
    }

    val presetsFlow: Flow<List<CustomSafePreset>> = context.presetDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> deserializePresets(prefs[Keys.PRESETS_JSON].orEmpty()) }

    suspend fun savePreset(preset: CustomSafePreset) {
        context.presetDataStore.edit { prefs ->
            val current = deserializePresets(prefs[Keys.PRESETS_JSON].orEmpty()).toMutableList()
            val idx = current.indexOfFirst { it.id == preset.id }
            if (idx >= 0) {
                current[idx] = preset
            } else {
                current.add(preset)
            }
            prefs[Keys.PRESETS_JSON] = serializePresets(current)
        }
    }

    suspend fun deletePreset(id: String) {
        context.presetDataStore.edit { prefs ->
            val filtered = deserializePresets(prefs[Keys.PRESETS_JSON].orEmpty())
                .filterNot { it.id == id }
            prefs[Keys.PRESETS_JSON] = serializePresets(filtered)
        }
    }

    companion object {
        internal fun serializePresets(presets: List<CustomSafePreset>): String {
            val array = JSONArray()
            presets.forEach { p ->
                val obj = JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("topPct", p.topPct.toDouble())
                    .put("bottomPct", p.bottomPct.toDouble())
                    .put("leftPct", p.leftPct.toDouble())
                    .put("rightPct", p.rightPct.toDouble())
                    .put("showSplit5050", p.showSplit5050)
                array.put(obj)
            }
            return array.toString()
        }

        internal fun deserializePresets(json: String): List<CustomSafePreset> {
            if (json.isBlank()) return emptyList()
            return runCatching {
                val array = JSONArray(json)
                buildList(array.length()) {
                    for (i in 0 until array.length()) {
                        val obj = array.getJSONObject(i)
                        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val name = obj.optString("name").takeIf { it.isNotBlank() } ?: continue
                        add(
                            CustomSafePreset(
                                id = id,
                                name = name,
                                topPct = obj.optDouble("topPct", 0.12).toFloat().coerceIn(0f, 0.40f),
                                bottomPct = obj.optDouble("bottomPct", 0.30).toFloat().coerceIn(0f, 0.50f),
                                leftPct = obj.optDouble("leftPct", 0.045).toFloat().coerceIn(0f, 0.40f),
                                rightPct = obj.optDouble("rightPct", 0.18).toFloat().coerceIn(0f, 0.45f),
                                showSplit5050 = obj.optBoolean("showSplit5050", false),
                            ),
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

        fun defaultNewPreset(id: String, name: String): CustomSafePreset = CustomSafePreset(
            id = id,
            name = name,
            topPct = SafeZoneProfiles.tiktokOrganic.topDangerBottom,
            bottomPct = 1f - SafeZoneProfiles.tiktokOrganic.bottomDangerTop,
            leftPct = SafeZoneProfiles.tiktokOrganic.leftMarginRight,
            rightPct = 1f - SafeZoneProfiles.tiktokOrganic.rightDangerLeft,
            showSplit5050 = false,
        )
    }
}
