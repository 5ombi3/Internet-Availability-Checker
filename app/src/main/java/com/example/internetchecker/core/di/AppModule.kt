package com.example.internetchecker.core.di

import android.content.Context
import com.example.internetchecker.feature.internetcheck.data.remote.HttpRemoteSiteChecker
import com.example.internetchecker.feature.internetcheck.data.repository.InternetCheckRepositoryImpl
import com.example.internetchecker.feature.internetcheck.data.repository.LastCheckRepository
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSettingsRepository
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.InternetCheckRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SettingsRepository
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository
import com.example.internetchecker.feature.internetcheck.domain.usecase.RunInternetCheckUseCase
import com.example.internetchecker.feature.notifications.LocalNotificationService

/**
 * Simple dependency injection module for managing app dependencies.
 * 
 * This provides a centralized way to create and manage dependencies
 * without requiring a full DI framework like Dagger or Hilt.
 */
object AppModule {
    
    private lateinit var applicationContext: Context
    
    /**
     * Initialize the module with application context.
     * Should be called once in Application.onCreate().
     */
    fun init(context: Context) {
        applicationContext = context.applicationContext
    }
    
    /**
     * Get the application context.
     */
    fun getApplicationContext(): Context = applicationContext
    
    // Repository instances
    val settingsRepository: SettingsRepository by lazy {
        SharedPreferencesSettingsRepository(applicationContext)
    }
    
    val siteListRepository: SiteListRepository by lazy {
        SharedPreferencesSiteListRepository(applicationContext)
    }
    
    val internetCheckRepository: InternetCheckRepository by lazy {
        InternetCheckRepositoryImpl(remoteSiteChecker)
    }
    
    val lastCheckRepository: LastCheckRepository by lazy {
        LastCheckRepository(applicationContext)
    }
    
    // Service instances
    val remoteSiteChecker by lazy {
        HttpRemoteSiteChecker()
    }
    
    val notificationService by lazy {
        LocalNotificationService()
    }
    
    // Use case instances
    val runInternetCheckUseCase by lazy {
        RunInternetCheckUseCase(
            internetCheckRepository = internetCheckRepository,
            siteListRepository = siteListRepository,
            settingsRepository = settingsRepository
        )
    }
}
