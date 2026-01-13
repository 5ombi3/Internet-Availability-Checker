package com.example.internetchecker.feature.internetcheck.data.repository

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

    private val sites = mutableListOf(
        // Белый список (российские/локальные ресурсы, по которым считаем "локальный" интернет)
        SiteEntry(
            id = "white_vk",
            url = "https://vk.com",
            enabled = true,
            type = SiteType.WHITE
        ),
        SiteEntry(
            id = "white_dzen",
            url = "https://dzen.ru",
            enabled = true,
            type = SiteType.WHITE
        ),
        SiteEntry(
            id = "white_mail_ru",
            url = "https://mail.ru",
            enabled = true,
            type = SiteType.WHITE
        ),
        SiteEntry(
            id = "white_rutube",
            url = "https://rutube.ru",
            enabled = true,
            type = SiteType.WHITE
        ),

        // Чёрный список (международные сайты — индикаторы полноценного интернета)
        SiteEntry(
            id = "black_google",
            url = "https://www.google.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_wikipedia",
            url = "https://www.wikipedia.org",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_github",
            url = "https://github.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_youtube",
            url = "https://www.youtube.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_cloudflare",
            url = "https://www.cloudflare.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_apple",
            url = "https://www.apple.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_microsoft",
            url = "https://www.microsoft.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_reddit",
            url = "https://www.reddit.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_amazon",
            url = "https://www.amazon.com",
            enabled = true,
            type = SiteType.BLACK
        ),
        SiteEntry(
            id = "black_bbc",
            url = "https://www.bbc.com",
            enabled = true,
            type = SiteType.BLACK
        )
    )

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
