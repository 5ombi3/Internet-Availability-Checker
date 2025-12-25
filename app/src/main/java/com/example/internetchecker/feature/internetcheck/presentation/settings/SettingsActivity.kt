package com.example.internetchecker.feature.internetcheck.presentation.settings

import android.os.Bundle
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CompoundButton
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.example.internetchecker.R
import com.example.internetchecker.feature.internetcheck.domain.entity.CheckInterval
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.RestrictionThresholdMode
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.presentation.settings.viewmodel.SettingsUiState
import com.example.internetchecker.feature.internetcheck.presentation.settings.viewmodel.SettingsViewModel
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.progressindicator.LinearProgressIndicator
import com.google.android.material.radiobutton.MaterialRadioButton
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Экран настроек приложения.
 *
 * Возможности:
 * - включить/выключить фоновые проверки;
 * - выбрать интервал проверки;
 * - настроить таймаут HTTP-запросов;
 * - включить/выключить уведомления и их типы;
 * - задать минимальный интервал между уведомлениями;
 * - перейти к экрану управления списками сайтов (SitesActivity).
 *
 * Разметка ожидается в файле activity_settings.xml.
 */
class SettingsActivity : ComponentActivity() {

    private val viewModel: SettingsViewModel by viewModels {
        SettingsViewModelFactory(
            settingsRepository = com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSettingsRepository(
                applicationContext
            ),
            siteListRepository = com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository(
                applicationContext
            ),
            appContext = applicationContext
        )
    }

    // Views
    private lateinit var toolbar: MaterialToolbar
    private lateinit var switchBackgroundChecks: SwitchMaterial
    private lateinit var spinnerInterval: android.widget.Spinner
    private lateinit var textIntervalValue: TextView
    private lateinit var seekTimeout: SeekBar
    private lateinit var textTimeoutValue: TextView
    private lateinit var switchNotificationsEnabled: SwitchMaterial
    private lateinit var switchNotifyRestricted: SwitchMaterial
    private lateinit var switchNotifyRestored: SwitchMaterial
    private lateinit var seekNotificationInterval: SeekBar
    private lateinit var textNotificationIntervalValue: TextView
    private lateinit var buttonOpenSites: View
    private lateinit var progressSaving: LinearProgressIndicator

    // Настройки порога ограничения
    private lateinit var radioGroupThresholdMode: RadioGroup
    private lateinit var radioThresholdPercentage: MaterialRadioButton
    private lateinit var radioThresholdCount: MaterialRadioButton
    private lateinit var layoutThresholdPercentage: View
    private lateinit var layoutThresholdCount: View
    private lateinit var seekThresholdPercentage: SeekBar
    private lateinit var textThresholdPercentageValue: TextView
    private lateinit var seekThresholdCount: SeekBar
    private lateinit var textThresholdCountValue: TextView

    // Флаг для предотвращения циклических вызовов при обновлении UI
    private var isUpdatingUi = false

    // Флаг для отслеживания первой загрузки UI
    private var isFirstLoad = true

    // Для удобства храним возможные предустановленные интервалы
    private val availableIntervalsMinutes = listOf(
        CheckInterval.FIVE.minutes,
        CheckInterval.TEN.minutes,
        CheckInterval.THIRTY.minutes,
        CheckInterval.ONE_HOUR.minutes
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        bindViews()
        setupToolbar()
        setupIntervalSpinner()
        observeViewModel()
    }

    override fun onResume() {
        super.onResume()
        // Обновляем данные при возврате из экрана сайтов,
        // чтобы актуализировать количество сайтов в чёрном списке
        viewModel.loadSettings()
    }

    private fun bindViews() {
        toolbar = findViewById(R.id.toolbarSettings)
        switchBackgroundChecks = findViewById(R.id.switchBackgroundChecks)
        spinnerInterval = findViewById(R.id.spinnerInterval)
        textIntervalValue = findViewById(R.id.textIntervalValue)
        seekTimeout = findViewById(R.id.seekTimeout)
        textTimeoutValue = findViewById(R.id.textTimeoutValue)
        switchNotificationsEnabled = findViewById(R.id.switchNotificationsEnabled)
        switchNotifyRestricted = findViewById(R.id.switchNotifyRestricted)
        switchNotifyRestored = findViewById(R.id.switchNotifyRestored)
        seekNotificationInterval = findViewById(R.id.seekNotificationInterval)
        textNotificationIntervalValue = findViewById(R.id.textNotificationIntervalValue)
        buttonOpenSites = findViewById(R.id.buttonOpenSites)
        progressSaving = findViewById(R.id.progressSaving)

        // Настройки порога ограничения
        radioGroupThresholdMode = findViewById(R.id.radioGroupThresholdMode)
        radioThresholdPercentage = findViewById(R.id.radioThresholdPercentage)
        radioThresholdCount = findViewById(R.id.radioThresholdCount)
        layoutThresholdPercentage = findViewById(R.id.layoutThresholdPercentage)
        layoutThresholdCount = findViewById(R.id.layoutThresholdCount)
        seekThresholdPercentage = findViewById(R.id.seekThresholdPercentage)
        textThresholdPercentageValue = findViewById(R.id.textThresholdPercentageValue)
        seekThresholdCount = findViewById(R.id.seekThresholdCount)
        textThresholdCountValue = findViewById(R.id.textThresholdCountValue)
    }

    private fun setupToolbar() {
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.setTitle(R.string.settings_title)
    }

    private fun setupIntervalSpinner() {
        val labels = availableIntervalsMinutes.map { minutes ->
            when (minutes) {
                5 -> getString(R.string.interval_5_min)
                10 -> getString(R.string.interval_10_min)
                30 -> getString(R.string.interval_30_min)
                60 -> getString(R.string.interval_60_min)
                else -> "${minutes} мин"
            }
        }

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            labels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

        spinnerInterval.adapter = adapter
    }

    private fun setupListeners() {
        switchBackgroundChecks.setOnCheckedChangeListener { _: CompoundButton, isChecked: Boolean ->
            viewModel.setBackgroundChecksEnabled(isChecked)
        }

        spinnerInterval.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            private var initialized = false
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                // Чтобы не слать события при первой инициализации,
                // можно проигнорировать первый вызов, но для простоты
                // будем полагаться на то, что ViewModel корректно обработает
                // лишний вызов.
                val minutes = availableIntervalsMinutes.getOrNull(position) ?: 5
                textIntervalValue.text =
                    getString(R.string.interval_format_minutes, minutes)
                viewModel.setCheckIntervalMinutes(minutes)
                initialized = true
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        seekTimeout.max = 60 // максимум 60 секунд, минимум зададим логикой
        seekTimeout.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(
                seekBar: SeekBar?,
                progress: Int,
                fromUser: Boolean
            ) {
                val seconds = if (progress < 1) 1 else progress
                textTimeoutValue.text =
                    getString(R.string.timeout_format_seconds, seconds)
                if (fromUser) {
                    viewModel.setRequestTimeoutSeconds(seconds)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        switchNotificationsEnabled.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setNotificationsEnabled(isChecked)
            updateNotificationControlsEnabled(isChecked)
        }

        switchNotifyRestricted.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setNotifyOnRestricted(isChecked)
        }

        switchNotifyRestored.setOnCheckedChangeListener { _, isChecked ->
            viewModel.setNotifyOnRestored(isChecked)
        }

        seekNotificationInterval.max = 120 // от 1 до 120 минут
        seekNotificationInterval.setOnSeekBarChangeListener(object :
            SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(
                seekBar: SeekBar?,
                progress: Int,
                fromUser: Boolean
            ) {
                val minutes = if (progress < 1) 1 else progress
                textNotificationIntervalValue.text =
                    getString(R.string.interval_format_minutes, minutes)
                if (fromUser) {
                    viewModel.setMinNotificationIntervalMinutes(minutes)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        buttonOpenSites.setOnClickListener {
            startActivity(
                android.content.Intent(
                    this,
                    com.example.internetchecker.feature.internetcheck.presentation.sites.SitesActivity::class.java
                )
            )
        }

        // Настройки порога ограничения
        radioGroupThresholdMode.setOnCheckedChangeListener { _, checkedId ->
            if (isUpdatingUi) return@setOnCheckedChangeListener
            when (checkedId) {
                R.id.radioThresholdPercentage -> {
                    viewModel.setRestrictionThresholdMode(RestrictionThresholdMode.PERCENTAGE)
                    layoutThresholdPercentage.visibility = View.VISIBLE
                    layoutThresholdCount.visibility = View.GONE
                }

                R.id.radioThresholdCount -> {
                    viewModel.setRestrictionThresholdMode(RestrictionThresholdMode.COUNT)
                    layoutThresholdPercentage.visibility = View.GONE
                    layoutThresholdCount.visibility = View.VISIBLE
                }
            }
        }

        seekThresholdPercentage.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val percentage = if (progress < 1) 1 else progress
                textThresholdPercentageValue.text =
                    getString(R.string.settings_threshold_percentage_format, percentage)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (!isUpdatingUi) {
                    val percentage = seekBar?.progress?.let { if (it < 1) 1 else it } ?: 1
                    viewModel.setRestrictionThresholdPercentage(percentage)
                }
            }
        })

        seekThresholdCount.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val count = if (progress < 1) 1 else progress
                textThresholdCountValue.text =
                    getString(R.string.settings_threshold_count_format, count)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                if (!isUpdatingUi) {
                    val count = seekBar?.progress?.let { if (it < 1) 1 else it } ?: 1
                    viewModel.setRestrictionThresholdCount(count)
                }
            }
        })
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collectLatest { state ->
                bindStateToUi(state)
                // Устанавливаем listeners после первой загрузки данных
                if (isFirstLoad) {
                    isFirstLoad = false
                    setupListeners()
                }
            }
        }
    }

    private fun bindStateToUi(state: SettingsUiState) {
        isUpdatingUi = true
        try {
            bindStateToUiInternal(state)
        } finally {
            isUpdatingUi = false
        }
    }

    private fun bindStateToUiInternal(state: SettingsUiState) {
        val settings = state.settings

        // Прогресс сохранения
        progressSaving.visibility =
            if (state.isSaving) View.VISIBLE else View.GONE

        // Ошибка (если есть)
        state.errorMessage?.let { msg ->
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        }

        // Фоновые проверки
        if (switchBackgroundChecks.isChecked != settings.backgroundChecksEnabled) {
            switchBackgroundChecks.isChecked = settings.backgroundChecksEnabled
        }

        // Интервал проверки — выбираем ближайший в списке availableIntervalsMinutes
        val intervalMinutes = settings.checkInterval.minutes
        val index = availableIntervalsMinutes.indexOf(intervalMinutes)
            .takeIf { it >= 0 } ?: 0
        if (spinnerInterval.selectedItemPosition != index) {
            spinnerInterval.setSelection(index, false)
        }
        textIntervalValue.text =
            getString(R.string.interval_format_minutes, intervalMinutes)

        // Таймаут HTTP
        val timeout = settings.requestTimeoutSeconds
        if (seekTimeout.progress != timeout) {
            seekTimeout.progress = timeout
        }
        textTimeoutValue.text =
            getString(R.string.timeout_format_seconds, timeout)

        // Уведомления
        val prefs = settings.notificationPreferences

        if (switchNotificationsEnabled.isChecked != prefs.enabled) {
            switchNotificationsEnabled.isChecked = prefs.enabled
        }
        updateNotificationControlsEnabled(prefs.enabled)

        if (switchNotifyRestricted.isChecked != prefs.notifyOnRestricted) {
            switchNotifyRestricted.isChecked = prefs.notifyOnRestricted
        }
        if (switchNotifyRestored.isChecked != prefs.notifyOnRestored) {
            switchNotifyRestored.isChecked = prefs.notifyOnRestored
        }

        val notifInterval = prefs.minIntervalBetweenNotificationsMinutes
        if (seekNotificationInterval.progress != notifInterval) {
            seekNotificationInterval.progress = notifInterval
        }
        textNotificationIntervalValue.text =
            getString(R.string.interval_format_minutes, notifInterval)

        // Настройки порога ограничения
        val threshold = settings.restrictionThreshold
        val blackListCount = state.blackListCount
        val hasBlackListSites = blackListCount > 0

        // Блокируем настройки порога, если нет сайтов в чёрном списке
        radioGroupThresholdMode.isEnabled = hasBlackListSites
        radioThresholdPercentage.isEnabled = hasBlackListSites
        radioThresholdCount.isEnabled = hasBlackListSites
        seekThresholdPercentage.isEnabled = hasBlackListSites
        seekThresholdCount.isEnabled = hasBlackListSites

        // Режим порога - используем check() на RadioGroup вместо isChecked на отдельных кнопках
        val expectedCheckedId = when (threshold.mode) {
            RestrictionThresholdMode.PERCENTAGE -> R.id.radioThresholdPercentage
            RestrictionThresholdMode.COUNT -> R.id.radioThresholdCount
        }
        if (radioGroupThresholdMode.checkedRadioButtonId != expectedCheckedId) {
            radioGroupThresholdMode.check(expectedCheckedId)
        }

        // Видимость блоков в зависимости от режима
        when (threshold.mode) {
            RestrictionThresholdMode.PERCENTAGE -> {
                layoutThresholdPercentage.visibility = View.VISIBLE
                layoutThresholdCount.visibility = View.GONE
            }

            RestrictionThresholdMode.COUNT -> {
                layoutThresholdPercentage.visibility = View.GONE
                layoutThresholdCount.visibility = View.VISIBLE
            }
        }

        // Порог в процентах
        val percentage = threshold.percentageThreshold
        if (seekThresholdPercentage.progress != percentage) {
            seekThresholdPercentage.progress = percentage
        }
        textThresholdPercentageValue.text =
            getString(R.string.settings_threshold_percentage_format, percentage)

        // Порог по количеству
        seekThresholdCount.max = if (hasBlackListSites) blackListCount else 1

        val count = threshold.countThreshold.coerceAtMost(blackListCount.coerceAtLeast(1))
        if (seekThresholdCount.progress != count) {
            seekThresholdCount.progress = count
        }
        textThresholdCountValue.text = if (hasBlackListSites) {
            getString(R.string.settings_threshold_count_format, count)
        } else {
            getString(R.string.settings_threshold_no_sites)
        }
    }

    private fun updateNotificationControlsEnabled(enabled: Boolean) {
        switchNotifyRestricted.isEnabled = enabled
        switchNotifyRestored.isEnabled = enabled
        seekNotificationInterval.isEnabled = enabled
        textNotificationIntervalValue.isEnabled = enabled
    }
}

/**
 * Фабрика для [SettingsViewModel], собирающая зависимости без DI-фреймворков.
 */
class SettingsViewModelFactory(
    private val settingsRepository: SettingsRepository,
    private val siteListRepository: com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository,
    private val appContext: android.content.Context
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SettingsViewModel::class.java)) {
            return SettingsViewModel(settingsRepository, siteListRepository, appContext) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
    }
}
