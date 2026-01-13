package com.example.internetchecker.feature.background.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.internetchecker.feature.internetcheck.data.remote.HttpRemoteSiteChecker
import com.example.internetchecker.feature.internetcheck.data.repository.InMemorySettingsRepository
import com.example.internetchecker.feature.internetcheck.data.repository.InternetCheckRepositoryImpl
import com.example.internetchecker.feature.internetcheck.data.repository.LastCheckRepository
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSettingsRepository
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository
import com.example.internetchecker.feature.internetcheck.domain.usecase.RunInternetCheckUseCase
import com.example.internetchecker.feature.notifications.LocalNotificationService
import java.util.concurrent.TimeUnit

/**
 * Имя уникальной периодической задачи WorkManager для проверки интернета.
 */
private const val INTERNET_CHECK_WORK_NAME = "internet_check_periodic_task"

/**
 * Worker, выполняющий периодическую проверку интернета в фоне.
 *
 * Логика:
 * - собирает зависимости (репозитории, use case, сервис уведомлений);
 * - выполняет RunInternetCheckUseCase;
 * - передаёт результат в LocalNotificationService для возможного показа
 *   уведомления в зависимости от настроек и перехода статуса.
 *
 * В этом варианте используется in-memory реализация репозиториев.
 * Позже их можно заменить на реализацию поверх SharedPreferences/Room,
 * не меняя интерфейсы доменного слоя.
 */
class InternetCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            // DI-сборка на месте (без DI-фреймворка)
            val siteListRepository = SharedPreferencesSiteListRepository(applicationContext)
            val settingsRepository = SharedPreferencesSettingsRepository(applicationContext)
            val remoteChecker = HttpRemoteSiteChecker()
            val internetCheckRepository = InternetCheckRepositoryImpl(remoteChecker)
            val runInternetCheck = RunInternetCheckUseCase(
                internetCheckRepository = internetCheckRepository,
                siteListRepository = siteListRepository,
                settingsRepository = settingsRepository
            )
            val notificationService = LocalNotificationService()
            val lastCheckRepository = LastCheckRepository(applicationContext)

            // Загружаем настройки — в том числе для уведомлений
            val settings = settingsRepository.loadSettings()

            // Выполняем проверку
            val result = runInternetCheck()

            // Сохраняем последний результат проверки
            lastCheckRepository.saveLastResult(result)

            // Инициализируем нотификации и обрабатываем результат.
            // previousStatus в этом MVP не сохраняется персистентно и передаётся как null.
            notificationService.initialize(applicationContext)
            notificationService.handleInternetCheckResult(
                context = applicationContext,
                previousStatus = null,
                result = result,
                settings = settings
            )

            Result.success()
        } catch (e: Exception) {
            // На уровне WorkManager важно не падать, а сигнализировать о неудаче.
            Result.retry()
        }
    }

    companion object {
        /**
         * Запланировать периодическую фоновую проверку интернета.
         *
         * @param context контекст приложения.
         * @param intervalMinutes желаемый интервал в минутах.
         *
         * WorkManager имеет минимальный допустимый интервал периодической
         * работы (обычно 15 минут). Если задать меньше — поднимаем до минимума.
         */
        fun schedulePeriodicInternetCheck(
            context: Context,
            intervalMinutes: Int
        ) {
            val minMinutes = 15
            val effectiveMinutes =
                if (intervalMinutes < minMinutes) minMinutes else intervalMinutes

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<InternetCheckWorker>(
                effectiveMinutes.toLong(),
                TimeUnit.MINUTES
            )
                .setConstraints(constraints)
                .build()

            WorkManager
                .getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    INTERNET_CHECK_WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
        }

        /**
         * Отменить запланированную фоновую проверку интернета.
         */
        fun cancelPeriodicInternetCheck(context: Context) {
            WorkManager
                .getInstance(context.applicationContext)
                .cancelUniqueWork(INTERNET_CHECK_WORK_NAME)
        }
    }
}
