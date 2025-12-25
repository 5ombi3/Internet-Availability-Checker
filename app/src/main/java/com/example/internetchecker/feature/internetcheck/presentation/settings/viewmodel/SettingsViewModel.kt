package com.example.internetchecker.feature.internetcheck.presentation.settings.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.internetchecker.feature.background.work.InternetCheckWorker
import com.example.internetchecker.feature.internetcheck.domain.entity.CheckInterval
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.NotificationPreferences
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdMode
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdSettings
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI-состояние экрана настроек.
 */
data class SettingsUiState(
    val settings: InternetCheckSettings = InternetCheckSettings.default(),
    val blackListCount: Int = 10,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

/**
 * ViewModel для экрана настроек.
 *
 * Обязанности:
 * - загрузка настроек при старте;
 * - обновление отдельных полей настроек (интервал, фон, уведомления, таймаут);
 * - сохранение настроек через [SettingsRepository];
 * - применение настроек фоновой проверки к WorkManager
 *   (включение/выключение периодической задачи).
 */
class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val siteListRepository: SiteListRepository,
    private val appContext: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState

    init {
        loadSettings()
    }

    /**
     * Загрузить текущие настройки.
     */
    fun loadSettings() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val loaded = settingsRepository.loadSettings()
                val blackList = siteListRepository.getBlackList()
                val blackListCount = blackList.size.coerceAtLeast(1)

                _uiState.update {
                    it.copy(
                        settings = loaded,
                        blackListCount = blackListCount,
                        isLoading = false,
                        errorMessage = null
                    )
                }

                // Применяем фоновые настройки после загрузки
                applyBackgroundSettings(loaded)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Ошибка загрузки настроек: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Сохранить переданные настройки и применить их к фоновым задачам.
     */
    private fun saveSettings(newSettings: InternetCheckSettings) {
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                settingsRepository.saveSettings(newSettings)
                _uiState.update {
                    it.copy(
                        settings = newSettings,
                        isSaving = false,
                        errorMessage = null
                    )
                }

                applyBackgroundSettings(newSettings)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Ошибка сохранения настроек: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Включить/выключить фоновые проверки.
     */
    fun setBackgroundChecksEnabled(enabled: Boolean) {
        val current = _uiState.value.settings
        val updated = current.copy(backgroundChecksEnabled = enabled)
        saveSettings(updated)
    }

    /**
     * Установить интервал проверки (в минутах).
     */
    fun setCheckIntervalMinutes(minutes: Int) {
        val clamped = if (minutes <= 0) 5 else minutes
        val current = _uiState.value.settings
        val updated = current.copy(checkInterval = CheckInterval(clamped))
        saveSettings(updated)
    }

    /**
     * Установить таймаут HTTP-запросов (в секундах).
     */
    fun setRequestTimeoutSeconds(seconds: Int) {
        val clamped = when {
            seconds < 1 -> 1
            seconds > 60 -> 60
            else -> seconds
        }
        val current = _uiState.value.settings
        val updated = current.copy(requestTimeoutSeconds = clamped)
        saveSettings(updated)
    }

    /**
     * Включить/выключить уведомления в целом.
     */
    fun setNotificationsEnabled(enabled: Boolean) {
        val current = _uiState.value.settings
        val prefs = current.notificationPreferences
        val updatedPrefs = prefs.copy(enabled = enabled)
        val updated = current.copy(notificationPreferences = updatedPrefs)
        saveSettings(updated)
    }

    /**
     * Включить/выключить уведомления при потере нормального интернета.
     */
    fun setNotifyOnRestricted(enabled: Boolean) {
        val current = _uiState.value.settings
        val prefs = current.notificationPreferences
        val updatedPrefs = prefs.copy(notifyOnRestricted = enabled)
        val updated = current.copy(notificationPreferences = updatedPrefs)
        saveSettings(updated)
    }

    /**
     * Включить/выключить уведомления при восстановлении интернета.
     */
    fun setNotifyOnRestored(enabled: Boolean) {
        val current = _uiState.value.settings
        val prefs = current.notificationPreferences
        val updatedPrefs = prefs.copy(notifyOnRestored = enabled)
        val updated = current.copy(notificationPreferences = updatedPrefs)
        saveSettings(updated)
    }

    /**
     * Установить минимальный интервал между уведомлениями (в минутах).
     */
    fun setMinNotificationIntervalMinutes(minutes: Int) {
        val clamped = when {
            minutes < 1 -> 1
            minutes > 120 -> 120
            else -> minutes
        }
        val current = _uiState.value.settings
        val prefs = current.notificationPreferences
        val updatedPrefs = prefs.copy(
            minIntervalBetweenNotificationsMinutes = clamped
        )
        val updated = current.copy(notificationPreferences = updatedPrefs)
        saveSettings(updated)
    }

    // region Restriction Threshold Settings

    /**
     * Установить режим порога ограничения (проценты или абсолютное число).
     */
    fun setRestrictionThresholdMode(mode: RestrictionThresholdMode) {
        val current = _uiState.value.settings
        val threshold = current.restrictionThreshold
        val updatedThreshold = threshold.copy(mode = mode)
        val updated = current.copy(restrictionThreshold = updatedThreshold)
        saveSettings(updated)
    }

    /**
     * Установить порог ограничения в процентах.
     */
    fun setRestrictionThresholdPercentage(percentage: Int) {
        val clamped = when {
            percentage < 1 -> 1
            percentage > 100 -> 100
            else -> percentage
        }
        val current = _uiState.value.settings
        val threshold = current.restrictionThreshold
        val updatedThreshold = threshold.copy(percentageThreshold = clamped)
        val updated = current.copy(restrictionThreshold = updatedThreshold)
        saveSettings(updated)
    }

    /**
     * Установить порог ограничения как абсолютное число недоступных сайтов.
     */
    fun setRestrictionThresholdCount(count: Int) {
        val maxCount = _uiState.value.blackListCount
        val clamped = when {
            count < 1 -> 1
            count > maxCount -> maxCount
            else -> count
        }
        val current = _uiState.value.settings
        val threshold = current.restrictionThreshold
        val updatedThreshold = threshold.copy(countThreshold = clamped)
        val updated = current.copy(restrictionThreshold = updatedThreshold)
        saveSettings(updated)
    }

    // endregion

    /**
     * Применить настройки фоновой проверки к WorkManager.
     *
     * Если backgroundChecksEnabled = true → планируем периодическую задачу.
     * Если = false → отменяем задачу.
     */
    private fun applyBackgroundSettings(settings: InternetCheckSettings) {
        if (settings.backgroundChecksEnabled) {
            InternetCheckWorker.schedulePeriodicInternetCheck(
                context = appContext,
                intervalMinutes = settings.checkInterval.minutes
            )
        } else {
            InternetCheckWorker.cancelPeriodicInternetCheck(appContext)
        }
    }
}
