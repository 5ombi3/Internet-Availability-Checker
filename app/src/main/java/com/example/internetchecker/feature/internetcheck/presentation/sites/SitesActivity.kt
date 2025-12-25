package com.example.internetchecker.feature.internetcheck.presentation.sites

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.data.repository.SharedPreferencesSiteListRepository
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry
import com.example.internetchecker.feature.internetcheck.domain.repository.SiteListRepository
import com.example.internetchecker.feature.internetcheck.presentation.sites.adapter.SiteAdapter
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.progressindicator.LinearProgressIndicator
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Activity для управления белым и чёрным списками сайтов.
 *
 * Возможности:
 * - просмотр белого и чёрного списков;
 * - добавление сайта в белый/чёрный список;
 * - удаление сайта;
 * - включение/выключение сайта.
 *
 * Логика данных инкапсулирована в [SitesViewModel].
 */
class SitesActivity : ComponentActivity() {

    private val viewModel: SitesViewModel by viewModels {
        SitesViewModelFactory(
            SharedPreferencesSiteListRepository(
                applicationContext
            )
        )
    }

    private lateinit var recyclerWhite: RecyclerView
    private lateinit var recyclerBlack: RecyclerView
    private lateinit var textWhiteEmpty: TextView
    private lateinit var textBlackEmpty: TextView
    private lateinit var buttonAddWhite: MaterialButton
    private lateinit var buttonAddBlack: MaterialButton
    private lateinit var progressSaving: LinearProgressIndicator
    private lateinit var buttonResetToDefaults: View

    private lateinit var adapterWhite: SiteAdapter
    private lateinit var adapterBlack: SiteAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Разметку для экрана можно создать вручную в Android Studio.
        // Здесь предполагается layout activity_sites.xml.
        setContentView(R.layout.activity_sites)

        val toolbar: MaterialToolbar = findViewById(R.id.toolbarSites)
        toolbar.setNavigationOnClickListener { finish() }

        recyclerWhite = findViewById(R.id.recyclerWhite)
        recyclerBlack = findViewById(R.id.recyclerBlack)
        textWhiteEmpty = findViewById<TextView>(R.id.textWhiteEmpty)
        textBlackEmpty = findViewById<TextView>(R.id.textBlackEmpty)
        buttonAddWhite = findViewById(R.id.buttonAddWhite)
        buttonAddBlack = findViewById(R.id.buttonAddBlack)
        progressSaving = findViewById(R.id.progressSaving)
        buttonResetToDefaults = findViewById(R.id.buttonResetToDefaults)

        setupRecyclerViews()
        setupButtons()
        observeViewModel()
    }

    private fun setupRecyclerViews() {
        adapterWhite = SiteAdapter(
            onToggleEnabled = { site -> viewModel.toggleSiteEnabled(site.id) },
            onDelete = { site -> confirmDelete(site) },
            onEdit = { site -> showEditSiteDialog(site) }
        )

        adapterBlack = SiteAdapter(
            onToggleEnabled = { site -> viewModel.toggleSiteEnabled(site.id) },
            onDelete = { site -> confirmDelete(site) },
            onEdit = { site -> showEditSiteDialog(site) }
        )

        recyclerWhite.layoutManager = LinearLayoutManager(this)
        recyclerWhite.adapter = adapterWhite
        recyclerWhite.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL)
        )

        recyclerBlack.layoutManager = LinearLayoutManager(this)
        recyclerBlack.adapter = adapterBlack
        recyclerBlack.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL)
        )
    }

    private fun setupButtons() {
        buttonAddWhite.setOnClickListener {
            showAddSiteDialog(SiteType.WHITE)
        }
        buttonAddBlack.setOnClickListener {
            showAddSiteDialog(SiteType.BLACK)
        }

        buttonResetToDefaults.setOnClickListener {
            viewModel.resetToDefaults()
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collectLatest { state ->
                // Обновляем списки
                adapterWhite.submitList(state.whiteSites)
                adapterBlack.submitList(state.blackSites)

                // Пустые состояния
                textWhiteEmpty.visibility =
                    if (state.whiteSites.isEmpty()) View.VISIBLE else View.GONE
                textBlackEmpty.visibility =
                    if (state.blackSites.isEmpty()) View.VISIBLE else View.GONE

                // Индикатор сохранения (какой-либо CRUD идёт)
                progressSaving.visibility =
                    if (state.isSaving) View.VISIBLE else View.GONE

                // Ошибка
                state.errorMessage?.let { msg ->
                    Toast.makeText(this@SitesActivity, msg, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showAddSiteDialog(type: SiteType) {
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_add_site, null, false)
        val editUrl: EditText = dialogView.findViewById(R.id.editUrl)

        val titleRes = when (type) {
            SiteType.WHITE -> R.string.sites_add_white
            SiteType.BLACK -> R.string.sites_add_black
        }

        AlertDialog.Builder(this)
            .setTitle(titleRes)
            .setView(dialogView)
            .setNegativeButton(R.string.sites_cancel, null)
            .setPositiveButton(R.string.sites_add_button) { _, _ ->
                val url = editUrl.text.toString().trim()
                val error = validateUrl(url)
                if (error != null) {
                    Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.addSite(url, type)
                }
            }
            .show()
    }

    private fun showEditSiteDialog(site: SiteEntry) {
        val dialogView = LayoutInflater.from(this)
            .inflate(R.layout.dialog_add_site, null, false)
        val editUrl: EditText = dialogView.findViewById(R.id.editUrl)
        editUrl.setText(site.url)

        AlertDialog.Builder(this)
            .setTitle(R.string.sites_edit_title)
            .setView(dialogView)
            .setNegativeButton(R.string.sites_cancel, null)
            .setPositiveButton(R.string.sites_save) { _, _ ->
                val url = editUrl.text.toString().trim()
                val error = validateUrl(url)
                if (error != null) {
                    Toast.makeText(this, error, Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.updateSiteUrl(site.id, url)
                }
            }
            .show()
    }

    private fun confirmDelete(site: SiteEntry) {
        val typeLabelRes = when (site.type) {
            SiteType.WHITE -> R.string.sites_type_white
            SiteType.BLACK -> R.string.sites_type_black
        }

        val typeLabel = getString(typeLabelRes)
        val message = getString(R.string.sites_delete_message, site.url, typeLabel)

        AlertDialog.Builder(this)
            .setTitle(R.string.sites_delete_title)
            .setMessage(message)
            .setNegativeButton(R.string.sites_cancel, null)
            .setPositiveButton(R.string.sites_delete_confirm) { _, _ ->
                viewModel.removeSite(site.id)
            }
            .show()
    }

    private fun validateUrl(url: String): String? {
        if (url.isBlank()) {
            return getString(R.string.sites_add_url_error_empty)
        }
        if (!(url.startsWith("http://") || url.startsWith("https://"))) {
            return getString(R.string.sites_add_url_error_scheme)
        }
        return null
    }
}

/**
 * Фабрика для [SitesViewModel].
 *
 * Сейчас по умолчанию использует [SharedPreferencesSiteListRepository],
 * но при желании можно передать сюда любую другую реализацию
 * (например, поверх Room или собственного API).
 */
class SitesViewModelFactory(
    private val siteListRepository: SiteListRepository
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(SitesViewModel::class.java)) {
            return SitesViewModel(siteListRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: $modelClass")
    }
}
