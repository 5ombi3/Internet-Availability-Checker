package com.example.internetchecker.feature.internetcheck.domain.entity

import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.core.enums.SiteType

/**
 * Доменная модель сайта в белом/чёрном списке.
 *
 * Аналогична SiteEntry из Flutter-версии:
 * - id        — уникальный идентификатор (hash/url/UUID);
 * - url       — полный URL (например, https://example.com);
 * - enabled   — участвует ли сайт в проверках;
 * - type      — белый или чёрный список.
 */
data class SiteEntry(
    val id: String,
    val url: String,
    val enabled: Boolean,
    val type: SiteType
)

/**
 * Статус проверки конкретного сайта.
 *
 * - OK          — сайт успешно ответил (доступен);
 * - NEGATIVE    — сайт недоступен (ошибка сети/HTTP != 2xx и т.п.);
 * - TIMEOUT     — запрос завершился по таймауту.
 */
enum class SiteCheckStatus {
    OK,
    NEGATIVE,
    TIMEOUT
}

/**
 * Результат проверки одного конкретного сайта.
 *
 * - siteId         — идентификатор сайта (совпадает с [SiteEntry.id]);
 * - url            — фактический URL, который проверяли;
 * - type           — белый или чёрный список;
 * - durationMillis — время выполнения запроса в миллисекундах;
 * - status         — итоговый статус [SiteCheckStatus];
 * - httpCode       — HTTP-код ответа (если есть; для TIMEOUT/ошибок может быть null).
 */
data class SiteCheckResult(
    val siteId: String,
    val url: String,
    val type: SiteType,
    val durationMillis: Long,
    val status: SiteCheckStatus,
    val httpCode: Int? = null
)

/**
 * Результат одной полной проверки доступности интернета.
 *
 * Содержит:
 * - агрегированный статус [status];
 * - время проверки [timestampMillis] (epoch millis);
 * - длительность проверки [totalDurationMillis];
 * - подробные результаты по каждому сайту [siteResults];
 * - агрегаты по белому/чёрному спискам (кол-во проверенных и доступных сайтов);
 * - для обратной совместимости также карты достижимости сайтов
 *   (whiteSitesReachable / blackSitesReachable), вычисляемые из [siteResults].
 */
data class InternetCheckResult(
    val status: InternetStatus,
    val timestampMillis: Long,
    val totalDurationMillis: Long,
    val siteResults: List<SiteCheckResult>,
    val whiteSitesReachable: Map<String, Boolean> = siteResults
        .filter { it.type == SiteType.WHITE }
        .associate { it.siteId to (it.status == SiteCheckStatus.OK) },
    val blackSitesReachable: Map<String, Boolean> = siteResults
        .filter { it.type == SiteType.BLACK }
        .associate { it.siteId to (it.status == SiteCheckStatus.OK) }
) {
    /**
     * Есть ли хотя бы один доступный сайт в белом списке.
     */
    val anyWhiteReachable: Boolean
        get() = whiteSitesReachable.values.any { it }

    /**
     * Есть ли хотя бы один доступный сайт в чёрном списке.
     */
    val anyBlackReachable: Boolean
        get() = blackSitesReachable.values.any { it }

    /**
     * Количество проверенных сайтов белого списка.
     */
    val totalWhiteSitesChecked: Int
        get() = siteResults.count { it.type == SiteType.WHITE }

    /**
     * Количество доступных сайтов белого списка.
     */
    val reachableWhiteSitesCount: Int
        get() = siteResults.count { it.type == SiteType.WHITE && it.status == SiteCheckStatus.OK }

    /**
     * Количество проверенных сайтов чёрного списка.
     */
    val totalBlackSitesChecked: Int
        get() = siteResults.count { it.type == SiteType.BLACK }

    /**
     * Количество доступных сайтов чёрного списка.
     */
    val reachableBlackSitesCount: Int
        get() = siteResults.count { it.type == SiteType.BLACK && it.status == SiteCheckStatus.OK }
}

/**
 * Режим определения порога для ограниченного интернета.
 *
 * - PERCENTAGE — порог задаётся в процентах от общего числа сайтов чёрного списка
 * - COUNT — порог задаётся как абсолютное число недоступных сайтов
 */
enum class RestrictionThresholdMode {
    PERCENTAGE,
    COUNT
}

/**
 * Настройки порога для определения ограниченного интернета.
 *
 * Интернет считается ограниченным, если:
 * - белые сайты доступны
 * - И недоступно сайтов из чёрного списка >= порогу
 *
 * @param mode режим определения порога (проценты или абсолютное число)
 * @param percentageThreshold порог в процентах (используется при mode = PERCENTAGE)
 * @param countThreshold порог как абсолютное число (используется при mode = COUNT)
 */
data class RestrictionThresholdSettings(
    val mode: RestrictionThresholdMode = RestrictionThresholdMode.PERCENTAGE,
    val percentageThreshold: Int = 30,
    val countThreshold: Int = 5
) {
    /**
     * Проверяет, является ли интернет ограниченным на основе количества
     * недоступных сайтов из чёрного списка.
     *
     * @param unreachableBlackCount количество недоступных сайтов чёрного списка
     * @param totalBlackCount общее количество сайтов чёрного списка
     * @return true, если порог превышен и интернет считается ограниченным
     */
    fun isRestricted(unreachableBlackCount: Int, totalBlackCount: Int): Boolean {
        if (totalBlackCount == 0) return false

        return when (mode) {
            RestrictionThresholdMode.PERCENTAGE -> {
                val unreachablePercent = (unreachableBlackCount * 100) / totalBlackCount
                unreachablePercent >= percentageThreshold
            }

            RestrictionThresholdMode.COUNT -> {
                unreachableBlackCount >= countThreshold
            }
        }
    }
}

/**
 * Интервал проверки интернета.
 *
 * Для хранения достаточно минут, чтобы компактно класть в SharedPreferences.
 */
data class CheckInterval(
    val minutes: Int
) {
    companion object {
        val FIVE = CheckInterval(5)
        val TEN = CheckInterval(10)
        val THIRTY = CheckInterval(30)
        val ONE_HOUR = CheckInterval(60)
    }
}

/**
 * Настройки уведомлений.
 *
 * - enabled      — включены ли уведомления вообще;
 * - notifyOnRestricted — уведомлять при потере нормального интернета;
 * - notifyOnRestored   — уведомлять при восстановлении;
 * - minIntervalBetweenNotificationsMinutes — минимальный интервал
 *   между двумя уведомлениями, в минутах.
 */
data class NotificationPreferences(
    val enabled: Boolean,
    val notifyOnRestricted: Boolean,
    val notifyOnRestored: Boolean,
    val minIntervalBetweenNotificationsMinutes: Int
)

/**
 * Общие настройки проверки интернета.
 *
 * - checkInterval        — интервал автоматической проверки;
 * - backgroundChecksEnabled — включена ли фоновая проверка (WorkManager);
 * - requestTimeoutSeconds   — таймаут HTTP-запросов;
 * - notificationPreferences — настройки уведомлений;
 * - restrictionThreshold    — настройки порога для определения ограниченного интернета.
 */
data class InternetCheckSettings(
    val checkInterval: CheckInterval,
    val backgroundChecksEnabled: Boolean,
    val requestTimeoutSeconds: Int,
    val notificationPreferences: NotificationPreferences,
    val restrictionThreshold: RestrictionThresholdSettings = RestrictionThresholdSettings()
) {
    companion object {
        /**
         * Значения по умолчанию для первого запуска приложения.
         */
        fun default(): InternetCheckSettings = InternetCheckSettings(
            checkInterval = CheckInterval.FIVE,
            backgroundChecksEnabled = false,
            requestTimeoutSeconds = 5,
            notificationPreferences = NotificationPreferences(
                enabled = true,
                notifyOnRestricted = true,
                notifyOnRestored = true,
                minIntervalBetweenNotificationsMinutes = 5
            ),
            restrictionThreshold = RestrictionThresholdSettings(
                mode = RestrictionThresholdMode.PERCENTAGE,
                percentageThreshold = 30,
                countThreshold = 5
            )
        )
    }
}
