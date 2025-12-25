package com.example.internetchecker.feature.internetcheck.domain.repository

import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry

/**
 * Репозиторий для работы с белым и чёрным списками сайтов.
 *
 * Задачи:
 * - предоставить актуальные списки сайтов для проверки;
 * - позволить пользователю добавлять/удалять/изменять записи;
 * - хранить состояние включённости сайтов (enabled).
 */
interface SiteListRepository {

    /**
     * Получить текущий белый список (разрешённые домены).
     */
    suspend fun getWhiteList(): List<SiteEntry>

    /**
     * Получить текущий чёрный список (обычные популярные сайты).
     */
    suspend fun getBlackList(): List<SiteEntry>

    /**
     * Добавить новый сайт (тип определяется полем [SiteEntry.type]).
     */
    suspend fun addSite(site: SiteEntry)

    /**
     * Удалить сайт по его идентификатору.
     */
    suspend fun removeSite(id: String)

    /**
     * Обновить существующий сайт (URL, enabled, type и т.п.).
     */
    suspend fun updateSite(site: SiteEntry)
}

/**
 * Репозиторий для работы с настройками проверки интернета.
 *
 * Отвечает за:
 * - загрузку настроек (с учётом значений по умолчанию);
 * - сохранение изменений пользовательских настроек.
 */
interface SettingsRepository {

    /**
     * Загрузить текущие настройки.
     *
     * Должен возвращать [InternetCheckSettings.default], если ранее
     * настройки ещё не сохранялись (первый запуск приложения).
     */
    suspend fun loadSettings(): InternetCheckSettings

    /**
     * Сохранить переданные настройки.
     */
    suspend fun saveSettings(settings: InternetCheckSettings)
}

/**
 * Репозиторий, инкапсулирующий логику проверки доступности сайтов
 * и определения итогового статуса интернета.
 *
 * Основная ответственность:
 * - проверить список сайтов (белый и чёрный) с учётом таймаута;
 * - собрать результаты по каждому сайту;
 * - на основе правил вывести [InternetCheckResult.status]:
 *   1) Белые сайты доступны + чёрные недоступны → RESTRICTED
 *   2) Белые недоступны + чёрные недоступны → OFFLINE
 *   3) Белые доступны + чёрные доступны → ONLINE
 *   4) Любой другой случай / ошибка → UNKNOWN
 */
interface InternetCheckRepository {

    /**
     * Выполнить одну полную проверку интернета.
     *
     * [whiteSites] и [blackSites] — списки сайтов, которые нужно проверить.
     * Ожидается, что в них уже отфильтрованы отключённые сайты (enabled = false).
     *
     * [timeoutSeconds] — максимальная длительность запроса к одному сайту.
     *
     * [restrictionThreshold] — настройки порога для определения ограниченного интернета.
     */
    suspend fun runCheck(
        whiteSites: List<SiteEntry>,
        blackSites: List<SiteEntry>,
        timeoutSeconds: Int,
        restrictionThreshold: RestrictionThresholdSettings = RestrictionThresholdSettings()
    ): InternetCheckResult
}
