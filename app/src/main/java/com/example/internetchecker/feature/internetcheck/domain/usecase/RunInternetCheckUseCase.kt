package com.example.internetchecker.feature.internetcheck.domain.usecase

import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry
import com.example.internetchecker.feature.internetcheck.domain.repository.InternetCheckRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository

/**
 * Use case: выполнить одну проверку доступности интернета.
 *
 * Orchestrates:
 * - загрузку настроек;
 * - загрузку белого и чёрного списков сайтов;
 * - фильтрацию отключённых сайтов;
 * - запуск проверки в [InternetCheckRepository].
 *
 * Логика статуса (реализуется в [InternetCheckRepository]):
 * 1) Белые сайты доступны + чёрные недоступны → RESTRICTED
 * 2) Белые недоступны + чёрные недоступны → OFFLINE
 * 3) Белые доступны + чёрные доступны → ONLINE
 * 4) Иной случай / ошибка → UNKNOWN
 */
class RunInternetCheckUseCase(
    private val internetCheckRepository: InternetCheckRepository,
    private val siteListRepository: SiteListRepository,
    private val settingsRepository: SettingsRepository
) {

    /**
     * Выполнить полную проверку состояния интернета.
     *
     * @return [InternetCheckResult] с агрегированным статусом и деталями
     *         по каждому сайту.
     */
    suspend operator fun invoke(): InternetCheckResult {
        // 1. Загрузить актуальные настройки
        val settings: InternetCheckSettings = settingsRepository.loadSettings()

        // 2. Загрузить списки сайтов
        val white: List<SiteEntry> = siteListRepository.getWhiteList()
        val black: List<SiteEntry> = siteListRepository.getBlackList()

        // 3. Отфильтровать выключенные сайты
        val enabledWhite = white.filter { it.enabled }
        val enabledBlack = black.filter { it.enabled }

        // 4. Запустить проверку через репозиторий
        return internetCheckRepository.runCheck(
            whiteSites = enabledWhite,
            blackSites = enabledBlack,
            timeoutSeconds = settings.requestTimeoutSeconds,
            restrictionThreshold = settings.restrictionThreshold
        )
    }
}
