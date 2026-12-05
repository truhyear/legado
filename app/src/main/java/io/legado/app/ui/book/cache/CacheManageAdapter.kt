package io.legado.app.ui.book.cache

import android.content.Context
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import io.legado.app.R
import io.legado.app.base.adapter.DiffRecyclerAdapter
import io.legado.app.base.adapter.ItemViewHolder
import io.legado.app.databinding.ItemCacheManageBookBinding
import io.legado.app.lib.theme.UiCorner
import io.legado.app.utils.gone
import io.legado.app.utils.visible

class CacheManageAdapter(
    context: Context,
    private val callback: Callback
) : DiffRecyclerAdapter<CacheBookItem, ItemCacheManageBookBinding>(context) {

    override val diffItemCallback: DiffUtil.ItemCallback<CacheBookItem> =
        object : DiffUtil.ItemCallback<CacheBookItem>() {
            override fun areItemsTheSame(oldItem: CacheBookItem, newItem: CacheBookItem): Boolean {
                return oldItem.groupKey == newItem.groupKey
            }

            override fun areContentsTheSame(oldItem: CacheBookItem, newItem: CacheBookItem): Boolean {
                return oldItem.book.name == newItem.book.name &&
                    oldItem.book.author == newItem.book.author &&
                    oldItem.book.latestChapterTitle == newItem.book.latestChapterTitle &&
                    oldItem.sourceKey == newItem.sourceKey &&
                    oldItem.sourceName == newItem.sourceName &&
                    oldItem.cachedCount == newItem.cachedCount &&
                    oldItem.totalChapterCount == newItem.totalChapterCount &&
                    oldItem.storageSizeBytes == newItem.storageSizeBytes &&
                    oldItem.storageSummary == newItem.storageSummary &&
                    oldItem.storageCalculated == newItem.storageCalculated &&
                    oldItem.mode == newItem.mode &&
                    oldItem.inBookshelf == newItem.inBookshelf &&
                    oldItem.sourceAvailable == newItem.sourceAvailable &&
                    oldItem.sourceVariants == newItem.sourceVariants
            }
        }

    override fun getViewBinding(parent: ViewGroup): ItemCacheManageBookBinding {
        return ItemCacheManageBookBinding.inflate(inflater, parent, false)
    }

    override fun convert(
        holder: ItemViewHolder,
        binding: ItemCacheManageBookBinding,
        item: CacheBookItem,
        payloads: MutableList<Any>
    ) = binding.run {
        val book = item.book
        root.background = UiCorner.rounded(
            ContextCompat.getColor(context, R.color.background_card),
            UiCorner.panelRadius(context)
        )
        btnSource.background = UiCorner.actionSelector(
            ContextCompat.getColor(context, R.color.background_menu),
            ContextCompat.getColor(context, R.color.background_card),
            UiCorner.actionRadius(context)
        )
        listOf(btnChapters, btnUpload, btnDelete, btnBookshelf).forEach {
            it.background = UiCorner.actionSelector(
                ContextCompat.getColor(context, R.color.background_card),
                ContextCompat.getColor(context, R.color.background_menu),
                UiCorner.actionRadius(context)
            )
        }
        ivCover.load(book, false)
        tvName.text = book.name
        btnSource.text = if (item.sourceAvailable) {
            item.sourceName
        } else {
            context.getString(R.string.cache_manage_source_deleted_chip, item.sourceName)
        }
        btnSource.isEnabled = item.sourceVariants.size > 1
        btnSource.alpha = if (item.sourceVariants.size > 1) 1f else 0.72f
        tvCache.text = context.getString(
            R.string.cache_manage_cached_count_with_size,
            item.cachedCount,
            item.totalChapterCount,
            item.formattedStorageSize()
        )
        tvCacheDetail.gone()
        btnBookshelf.setText(
            if (item.inBookshelf) R.string.cache_manage_use_cache
            else R.string.cache_manage_add_bookshelf
        )
        if (item.manifest != null) btnBookshelf.visible() else btnBookshelf.gone()
        val hasCache = item.cachedCount > 0
        btnUpload.isEnabled = hasCache
        btnDelete.isEnabled = hasCache
        btnUpload.alpha = if (hasCache) 1f else 0.45f
        btnDelete.alpha = if (hasCache) 1f else 0.45f
    }

    override fun registerListener(holder: ItemViewHolder, binding: ItemCacheManageBookBinding) {
        binding.root.setOnClickListener {
            getItem(holder.layoutPosition)?.let(callback::openChapters)
        }
        binding.btnChapters.setOnClickListener {
            getItem(holder.layoutPosition)?.let(callback::openChapters)
        }
        binding.btnUpload.setOnClickListener {
            getItem(holder.layoutPosition)?.let(callback::upload)
        }
        binding.btnBookshelf.setOnClickListener {
            getItem(holder.layoutPosition)?.let(callback::restoreToBookshelf)
        }
        binding.btnDelete.setOnClickListener {
            getItem(holder.layoutPosition)?.let(callback::deleteBookCache)
        }
        binding.btnSource.setOnClickListener {
            getItem(holder.layoutPosition)?.let(callback::selectSource)
        }
    }

    interface Callback {
        fun openChapters(item: CacheBookItem)
        fun upload(item: CacheBookItem)
        fun restoreToBookshelf(item: CacheBookItem)
        fun deleteBookCache(item: CacheBookItem)
        fun selectSource(item: CacheBookItem)
    }

    private fun CacheBookItem.formattedStorageSize(): String {
        if (!storageCalculated) {
            return context.getString(R.string.cache_manage_size_calculating)
        }
        val bytes = storageSizeBytes
        val mb = bytes.toDouble() / 1024.0 / 1024.0
        return if (mb >= 0.01) {
            String.format(java.util.Locale.getDefault(), "%.2f MB", mb)
        } else {
            String.format(java.util.Locale.getDefault(), "%.1f KB", bytes / 1024.0)
        }
    }
}
