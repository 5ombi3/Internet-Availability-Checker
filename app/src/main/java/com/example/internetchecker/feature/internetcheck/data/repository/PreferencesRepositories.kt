package com.example.internetchecker.feature.internetcheck.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.CheckInterval
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.NotificationPreferences
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdMode
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository
import org.json.JSONArray
import org.json.JSONObject

/**
 * Хранилище настроек на основе SharedPreferences.
 *
 * Ключевая идея:
 * - все поля [InternetCheckSettings] сериализуются в примитивы (Boolean/Int/String)
 *   и кладутся в prefs с префиксом SETTINGS_*
 * - при чтении, если что-то отсутствует/битое — подставляются значения из
 *   [InternetCheckSettings.default()]
 */
class SharedPreferencesSettingsRepository(
    private val context: Context
) : SettingsRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME_SETTINGS, Context.MODE_PRIVATE)
    }

    override suspend fun loadSettings(): InternetCheckSettings {
        val def = InternetCheckSettings.default()

        val backgroundChecksEnabled = prefs.getBoolean(
            KEY_BG_CHECKS_ENABLED,
            def.backgroundChecksEnabled
        )

        val intervalMinutes = prefs.getInt(
            KEY_CHECK_INTERVAL_MINUTES,
            def.checkInterval.minutes
        )

        val timeoutSeconds = prefs.getInt(
            KEY_TIMEOUT_SECONDS,
            def.requestTimeoutSeconds
        )

        val notifEnabled = prefs.getBoolean(
            KEY_NOTIF_ENABLED,
            def.notificationPreferences.enabled
        )
        val notifRestricted = prefs.getBoolean(
            KEY_NOTIF_ON_RESTRICTED,
            def.notificationPreferences.notifyOnRestricted
        )
        val notifRestored = prefs.getBoolean(
            KEY_NOTIF_ON_RESTORED,
            def.notificationPreferences.notifyOnRestored
        )
        val notifMinInterval = prefs.getInt(
            KEY_NOTIF_MIN_INTERVAL_MINUTES,
            def.notificationPreferences.minIntervalBetweenNotificationsMinutes
        )

        // Настройки порога ограничения
        val thresholdModeStr = prefs.getString(
            KEY_RESTRICTION_THRESHOLD_MODE,
            def.restrictionThreshold.mode.name
        ) ?: def.restrictionThreshold.mode.name
        val thresholdMode = runCatching { RestrictionThresholdMode.valueOf(thresholdModeStr) }
            .getOrDefault(def.restrictionThreshold.mode)
        val thresholdPercentage = prefs.getInt(
            KEY_RESTRICTION_THRESHOLD_PERCENTAGE,
            def.restrictionThreshold.percentageThreshold
        )
        val thresholdCount = prefs.getInt(
            KEY_RESTRICTION_THRESHOLD_COUNT,
            def.restrictionThreshold.countThreshold
        )

        return InternetCheckSettings(
            backgroundChecksEnabled = backgroundChecksEnabled,
            checkInterval = CheckInterval(intervalMinutes),
            requestTimeoutSeconds = timeoutSeconds,
            notificationPreferences = NotificationPreferences(
                enabled = notifEnabled,
                notifyOnRestricted = notifRestricted,
                notifyOnRestored = notifRestored,
                minIntervalBetweenNotificationsMinutes = notifMinInterval
            ),
            restrictionThreshold = RestrictionThresholdSettings(
                mode = thresholdMode,
                percentageThreshold = thresholdPercentage,
                countThreshold = thresholdCount
            )
        )
    }

    override suspend fun saveSettings(settings: InternetCheckSettings) {
        prefs.edit()
            .putBoolean(KEY_BG_CHECKS_ENABLED, settings.backgroundChecksEnabled)
            .putInt(KEY_CHECK_INTERVAL_MINUTES, settings.checkInterval.minutes)
            .putInt(KEY_TIMEOUT_SECONDS, settings.requestTimeoutSeconds)
            .putBoolean(
                KEY_NOTIF_ENABLED,
                settings.notificationPreferences.enabled
            )
            .putBoolean(
                KEY_NOTIF_ON_RESTRICTED,
                settings.notificationPreferences.notifyOnRestricted
            )
            .putBoolean(
                KEY_NOTIF_ON_RESTORED,
                settings.notificationPreferences.notifyOnRestored
            )
            .putInt(
                KEY_NOTIF_MIN_INTERVAL_MINUTES,
                settings.notificationPreferences.minIntervalBetweenNotificationsMinutes
            )
            .putString(
                KEY_RESTRICTION_THRESHOLD_MODE,
                settings.restrictionThreshold.mode.name
            )
            .putInt(
                KEY_RESTRICTION_THRESHOLD_PERCENTAGE,
                settings.restrictionThreshold.percentageThreshold
            )
            .putInt(
                KEY_RESTRICTION_THRESHOLD_COUNT,
                settings.restrictionThreshold.countThreshold
            )
            .apply()
    }

    companion object {
        private const val PREFS_NAME_SETTINGS = "internet_checker_settings"

        private const val KEY_BG_CHECKS_ENABLED = "settings_bg_checks_enabled"
        private const val KEY_CHECK_INTERVAL_MINUTES = "settings_check_interval_minutes"
        private const val KEY_TIMEOUT_SECONDS = "settings_timeout_seconds"

        private const val KEY_NOTIF_ENABLED = "settings_notif_enabled"
        private const val KEY_NOTIF_ON_RESTRICTED = "settings_notif_on_restricted"
        private const val KEY_NOTIF_ON_RESTORED = "settings_notif_on_restored"
        private const val KEY_NOTIF_MIN_INTERVAL_MINUTES =
            "settings_notif_min_interval_minutes"

        private const val KEY_RESTRICTION_THRESHOLD_MODE = "settings_restriction_threshold_mode"
        private const val KEY_RESTRICTION_THRESHOLD_PERCENTAGE =
            "settings_restriction_threshold_percentage"
        private const val KEY_RESTRICTION_THRESHOLD_COUNT =
            "settings_restriction_threshold_count"
    }
}

/**
 * Хранилище белого/чёрного списков сайтов на основе SharedPreferences.
 *
 * Для простоты:
 * - всё хранится в одном JSON-массиве в строке:
 *   [
 *     {
 *       "id": "...",
 *       "url": "...",
 *       "enabled": true,
 *       "type": "WHITE" | "BLACK"
 *     },
 *     ...
 *   ]
 *
 * - при первом обращении, если хранилище пустое, инициализируем его
 *   предустановленными значениями (белый/чёрный список из задания).
 */
class SharedPreferencesSiteListRepository(
    private val context: Context
) : SiteListRepository {

    private val prefs: SharedPreferences by lazy {
        context.getSharedPreferences(PREFS_NAME_SITES, Context.MODE_PRIVATE)
    }

    override suspend fun getWhiteList(): List<SiteEntry> =
        loadAllSites().filter { it.type == SiteType.WHITE }

    override suspend fun getBlackList(): List<SiteEntry> =
        loadAllSites().filter { it.type == SiteType.BLACK }

    override suspend fun addSite(site: SiteEntry) {
        val list = loadAllSites().toMutableList()
        // Если id уже существует — перезаписываем
        val index = list.indexOfFirst { it.id == site.id }
        if (index >= 0) {
            list[index] = site
        } else {
            list.add(site)
        }
        saveAllSites(list)
    }

    override suspend fun removeSite(id: String) {
        val list = loadAllSites().filterNot { it.id == id }
        saveAllSites(list)
    }

    override suspend fun updateSite(site: SiteEntry) {
        val list = loadAllSites().toMutableList()
        val index = list.indexOfFirst { it.id == site.id }
        if (index >= 0) {
            list[index] = site
            saveAllSites(list)
        }
    }

    // region Internal helpers

    private fun loadAllSites(): List<SiteEntry> {
        val raw = prefs.getString(KEY_SITES_JSON, null)
        if (raw.isNullOrBlank()) {
            // Первый запуск — инициализируем предустановленными списками
            val defaults = defaultSites()
            saveAllSites(defaults)
            return defaults
        }

        return try {
            val array = JSONArray(raw)
            val result = mutableListOf<SiteEntry>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue

                val idRaw = obj.optString("id", "")
                val urlRaw = obj.optString("url", "")

                if (idRaw.isBlank() || urlRaw.isBlank()) {
                    continue
                }

                val enabled = obj.optBoolean("enabled", true)
                val typeStr = obj.optString("type", SiteType.WHITE.name)
                val type = runCatching { SiteType.valueOf(typeStr) }
                    .getOrDefault(SiteType.WHITE)

                val site = SiteEntry(
                    id = idRaw,
                    url = urlRaw,
                    enabled = enabled,
                    type = type
                )
                result.add(site)
            }
            result
        } catch (_: Exception) {
            // Если что-то пошло не так с JSON — сбрасываем к предустановленным
            val defaults = defaultSites()
            saveAllSites(defaults)
            defaults
        }
    }

    private fun saveAllSites(sites: List<SiteEntry>) {
        val array = JSONArray()
        sites.forEach { site ->
            val obj = JSONObject()
                .put("id", site.id)
                .put("url", site.url)
                .put("enabled", site.enabled)
                .put("type", site.type.name)
            array.put(obj)
        }
        prefs.edit()
            .putString(KEY_SITES_JSON, array.toString())
            .apply()
    }

    /**
     * Сбросить белый и чёрный списки к предустановленным значениям.
     */
    suspend fun resetToDefaults() {
        val defaults = defaultSites()
        saveAllSites(defaults)
    }

    /**
     * Предустановленный набор сайтов:
     * - Белый список: vk.com, dzen.ru, mail.ru, rutube.ru
     * - Чёрный список: google.com, wikipedia.org, github.com, youtube.com,
     *   cloudflare.com, apple.com, microsoft.com, reddit.com, amazon.com, bbc.com
     */
    private fun defaultSites(): List<SiteEntry> = listOf(
        // Белый список (локальные / РФ-сайты)
        SiteEntry(
            id = "white_vk",
            url = "https://vk.com",
            enabled = true,
            type = SiteType.WHITE
        ),
        SiteEntry(
            id = "white_dzen",
            url = "https://dzen.ru",
            enabled = true,
            type = SiteType.WHITE
        ),
        SiteEntry(
            id = "white_mail_ru",
            url = "https://mail.ru",
            enabled = true,
            type = SiteType.WHITE
        ),
        SiteEntry(
            id = "white_rutube",
            url = "https://rutube.ru",
            enabled = true,
            type = SiteType.WHITE
        ),

        // Чёрный список (международные сайты — индикатор полноценного интернета)
        SiteEntry(
            id = "black_google",
            url = "https://www.google.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_wikipedia",
            url = "https://www.wikipedia.org",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_github",
            url = "https://github.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_youtube",
            url = "https://www.youtube.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_cloudflare",
            url = "https://www.cloudflare.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_apple",
            url = "https://www.apple.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_microsoft",
            url = "https://www.microsoft.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_reddit",
            url = "https://www.reddit.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_amazon",
            url = "https://www.amazon.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_bbc",
            url = "https://www.bbc.com",
            enabled = true,
            type = SiteType.BLACK
        )
    )

    companion object {
        private const val PREFS_NAME_SITES = "internet_checker_sites"
        private const val KEY_SITES_JSON = "sites_json"
    }

    // endregion
}
