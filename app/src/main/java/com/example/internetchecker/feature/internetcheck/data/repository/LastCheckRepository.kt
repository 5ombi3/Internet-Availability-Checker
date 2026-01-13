package com.example.internetchecker.feature.internetcheck.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckStatus
import org.json.JSONArray
import org.json.JSONObject

/**
 * Репозиторий для хранения последнего результата проверки интернета.
 *
 * Использует простой JSON в SharedPreferences:
 *
 * {
 *   "status": "ONLINE" | "OFFLINE" | "RESTRICTED" | "UNKNOWN",
 *   "timestampMillis": 1234567890,
 *   "totalDurationMillis": 1234,
 *   "siteResults": [
 *     {
 *       "siteId": "white_google",
 *       "url": "https://www.google.com",
 *       "type": "WHITE" | "BLACK",
 *       "method": "HTTPS GET",
 *       "status": "OK" | "NEGATIVE" | "TIMEOUT",
 *       "httpCode": 200
 *     },
 *     ...
 *   ]
 * }
 */
class LastCheckRepository(
    context: Context
) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME_LAST_CHECK, Context.MODE_PRIVATE)

    /**
     * Сохранить последний результат проверки.
     */
    fun saveLastResult(result: InternetCheckResult) {
        try {
            val root = JSONObject()
                .put(KEY_STATUS, result.status.name)
                .put(KEY_TIMESTAMP, result.timestampMillis)
                .put(KEY_DURATION, result.totalDurationMillis)

            val sitesArray = JSONArray()
            result.siteResults.forEach { site ->
                val obj = JSONObject()
                    .put(KEY_SITE_ID, site.siteId)
                    .put(KEY_URL, site.url)
                    .put(KEY_TYPE, site.type.name)
                    .put(KEY_DURATION_MILLIS, site.durationMillis)
                    .put(KEY_SITE_STATUS, site.status.name)

                if (site.httpCode != null) {
                    obj.put(KEY_HTTP_CODE, site.httpCode)
                }

                sitesArray.put(obj)
            }

            root.put(KEY_SITE_RESULTS, sitesArray)

            prefs.edit()
                .putString(KEY_LAST_RESULT_JSON, root.toString())
                .commit()
        } catch (_: Exception) {
            // В случае ошибки сериализации просто не сохраняем результат.
        }
    }

    /**
     * Загрузить последний результат проверки.
     *
     * @return [InternetCheckResult] или null, если данных ещё нет
     *         или формат повреждён.
     */
    fun loadLastResult(): InternetCheckResult? {
        val raw = prefs.getString(KEY_LAST_RESULT_JSON, null) ?: return null

        return try {
            val root = JSONObject(raw)

            val statusStr = root.optString(KEY_STATUS, InternetStatus.UNKNOWN.name)
            val status = runCatching { InternetStatus.valueOf(statusStr) }
                .getOrDefault(InternetStatus.UNKNOWN)

            val timestamp = root.optLong(KEY_TIMESTAMP, 0L)
            val duration = root.optLong(KEY_DURATION, 0L)

            val siteResultsJson = root.optJSONArray(KEY_SITE_RESULTS) ?: JSONArray()
            val siteResults = mutableListOf<SiteCheckResult>()

            for (i in 0 until siteResultsJson.length()) {
                val obj = siteResultsJson.optJSONObject(i) ?: continue

                val siteId = obj.optString(KEY_SITE_ID, "")
                val url = obj.optString(KEY_URL, "")
                if (siteId.isBlank() || url.isBlank()) continue

                val typeStr = obj.optString(KEY_TYPE, SiteType.WHITE.name)
                val type = runCatching { SiteType.valueOf(typeStr) }
                    .getOrDefault(SiteType.WHITE)

                val siteDuration = obj.optLong(KEY_DURATION_MILLIS, 0L)
                val statusSiteStr =
                    obj.optString(KEY_SITE_STATUS, SiteCheckStatus.NEGATIVE.name)
                val siteStatus = runCatching { SiteCheckStatus.valueOf(statusSiteStr) }
                    .getOrDefault(SiteCheckStatus.NEGATIVE)

                val httpCode = if (obj.has(KEY_HTTP_CODE)) {
                    obj.optInt(KEY_HTTP_CODE)
                } else {
                    null
                }

                siteResults.add(
                    SiteCheckResult(
                        siteId = siteId,
                        url = url,
                        type = type,
                        durationMillis = siteDuration,
                        status = siteStatus,
                        httpCode = httpCode
                    )
                )
            }

            // Конструктор InternetCheckResult сам посчитает карты достижимости.
            InternetCheckResult(
                status = status,
                timestampMillis = timestamp,
                totalDurationMillis = duration,
                siteResults = siteResults
            )
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Очистить сохранённый результат.
     */
    fun clear() {
        prefs.edit()
            .remove(KEY_LAST_RESULT_JSON)
            .apply()
    }

    companion object {
        private const val PREFS_NAME_LAST_CHECK = "internet_checker_last_check"

        private const val KEY_LAST_RESULT_JSON = "last_result_json"

        private const val KEY_STATUS = "status"
        private const val KEY_TIMESTAMP = "timestampMillis"
        private const val KEY_DURATION = "totalDurationMillis"
        private const val KEY_SITE_RESULTS = "siteResults"

        private const val KEY_SITE_ID = "siteId"
        private const val KEY_URL = "url"
        private const val KEY_TYPE = "type"
        private const val KEY_DURATION_MILLIS = "durationMillis"
        private const val KEY_SITE_STATUS = "status"
        private const val KEY_HTTP_CODE = "httpCode"
    }
}
