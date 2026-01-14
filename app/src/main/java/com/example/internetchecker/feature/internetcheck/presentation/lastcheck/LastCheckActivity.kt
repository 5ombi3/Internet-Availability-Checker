package com.example.internetchecker.feature.internetcheck.presentation.lastcheck

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.example.internetchecker.feature.internetcheck.presentation.common.BaseActivity
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckStatus
import com.example.internetchecker.feature.internetcheck.data.repository.LastCheckRepository
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckResult
import com.google.android.material.appbar.MaterialToolbar

/**
 * Экран отображения результата последней проверки интернета.
 *
 * Показывает:
 * - итоговый статус;
 * - время проверки;
 * - длительность проверки;
 * - агрегаты по белому/чёрному спискам;
 * - списки всех проверенных сайтов (белый/чёрный) с временем запроса и HTTP-кодом.
 */
class LastCheckActivity : BaseActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var cardLastCheckSummary: com.google.android.material.card.MaterialCardView
    private lateinit var textStatus: TextView
    private lateinit var textTimestamp: TextView
    private lateinit var chipLastWhite: TextView
    private lateinit var chipLastBlack: TextView
    private lateinit var textEmpty: TextView
    private lateinit var textHeaderWhite: TextView
    private lateinit var textHeaderBlack: TextView
    private lateinit var recyclerWhiteSites: RecyclerView
    private lateinit var recyclerBlackSites: RecyclerView
    private lateinit var textListWhiteDump: TextView
    private lateinit var textListBlackDump: TextView
    private lateinit var textWhiteEmpty: TextView
    private lateinit var textBlackEmpty: TextView
    private lateinit var buttonDownload: LinearLayout

    private lateinit var adapterWhite: LastCheckSitesAdapter
    private lateinit var adapterBlack: LastCheckSitesAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_last_check)

        bindViews()
        setupToolbar()
        setupRecycler()
        loadLastResult()
        initBottomNavigation(R.id.navigation_home)
    }

    private fun bindViews() {
        toolbar = findViewById(R.id.toolbarLastCheck)
        cardLastCheckSummary = findViewById(R.id.cardLastCheckSummary)
        textStatus = findViewById(R.id.textLastCheckStatus)
        textTimestamp = findViewById(R.id.textLastCheckTime)
        chipLastWhite = findViewById(R.id.chipLastWhite)
        chipLastBlack = findViewById(R.id.chipLastBlack)
        textEmpty = findViewById(R.id.textLastCheckEmpty)
        textHeaderWhite = findViewById(R.id.textHeaderWhite)
        textHeaderBlack = findViewById(R.id.textHeaderBlack)
        recyclerWhiteSites = findViewById(R.id.recyclerLastCheckWhite)
        recyclerBlackSites = findViewById(R.id.recyclerLastCheckBlack)
        textListWhiteDump = findViewById(R.id.textListWhiteDump)
        textListBlackDump = findViewById(R.id.textListBlackDump)
        textWhiteEmpty = findViewById(R.id.textWhiteEmpty)
        textBlackEmpty = findViewById(R.id.textBlackEmpty)
        buttonDownload = findViewById(R.id.buttonDownload)
    }

    // bottom navigation handled by BaseActivity

    private fun setupToolbar() {
        toolbar.setNavigationOnClickListener { finish() }
        toolbar.title = getString(R.string.last_check)
    }

    private fun setupRecycler() {
        adapterWhite = LastCheckSitesAdapter()
        adapterBlack = LastCheckSitesAdapter()

        recyclerWhiteSites.layoutManager = LinearLayoutManager(this)
        recyclerWhiteSites.adapter = adapterWhite
        recyclerWhiteSites.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL)
        )

        recyclerBlackSites.layoutManager = LinearLayoutManager(this)
        recyclerBlackSites.adapter = adapterBlack
        recyclerBlackSites.addItemDecoration(
            DividerItemDecoration(this, DividerItemDecoration.VERTICAL)
        )
        
        buttonDownload.setOnClickListener { 
        downloadStatistics()
    }
    }

    private fun downloadStatistics() {
        val repo = LastCheckRepository(applicationContext)
        val result = repo.loadLastResult()
        
        if (result == null || result.siteResults.isEmpty()) {
            Toast.makeText(this, "Нет данных для скачивания", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Создаем текстовый контент
        val content = buildString {
            appendLine("=== СТАТИСТИКА ПРОВЕРКИ ИНТЕРНЕТА ===")
            appendLine()
            appendLine("Время проверки: ${java.text.SimpleDateFormat(
                "HH:mm:ss dd.MM.yyyy", 
                java.util.Locale.getDefault()
            ).format(java.util.Date(result.timestampMillis))}")
            appendLine("Длительность: ${result.totalDurationMillis} мс")
            appendLine()
            
            // Общая статистика
            val totalWhite = result.totalWhiteSitesChecked
            val reachableWhite = result.reachableWhiteSitesCount
            val totalBlack = result.totalBlackSitesChecked
            val reachableBlack = result.reachableBlackSitesCount
            
            appendLine("=== ОБЩАЯ СТАТИСТИКА ===")
            appendLine("Белый список: проверено $totalWhite, доступно $reachableWhite")
            appendLine("Чёрный список: проверено $totalBlack, доступно $reachableBlack")
            appendLine()
            
            // Детальная информация по сайтам
            appendLine("=== ДЕТАЛЬНАЯ ИНФОРМАЦИЯ ПО САЙТАМ ===")
            appendLine()
            
            // Белый список
            appendLine("--- БЕЛЫЙ СПИСОК ---")
            val whiteSites = result.siteResults.filter { it.type == SiteType.WHITE }
            whiteSites.forEach { site ->
                appendLine("Сайт: ${site.url}")
                appendLine("Статус: ${if (site.status == SiteCheckStatus.OK) "Доступен" else "Недоступен"}")
                appendLine("Время ответа: ${site.durationMillis} мс")
                appendLine("HTTP код: ${site.httpCode ?: "N/A"}")
                appendLine()
            }
            
            // Чёрный список
            appendLine("--- ЧЁРНЫЙ СПИСОК ---")
            val blackSites = result.siteResults.filter { it.type == SiteType.BLACK }
            blackSites.forEach { site ->
                appendLine("Сайт: ${site.url}")
                appendLine("Статус: ${if (site.status == SiteCheckStatus.OK) "Доступен" else "Недоступен"}")
                appendLine("Время ответа: ${site.durationMillis} мс")
                appendLine("HTTP код: ${site.httpCode ?: "N/A"}")
                appendLine()
            }
        }
        
        // Создаем файл и запускаем скачивание
        try {
            val fileName = "internet_check_${java.text.SimpleDateFormat(
                "yyyyMMdd_HHmmss", 
                java.util.Locale.getDefault()
            ).format(java.util.Date())}.txt"
            
            // Создаем временный файл
            val file = java.io.File(getExternalFilesDir(null), fileName)
            file.writeText(content, charset("UTF-8"))
            
            // Создаем Intent для скачивания
            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri.fromFile(file))
                putExtra(android.content.Intent.EXTRA_SUBJECT, "Статистика проверки интернета")
                putExtra(android.content.Intent.EXTRA_TEXT, "Статистика проверки интернета от ${java.text.SimpleDateFormat(
                    "HH:mm:ss dd.MM.yyyy", 
                    java.util.Locale.getDefault()
                ).format(java.util.Date(result.timestampMillis))}")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            
            startActivity(android.content.Intent.createChooser(intent, "Сохранить статистику"))
            
        } catch (e: Exception) {
            Toast.makeText(this, "Ошибка при создании файла: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadLastResult() {
        val repo = LastCheckRepository(applicationContext)
        val result = repo.loadLastResult()

        if (result == null || result.siteResults.isEmpty()) {
            textEmpty.visibility = View.VISIBLE
            recyclerWhiteSites.visibility = View.GONE
            recyclerBlackSites.visibility = View.GONE

            textStatus.text = getString(R.string.status_unknown)
            textTimestamp.text = getString(R.string.last_check_never)
            chipLastWhite.text = ""
            chipLastBlack.text = ""
            return
        }

        textEmpty.visibility = View.GONE

        // Делим список сайтов на белый и чёрный
        val whiteSites = result.siteResults.filter { it.type == SiteType.WHITE }
        val blackSites = result.siteResults.filter { it.type == SiteType.BLACK }
        
        // Always show recycler views and empty states
        recyclerWhiteSites.visibility = View.VISIBLE
        recyclerBlackSites.visibility = View.VISIBLE
        
        textWhiteEmpty.visibility = if (whiteSites.isEmpty()) View.VISIBLE else View.GONE
        textBlackEmpty.visibility = if (blackSites.isEmpty()) View.VISIBLE else View.GONE

        // Статус
        val statusText = when (result.status) {
            InternetStatus.ONLINE -> getString(R.string.status_online)
            InternetStatus.RESTRICTED -> getString(R.string.status_restricted)
            InternetStatus.OFFLINE -> getString(R.string.status_offline)
            InternetStatus.UNKNOWN -> getString(R.string.status_unknown)
        }
        textStatus.text = statusText
        
        // Устанавливаем градиентный фон в зависимости от статуса
        val backgroundRes = when (result.status) {
            InternetStatus.ONLINE -> R.drawable.bg_widget_gradient_online
            InternetStatus.RESTRICTED -> R.drawable.bg_widget_gradient_restricted
            InternetStatus.OFFLINE -> R.drawable.bg_widget_gradient_offline
            InternetStatus.UNKNOWN -> R.drawable.bg_widget_gradient_unknown
        }
        cardLastCheckSummary.setBackgroundResource(backgroundRes)

        // Время проверки
        val ts = java.text.SimpleDateFormat(
            "HH:mm:ss dd.MM.yyyy",
            java.util.Locale.getDefault()
        ).format(java.util.Date(result.timestampMillis))
        textTimestamp.text = getString(R.string.last_check_prefix, ts)

        // Агрегаты по белому/чёрному спискам
        val totalWhite = result.totalWhiteSitesChecked
        val reachableWhite = result.reachableWhiteSitesCount
        val totalBlack = result.totalBlackSitesChecked
        val reachableBlack = result.reachableBlackSitesCount

        chipLastWhite.text = getString(R.string.white_list_summary, totalWhite, reachableWhite)
        chipLastBlack.text = getString(R.string.black_list_summary, totalBlack, reachableBlack)

        adapterWhite.submitList(whiteSites)
        adapterBlack.submitList(blackSites)

        // Fallback textual dumps: show only when the corresponding list is empty
        if (whiteSites.isNotEmpty()) {
            textListWhiteDump.visibility = View.GONE
        } else {
            val dump = whiteSites.joinToString(separator = "\n") { s ->
                val status = when (s.status) {
                    SiteCheckStatus.OK -> "OK"
                    SiteCheckStatus.NEGATIVE -> "FAILED"
                    SiteCheckStatus.TIMEOUT -> "TIMEOUT"
                }
                "${s.url} — ${s.durationMillis} ms — $status"
            }
            textListWhiteDump.text = dump
            textListWhiteDump.visibility = View.VISIBLE
        }

        if (blackSites.isNotEmpty()) {
            textListBlackDump.visibility = View.GONE
        } else {
            val dump = blackSites.joinToString(separator = "\n") { s ->
                val status = when (s.status) {
                    SiteCheckStatus.OK -> "OK"
                    SiteCheckStatus.NEGATIVE -> "FAILED"
                    SiteCheckStatus.TIMEOUT -> "TIMEOUT"
                }
                "${s.url} — ${s.durationMillis} ms — $status"
            }
            textListBlackDump.text = dump
            textListBlackDump.visibility = View.VISIBLE
        }
    }
}

/**
 * Адаптер для списка результатов проверки сайтов в LastCheckActivity.
 *
 * Переиспользуется отдельно для белого и чёрного списков.
 */
private class LastCheckSitesAdapter :
    RecyclerView.Adapter<LastCheckSitesAdapter.ViewHolder>() {

    private val items = mutableListOf<SiteCheckResult>()

    fun submitList(newItems: List<SiteCheckResult>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
        val view = android.view.LayoutInflater.from(parent.context)
            .inflate(R.layout.item_last_check_site, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(items[position])
    }

    override fun getItemCount(): Int = items.size

    class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

        private val textUrl: TextView = itemView.findViewById(R.id.textSiteUrl)
        private val textTime: TextView = itemView.findViewById(R.id.textSiteTime)
        private val textCode: TextView = itemView.findViewById(R.id.textSiteCode)
        private val textResult: TextView = itemView.findViewById(R.id.textSiteResult)

        fun bind(item: SiteCheckResult) {
            textUrl.text = item.url

            // Время выполнения запроса
            textTime.text = itemView.context.getString(R.string.request_time_ms, item.durationMillis)

            // HTTP-код ответа (если есть)
            textCode.text = item.httpCode?.let { itemView.context.getString(R.string.http_code, it) } ?: ""

            // Устанавливаем текст и цвет в зависимости от статуса
            val (resultText, textColor) = when (item.status) {
                SiteCheckStatus.OK -> {
                    val statusDetails = if (item.httpCode != null) {
                        "✓ Доступен (HTTP ${item.httpCode})"
                    } else {
                        "✓ Доступен"
                    }
                    statusDetails to android.graphics.Color.rgb(0, 128, 0) // Зеленый
                }

                SiteCheckStatus.NEGATIVE -> {
                    val statusDetails = if (item.httpCode != null) {
                        "✗ Недоступен (HTTP ${item.httpCode})"
                    } else {
                        "✗ Недоступен"
                    }
                    statusDetails to android.graphics.Color.rgb(204, 0, 0) // Красный
                }

                SiteCheckStatus.TIMEOUT -> {
                    "⏱ Таймаут (превышено время ожидания)" to android.graphics.Color.rgb(255, 140, 0) // Оранжевый
                }
            }

            textResult.text = resultText
            textResult.setTextColor(textColor)

            // Цветовая индикация HTTP кода
            item.httpCode?.let { code ->
                val codeColor = when (code) {
                    in 200..299 -> android.graphics.Color.rgb(0, 128, 0) // 2xx - зеленый
                    in 300..399 -> android.graphics.Color.rgb(0, 100, 200) // 3xx - синий
                    in 400..499 -> android.graphics.Color.rgb(255, 140, 0) // 4xx - оранжевый
                    in 500..599 -> android.graphics.Color.rgb(204, 0, 0) // 5xx - красный
                    else -> android.graphics.Color.rgb(128, 128, 128) // другое - серый
                }
                textCode.setTextColor(codeColor)
            }
        }
    }
}
