package com.example.internetchecker.feature.internetcheck.presentation.sites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * UI-состояние экрана управления списками сайтов (белый/чёрный список).
 */
data class SiteListUiState(
    val whiteSites: List<SiteEntry> = emptyList(),
    val blackSites: List<SiteEntry> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null
)

/**
 * ViewModel, управляющая белым и чёрным списками сайтов.
 *
 * Функциональность:
 * - первоначальная загрузка списков из [SiteListRepository];
 * - добавление сайта;
 * - удаление сайта;
 * - переключение enabled;
 * - обновление URL.
 */
class SitesViewModel(
    private val siteListRepository: SiteListRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SiteListUiState(isLoading = true))
    val uiState: StateFlow<SiteListUiState> = _uiState

    init {
        loadSites()
    }

    /**
     * Загрузить текущие списки сайтов из репозитория.
     */
    fun loadSites() {
        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val white = siteListRepository.getWhiteList()
                val black = siteListRepository.getBlackList()

                _uiState.update {
                    it.copy(
                        whiteSites = white,
                        blackSites = black,
                        isLoading = false,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = "Ошибка загрузки списков сайтов: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Добавить новый сайт в указанный список.
     *
     * @param url  полный URL сайта (ожидается, что уже провалидирован).
     * @param type белый или чёрный список.
     */
    fun addSite(url: String, type: SiteType) {
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val id = generateId(url, type)
                val newSite = SiteEntry(
                    id = id,
                    url = url,
                    enabled = true,
                    type = type
                )

                siteListRepository.addSite(newSite)

                _uiState.update { current ->
                    when (type) {
                        SiteType.WHITE -> current.copy(
                            whiteSites = current.whiteSites + newSite,
                            isSaving = false
                        )

                        SiteType.BLACK -> current.copy(
                            blackSites = current.blackSites + newSite,
                            isSaving = false
                        )
                    }
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Ошибка добавления сайта: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Удалить сайт по его идентификатору.
     */
    fun removeSite(id: String) {
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                siteListRepository.removeSite(id)

                _uiState.update { current ->
                    current.copy(
                        whiteSites = current.whiteSites.filterNot { it.id == id },
                        blackSites = current.blackSites.filterNot { it.id == id },
                        isSaving = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Ошибка удаления сайта: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Переключить флаг enabled у сайта.
     */
    fun toggleSiteEnabled(id: String) {
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val currentSite = findSiteById(id)
                if (currentSite == null) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = "Сайт не найден"
                        )
                    }
                    return@launch
                }

                val updated = currentSite.copy(enabled = !currentSite.enabled)
                siteListRepository.updateSite(updated)

                _uiState.update { current ->
                    current.updateSiteInLists(updated).copy(isSaving = false)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Ошибка обновления сайта: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Обновить URL сайта по его идентификатору.
     */
    fun updateSiteUrl(id: String, newUrl: String) {
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val currentSite = findSiteById(id)
                if (currentSite == null) {
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = "Сайт не найден"
                        )
                    }
                    return@launch
                }

                val updated = currentSite.copy(url = newUrl)
                siteListRepository.updateSite(updated)

                _uiState.update { current ->
                    current.updateSiteInLists(updated).copy(isSaving = false)
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Ошибка обновления URL сайта: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Найти сайт по id среди текущих списков в состоянии.
     */
    private fun findSiteById(id: String): SiteEntry? {
        val state = _uiState.value
        return state.whiteSites.firstOrNull { it.id == id }
            ?: state.blackSites.firstOrNull { it.id == id }
    }

    /**
     * Сбросить белый и чёрный списки к значениям по умолчанию.
     *
     * Предполагается, что конкретная реализация [SiteListRepository]
     * (например, SharedPreferencesSiteListRepository) поддерживает
     * метод resetToDefaults().
     */
    fun resetToDefaults() {
        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                // Пытаемся вызвать resetToDefaults() через приведение типа.
                val resettable = siteListRepository as? Any
                if (resettable is com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository) {
                    resettable.resetToDefaults()
                }

                // После сброса перечитываем списки из репозитория.
                val white = siteListRepository.getWhiteList()
                val black = siteListRepository.getBlackList()

                _uiState.update {
                    it.copy(
                        whiteSites = white,
                        blackSites = black,
                        isSaving = false,
                        errorMessage = null
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Ошибка сброса списков: ${e.message ?: e::class.java.simpleName}"
                    )
                }
            }
        }
    }

    /**
     * Простейший генератор id на основе URL и типа списка.
     *
     * Для MVP этого достаточно. В будущем можно перейти на UUID.
     */
    private fun generateId(url: String, type: SiteType): String {
        val prefix = when (type) {
            SiteType.WHITE -> "white_"
            SiteType.BLACK -> "black_"
        }
        val normalized = url
            .lowercase()
            .replace(Regex("[^a-z0-9]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return prefix + normalized
    }
}

/**
 * Вспомогательная функция для обновления сайта в текущем состоянии.
 */
private fun SiteListUiState.updateSiteInLists(updated: SiteEntry): SiteListUiState {
    return when (updated.type) {
        SiteType.WHITE -> copy(
            whiteSites = whiteSites.map { if (it.id == updated.id) updated else it }
        )

        SiteType.BLACK -> copy(
            blackSites = blackSites.map { if (it.id == updated.id) updated else it }
        )
    }
}
