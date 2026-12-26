package com.cnpstar.framesafe.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cnpstar.framesafe.model.BracketStyle
import com.cnpstar.framesafe.model.DeviceVariant
import com.cnpstar.framesafe.model.OverlayVisualMode
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.UnitDisplayMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(name = "framesafe_studio_prefs")

data class StudioPreferences(
    val lastFreePlatform: PlatformMode = PlatformMode.TIKTOK_ORGANIC,
    val showUiSimulation: Boolean = true,
    val visualMode: OverlayVisualMode = OverlayVisualMode.STANDARD,
    val showFeed45Guide: Boolean = false,
    val showGrid34Guide: Boolean = false,
    val showCenterAxis: Boolean = false,
    val fillViewport: Boolean = true,
    val hasSeenFirstRunTip: Boolean = false,
    val safeAccentHex: String = "#00E5B0",
    val dangerOpacity: Float = 0.26f,
    val bracketStyle: BracketStyle = BracketStyle.VIEWFINDER,
    val unitDisplayMode: UnitDisplayMode = UnitDisplayMode.PX,
    val autoSyncEnabled: Boolean = true,
    val deviceVariant: DeviceVariant = DeviceVariant.STANDARD_9_16,
    val isRtlLayout: Boolean = false,
    val useRealisticUiSkin: Boolean = false,
)

class StudioPreferencesRepository(private val context: Context) {

    private object Keys {
        val PLATFORM = stringPreferencesKey("last_free_platform")
        val UI_SIMULATION = booleanPreferencesKey("show_ui_simulation")
        val VISUAL_MODE = stringPreferencesKey("visual_mode")
        val FEED_4_5 = booleanPreferencesKey("show_feed_4_5")
        val GRID_3_4 = booleanPreferencesKey("show_grid_3_4")
        val CENTER_AXIS = booleanPreferencesKey("show_center_axis")
        val FILL_VIEWPORT = booleanPreferencesKey("fill_viewport")
        val SEEN_FIRST_RUN_TIP = booleanPreferencesKey("seen_first_run_tip")
        val SAFE_ACCENT_HEX = stringPreferencesKey("safe_accent_hex")
        val DANGER_OPACITY = floatPreferencesKey("danger_opacity")
        val BRACKET_STYLE = stringPreferencesKey("bracket_style")
        val UNIT_DISPLAY_MODE = stringPreferencesKey("unit_display_mode")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val DEVICE_VARIANT = stringPreferencesKey("device_variant")
        val IS_RTL_LAYOUT = booleanPreferencesKey("is_rtl_layout")
        val USE_REALISTIC_UI_SKIN = booleanPreferencesKey("use_realistic_ui_skin")
    }

    val preferencesFlow: Flow<StudioPreferences> = context.studioDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val savedPlatform = prefs[Keys.PLATFORM]
                ?.let { name -> PlatformMode.entries.firstOrNull { it.name == name && !it.requiresRewardedUnlock } }
                ?: PlatformMode.TIKTOK_ORGANIC

            val savedVisualMode = prefs[Keys.VISUAL_MODE]
                ?.let { name -> OverlayVisualMode.entries.firstOrNull { it.name == name } }
                ?: OverlayVisualMode.STANDARD

            val savedBracketStyle = prefs[Keys.BRACKET_STYLE]
                ?.let { name -> BracketStyle.entries.firstOrNull { it.name == name } }
                ?: BracketStyle.VIEWFINDER

            val savedUnitMode = prefs[Keys.UNIT_DISPLAY_MODE]
                ?.let { name -> UnitDisplayMode.entries.firstOrNull { it.name == name } }
                ?: UnitDisplayMode.PX

            val savedDeviceVariant = prefs[Keys.DEVICE_VARIANT]
                ?.let { name -> DeviceVariant.entries.firstOrNull { it.name == name } }
                ?: DeviceVariant.STANDARD_9_16

            StudioPreferences(
                lastFreePlatform = savedPlatform,
                showUiSimulation = prefs[Keys.UI_SIMULATION] ?: true,
                visualMode = savedVisualMode,
                showFeed45Guide = prefs[Keys.FEED_4_5] ?: false,
                showGrid34Guide = prefs[Keys.GRID_3_4] ?: false,
                showCenterAxis = prefs[Keys.CENTER_AXIS] ?: false,
                fillViewport = prefs[Keys.FILL_VIEWPORT] ?: true,
                hasSeenFirstRunTip = prefs[Keys.SEEN_FIRST_RUN_TIP] ?: false,
                safeAccentHex = prefs[Keys.SAFE_ACCENT_HEX]?.takeIf { it.isNotBlank() } ?: "#00E5B0",
                dangerOpacity = (prefs[Keys.DANGER_OPACITY] ?: 0.26f).coerceIn(0.15f, 0.55f),
                bracketStyle = savedBracketStyle,
                unitDisplayMode = savedUnitMode,
                autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: true,
                deviceVariant = savedDeviceVariant,
                isRtlLayout = prefs[Keys.IS_RTL_LAYOUT] ?: false,
                useRealisticUiSkin = prefs[Keys.USE_REALISTIC_UI_SKIN] ?: false,
            )
        }

    suspend fun savePlatform(mode: PlatformMode) {
        if (mode.requiresRewardedUnlock) return
        context.studioDataStore.edit { it[Keys.PLATFORM] = mode.name }
    }

    suspend fun saveShowUiSimulation(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.UI_SIMULATION] = enabled }
    }

    suspend fun saveVisualMode(mode: OverlayVisualMode) {
        context.studioDataStore.edit { it[Keys.VISUAL_MODE] = mode.name }
    }

    suspend fun saveFeed45Guide(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.FEED_4_5] = enabled }
    }

    suspend fun saveGrid34Guide(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.GRID_3_4] = enabled }
    }

    suspend fun saveCenterAxis(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.CENTER_AXIS] = enabled }
    }

    suspend fun saveFillViewport(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.FILL_VIEWPORT] = enabled }
    }

    suspend fun markFirstRunTipSeen() {
        context.studioDataStore.edit { it[Keys.SEEN_FIRST_RUN_TIP] = true }
    }

    suspend fun saveSafeAccentHex(hex: String) {
        if (hex.isBlank()) return
        context.studioDataStore.edit { it[Keys.SAFE_ACCENT_HEX] = hex.trim() }
    }

    suspend fun saveDangerOpacity(opacity: Float) {
        context.studioDataStore.edit { it[Keys.DANGER_OPACITY] = opacity.coerceIn(0.15f, 0.55f) }
    }

    suspend fun saveBracketStyle(style: BracketStyle) {
        context.studioDataStore.edit { it[Keys.BRACKET_STYLE] = style.name }
    }

    suspend fun saveUnitDisplayMode(mode: UnitDisplayMode) {
        context.studioDataStore.edit { it[Keys.UNIT_DISPLAY_MODE] = mode.name }
    }

    suspend fun saveAutoSyncEnabled(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.AUTO_SYNC_ENABLED] = enabled }
    }

    suspend fun saveDeviceVariant(variant: DeviceVariant) {
        context.studioDataStore.edit { it[Keys.DEVICE_VARIANT] = variant.name }
    }

    suspend fun saveIsRtlLayout(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.IS_RTL_LAYOUT] = enabled }
    }

    suspend fun saveUseRealisticUiSkin(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.USE_REALISTIC_UI_SKIN] = enabled }
    }
}
