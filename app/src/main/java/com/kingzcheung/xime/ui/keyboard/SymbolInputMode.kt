package com.kingzcheung.xime.ui.keyboard

import com.kingzcheung.xime.keyboard.GestureAction

enum class SymbolInputMode(val label: String) {
    // Keep the stored enum name compatible with existing preferences.
    SWIPE_UP("滑动输入"), LONG_PRESS("长按输入")
}

/** Existing up/down configuration remains the top/bottom slot, including custom values.
 * Apply after long-press adaptation so its disabled top-slot gesture follows the same direction.
 * Corner-symbol keys and clear/undo follow this setting; kana flick gestures keep their contracts.
 */
internal fun KeyGestureActions.withSymbolSwipeDirection(reverse: Boolean): KeyGestureActions =
    if (reverse) this else copy(
        upText = downText, downText = upText,
        onUp = onDown, onDown = onUp,
        upPreviewText = downPreviewText, downPreviewText = upPreviewText,
        upPreviewFromTop = downPreviewFromTop, downPreviewFromTop = upPreviewFromTop,
        blockUpSwipe = blockDownSwipe, blockDownSwipe = blockUpSwipe,
    )

/** Function keys opt in explicitly; repeat, tap and horizontal editing actions stay unchanged. */
internal fun RepeatingKeyActions.withSymbolSwipeDirection(reverse: Boolean): RepeatingKeyActions =
    if (reverse) this else copy(
        onUp = onDown, onDown = onUp,
        upLabel = downLabel?.replaceFirst("下滑", "上滑"),
        downLabel = upLabel?.replaceFirst("上滑", "下滑"),
        swappedVertical = !swappedVertical,
    )

/** Only literal input opts in; editing commands and dedicated function keys keep their gestures. */
internal fun symbolInputValue(value: String?, action: GestureAction?): String? =
    value?.takeIf { it.isNotBlank() && (action == null || action == GestureAction.COMMIT) }

/** 「长按输入」的默认时长；设置项 [KeyboardInputPreferences.symbolLongPressSeconds] 的默认值（用户 11-15 定 0.5 秒，原来 0.3 秒）。 */
internal const val DEFAULT_SYMBOL_LONG_PRESS_MS = 500L

/**
 * 「长按输入」（关闭角标滑动）：
 * - 只有 1 个角标且没有其他扩展符号时，按满 [timeoutMillis] 立刻输入并显示气泡；
 * - 存在下角标、左右拂动符号、自定义长按符号或内置长按字母时，合并去重后弹出完整长按气泡，避免符号缺失。
 */
internal fun KeyGestureActions.withSymbolInput(
    mode: SymbolInputMode, symbol: String?, keepSwipe: Boolean = false,
    timeoutMillis: Long = DEFAULT_SYMBOL_LONG_PRESS_MS,
    extraSymbols: List<String> = emptyList(),
    downSymbol: String? = null,
    leftSymbol: String? = null,
    rightSymbol: String? = null,
): KeyGestureActions {
    if (mode != SymbolInputMode.LONG_PRESS || onLongPress != null || longPressDrawableIds.isNotEmpty()) return this
    val commitUpper = onUp
    val commitLower = onDown
    val commitLeft = onLeft
    val commitRight = onRight
    val selectExtra = onLongPressSelect
    val top = symbol?.takeIf { it.isNotEmpty() && (commitUpper != null || selectExtra != null) }
    val bottom = downSymbol?.takeIf { it.isNotEmpty() && (commitLower != null || selectExtra != null) }
    val left = leftSymbol?.takeIf { it.isNotEmpty() && (commitLeft != null || selectExtra != null) }
    val right = rightSymbol?.takeIf { it.isNotEmpty() && (commitRight != null || selectExtra != null) }
    val merged = buildList {
        top?.let(::add)
        bottom?.let { if (it !in this) add(it) }
        left?.let { if (it !in this) add(it) }
        right?.let { if (it !in this) add(it) }
        extraSymbols.forEach { if (it.isNotEmpty() && it !in this) add(it) }
        longPressItems.forEach { if (it.isNotEmpty() && it !in this) add(it) }
    }
    if (merged.isEmpty()) return this
    val pick: (String) -> Unit = { chosen ->
        when {
            top != null && chosen == top && commitUpper != null -> commitUpper.invoke(top)
            bottom != null && chosen == bottom && commitLower != null -> commitLower.invoke(bottom)
            left != null && chosen == left && commitLeft != null -> commitLeft.invoke()
            right != null && chosen == right && commitRight != null -> commitRight.invoke()
            else -> selectExtra?.invoke(chosen)
        }
    }
    if (merged.size > 1) {
        return copy(
            onUp = if (keepSwipe) onUp else null,
            blockUpSwipe = !keepSwipe,
            longPressTimeoutMillis = timeoutMillis,
            longPressItems = merged,
            longPressCenterItems = listOfNotNull(top ?: bottom ?: merged.firstOrNull()),
            onLongPress = null,
            onLongPressSelect = pick,
            longPressBubbleText = null,
        )
    }
    val only = merged.single()
    return copy(
        onUp = if (keepSwipe) onUp else null,
        blockUpSwipe = !keepSwipe,
        longPressTimeoutMillis = timeoutMillis,
        // The timeout callback commits once; no release-time menu may commit a second value.
        longPressItems = emptyList(),
        onLongPressSelect = null,
        onLongPress = { pick(only) },
        longPressBubbleText = only,
    )
}

internal fun KeyGestureActions.withGlideCornerMenu(
    upper: String?, lower: String?, timeoutMillis: Long = DEFAULT_SYMBOL_LONG_PRESS_MS,
    extraSymbols: List<String> = emptyList(),
    leftSymbol: String? = null,
    rightSymbol: String? = null,
): KeyGestureActions {
    if (onLongPress != null || longPressDrawableIds.isNotEmpty()) return this
    val commitUpper = onUp
    val commitLower = onDown
    val commitLeft = onLeft
    val commitRight = onRight
    val selectExtra = onLongPressSelect
    val top = upper?.takeIf { it.isNotEmpty() && (commitUpper != null || selectExtra != null) }
    val bottom = lower?.takeIf { it.isNotEmpty() && (commitLower != null || selectExtra != null) && it != top }
    val left = leftSymbol?.takeIf { it.isNotEmpty() && (commitLeft != null || selectExtra != null) }
    val right = rightSymbol?.takeIf { it.isNotEmpty() && (commitRight != null || selectExtra != null) }
    val items = buildList {
        top?.let(::add)
        bottom?.let { if (it !in this) add(it) }
        left?.let { if (it !in this) add(it) }
        right?.let { if (it !in this) add(it) }
        extraSymbols.forEach { if (it.isNotEmpty() && it !in this) add(it) }
        longPressItems.forEach { if (it.isNotEmpty() && it !in this) add(it) }
    }
    if (items.isEmpty()) return this
    val pick: (String) -> Unit = { chosen ->
        when {
            top != null && chosen == top && commitUpper != null -> commitUpper.invoke(top)
            bottom != null && chosen == bottom && commitLower != null -> commitLower.invoke(bottom)
            left != null && chosen == left && commitLeft != null -> commitLeft.invoke()
            right != null && chosen == right && commitRight != null -> commitRight.invoke()
            else -> selectExtra?.invoke(chosen)
        }
    }
    return copy(
        onUp = null, blockUpSwipe = true, onDown = null, blockDownSwipe = true,
        longPressTimeoutMillis = timeoutMillis,
        longPressItems = if (items.size > 1) items else emptyList(),
        longPressCenterItems = listOfNotNull(top ?: bottom ?: items.firstOrNull()),
        onLongPressSelect = if (items.size > 1) pick else null,
        onLongPress = if (items.size > 1) null else ({ pick(items.single()) }),
        longPressBubbleText = items.singleOrNull(),
    )
}
