package com.example.internetchecker.feature.internetcheck.presentation.main

import android.os.Bundle
import android.view.animation.AnimationUtils
import android.view.animation.AccelerateDecelerateInterpolator
import com.example.internetchecker.feature.internetcheck.presentation.common.BaseActivity
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.feature.internetcheck.data.remote.HttpRemoteSiteChecker
import com.example.internetchecker.feature.internetcheck.data.repository.InMemorySettingsRepository
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository
import com.example.internetchecker.feature.internetcheck.data.repository.InternetCheckRepositoryImpl
import com.example.internetchecker.feature.internetcheck.data.repository.LastCheckRepository
import com.example.internetchecker.feature.internetcheck.domain.usecase.RunInternetCheckUseCase
import com.example.internetchecker.feature.notifications.LocalNotificationService
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.progressindicator.CircularProgressIndicator
import com.google.android.material.textview.MaterialTextView
import android.widget.ImageView
import android.widget.LinearLayout
import android.view.View
import android.view.ViewPropertyAnimator
import android.content.res.ColorStateList
import android.widget.TextView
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
    val siteResults: List<com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckResult> = emptyList(),
    val errorMessage: String? = null
)

/**
 * ViewModel для главного экрана.
 *
 * Собирает зависимости (репозитории, use case, сервис уведомлений) и
 * выполняет проверку интернета по кнопке "Проверить сейчас".
 */
class InternetStatusViewModel(
    private val runInternetCheckUseCase: RunInternetCheckUseCase,
    private val settingsRepository: InMemorySettingsRepository,
    private val notificationService: LocalNotificationService,
    private val lastCheckRepository: LastCheckRepository,
    private val applicationContext: android.content.Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(InternetStatusUiState())
    val uiState: StateFlow<InternetStatusUiState> = _uiState

    init {
        // Загружаем последний сохранённый результат при инициализации
        loadLastSavedResult()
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
    fun checkNow() {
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

                // Обновляем UI (включая подробные результаты по сайтам)
                _uiState.update {
                    it.copy(
                        isChecking = false,
                        status = result.status,
                        lastCheckTimeMillis = result.timestampMillis,
                        lastCheckDurationMillis = result.totalDurationMillis,
                        siteResults = result.siteResults,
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
            val settingsRepository = InMemorySettingsRepository()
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
                notificationService = notificationService,
                lastCheckRepository = lastCheckRepository,
                applicationContext = applicationContext
            ) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
    }
}

/**
 * Главная Activity приложения.
 *
 * Показывает текущий статус интернета и кнопку "Проверить сейчас".
 * Для простоты используется существующая разметка activity_main.xml, которую
 * ты можешь настроить в Android Studio:
 *
 * Примерный layout (activity_main.xml):
 *
 * <androidx.coordinatorlayout.widget.CoordinatorLayout ...>
 *   <LinearLayout
 *       android:orientation="vertical"
 *       android:gravity="center"
 *       ... >
 *     <com.google.android.material.card.MaterialCardView
 *         android:id="@+id/cardStatus"
 *         ... >
 *       <LinearLayout ... >
 *         <com.google.android.material.textview.MaterialTextView
 *             android:id="@+id/textStatus"
 *             ... />
 *         <com.google.android.material.textview.MaterialTextView
 *             android:id="@+id/textLastCheck"
 *             ... />
 *         <com.google.android.material.textview.MaterialTextView
 *             android:id="@+id/textDuration"
 *             ... />
 *         <com.google.android.material.textview.MaterialTextView
 *             android:id="@+id/textError"
 *             ... />
 *       </LinearLayout>
 *     </com.google.android.material.card.MaterialCardView>
 *
 *     <com.google.android.material.button.MaterialButton
 *         android:id="@+id/buttonCheckNow"
 *         ... />
 *
 *     <com.google.android.material.progressindicator.CircularProgressIndicator
 *         android:id="@+id/progressChecking"
 *         ... />
 *   </LinearLayout>
 * </androidx.coordinatorlayout.widget.CoordinatorLayout>
 */
class MainActivity : BaseActivity() {

    private val viewModel: InternetStatusViewModel by viewModels {
        InternetStatusViewModelFactory(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Предполагаем, что разметка называется activity_main
        setContentView(R.layout.activity_main)

        // init bottom navigation (highlight home)
        initBottomNavigation(R.id.navigation_home)

        val cardStatus: MaterialCardView = findViewById(R.id.cardStatus)
        val circleStatusBg: View = findViewById(R.id.circleStatusBg)
        val imageStatusIcon: ImageView = findViewById(R.id.imageStatusIcon)
        val textStatus: MaterialTextView = findViewById(R.id.textStatus)
        val textLastCheck: MaterialTextView = findViewById(R.id.textLastCheck)
        val textDuration: MaterialTextView = findViewById(R.id.textDuration)
        val textError: MaterialTextView = findViewById(R.id.textError)
        val cardCheckNow: MaterialCardView = findViewById(R.id.cardCheckNow)
        val buttonCheckNow: LinearLayout = findViewById(R.id.buttonCheckNow)
        val progressChecking: CircularProgressIndicator =
            findViewById(R.id.progressChecking)
        val cardLastCheck: MaterialCardView = findViewById(R.id.cardLastCheck)
        val buttonLastCheck: LinearLayout = findViewById(R.id.buttonLastCheck)
        val bottomNavigation: com.google.android.material.bottomnavigation.BottomNavigationView =
            findViewById(R.id.bottomNavigation)

        // Обработка нажатия на "Проверить сейчас"
        buttonCheckNow.setOnClickListener {
            animateCheckButton(buttonCheckNow)
            viewModel.checkNow()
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

        // Bottom navigation handling (navigate to settings when selected)
        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.navigation_settings -> {
                    startActivity(
                        android.content.Intent(
                            this,
                            com.example.internetchecker.feature.internetcheck.presentation.settings.SettingsActivity::class.java
                        )
                    )
                    true
                }
                else -> true
            }
        }

        // Ensure home is selected when returning to this activity
        // so the highlighted nav icon matches current screen.
        lifecycleScope.launch {
            // post to main loop to ensure view measured
            android.os.Handler(android.os.Looper.getMainLooper()).post {
                try {
                    bottomNavigation.selectedItemId = R.id.navigation_home
                } catch (_: Exception) {
                }
            }
        }

        // Подписка на состояние UI и его обновление.
        lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                // Показ/скрытие кнопки "Последняя проверка": показываем её после первой проверки.
                cardLastCheck.visibility =
                    if (state.lastCheckTimeMillis != null) android.view.View.VISIBLE
                    else android.view.View.GONE

                // Скрываем все элементы статуса до первой проверки
                val hasFirstCheck = state.lastCheckTimeMillis != null
                val wasVisible = cardStatus.visibility == android.view.View.VISIBLE
                cardStatus.visibility = if (hasFirstCheck) android.view.View.VISIBLE else android.view.View.INVISIBLE
                textLastCheck.visibility = if (hasFirstCheck) android.view.View.VISIBLE else android.view.View.INVISIBLE
                textDuration.visibility = if (hasFirstCheck) android.view.View.VISIBLE else android.view.View.INVISIBLE

                if (!hasFirstCheck) {
                    textStatus.text = ""
                    return@collect
                }
                
                // Анимируем появление карточки статуса при первой проверке
                if (hasFirstCheck && !wasVisible) {
                    animateStatusCard(cardStatus)
                }

                // Статус
                textStatus.text = when (state.status) {
                    InternetStatus.ONLINE -> "Интернет доступен"
                    InternetStatus.RESTRICTED -> "Интернет ограничен"
                    InternetStatus.OFFLINE -> "Интернета нет"
                    InternetStatus.UNKNOWN -> "Статус неизвестен"
                }

                // Цвет индикации статуса — окрашиваем круглый фон, иконку и обновляем градиент карточки.
                val colorRes = when (state.status) {
                    InternetStatus.ONLINE -> R.color.status_online
                    InternetStatus.RESTRICTED -> R.color.status_restricted
                    InternetStatus.OFFLINE -> R.color.status_offline
                    InternetStatus.UNKNOWN -> R.color.status_unknown
                }
                val backgroundRes = when (state.status) {
                    InternetStatus.ONLINE -> R.drawable.bg_widget_gradient_online
                    InternetStatus.RESTRICTED -> R.drawable.bg_widget_gradient_restricted
                    InternetStatus.OFFLINE -> R.drawable.bg_widget_gradient_offline
                    InternetStatus.UNKNOWN -> R.drawable.bg_widget_gradient_unknown
                }
                try {
                    val color = resources.getColor(colorRes, theme)
                    circleStatusBg.backgroundTintList = ColorStateList.valueOf(color)
                    imageStatusIcon.imageTintList = ColorStateList.valueOf(resources.getColor(android.R.color.white, theme))
                    cardStatus.setBackgroundResource(backgroundRes)
                } catch (_: Exception) {}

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

                // Обновим быстрые счётчики доступных/недоступных сайтов
                val available = state.siteResults.count { it.status == com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckStatus.OK }
                val total = state.siteResults.size
                val unavailable = total - available
                val chipAvailable: android.widget.TextView? = findViewById(com.example.internetchecker.R.id.chipAvailable)
                val chipUnavailable: android.widget.TextView? = findViewById(com.example.internetchecker.R.id.chipUnavailable)
                chipAvailable?.text = "$available доступно"
                chipUnavailable?.text = "$unavailable недоступно"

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
                    animateProgressIndicator(progressChecking)
                    progressChecking.visibility = android.view.View.VISIBLE
                    buttonCheckNow.isClickable = false
                    // Обновляем текст в TextView внутри LinearLayout
                    (buttonCheckNow.getChildAt(0) as? TextView)?.text = getString(R.string.checking_now)
                } else {
                    progressChecking.visibility = android.view.View.GONE
                    buttonCheckNow.isClickable = true
                    // Обновляем текст в TextView внутри LinearLayout
                    (buttonCheckNow.getChildAt(0) as? TextView)?.text = getString(R.string.check_now)
                }
            }
        }
    }
    
    /**
     * Анимирует появление карточки статуса
     */
    private fun animateStatusCard(card: MaterialCardView) {
        card.alpha = 0f
        card.translationY = 100f
        card.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(300)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()
    }
    
    /**
     * Анимирует кнопку проверки
     */
    private fun animateCheckButton(button: LinearLayout) {
        button.animate()
            .scaleX(0.95f)
            .scaleY(0.95f)
            .setDuration(100)
            .withEndAction {
                button.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(100)
                    .start()
            }
            .start()
    }
    
    /**
     * Анимирует появление прогресс индикатора
     */
    private fun animateProgressIndicator(progress: CircularProgressIndicator) {
        progress.alpha = 0f
        progress.scaleX = 0.5f
        progress.scaleY = 0.5f
        progress.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200)
            .setInterpolator(AccelerateDecelerateInterpolator())
            .start()
    }
    
    /**
     * Анимирует изменение цвета статуса
     */
    private fun animateStatusColorChange(view: View, targetColor: Int) {
        val colorAnimation = AnimationUtils.loadAnimation(this, R.anim.fade_in)
        view.startAnimation(colorAnimation)
        // Здесь можно добавить более сложную анимацию изменения цвета
    }
}
