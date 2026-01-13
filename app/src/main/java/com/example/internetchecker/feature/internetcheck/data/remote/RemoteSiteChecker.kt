package com.example.internetchecker.feature.internetcheck.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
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
 * Реализация [RemoteSiteChecker] на базе OkHttp.
 *
 * Алгоритм:
 * 1. Выполняем HTTP GET-запрос.
 * 2. Статусы 200–399 считаются успешными.
 * 3. Любая ошибка сети / таймаут → недоступен.
 *
 * Таймаут для GET-запроса берется из параметра или используется 10 секунд по умолчанию.
 */
class HttpRemoteSiteChecker(
    private val baseClient: OkHttpClient = OkHttpClient()
) : RemoteSiteChecker {

    override suspend fun checkSite(
        url: String,
        timeoutSeconds: Int
    ): SiteCheckResponse = withContext(Dispatchers.IO) {
        try {
            val uri = url.trim()
            if (uri.isEmpty()) return@withContext SiteCheckResponse(false, null)

            // Всегда выполняем GET. Таймаут берём из timeoutSeconds, но если он
            // не задан (<= 0), используем дефолтное значение 10 секунд.
            val effectiveTimeoutSeconds = if (timeoutSeconds <= 0) 10 else timeoutSeconds

            val getRequest = Request.Builder()
                .url(uri)
                .get()
                .build()

            val getClient = baseClient.newBuilder()
                .callTimeout(effectiveTimeoutSeconds.toLong(), TimeUnit.SECONDS)
                .build()

            getClient.newCall(getRequest).execute().use { response ->
                val code = response.code
                SiteCheckResponse(
                    isReachable = isSuccessStatus(code),
                    httpCode = code
                )
            }
        } catch (_: IllegalArgumentException) {
            // Некорректный URL.
            SiteCheckResponse(false, null)
        } catch (_: TimeoutException) {
            // Таймаут запроса.
            SiteCheckResponse(false, null)
        } catch (_: Exception) {
            // Любая другая ошибка сети / SSL и т.п.
            SiteCheckResponse(false, null)
        }
    }

    private fun isSuccessStatus(statusCode: Int): Boolean {
        return statusCode in 200..399
    }
}
