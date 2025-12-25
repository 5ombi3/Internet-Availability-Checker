package com.example.internetchecker.feature.internetcheck.data.repository

import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.data.remote.RemoteSiteChecker
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckStatus
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry
import com.example.internetchecker.feature.internetcheck.domain.repository.InternetCheckRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlin.system.measureTimeMillis

/**
 * Реализация [InternetCheckRepository], использующая [RemoteSiteChecker]
 * для реальной HTTP‑проверки сайтов.
 *
 * Алгоритм:
 * - Параллельно (с ограничением по количеству одновременных запросов)
 *   проверяем сайты из белого и чёрного списков.
 * - Определяем:
 *   - есть ли хотя бы один доступный белый сайт;
 *   - есть ли хотя бы один доступный чёрный сайт.
 * - Применяем правила:
 *   1) Белые доступны + чёрные недоступны  → RESTRICTED
 *   2) Белые недоступны + чёрные недоступны → OFFLINE
 *   3) Белые доступны + чёрные доступны    → ONLINE
 *   4) Любой другой случай                 → UNKNOWN.
 */
class InternetCheckRepositoryImpl(
    private val remoteSiteChecker: RemoteSiteChecker,
    private val maxConcurrentRequests: Int = 4,
) : InternetCheckRepository {

    override suspend fun runCheck(
        whiteSites: List<SiteEntry>,
        blackSites: List<SiteEntry>,
        timeoutSeconds: Int,
        restrictionThreshold: RestrictionThresholdSettings,
    ): InternetCheckResult = withContext(Dispatchers.IO) {
        val startTimestamp = System.currentTimeMillis()

        lateinit var siteResults: List<SiteCheckResult>

        val durationMillis = measureTimeMillis {
            siteResults = checkSitesBatch(
                whiteSites = whiteSites,
                blackSites = blackSites,
                timeoutSeconds = timeoutSeconds,
            )
        }

        val anyWhiteReachable = siteResults.any {
            it.type == SiteType.WHITE && it.status == SiteCheckStatus.OK
        }

        val totalBlack = siteResults.count { it.type == SiteType.BLACK }
        val reachableBlack = siteResults.count {
            it.type == SiteType.BLACK && it.status == SiteCheckStatus.OK
        }
        val unreachableBlack = totalBlack - reachableBlack

        val status = determineStatus(
            anyWhiteReachable = anyWhiteReachable,
            totalBlackCount = totalBlack,
            unreachableBlackCount = unreachableBlack,
            restrictionThreshold = restrictionThreshold,
        )

        InternetCheckResult(
            status = status,
            timestampMillis = startTimestamp + durationMillis,
            totalDurationMillis = durationMillis,
            siteResults = siteResults,
        )
    }

    /**
     * Проверяет белый и чёрный списки сайтов с ограничением параллелизма.
     *
     * RemoteSiteChecker возвращает [SiteCheckResponse] с информацией о доступности
     * и HTTP коде ответа. Формируем [SiteCheckResult] со статусами OK/NEGATIVE/TIMEOUT,
     * HTTP кодом и временем выполнения запроса [durationMillis] для каждого сайта.
     */
    private suspend fun checkSitesBatch(
        whiteSites: List<SiteEntry>,
        blackSites: List<SiteEntry>,
        timeoutSeconds: Int,
    ): List<SiteCheckResult> = coroutineScope {
        if (whiteSites.isEmpty() && blackSites.isEmpty()) return@coroutineScope emptyList()

        val results = mutableListOf<SiteCheckResult>()

        suspend fun processSites(sites: List<SiteEntry>) {
            if (sites.isEmpty()) return

            // Делим список на чанки по [maxConcurrentRequests].
            val chunks = sites.chunked(maxConcurrentRequests.coerceAtLeast(1))

            for (chunk in chunks) {
                val jobs = chunk.map { site ->
                    async {
                        var reachable = false
                        var httpCode: Int? = null
                        val elapsed = measureTimeMillis {
                            try {
                                val response = remoteSiteChecker.checkSite(
                                    url = site.url,
                                    timeoutSeconds = timeoutSeconds,
                                )
                                reachable = response.isReachable
                                httpCode = response.httpCode
                            } catch (_: Exception) {
                                reachable = false
                                httpCode = null
                            }
                        }

                        SiteCheckResult(
                            siteId = site.id,
                            url = site.url,
                            type = site.type,
                            durationMillis = elapsed,
                            status = if (reachable) SiteCheckStatus.OK else SiteCheckStatus.NEGATIVE,
                            httpCode = httpCode
                        )
                    }
                }
                jobs.forEach { job ->
                    results.add(job.await())
                }
            }
        }

        processSites(whiteSites)
        processSites(blackSites)

        results
    }

    /**
     * Определяет итоговый статус интернета на основе доступности
     * сайтов из белого и чёрного списков с учётом порога ограничения.
     *
     * Логика:
     * - OFFLINE: белые сайты недоступны
     * - RESTRICTED: белые сайты доступны, но недоступных чёрных сайтов >= порогу
     * - ONLINE: белые сайты доступны и недоступных чёрных сайтов < порога
     * - UNKNOWN: нет данных для определения
     */
    private fun determineStatus(
        anyWhiteReachable: Boolean,
        totalBlackCount: Int,
        unreachableBlackCount: Int,
        restrictionThreshold: RestrictionThresholdSettings,
    ): InternetStatus {
        return when {
            // Если белые сайты недоступны — интернета нет
            !anyWhiteReachable -> InternetStatus.OFFLINE

            // Если нет чёрных сайтов для проверки — считаем онлайн
            totalBlackCount == 0 -> InternetStatus.ONLINE

            // Проверяем порог ограничения
            restrictionThreshold.isRestricted(unreachableBlackCount, totalBlackCount) ->
                InternetStatus.RESTRICTED

            // Белые доступны и порог не превышен — полный интернет
            else -> InternetStatus.ONLINE
        }
    }
}
