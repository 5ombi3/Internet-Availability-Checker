package com.example.internetchecker.feature.internetcheck.presentation.common

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.internetchecker.R
import com.google.android.material.bottomnavigation.BottomNavigationView

open class BaseActivity : AppCompatActivity() {

    protected fun initBottomNavigation(selectedItemId: Int) {
        try {
            val bottomNav = findViewById<BottomNavigationView?>(R.id.bottomNavigation)
            bottomNav?.setOnItemSelectedListener { item ->
                when (item.itemId) {
                    R.id.navigation_home -> {
                        if (selectedItemId != R.id.navigation_home) {
                            startActivity(
                                Intent(
                                    this,
                                    com.example.internetchecker.feature.internetcheck.presentation.main.MainActivity::class.java
                                )
                            )
                            finish()
                        }
                        true
                    }
                    R.id.navigation_settings -> {
                        if (selectedItemId != R.id.navigation_settings) {
                            startActivity(
                                Intent(
                                    this,
                                    com.example.internetchecker.feature.internetcheck.presentation.settings.SettingsActivity::class.java
                                )
                            )
                            finish()
                        }
                        true
                    }
                    else -> false
                }
            }
            // set selected programmatically (safe)
            bottomNav?.selectedItemId = selectedItemId
        } catch (e: Exception) {
            // ignore if bottom nav not present or any runtime issue
        }
    }
}
