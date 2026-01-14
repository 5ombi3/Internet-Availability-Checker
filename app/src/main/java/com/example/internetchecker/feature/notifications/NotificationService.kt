package com.example.internetchecker.feature.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.core.enums.NotificationEventType
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Доменный интерфейс сервиса уведомлений.
 *
 * Цели:
 * - абстрагировать показ уведомлений от конкретной реализации;
 * - инкапсулировать бизнес‑логику:
 *   - при каких переходах статуса показывать уведомление;
 *   - как учитывать настройки пользователя;
 *   - как соблюдать минимальный интервал между уведомлениями.
 */
interface NotificationService {

    /**
     * Инициализация подсистемы уведомлений.
     *
     * Вызывается один раз при старте приложения (до первого показа уведомлений).
     */
    suspend fun initialize(context: Context)

    /**
     * Обработать результат проверки интернета и, при необходимости,
     * показать уведомление пользователю.
     *
     * @param previousStatus статус до проверки (может быть null, если это первая проверка).
     * @param result результат текущей проверки.
     * @param settings актуальные настройки пользователя.
     */
    suspend fun handleInternetCheckResult(
        context: Context,
        previousStatus: InternetStatus?,
        result: InternetCheckResult,
        settings: InternetCheckSettings
    )

    /**
     * Сброс внутреннего состояния сервиса уведомлений
     * (предыдущий статус, время последнего уведомления и т.д.).
     */
    suspend fun resetState()

    /**
     * Показать тестовое уведомление для отладки.
     */
    suspend fun showTestNotification(context: Context, type: NotificationEventType)
}

/**
 * Минимальная MVP‑реализация [NotificationService] на базе
 * стандартного NotificationManager/NotificationCompat.
 *
 * Упрощения:
 * - состояние (previousStatus, lastNotificationTime) хранится в оперативной
 *   памяти и не переживает перезапуск приложения;
 * - нет полноценного запроса runtime‑разрешения на Android 13+ (предполагается,
 *   что разработчик позаботится об этом отдельно в UI);
 * - тексты уведомлений захардкожены (можно вынести в ресурсы строк).
 */
class LocalNotificationService : NotificationService {

    private var previousStatus: InternetStatus? = null
    private var lastNotificationTimeMs: Long? = null

    private val channelIdInternet = "internet_status_channel"
    private val channelNameInternet = "Статус интернета"

    override suspend fun initialize(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelIdInternet,
                channelNameInternet,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Уведомления о потере/восстановлении интернета"
            }

            val manager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    override suspend fun handleInternetCheckResult(
        context: Context,
        previousStatus: InternetStatus?,
        result: InternetCheckResult,
        settings: InternetCheckSettings
    ) = withContext(Dispatchers.Default) {
        val prefs = settings.notificationPreferences

        // Обновляем внутренний previousStatus, если он ещё не установлен.
        if (this@LocalNotificationService.previousStatus == null) {
            this@LocalNotificationService.previousStatus = previousStatus
        }

        // Если уведомления глобально отключены — ничего не делаем.
        if (!prefs.enabled) {
            this@LocalNotificationService.previousStatus = result.status
            return@withContext
        }

        val eventType = detectEventType(
            oldStatus = this@LocalNotificationService.previousStatus,
            newStatus = result.status,
            notifyOnRestricted = prefs.notifyOnRestricted,
            notifyOnRestored = prefs.notifyOnRestored
        ) ?: run {
            this@LocalNotificationService.previousStatus = result.status
            return@withContext
        }

        // Проверям минимальный интервал между уведомлениями.
        val minIntervalMs =
            prefs.minIntervalBetweenNotificationsMinutes * 60_000L
        if (!canSendNotificationNow(minIntervalMs)) {
            this@LocalNotificationService.previousStatus = result.status
            return@withContext
        }

        when (eventType) {
            NotificationEventType.INTERNET_LOST -> {
                showInternetLostNotification(context, result.status)
            }

            NotificationEventType.INTERNET_RESTORED -> {
                showInternetRestoredNotification(context)
            }
        }
        
        // Дополнительно показываем уведомление о текущем статусе
        showCurrentStatusNotification(context, result.status)

        lastNotificationTimeMs = System.currentTimeMillis()
        this@LocalNotificationService.previousStatus = result.status
    }

    override suspend fun resetState() {
        previousStatus = null
        lastNotificationTimeMs = null
    }

    override suspend fun showTestNotification(
        context: Context,
        type: NotificationEventType
    ) {
        when (type) {
            NotificationEventType.INTERNET_LOST ->
                showInternetLostNotification(context, InternetStatus.RESTRICTED)

            NotificationEventType.INTERNET_RESTORED ->
                showInternetRestoredNotification(context)
        }
    }

    /**
     * Определение типа события (потеря/восстановление интернета)
     * по переходу между статусами.
     */
    private fun detectEventType(
        oldStatus: InternetStatus?,
        newStatus: InternetStatus,
        notifyOnRestricted: Boolean,
        notifyOnRestored: Boolean
    ): NotificationEventType? {
        if (oldStatus == null) {
            // Для первой проверки не шлём уведомление.
            return null
        }

        // Потеря нормального интернета: ONLINE -> RESTRICTED/OFFLINE.
        val isLoss =
            oldStatus == InternetStatus.ONLINE &&
                    (newStatus == InternetStatus.RESTRICTED ||
                            newStatus == InternetStatus.OFFLINE)

        if (isLoss && notifyOnRestricted) {
            return NotificationEventType.INTERNET_LOST
        }

        // Восстановление интернета: RESTRICTED/OFFLINE -> ONLINE.
        val isRestore =
            (oldStatus == InternetStatus.RESTRICTED ||
                    oldStatus == InternetStatus.OFFLINE) &&
                    newStatus == InternetStatus.ONLINE

        if (isRestore && notifyOnRestored) {
            return NotificationEventType.INTERNET_RESTORED
        }

        return null
    }

    /**
     * Проверка, прошёл ли минимальный интервал между уведомлениями.
     */
    private fun canSendNotificationNow(minIntervalMs: Long): Boolean {
        val last = lastNotificationTimeMs ?: return true
        val diff = System.currentTimeMillis() - last
        return diff >= minIntervalMs
    }

    private fun showInternetLostNotification(
        context: Context,
        status: InternetStatus
    ) {
        val body = when (status) {
            InternetStatus.RESTRICTED ->
                "Интернет ограничен: доступны только отдельные сайты."
            InternetStatus.OFFLINE ->
                "Похоже, интернет недоступен."
            else ->
                "Изменился статус подключения к интернету."
        }

        val notification = NotificationCompat.Builder(context, channelIdInternet)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Проблемы с интернетом")
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            NotificationManagerCompat.from(context).notify(1, notification)
        }
    }

    private fun showInternetRestoredNotification(context: Context) {
        val notification = NotificationCompat.Builder(context, channelIdInternet)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Интернет доступен")
            .setContentText("Полноценный доступ к интернету снова доступен.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()

        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            NotificationManagerCompat.from(context).notify(2, notification)
        }
    }
    
    private fun showCurrentStatusNotification(context: Context, status: InternetStatus) {
        val (title, body) = when (status) {
            InternetStatus.ONLINE -> 
                "Интернет доступен" to "Полноценный доступ к интернету."
            InternetStatus.RESTRICTED -> 
                "Интернет ограничен" to "Доступны только отдельные сайты."
            InternetStatus.OFFLINE -> 
                "Интернет недоступен" to "Похоже, интернет не работает."
            InternetStatus.UNKNOWN -> 
                "Неизвестный статус" to "Не удалось определить статус интернета."
        }

        val notification = NotificationCompat.Builder(context, channelIdInternet)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        if (NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            NotificationManagerCompat.from(context).notify(3, notification)
        }
    }
}
