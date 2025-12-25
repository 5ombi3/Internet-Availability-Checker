package com.example.internetchecker.feature.internetcheck.presentation.lastcheck

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.recyclerview.widget.DividerItemDecoration
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.InternetStatus
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.data.repository.LastCheckRepository
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckResult
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteCheckStatus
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
class LastCheckActivity : ComponentActivity() {

    private lateinit var toolbar: MaterialToolbar
    private lateinit var textStatus: TextView
    private lateinit var textTimestamp: TextView
    private lateinit var textDuration: TextView
    private lateinit var textWhiteStats: TextView
    private lateinit var textBlackStats: TextView
    private lateinit var textEmpty: TextView
    private lateinit var recyclerWhiteSites: RecyclerView
    private lateinit var recyclerBlackSites: RecyclerView

    private lateinit var adapterWhite: LastCheckSitesAdapter
    private lateinit var adapterBlack: LastCheckSitesAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_last_check)

        bindViews()
        setupToolbar()
        setupRecycler()
        loadLastResult()
    }

    private fun bindViews() {
        toolbar = findViewById(R.id.toolbarLastCheck)
        textStatus = findViewById(R.id.textLastCheckStatus)
        textTimestamp = findViewById(R.id.textLastCheckTime)
        textDuration = findViewById(R.id.textLastCheckDuration)
        textWhiteStats = findViewById(R.id.textWhiteStats)
        textBlackStats = findViewById(R.id.textBlackStats)
        textEmpty = findViewById(R.id.textLastCheckEmpty)
        recyclerWhiteSites = findViewById(R.id.recyclerLastCheckWhite)
        recyclerBlackSites = findViewById(R.id.recyclerLastCheckBlack)
    }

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
            textDuration.text = ""
            textWhiteStats.text = ""
            textBlackStats.text = ""
            return
        }

        textEmpty.visibility = View.GONE
        recyclerWhiteSites.visibility = View.VISIBLE
        recyclerBlackSites.visibility = View.VISIBLE

        // Статус
        val statusText = when (result.status) {
            InternetStatus.ONLINE -> getString(R.string.status_online)
            InternetStatus.RESTRICTED -> getString(R.string.status_restricted)
            InternetStatus.OFFLINE -> getString(R.string.status_offline)
            InternetStatus.UNKNOWN -> getString(R.string.status_unknown)
        }
        textStatus.text = statusText

        // Время проверки
        val ts = java.text.SimpleDateFormat(
            "HH:mm:ss dd.MM.yyyy",
            java.util.Locale.getDefault()
        ).format(java.util.Date(result.timestampMillis))
        textTimestamp.text = getString(R.string.last_check_prefix, ts)

        // Длительность
        textDuration.text = getString(R.string.check_duration_ms, result.totalDurationMillis)

        // Агрегаты по белому/чёрному спискам
        val totalWhite = result.totalWhiteSitesChecked
        val reachableWhite = result.reachableWhiteSitesCount
        val totalBlack = result.totalBlackSitesChecked
        val reachableBlack = result.reachableBlackSitesCount

        textWhiteStats.text = "Белый список: проверено $totalWhite, доступно $reachableWhite"
        textBlackStats.text = "Чёрный список: проверено $totalBlack, доступно $reachableBlack"

        // Делим список сайтов на белый и чёрный
        val whiteSites = result.siteResults.filter { it.type == SiteType.WHITE }
        val blackSites = result.siteResults.filter { it.type == SiteType.BLACK }

        adapterWhite.submitList(whiteSites)
        adapterBlack.submitList(blackSites)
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
            textTime.text = "Время: ${item.durationMillis} мс"

            // HTTP-код ответа (если есть)
            textCode.text = item.httpCode?.let { "HTTP $it" } ?: ""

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
