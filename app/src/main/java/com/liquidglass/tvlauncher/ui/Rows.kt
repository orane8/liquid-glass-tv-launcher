package com.liquidglass.tvlauncher.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.liquidglass.tvlauncher.data.AppEntry
import com.liquidglass.tvlauncher.logic.CW_MAX_H
import com.liquidglass.tvlauncher.logic.CW_MAX_W
import com.liquidglass.tvlauncher.logic.CwItem
import com.liquidglass.tvlauncher.logic.GlassTheme
import com.liquidglass.tvlauncher.logic.POSTER_CARD_H_DP
import com.liquidglass.tvlauncher.logic.POSTER_CARD_W_DP
import com.liquidglass.tvlauncher.logic.POSTER_MAX_H
import com.liquidglass.tvlauncher.logic.POSTER_MAX_W
import com.liquidglass.tvlauncher.logic.TitleCard
import com.liquidglass.tvlauncher.logic.landscapeArtUrl
import com.liquidglass.tvlauncher.logic.posterUrl
import com.liquidglass.tvlauncher.logic.usableArtUri

class RowRecyclerView(context: android.content.Context) : RecyclerView(context) {
    var leaveUp: (() -> View?)? = null
    var leaveDown: (() -> View?)? = null
    var leaveLeft: (() -> View?)? = null

    init {
        isFocusable = false
        descendantFocusability = FOCUS_AFTER_DESCENDANTS
        overScrollMode = OVER_SCROLL_NEVER
        setHasFixedSize(true)
        itemAnimator = null
        setItemViewCacheSize(8)
        isNestedScrollingEnabled = false
    }

    override fun focusSearch(focused: View, direction: Int): View? {
        val pos = getChildAdapterPosition(focused)
        val count = adapter?.itemCount ?: 0
        val horizontal = (layoutManager as? LinearLayoutManager)?.orientation != LinearLayoutManager.VERTICAL
        if (!horizontal) {
            return when (direction) {
                FOCUS_UP -> when {
                    pos <= 0 -> leaveUp?.invoke() ?: focused
                    else -> findViewHolderForAdapterPosition(pos - 1)?.itemView ?: focused
                }
                FOCUS_DOWN -> when {
                    pos < 0 || pos >= count - 1 -> leaveDown?.invoke() ?: focused
                    else -> findViewHolderForAdapterPosition(pos + 1)?.itemView ?: focused
                }
                FOCUS_LEFT -> leaveLeft?.invoke() ?: focused
                FOCUS_RIGHT -> focused
                else -> focused
            }
        }
        return when (direction) {
            FOCUS_LEFT -> if (pos <= 0) focused else super.focusSearch(focused, direction) ?: focused
            FOCUS_RIGHT -> if (pos < 0 || pos >= count - 1) focused else super.focusSearch(focused, direction) ?: focused
            FOCUS_UP -> leaveUp?.invoke() ?: focused
            FOCUS_DOWN -> leaveDown?.invoke() ?: focused
            else -> super.focusSearch(focused, direction) ?: focused
        }
    }

    fun childFor(index: Int): View? {
        val count = adapter?.itemCount ?: return null
        if (count == 0) return null
        val clamped = index.coerceIn(0, count - 1)
        findViewHolderForAdapterPosition(clamped)?.itemView?.let { return it }
        scrollToPosition(clamped)
        return getChildAt(0)
    }
}

class GridRecyclerView(context: android.content.Context) : RecyclerView(context) {
    var leaveUp: (() -> View?)? = null

    init {
        isFocusable = false
        descendantFocusability = FOCUS_AFTER_DESCENDANTS
        overScrollMode = OVER_SCROLL_NEVER
        setHasFixedSize(true)
        itemAnimator = null
        setItemViewCacheSize(4)
    }

    override fun focusSearch(focused: View, direction: Int): View? {
        val pos = getChildAdapterPosition(focused)
        val span = (layoutManager as? androidx.recyclerview.widget.GridLayoutManager)?.spanCount ?: 5
        val count = adapter?.itemCount ?: 0
        if (direction == FOCUS_UP && pos in 0 until span) return leaveUp?.invoke() ?: focused
        if (direction == FOCUS_DOWN && pos >= 0 && pos + span >= count) return focused
        if (direction == FOCUS_LEFT && pos >= 0 && pos % span == 0) return focused
        if (direction == FOCUS_RIGHT && pos >= 0 && (pos % span == span - 1 || pos >= count - 1)) return focused
        return super.focusSearch(focused, direction) ?: focused
    }
}

class CwAdapter(
    private val cache: BitmapCache,
    private val onClick: (CwItem) -> Unit,
    private val onLong: (CwItem) -> Unit,
    private val onFocused: (CwItem) -> Unit,
) : RecyclerView.Adapter<CwAdapter.Holder>() {
    private val items = ArrayList<CwItem>()
    private var activeId: String? = null

    private companion object {
        const val PAYLOAD_CONTENT = "content"
    }

    init {
        setHasStableIds(true)
    }

    fun snapshot(): List<CwItem> = items.toList()

    fun itemAt(index: Int): CwItem? = items.getOrNull(index)

    fun submit(next: List<CwItem>) {
        val shown = next.take(4)
        val sameOrder = items.map { it.id } == shown.map { it.id }
        items.clear()
        items.addAll(shown)
        if (sameOrder && items.isNotEmpty()) notifyItemRangeChanged(0, items.size, PAYLOAD_CONTENT)
        else notifyDataSetChanged()
    }

    fun setActive(id: String?) {
        activeId = id
    }

    fun activeId(): String? = activeId

    override fun getItemId(position: Int): Long = items.getOrNull(position)?.id?.hashCode()?.toLong() ?: RecyclerView.NO_ID

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(78)).apply {
                bottomMargin = context.dp(8)
            }
            isFocusable = true
            isClickable = true
            isFocusableInTouchMode = true
            clipChildren = false
            setPadding(context.dp(8), context.dp(6), context.dp(8), context.dp(6))
            background = glassDrawable(0x66141A24, 0x33FFFFFF, context.dpf(16f))
        }
        val art = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(context.dp(112), context.dp(63))
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = GradientDrawable().apply {
                cornerRadius = context.dpf(10f)
                setColor(0xFF10141C.toInt())
            }
        }
        val image = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val bar = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(3), Gravity.BOTTOM)
            setBackgroundColor(Color.WHITE)
            pivotX = 0f
        }
        art.addView(image)
        art.addView(bar)
        val copy = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = context.dp(10)
            }
        }
        val title = TextView(context).apply {
            styleBody(13f, bold = true)
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val meta = TextView(context).apply {
            styleBody(11f, 0xB3FFFFFF.toInt())
            includeFontPadding = false
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        copy.addView(title)
        copy.addView(meta)
        root.addView(art)
        root.addView(copy)
        return Holder(root, image, title, meta, bar)
    }

    override fun onBindViewHolder(holder: Holder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty()) {
            bindCard(holder, position, reloadArt = false)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        bindCard(holder, position, reloadArt = true)
    }

    fun paintHighlights(row: RecyclerView) {
        for (index in 0 until row.childCount) {
            val child = row.getChildAt(index)
            val position = row.getChildAdapterPosition(child)
            val item = items.getOrNull(position) ?: continue
            paintHighlight(child, item.id == activeId)
        }
    }

    private fun bindCard(holder: Holder, position: Int, reloadArt: Boolean) {
        val item = items[position]
        val caption = cwCaption(item)
        holder.title.text = item.title
        holder.meta.text = caption.ifBlank { item.genreLine }
        holder.meta.visibility = View.VISIBLE
        paintHighlight(holder.root, item.id == activeId)
        if (item.progress > 0.01f) {
            holder.bar.visibility = View.VISIBLE
            holder.bar.scaleX = item.progress.coerceIn(0.04f, 1f)
        } else {
            holder.bar.visibility = View.GONE
        }
        if (reloadArt) {
            bindPhoto(
                cache,
                holder.image,
                "cw:${item.id}",
                landscapeArtUrl(item.backgroundUri, item.posterUri, item.imdbId ?: item.id),
                CW_MAX_W,
                CW_MAX_H,
                Bitmap.Config.RGB_565,
                exact = false,
            )
        }
        holder.root.tag = item.id
        holder.root.contentDescription = item.title
        holder.root.setOnClickListener {
            val current = itemAt(holder.bindingAdapterPosition) ?: return@setOnClickListener
            onClick(current)
        }
        holder.root.setOnLongClickListener {
            val current = itemAt(holder.bindingAdapterPosition) ?: return@setOnLongClickListener true
            onLong(current)
            true
        }
    }

    private fun paintHighlight(root: View, active: Boolean) {
        root.background = glassDrawable(
            if (active) 0x88303A4C.toInt() else 0x66141A24,
            if (active) 0xCCFFFFFF.toInt() else 0x33FFFFFF,
            root.context.dpf(16f),
            if (active) 2 else 1,
        )
    }

    override fun onViewRecycled(holder: Holder) {
        holder.image.tag = null
        holder.image.setImageDrawable(null)
    }

    inner class Holder(
        val root: LinearLayout,
        val image: ImageView,
        val title: TextView,
        val meta: TextView,
        val bar: View,
    ) : RecyclerView.ViewHolder(root) {
        init {
            root.id = View.generateViewId()
            root.tvFocus(12f, onFocused = {
                val position = bindingAdapterPosition
                itemAt(position)?.let(onFocused)
            }, strokeDp = 2f, scale = 1.04f)
        }
    }
}

private fun cwCaption(item: CwItem): String {
    val subtitle = item.subtitle.trim()
    val key = subtitle.lowercase()
    if (subtitle.isBlank()) return ""
    if (key == "launched" || key == "cinelive" || key == "opened in player") return ""
    if (subtitle.equals(item.source.trim(), ignoreCase = true)) return ""
    if (subtitle.equals(item.genreLine.trim(), ignoreCase = true)) return ""
    return subtitle
}

class TitleAdapter(
    private val cache: BitmapCache,
    private val onClick: (TitleCard) -> Unit,
    private val onFocused: (TitleCard) -> Unit,
) : RecyclerView.Adapter<TitleAdapter.Holder>() {
    private val items = ArrayList<TitleCard>()

    fun submit(next: List<TitleCard>) {
        items.clear()
        items.addAll(next)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val frame = FrameLayout(context).apply {
            layoutParams = RecyclerView.LayoutParams(context.dp(POSTER_CARD_W_DP), context.dp(POSTER_CARD_H_DP)).apply {
                marginEnd = context.dp(14)
            }
            isFocusable = true
            isClickable = true
            isFocusableInTouchMode = true
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpf(10f)
                setColor(0xFF10141C.toInt())
            }
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        }
        val image = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        frame.addView(image)
        return Holder(frame, image)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        bindPhoto(
            cache,
            holder.image,
            "poster:${item.id}",
            posterUrl(item.posterUri, item.imdbId ?: item.id),
            POSTER_MAX_W,
            POSTER_MAX_H,
            Bitmap.Config.ARGB_8888,
            exact = true,
        )
        holder.frame.tag = item
        holder.frame.contentDescription = item.name
        holder.frame.setOnClickListener { onClick(item) }
    }

    override fun onViewRecycled(holder: Holder) {
        holder.image.tag = null
        holder.image.setImageDrawable(null)
    }

    inner class Holder(val frame: FrameLayout, val image: ImageView) : RecyclerView.ViewHolder(frame) {
        init {
            frame.tvFocus(10f, Color.WHITE, onFocused = {
                (frame.tag as? TitleCard)?.let(onFocused)
            }, strokeDp = 3f, scale = 1.06f)
        }
    }
}

class DockAdapter(
    private val icons: (AppEntry, ImageView) -> Unit,
    private val onClick: (AppEntry) -> Unit,
    private val removeBadge: Boolean = false,
    private val showLabel: Boolean = false,
    private val onFocused: (AppEntry) -> Unit = {},
) : RecyclerView.Adapter<DockAdapter.Holder>() {
    private val items = ArrayList<AppEntry>()

    fun submit(next: List<AppEntry>) {
        items.clear()
        items.addAll(next)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val frame = FrameLayout(context).apply {
            layoutParams = RecyclerView.LayoutParams(
                if (showLabel) context.dp(64) else context.dp(44),
                if (showLabel) context.dp(68) else context.dp(44),
            ).apply {
                marginEnd = context.dp(if (showLabel) 8 else 10)
            }
            isFocusable = true
            isClickable = true
            isFocusableInTouchMode = true
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = context.dpf(12f)
                setColor(0xFF1A1E28.toInt())
            }
        }
        val iconSize = context.dp(44)
        val image = ImageView(context).apply {
            layoutParams = FrameLayout.LayoutParams(iconSize, iconSize, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val letter = TextView(context).apply {
            layoutParams = FrameLayout.LayoutParams(iconSize, iconSize, Gravity.TOP or Gravity.CENTER_HORIZONTAL)
            gravity = Gravity.CENTER
            styleBody(16f, bold = true)
        }
        frame.addView(letter)
        frame.addView(image)
        if (showLabel) {
            frame.background = null
            frame.clipToOutline = false
            val squircle = GradientDrawable().apply {
                cornerRadius = context.dpf(12f)
                setColor(0xFF1A1E28.toInt())
            }
            image.background = squircle
            image.clipToOutline = true
            letter.background = squircle
            frame.addView(TextView(context).apply {
                tag = "dock-label"
                gravity = Gravity.CENTER
                styleBody(10f, 0xE6FFFFFF.toInt())
                includeFontPadding = false
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
            })
        }
        if (removeBadge) {
            frame.clipChildren = false
            frame.clipToOutline = false
            frame.addView(TextView(context).apply {
                text = "−"
                gravity = Gravity.CENTER
                styleBody(10f, bold = true)
                background = glassDrawable(0xE612141A.toInt(), 0x66FFFFFF, context.dpf(8f))
                layoutParams = FrameLayout.LayoutParams(context.dp(16), context.dp(16), Gravity.TOP or Gravity.END)
            })
        }
        return Holder(frame, image, letter)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val app = items[position]
        holder.letter.text = app.label.take(1).uppercase()
        holder.frame.contentDescription = app.label
        (holder.frame.findViewWithTag("dock-label") as? TextView)?.text = app.label
        holder.image.tag = "icon:${app.packageName}"
        holder.frame.tag = app
        holder.frame.setOnClickListener { onClick(app) }
        icons(app, holder.image)
    }

    override fun onViewRecycled(holder: Holder) {
        holder.image.tag = null
        holder.image.setImageDrawable(null)
    }

    inner class Holder(val frame: FrameLayout, val image: ImageView, val letter: TextView) : RecyclerView.ViewHolder(frame) {
        init {
            frame.tvFocus(12f, Color.WHITE, onFocused = {
                (frame.tag as? AppEntry)?.let(onFocused)
            }, strokeDp = 2.5f, scale = 1.12f)
        }
    }
}

private fun bindPhoto(
    cache: BitmapCache,
    image: ImageView,
    posterKey: String?,
    posterUri: String? = null,
    maxW: Int = POSTER_MAX_W,
    maxH: Int = POSTER_MAX_H,
    config: Bitmap.Config = Bitmap.Config.ARGB_8888,
    exact: Boolean = true,
) {
    if (!posterUri.isNullOrBlank() && !posterKey.isNullOrBlank()) {
        image.tag = posterKey
        val poster = cache.get(posterKey)
        if (poster != null) {
            image.setImageBitmap(poster)
            return
        }
        image.setImageDrawable(null)
        cache.load(posterKey, image) { cache.fetchRemote(posterKey, posterUri, maxW, maxH, config, exact) }
        return
    }
    image.tag = null
    image.setImageDrawable(null)
}

class AppAdapter(
    private val theme: () -> GlassTheme,
    private val pinned: () -> Set<String>,
    private val icons: (AppEntry, ImageView) -> Unit,
    private val onClick: (AppEntry) -> Unit,
    private val onLong: (AppEntry) -> Unit,
) : RecyclerView.Adapter<AppAdapter.Holder>() {
    private val items = ArrayList<AppEntry>()

    fun submit(next: List<AppEntry>) {
        items.clear()
        items.addAll(next)
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val context = parent.context
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = RecyclerView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(128)).apply {
                val gap = context.dp(6)
                setMargins(gap, gap, gap, gap)
            }
            gravity = Gravity.CENTER_HORIZONTAL
            isFocusable = true
            isClickable = true
            isFocusableInTouchMode = true
        }
        val tile = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, context.dp(84))
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
        }
        val image = ImageView(context).apply {
            val size = context.dp(48)
            layoutParams = FrameLayout.LayoutParams(size, size, Gravity.CENTER)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        val star = TextView(context).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                setMargins(0, context.dp(4), context.dp(4), 0)
            }
            text = "✓"
            setPadding(context.dp(4), context.dp(1), context.dp(4), context.dp(1))
            styleBody(9f)
            background = glassDrawable(0xCC000000.toInt(), Color.TRANSPARENT, context.dpf(6f), 0)
        }
        tile.addView(image)
        tile.addView(star)
        val label = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = context.dp(4)
            }
            gravity = Gravity.CENTER
            styleBody(12f)
            maxLines = 1
        }
        root.addView(tile)
        root.addView(label)
        return Holder(root, tile, image, star, label)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val app = items[position]
        holder.label.text = app.label
        holder.star.visibility = if (app.packageName in pinned()) View.VISIBLE else View.GONE
        holder.tile.background = glassDrawable(themeFill(theme()), themeStroke(theme()), holder.tile.context.dpf(14f))
        holder.image.tag = "icon:${app.packageName}"
        holder.root.setOnClickListener { onClick(app) }
        holder.root.setOnLongClickListener { onLong(app); true }
        icons(app, holder.image)
    }

    override fun onViewRecycled(holder: Holder) {
        holder.image.tag = null
        holder.image.setImageDrawable(null)
    }

    class Holder(
        val root: LinearLayout,
        val tile: FrameLayout,
        val image: ImageView,
        val star: TextView,
        val label: TextView,
    ) : RecyclerView.ViewHolder(root) {
        init { root.tvFocus(16f) }
    }
}
