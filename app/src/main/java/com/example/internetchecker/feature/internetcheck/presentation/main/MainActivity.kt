package com.example.internetchecker.feature.internetcheck.presentation.main

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.feature.internetcheck.data.remote.HttpRemoteSiteChecker
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSettingsRepository
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository
import com.example.internetchecker.feature.internetcheck.data.repository.InternetCheckRepositoryImpl
import com.example.internetchecker.feature.internetcheck.data.repository.LastCheckRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository
import com.example.internetchecker.feature.internetcheck.domain.usecase.RunInternetCheckUseCase
import com.example.internetchecker.feature.notifications.LocalNotificationService
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textview.MaterialTextView
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Состояние главного экрана со статусом интернета.
 */
data class InternetStatusUiState(
    val status: InternetStatus = InternetStatus.UNKNOWN,
    val isChecking: Boolean = false,
    val lastCheckTimeMillis: Long? = null,
    val lastCheckDurationMillis: Long? = null,
    val errorMessage: String? = null,
    val blackListCount: Int = 0,
    val canCheck: Boolean = false
)

/**
 * ViewModel для главного экрана.
 *
 * Собирает зависимости (репозитории, use case, сервис уведомлений) и
 * выполняет проверку интернета по кнопке "Проверить сейчас".
 */
class InternetStatusViewModel(
    private val runInternetCheckUseCase: RunInternetCheckUseCase,
    private val settingsRepository: SettingsRepository,
    private val siteListRepository: SiteListRepository,
    private val notificationService: LocalNotificationService,
    private val lastCheckRepository: LastCheckRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(InternetStatusUiState())
    val uiState: StateFlow<InternetStatusUiState> = _uiState

    init {
        // Загружаем последний сохранённый результат при инициализации
        loadLastSavedResult()
        // Загружаем количество сайтов в чёрном списке
        loadBlackListCount()
    }

    /**
     * Загрузить количество сайтов в чёрном списке.
     */
    fun loadBlackListCount() {
        viewModelScope.launch {
            try {
                val blackList = siteListRepository.getBlackList()
                val enabledCount = blackList.count { it.enabled }
                _uiState.update {
                    it.copy(
                        blackListCount = enabledCount,
                        canCheck = enabledCount > 0
                    )
                }
            } catch (_: Exception) {
                // При ошибке оставляем текущее значение
            }
        }
    }

    /**
     * Загрузить последний сохранённый результат проверки из хранилища.
     */
    private fun loadLastSavedResult() {
        val lastResult = lastCheckRepository.loadLastResult()
        if (lastResult != null) {
            _uiState.update {
                it.copy(
                    status = lastResult.status,
                    lastCheckTimeMillis = lastResult.timestampMillis,
                    lastCheckDurationMillis = lastResult.totalDurationMillis
                )
            }
        }
    }

    /**
     * Выполнить ручную проверку состояния интернета.
     */
    fun checkNow(applicationContext: android.content.Context) {
        if (_uiState.value.isChecking) return

        _uiState.update {
            it.copy(
                isChecking = true,
                errorMessage = null
            )
        }

        viewModelScope.launch {
            try {
                val result = runInternetCheckUseCase()
                // Сохраняем последний результат проверки
                lastCheckRepository.saveLastResult(result)

                val settings = settingsRepository.loadSettings()

                // Обновляем UI
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        status = result.status,
                        lastCheckTimeMillis = result.timestampMillis,
                        lastCheckDurationMillis = result.totalDurationMillis,
                        errorMessage = null
                    )
                }

                // Инициализируем и обрабатываем результат для уведомлений.
                notificationService.initialize(applicationContext)
                notificationService.handleInternetCheckResult(
                    context = applicationContext,
                    previousStatus = null, // для MVP не храним previousStatus персистентно
                    result = result,
                    settings = settings
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        errorMessage = "Ошибка проверки: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }
}

/**
 * Фабрика для [InternetStatusViewModel], собирающая зависимости без DI-фреймворка.
 */
class InternetStatusViewModelFactory(
    private val applicationContext: android.content.Context
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InternetStatusViewModel::class.java)) {
            // DI-сборка (для MVP) внутри фабрики:
            val settingsRepository = SharedPreferencesSettingsRepository(applicationContext)
            val siteListRepository = SharedPreferencesSiteListRepository(applicationContext)
            val remoteChecker = HttpRemoteSiteChecker()
            val internetCheckRepository = InternetCheckRepositoryImpl(remoteChecker)
            val runInternetCheckUseCase = RunInternetCheckUseCase(
                internetCheckRepository = internetCheckRepository,
                siteListRepository = siteListRepository,
                settingsRepository = settingsRepository
            )
            val notificationService = LocalNotificationService()
            val lastCheckRepository = LastCheckRepository(applicationContext)

            return InternetStatusViewModel(
                runInternetCheckUseCase = runInternetCheckUseCase,
                settingsRepository = settingsRepository,
                siteListRepository = siteListRepository,
                notificationService = notificationService,
                lastCheckRepository = lastCheckRepository
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
    }
}

/**
 * Главная Activity приложения.
 *
 * Показывает текущий статус интернета и кнопку "Проверить сейчас".
 */
class MainActivity : ComponentActivity() {

    private val viewModel: InternetStatusViewModel by viewModels {
        InternetStatusViewModelFactory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val cardStatus: MaterialCardView = findViewById(R.id.cardStatus)
        val textStatus: MaterialTextView = findViewById(R.id.textStatus)
        val textLastCheck: MaterialTextView = findViewById(R.id.textLastCheck)
        val textDuration: MaterialTextView = findViewById(R.id.textDuration)
        val textError: MaterialTextView = findViewById(R.id.textError)
        val buttonCheckNow: MaterialButton = findViewById(R.id.buttonCheckNow)
        val progressChecking: CircularProgressIndicator = findViewById(R.id.progressChecking)
        val buttonLastCheck: MaterialButton = findViewById(R.id.buttonLastCheck)
        val buttonOpenSettings: MaterialButton = findViewById(R.id.buttonOpenSettings)

        // Обработка нажатия на "Проверить сейчас"
        buttonCheckNow.setOnClickListener {
            viewModel.checkNow(applicationContext)
        }

        // Переход к экрану последней проверки
        buttonLastCheck.setOnClickListener {
            startActivity(
                android.content.Intent(
                    this,
                    com.example.internetchecker.feature.internetcheck.presentation.lastcheck.LastCheckActivity::class.java
                )
            )
        }

        // Переход к экрану настроек
        buttonOpenSettings.setOnClickListener {
            startActivity(
                android.content.Intent(
                    this,
                    com.example.internetchecker.feature.internetcheck.presentation.settings.SettingsActivity::class.java
                )
            )
        }

        // Подписка на состояние UI и его обновление.
        lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                // Показ/скрытие кнопки "Последняя проверка"
                buttonLastCheck.visibility =
                    if (state.lastCheckTimeMillis != null) android.view.View.VISIBLE
                    else android.view.View.GONE

                // Статус
                textStatus.text = when (state.status) {
                    InternetStatus.ONLINE -> "Интернет доступен"
                    InternetStatus.RESTRICTED -> "Интернет ограничен"
                    InternetStatus.OFFLINE -> "Интернета нет"
                    InternetStatus.UNKNOWN -> "Статус неизвестен"
                }

                // Цвет/фон карточки в зависимости от статуса
                val colorRes = when (state.status) {
                    InternetStatus.ONLINE -> R.color.teal_200
                    InternetStatus.RESTRICTED -> android.R.color.holo_orange_light
                    InternetStatus.OFFLINE -> android.R.color.holo_red_light
                    InternetStatus.UNKNOWN -> android.R.color.darker_gray
                }
                cardStatus.setCardBackgroundColor(
                    resources.getColor(colorRes, theme)
                )

                // Время последней проверки
                textLastCheck.text = state.lastCheckTimeMillis?.let { millis ->
                    val dt = java.text.SimpleDateFormat(
                        "HH:mm:ss dd.MM.yyyy",
                        java.util.Locale.getDefault()
                    ).format(java.util.Date(millis))
                    "Последняя проверка: $dt"
                } ?: "Пока не проверяли"

                // Длительность проверки
                textDuration.text = state.lastCheckDurationMillis?.let { ms ->
                    "Время проверки: ${ms} мс"
                } ?: ""

                // Ошибка (если есть)
                if (state.errorMessage != null) {
                    textError.text = state.errorMessage
                    textError.visibility = android.view.View.VISIBLE
                } else {
                    textError.text = ""
                    textError.visibility = android.view.View.GONE
                }

                // Кнопка и прогресс
                if (state.isChecking) {
                    progressChecking.visibility = android.view.View.VISIBLE
                    buttonCheckNow.isEnabled = false
                    buttonCheckNow.text = getString(R.string.checking_now)
                } else {
                    progressChecking.visibility = android.view.View.GONE
                    // Блокируем кнопку, если нет сайтов в чёрном списке
                    buttonCheckNow.isEnabled = state.canCheck
                    buttonCheckNow.text = if (state.canCheck) {
                        getString(R.string.check_now)
                    } else {
                        getString(R.string.check_no_sites)
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Обновляем количество сайтов при возврате из настроек
        viewModel.loadBlackListCount()
    }
}
