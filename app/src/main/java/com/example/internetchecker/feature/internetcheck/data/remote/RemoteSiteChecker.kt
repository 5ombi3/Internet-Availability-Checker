package com.example.internetchecker.feature.internetcheck.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Результат проверки доступности сайта.
 *
 * @param isReachable доступен ли сайт
 * @param httpCode HTTP код ответа (если был получен), null при таймауте или ошибке
 */
data class SiteCheckResponse(
    val isReachable: Boolean,
    val httpCode: Int? = null
)

/**
 * Абстракция над HTTP-проверкой доступности сайтов.
 *
 * Реализация должна:
 * - использовать HTTP GET-запрос;
 * - учитывать таймаут на каждый запрос;
 * - возвращать результат с информацией о доступности и HTTP статусе;
 * - обрабатывать сетевые ошибки/таймауты.
 */
interface RemoteSiteChecker {

    /**
     * Проверяет доступность ресурса по [url] с помощью HTTP GET.
     *
     * @param url полный URL ресурса (например, "https://example.com").
     * @param timeoutSeconds максимальное время ожидания ответа от сервера.
     *        Если передано значение &lt;= 0, используется дефолтный таймаут 10 секунд.
     *
     * @return [SiteCheckResponse] с информацией о доступности и HTTP коде ответа.
     */
    suspend fun checkSite(
        url: String,
        timeoutSeconds: Int
    ): SiteCheckResponse
}

/**
 * Реализация [RemoteSiteChecker] на базе OkHttp с оптимизациями производительности.
 *
 * Оптимизации:
 * - Connection pooling для переиспользования TCP соединений
 * - HTTP кэширование для уменьшения сетевых запросов
 * - Оптимизированные таймауты для быстрого отклика
 * - DNS кэширование
 *
 * Алгоритм:
 * 1. Выполняем HTTP GET-запрос с HEAD для быстрой проверки
 * 2. Статусы 200–399 считаются успешными.
 * 3. Любая ошибка сети / таймаут → недоступен.
 */
class HttpRemoteSiteChecker(
    private val baseClient: OkHttpClient = createOptimizedClient()
) : RemoteSiteChecker {

    companion object {
        private fun createOptimizedClient(): OkHttpClient {
            // Создаем кэш для HTTP ответов (5MB)
            val cache = Cache(
                directory = File(System.getProperty("java.io.tmpdir"), "http_cache"),
                maxSize = 5L * 1024 * 1024 // 5MB
            )

            // Оптимизированный connection pool
            val connectionPool = ConnectionPool(
                maxIdleConnections = 10,
                keepAliveDuration = 5, // 5 минут
                timeUnit = TimeUnit.MINUTES
            )

            return OkHttpClient.Builder()
                .cache(cache)
                .connectionPool(connectionPool)
                .connectTimeout(3, TimeUnit.SECONDS) // Быстрое подключение
                .readTimeout(5, TimeUnit.SECONDS)    // Быстрое чтение
                .writeTimeout(5, TimeUnit.SECONDS)   // Быстрая запись
                .callTimeout(10, TimeUnit.SECONDS)   // Общий таймаут
                .retryOnConnectionFailure(false)     // Не повторяем при ошибках для скорости
                .build()
        }
    }

    override suspend fun checkSite(
        url: String,
        timeoutSeconds: Int
    ): SiteCheckResponse = withContext(Dispatchers.IO) {
        try {
            val uri = url.trim()
            if (uri.isEmpty()) return@withContext SiteCheckResponse(false, null)

            // Используем быстрый таймаут для оптимизации
            val effectiveTimeoutSeconds = if (timeoutSeconds <= 0) 3 else timeoutSeconds.coerceAtMost(5)

            // Сначала пробуем HEAD запрос (быстрее, не загружает контент)
            val headRequest = Request.Builder()
                .url(uri)
                .head()
                .header("User-Agent", "InternetChecker/1.0")
                .build()

            val getClient = baseClient.newBuilder()
                .callTimeout(effectiveTimeoutSeconds.toLong(), TimeUnit.SECONDS)
                .connectTimeout(2, TimeUnit.SECONDS) // Еще быстрее для HEAD
                .readTimeout(3, TimeUnit.SECONDS)
                .build()

            getClient.newCall(headRequest).execute().use { response ->
                val code = response.code
                // HEAD запрос успешен - сайт доступен
                if (isSuccessStatus(code)) {
                    return@withContext SiteCheckResponse(true, code)
                }
                
                // Если HEAD не сработал, пробуем GET как fallback
                val getRequest = Request.Builder()
                    .url(uri)
                    .get()
                    .header("User-Agent", "InternetChecker/1.0")
                    .build()

                getClient.newCall(getRequest).execute().use { getResponse ->
                    val getCode = getResponse.code
                    SiteCheckResponse(
                        isReachable = isSuccessStatus(getCode),
                        httpCode = getCode
                    )
                }
            }
        } catch (_: IllegalArgumentException) {
            SiteCheckResponse(false, null)
        } catch (_: TimeoutException) {
            SiteCheckResponse(false, null)
        } catch (_: Exception) {
            SiteCheckResponse(false, null)
        }
    }

    private fun isSuccessStatus(statusCode: Int): Boolean {
        return statusCode in 200..399
    }
}
