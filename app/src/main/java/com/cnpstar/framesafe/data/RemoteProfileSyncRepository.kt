package com.cnpstar.framesafe.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cnpstar.framesafe.model.ChromeElementKind
import com.cnpstar.framesafe.model.NormalizedRect
import com.cnpstar.framesafe.model.PlatformMode
import com.cnpstar.framesafe.model.SafeZoneProfile
import com.cnpstar.framesafe.model.SafeZoneProfiles
import com.cnpstar.framesafe.model.UiChromeElement
import com.cnpstar.framesafe.model.applyEdgeMargins
import com.cnpstar.framesafe.model.clampSafeRect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

private val Context.registrySyncDataStore: DataStore<Preferences> by preferencesDataStore(name = "framesafe_registry_sync")

data class ProfileEdgeDiff(
    val modeName: String,
    val oldVersion: String,
    val newVersion: String,
    val topDeltaPx: Int,
    val bottomDeltaPx: Int,
    val leftDeltaPx: Int,
    val rightDeltaPx: Int,
    val hasChanges: Boolean,
)

data class RegistrySnapshot(
    val registryVersion: String,
    val updatedAt: String,
    val remoteFeedUrl: String,
    val changelog: List<String>,
    val profilesByMode: Map<PlatformMode, SafeZoneProfile>,
    val profileVersions: Map<PlatformMode, String> = emptyMap(),
)

data class SyncResult(
    val status: Status,
    val currentVersion: String,
    val remoteVersion: String? = null,
    val snapshot: RegistrySnapshot? = null,
    val diffs: List<ProfileEdgeDiff> = emptyList(),
    val errorMessage: String? = null,
) {
    enum class Status {
        UP_TO_DATE,
        UPDATE_AVAILABLE,
        ERROR,
    }
}

/**
 * Syncs Living Safe-Zone Registry JSON (schema v3) using org.json + HttpURLConnection
 * and stores both cached registry JSON and per-platform user edge overrides separately
 * inside Jetpack DataStore so remote sync never clobbers user overrides.
 */
class RemoteProfileSyncRepository(private val context: Context) {

    private object Keys {
        val CACHED_REGISTRY_JSON = stringPreferencesKey("cached_registry_json")
        val PLATFORM_OVERRIDES_JSON = stringPreferencesKey("platform_overrides_json")
    }

    @Volatile
    private var lastFetchedRawJsonByVersion: Pair<String, String>? = null

    val platformOverridesFlow: Flow<Map<PlatformMode, NormalizedRect>> = context.registrySyncDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> deserializeOverrides(prefs[Keys.PLATFORM_OVERRIDES_JSON].orEmpty()) }

    fun loadBundledSnapshot(): RegistrySnapshot? = runCatching {
        context.assets.open(BUNDLED_ASSET_NAME).bufferedReader().use { reader ->
            parseRegistryJson(reader.readText())
        }
    }.getOrNull()

    suspend fun loadInitialSnapshot(): RegistrySnapshot? = withContext(Dispatchers.IO) {
        val cachedJson = runCatching {
            context.registrySyncDataStore.data.catch { emit(emptyPreferences()) }.first()[Keys.CACHED_REGISTRY_JSON]
        }.getOrNull()
        val cachedSnapshot = cachedJson?.takeIf { it.isNotBlank() }?.let { parseRegistryJson(it) }
        val bundledSnapshot = loadBundledSnapshot()

        when {
            cachedSnapshot != null && bundledSnapshot != null -> {
                if (cachedSnapshot.registryVersion >= bundledSnapshot.registryVersion) {
                    cachedSnapshot
                } else {
                    bundledSnapshot
                }
            }
            cachedSnapshot != null -> cachedSnapshot
            bundledSnapshot != null -> bundledSnapshot
            else -> null
        }
    }

    suspend fun checkForUpdates(remoteUrl: String, current: RegistrySnapshot): SyncResult =
        withContext(Dispatchers.IO) {
            val trimmedUrl = remoteUrl.trim()
            if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("https://") && !trimmedUrl.startsWith("http://"))) {
                return@withContext SyncResult(
                    status = SyncResult.Status.ERROR,
                    currentVersion = current.registryVersion,
                    errorMessage = "Invalid registry feed URL",
                )
            }

            var connection: HttpURLConnection? = null
            try {
                connection = (URL(trimmedUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = HTTP_TIMEOUT_MS
                    readTimeout = HTTP_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("Accept", "application/json")
                }

                val statusCode = connection.responseCode
                if (statusCode !in 200..299) {
                    return@withContext SyncResult(
                        status = SyncResult.Status.ERROR,
                        currentVersion = current.registryVersion,
                        errorMessage = "HTTP $statusCode",
                    )
                }

                val body = BufferedInputStream(connection.inputStream).use { input ->
                    val bytes = readBoundedBytes(input, MAX_PAYLOAD_BYTES)
                    bytes.toString(Charsets.UTF_8)
                }

                val incoming = parseRegistryJson(body)
                    ?: return@withContext SyncResult(
                        status = SyncResult.Status.ERROR,
                        currentVersion = current.registryVersion,
                        errorMessage = "Malformed registry payload",
                    )

                lastFetchedRawJsonByVersion = incoming.registryVersion to body
                val diffs = computeDiffs(current, incoming)
                val hasUpdates = incoming.registryVersion != current.registryVersion || diffs.any { it.hasChanges }

                SyncResult(
                    status = if (hasUpdates) SyncResult.Status.UPDATE_AVAILABLE else SyncResult.Status.UP_TO_DATE,
                    currentVersion = current.registryVersion,
                    remoteVersion = incoming.registryVersion,
                    snapshot = incoming,
                    diffs = diffs,
                )
            } catch (e: Exception) {
                SyncResult(
                    status = SyncResult.Status.ERROR,
                    currentVersion = current.registryVersion,
                    errorMessage = e.message ?: "Network error",
                )
            } finally {
                connection?.disconnect()
            }
        }

    suspend fun saveCachedRegistry(snapshot: RegistrySnapshot) {
        val rawMatch = lastFetchedRawJsonByVersion?.takeIf { it.first == snapshot.registryVersion }?.second
        val payload = rawMatch ?: serializeSnapshot(snapshot)
        context.registrySyncDataStore.edit { prefs ->
            prefs[Keys.CACHED_REGISTRY_JSON] = payload
        }
    }

    suspend fun savePlatformOverride(mode: PlatformMode, rect: NormalizedRect) {
        if (mode == PlatformMode.CUSTOM_PRESET) return
        val clamped = clampSafeRect(rect)
        context.registrySyncDataStore.edit { prefs ->
            val current = deserializeOverrides(prefs[Keys.PLATFORM_OVERRIDES_JSON].orEmpty()).toMutableMap()
            current[mode] = clamped
            prefs[Keys.PLATFORM_OVERRIDES_JSON] = serializeOverrides(current)
        }
    }

    suspend fun clearPlatformOverride(mode: PlatformMode) {
        context.registrySyncDataStore.edit { prefs ->
            val current = deserializeOverrides(prefs[Keys.PLATFORM_OVERRIDES_JSON].orEmpty()).toMutableMap()
            current.remove(mode)
            prefs[Keys.PLATFORM_OVERRIDES_JSON] = serializeOverrides(current)
        }
    }

    companion object {
        const val BUNDLED_ASSET_NAME = "safe_zone_registry.json"
        private const val HTTP_TIMEOUT_MS = 5_000
        private const val MAX_PAYLOAD_BYTES = 512 * 1024

        internal fun parseRegistryJson(json: String): RegistrySnapshot? {
            if (json.isBlank()) return null
            return runCatching {
                val root = JSONObject(json)
                val schemaVersion = root.optInt("schemaVersion", -1)
                if (schemaVersion != 3) return@runCatching null

                val registryVersion = root.optString("registryVersion").trim()
                if (registryVersion.isBlank()) return@runCatching null

                val updatedAt = root.optString("updatedAt").trim()
                val remoteFeedUrl = root.optString("remoteFeedUrl").trim()

                val changelog = mutableListOf<String>()
                val changelogArr = root.optJSONArray("changelog")
                if (changelogArr != null) {
                    for (i in 0 until changelogArr.length()) {
                        val item = changelogArr.optString(i).trim()
                        if (item.isNotBlank()) changelog.add(item)
                    }
                }

                val profilesArr = root.optJSONArray("profiles") ?: return@runCatching null
                if (profilesArr.length() == 0) return@runCatching null

                val profilesByMode = mutableMapOf<PlatformMode, SafeZoneProfile>()
                val profileVersions = mutableMapOf<PlatformMode, String>()

                for (i in 0 until profilesArr.length()) {
                    val obj = profilesArr.optJSONObject(i) ?: continue
                    val modeStr = obj.optString("mode").trim()
                    val slugStr = obj.optString("slug").trim()
                    val mode = PlatformMode.entries.firstOrNull {
                        it.name == modeStr || (slugStr.isNotBlank() && it.fileSlug == slugStr)
                    } ?: continue
                    if (mode == PlatformMode.CUSTOM_PRESET) continue

                    val rectObj = obj.optJSONObject("safeRect") ?: continue
                    val safeRect = parseNormalizedRect(rectObj) ?: continue
                    if (!isValidRect(safeRect)) continue

                    val topDanger = obj.optDouble("topDangerBottom", safeRect.top.toDouble()).toFloat()
                    val bottomDanger = obj.optDouble("bottomDangerTop", safeRect.bottom.toDouble()).toFloat()
                    val rightDanger = obj.optDouble("rightDangerLeft", safeRect.right.toDouble()).toFloat()
                    val rightColTop = obj.optDouble("rightColumnTop", safeRect.top.toDouble()).toFloat()
                    val rightColBottom = obj.optDouble("rightColumnBottom", safeRect.bottom.toDouble()).toFloat()
                    val leftMargin = obj.optDouble("leftMarginRight", safeRect.left.toDouble()).toFloat()
                    val hasSponsoredCta = obj.optBoolean("hasSponsoredCta", mode == PlatformMode.TIKTOK_AD)

                    val chromeElements = mutableListOf<UiChromeElement>()
                    val chromeArr = obj.optJSONArray("chromeElements")
                    if (chromeArr != null) {
                        for (j in 0 until chromeArr.length()) {
                            val elemObj = chromeArr.optJSONObject(j) ?: continue
                            if (!elemObj.optBoolean("visible", true)) continue
                            val kindStr = elemObj.optString("kind").trim()
                            val kind = ChromeElementKind.entries.firstOrNull { it.name == kindStr } ?: continue
                            val elemRectObj = elemObj.optJSONObject("rect") ?: continue
                            val elemRect = parseNormalizedRect(elemRectObj) ?: continue
                            if (!isValidRect(elemRect)) continue
                            chromeElements.add(UiChromeElement(kind = kind, rect = elemRect))
                        }
                    }

                    val fallbackChrome = if (chromeElements.isEmpty()) {
                        SafeZoneProfiles.forMode(mode).chromeElements
                    } else {
                        chromeElements
                    }

                    val profile = SafeZoneProfile(
                        mode = mode,
                        safeRect = safeRect,
                        topDangerBottom = topDanger.coerceIn(0f, 1f),
                        bottomDangerTop = bottomDanger.coerceIn(0f, 1f),
                        rightDangerLeft = rightDanger.coerceIn(0f, 1f),
                        rightColumnTop = rightColTop.coerceIn(0f, 1f),
                        rightColumnBottom = rightColBottom.coerceIn(0f, 1f),
                        leftMarginRight = leftMargin.coerceIn(0f, 1f),
                        hasSponsoredCta = hasSponsoredCta,
                        chromeElements = fallbackChrome,
                    )
                    profilesByMode[mode] = profile
                    val version = obj.optString("version").trim().ifBlank { registryVersion }
                    profileVersions[mode] = version
                }

                if (profilesByMode.isEmpty()) return@runCatching null

                // Ensure COMMON_ALL exists if the four core platforms are present
                val coreModes = listOf(
                    PlatformMode.TIKTOK_ORGANIC,
                    PlatformMode.TIKTOK_AD,
                    PlatformMode.INSTAGRAM_REELS,
                    PlatformMode.YOUTUBE_SHORTS,
                )
                if (!profilesByMode.containsKey(PlatformMode.COMMON_ALL) && coreModes.all { profilesByMode.containsKey(it) }) {
                    val coreProfiles = coreModes.mapNotNull { profilesByMode[it] }
                    val commonLeft = coreProfiles.maxOf { it.safeRect.left }
                    val commonTop = coreProfiles.maxOf { it.safeRect.top }
                    val commonRight = coreProfiles.minOf { it.safeRect.right }
                    val commonBottom = coreProfiles.minOf { it.safeRect.bottom }
                    val commonRightTop = coreProfiles.minOf { it.rightColumnTop }
                    profilesByMode[PlatformMode.COMMON_ALL] = applyEdgeMargins(
                        base = SafeZoneProfiles.commonAll,
                        top = commonTop,
                        bottom = 1f - commonBottom,
                        left = commonLeft,
                        right = 1f - commonRight,
                        rightColTop = commonRightTop,
                    )
                    profileVersions[PlatformMode.COMMON_ALL] = registryVersion
                }

                RegistrySnapshot(
                    registryVersion = registryVersion,
                    updatedAt = updatedAt,
                    remoteFeedUrl = remoteFeedUrl,
                    changelog = changelog,
                    profilesByMode = profilesByMode,
                    profileVersions = profileVersions,
                )
            }.getOrNull()
        }

        internal fun computeDiffs(current: RegistrySnapshot, incoming: RegistrySnapshot): List<ProfileEdgeDiff> {
            return PlatformMode.entries.mapNotNull { mode ->
                if (mode == PlatformMode.CUSTOM_PRESET) return@mapNotNull null
                val nextProfile = incoming.profilesByMode[mode] ?: return@mapNotNull null
                val prevProfile = current.profilesByMode[mode] ?: SafeZoneProfiles.forMode(mode)

                val oldTopPx = (prevProfile.safeRect.top * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
                val newTopPx = (nextProfile.safeRect.top * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
                val oldBottomMarginPx = ((1f - prevProfile.safeRect.bottom) * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
                val newBottomMarginPx = ((1f - nextProfile.safeRect.bottom) * SafeZoneProfiles.EXPORT_HEIGHT).roundToInt()
                val oldLeftPx = (prevProfile.safeRect.left * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()
                val newLeftPx = (nextProfile.safeRect.left * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()
                val oldRightMarginPx = ((1f - prevProfile.safeRect.right) * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()
                val newRightMarginPx = ((1f - nextProfile.safeRect.right) * SafeZoneProfiles.EXPORT_WIDTH).roundToInt()

                val topDeltaPx = newTopPx - oldTopPx
                val bottomDeltaPx = newBottomMarginPx - oldBottomMarginPx
                val leftDeltaPx = newLeftPx - oldLeftPx
                val rightDeltaPx = newRightMarginPx - oldRightMarginPx
                val oldVer = current.profileVersions[mode] ?: current.registryVersion
                val newVer = incoming.profileVersions[mode] ?: incoming.registryVersion

                ProfileEdgeDiff(
                    modeName = mode.name,
                    oldVersion = oldVer,
                    newVersion = newVer,
                    topDeltaPx = topDeltaPx,
                    bottomDeltaPx = bottomDeltaPx,
                    leftDeltaPx = leftDeltaPx,
                    rightDeltaPx = rightDeltaPx,
                    hasChanges = topDeltaPx != 0 ||
                        bottomDeltaPx != 0 ||
                        leftDeltaPx != 0 ||
                        rightDeltaPx != 0 ||
                        oldVer != newVer,
                )
            }
        }

        internal fun serializeOverrides(overrides: Map<PlatformMode, NormalizedRect>): String {
            val root = JSONObject()
            overrides.forEach { (mode, rect) ->
                if (mode != PlatformMode.CUSTOM_PRESET) {
                    val obj = JSONObject()
                        .put("left", rect.left.toDouble())
                        .put("top", rect.top.toDouble())
                        .put("right", rect.right.toDouble())
                        .put("bottom", rect.bottom.toDouble())
                    root.put(mode.name, obj)
                }
            }
            return root.toString()
        }

        internal fun deserializeOverrides(json: String): Map<PlatformMode, NormalizedRect> {
            if (json.isBlank()) return emptyMap()
            return runCatching {
                val root = JSONObject(json)
                val result = mutableMapOf<PlatformMode, NormalizedRect>()
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val mode = PlatformMode.entries.firstOrNull { it.name == key } ?: continue
                    if (mode == PlatformMode.CUSTOM_PRESET) continue
                    val rectObj = root.optJSONObject(key) ?: continue
                    val rect = parseNormalizedRect(rectObj) ?: continue
                    result[mode] = clampSafeRect(rect)
                }
                result
            }.getOrDefault(emptyMap())
        }

        internal fun serializeSnapshot(snapshot: RegistrySnapshot): String {
            val root = JSONObject()
                .put("schemaVersion", 3)
                .put("registryVersion", snapshot.registryVersion)
                .put("updatedAt", snapshot.updatedAt)
                .put("remoteFeedUrl", snapshot.remoteFeedUrl)
                .put("changelog", JSONArray(snapshot.changelog))

            val profilesArr = JSONArray()
            snapshot.profilesByMode.forEach { (mode, profile) ->
                val chromeArr = JSONArray()
                profile.chromeElements.forEach { elem ->
                    chromeArr.put(
                        JSONObject()
                            .put("kind", elem.kind.name)
                            .put("visible", true)
                            .put(
                                "rect",
                                JSONObject()
                                    .put("left", elem.rect.left.toDouble())
                                    .put("top", elem.rect.top.toDouble())
                                    .put("right", elem.rect.right.toDouble())
                                    .put("bottom", elem.rect.bottom.toDouble()),
                            ),
                    )
                }
                profilesArr.put(
                    JSONObject()
                        .put("mode", mode.name)
                        .put("slug", mode.fileSlug)
                        .put("version", snapshot.profileVersions[mode] ?: snapshot.registryVersion)
                        .put(
                            "safeRect",
                            JSONObject()
                                .put("left", profile.safeRect.left.toDouble())
                                .put("top", profile.safeRect.top.toDouble())
                                .put("right", profile.safeRect.right.toDouble())
                                .put("bottom", profile.safeRect.bottom.toDouble()),
                        )
                        .put("topDangerBottom", profile.topDangerBottom.toDouble())
                        .put("bottomDangerTop", profile.bottomDangerTop.toDouble())
                        .put("rightDangerLeft", profile.rightDangerLeft.toDouble())
                        .put("rightColumnTop", profile.rightColumnTop.toDouble())
                        .put("rightColumnBottom", profile.rightColumnBottom.toDouble())
                        .put("leftMarginRight", profile.leftMarginRight.toDouble())
                        .put("hasSponsoredCta", profile.hasSponsoredCta)
                        .put("chromeElements", chromeArr),
                )
            }
            root.put("profiles", profilesArr)
            return root.toString()
        }

        private fun parseNormalizedRect(obj: JSONObject): NormalizedRect? {
            if (!obj.has("left") || !obj.has("top") || !obj.has("right") || !obj.has("bottom")) {
                return null
            }
            val left = obj.optDouble("left", Double.NaN).toFloat()
            val top = obj.optDouble("top", Double.NaN).toFloat()
            val right = obj.optDouble("right", Double.NaN).toFloat()
            val bottom = obj.optDouble("bottom", Double.NaN).toFloat()
            if (!left.isFinite() || !top.isFinite() || !right.isFinite() || !bottom.isFinite()) {
                return null
            }
            return NormalizedRect(left = left, top = top, right = right, bottom = bottom)
        }

        private fun isValidRect(rect: NormalizedRect): Boolean =
            rect.left in 0f..1f &&
                rect.top in 0f..1f &&
                rect.right in 0f..1f &&
                rect.bottom in 0f..1f &&
                rect.left < rect.right &&
                rect.top < rect.bottom

        private fun readBoundedBytes(input: BufferedInputStream, maxBytes: Int): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(4096)
            var total = 0
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read
                if (total > maxBytes) throw IllegalStateException("Registry payload too large")
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }
}
