package com.liquidglass.tvlauncher.logic

const val CHOICE_SELECTED_FILL = 0xFFFFFFFF.toInt()
const val CHOICE_SELECTED_TEXT = 0xFF0B1020.toInt()
const val CHOICE_IDLE_FILL = 0x1AFFFFFF
const val CHOICE_IDLE_TEXT = 0xFFFFFFFF.toInt()
const val CHOICE_FOCUS_STROKE = 0xFF67E8F9.toInt()
const val CHOICE_FOCUS_STROKE_DP = 2.5f
const val CHOICE_FOCUS_SCALE = 1.03f
const val HERO_PREVIEW_DEBOUNCE_MS = 180L

data class ChoiceStyle(
    val label: String,
    val fill: Int,
    val textColor: Int,
    val selected: Boolean,
)

fun choiceStyle(label: String, selected: Boolean): ChoiceStyle = ChoiceStyle(
    label = if (selected) "✓  $label" else label,
    fill = if (selected) CHOICE_SELECTED_FILL else CHOICE_IDLE_FILL,
    textColor = if (selected) CHOICE_SELECTED_TEXT else CHOICE_IDLE_TEXT,
    selected = selected,
)

fun choiceStyles(labels: List<String>, selected: Int): List<ChoiceStyle> =
    labels.mapIndexed { index, label -> choiceStyle(label, index == selected) }

fun persistedChoiceIndex(ids: List<String>, storedId: String?): Int {
    if (storedId.isNullOrBlank()) return 0
    val index = ids.indexOf(storedId)
    return if (index >= 0) index else 0
}

/** Debounced hero spotlight. Rapid focus changes collapse into one image load. */
class HeroPreview {
    var shownId: String? = null
        private set
    var loads: Int = 0
        private set
    private var pendingId: String? = null
    private var dueAt: Long = Long.MAX_VALUE

    fun focus(id: String, nowMs: Long) {
        if (pendingId == null && id == shownId) return
        pendingId = id
        dueAt = nowMs + HERO_PREVIEW_DEBOUNCE_MS
    }

    fun tick(nowMs: Long): Boolean {
        val pending = pendingId ?: return false
        if (nowMs < dueAt) return false
        if (pending != shownId) loads += 1
        shownId = pending
        pendingId = null
        return true
    }
}
