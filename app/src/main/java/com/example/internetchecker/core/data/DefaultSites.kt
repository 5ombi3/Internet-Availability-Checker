package com.example.internetchecker.core.data

import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry

/**
 * Centralized source of truth for default site lists.
 * 
 * This object contains the predefined white and black list sites
 * that are used when initializing repositories or resetting to defaults.
 */
object DefaultSites {
    
    /**
     * Returns the complete list of default sites (both white and black lists).
     */
    fun getAllDefaultSites(): List<SiteEntry> = listOf(
        // White list (local/Russian sites)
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
        
        // Black list (international sites - indicators of full internet)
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
    
    /**
     * Returns only the white list sites.
     */
    fun getWhiteListSites(): List<SiteEntry> = 
        getAllDefaultSites().filter { it.type == SiteType.WHITE }
    
    /**
     * Returns only the black list sites.
     */
    fun getBlackListSites(): List<SiteEntry> = 
        getAllDefaultSites().filter { it.type == SiteType.BLACK }
}
