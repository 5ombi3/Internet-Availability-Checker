package com.example.internetchecker.feature.internetcheck.data.repository

import com.example.internetchecker.core.data.DefaultSites
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.InternetCheckSettings
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository

/**
 * Простая in-memory реализация [SettingsRepository].
 *
 * Подходит для раннего этапа разработки / отладки. Настройки
 * хранятся только в оперативной памяти и не переживают перезапуск
 * приложения.
 *
 * Позже её можно заменить на реализацию поверх SharedPreferences
 * или DataStore, не меняя интерфейс [SettingsRepository].
 */
class InMemorySettingsRepository : SettingsRepository {

    private var settings: InternetCheckSettings = InternetCheckSettings.default()

    override suspend fun loadSettings(): InternetCheckSettings = settings

    override suspend fun saveSettings(settings: InternetCheckSettings) {
        this.settings = settings
    }
}

/**
 * Простая in-memory реализация [SiteListRepository].
 *
 * Содержит предустановленные белый и чёрный списки сайтов и
 * поддерживает базовый CRUD:
 * - добавление сайта;
 * - удаление сайта;
 * - обновление сайта (URL, enabled, type).
 *
 * Данные живут только в памяти процесса и не сохраняются
 * между перезапусками приложения.
 */
class InMemorySiteListRepository : SiteListRepository {

    private val sites = DefaultSites.getAllDefaultSites().toMutableList()

    override suspend fun getWhiteList(): List<SiteEntry> =
        sites.filter { it.type == SiteType.WHITE }

    override suspend fun getBlackList(): List<SiteEntry> =
        sites.filter { it.type == SiteType.BLACK }

    override suspend fun addSite(site: SiteEntry) {
        sites.add(site)
    }

    override suspend fun removeSite(id: String) {
        sites.removeAll { it.id == id }
    }

    override suspend fun updateSite(site: SiteEntry) {
        val index = sites.indexOfFirst { it.id == site.id }
        if (index != -1) {
            sites[index] = site
        }
    }
}
