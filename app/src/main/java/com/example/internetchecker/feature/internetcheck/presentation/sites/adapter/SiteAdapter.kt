package com.example.internetchecker.feature.internetcheck.presentation.sites.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.Switch
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.internetchecker.R
import com.example.internetchecker.core.enums.SiteType
import com.example.internetchecker.feature.internetcheck.domain.entity.SiteEntry

/**
 * Элемент списка для отображения сайта (белый/чёрный список).
 *
 * Поддерживает:
 * - отображение URL;
 * - отображение типа (белый/чёрный список);
 * - переключение enabled (Switch);
 * - удаление (иконка корзины);
 * - редактирование URL по нажатию на элемент.
 */
class SiteAdapter(
    private val onToggleEnabled: (SiteEntry) -> Unit,
    private val onDelete: (SiteEntry) -> Unit,
    private val onEdit: (SiteEntry) -> Unit
) : ListAdapter<SiteEntry, SiteAdapter.SiteViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SiteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_site_entry, parent, false)
        return SiteViewHolder(view, onToggleEnabled, onDelete, onEdit)
    }

    override fun onBindViewHolder(holder: SiteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class SiteViewHolder(
        itemView: View,
        private val onToggleEnabled: (SiteEntry) -> Unit,
        private val onDelete: (SiteEntry) -> Unit,
        private val onEdit: (SiteEntry) -> Unit
    ) : RecyclerView.ViewHolder(itemView) {

        private val switchEnabled: Switch = itemView.findViewById(R.id.switchEnabled)
        private val textUrl: TextView = itemView.findViewById(R.id.textUrl)
        private val textType: TextView = itemView.findViewById(R.id.textType)
        private val buttonDelete: ImageButton = itemView.findViewById(R.id.buttonDelete)

        private var currentSite: SiteEntry? = null
        private var isBinding = false

        init {
            switchEnabled.setOnCheckedChangeListener { _, _ ->
                if (isBinding) return@setOnCheckedChangeListener
                currentSite?.let { onToggleEnabled(it) }
            }

            buttonDelete.setOnClickListener {
                currentSite?.let { onDelete(it) }
            }

            itemView.setOnClickListener {
                currentSite?.let { onEdit(it) }
            }
        }

        fun bind(site: SiteEntry) {
            currentSite = site
            isBinding = true

            textUrl.text = site.url
            textType.text = when (site.type) {
                SiteType.WHITE -> itemView.context.getString(R.string.sites_type_white)
                SiteType.BLACK -> itemView.context.getString(R.string.sites_type_black)
            }

            switchEnabled.isChecked = site.enabled

            textUrl.paint.isStrikeThruText = !site.enabled

            isBinding = false
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<SiteEntry>() {
        override fun areItemsTheSame(oldItem: SiteEntry, newItem: SiteEntry): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: SiteEntry, newItem: SiteEntry): Boolean {
            return oldItem == newItem
        }
    }
}
