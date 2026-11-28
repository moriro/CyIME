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
 * 「长按输入」（关闭角标滑动）：按满 [timeoutMillis] 立刻输入上方角标，不等松手；
 * 同时把气泡换成刚输入的角标，松手消失（用户 11-08，各布局、各语言一样）。
 */
internal fun KeyGestureActions.withSymbolInput(
    mode: SymbolInputMode, symbol: String?, keepSwipe: Boolean = false,
    timeoutMillis: Long = DEFAULT_SYMBOL_LONG_PRESS_MS,
    extraSymbols: List<String> = emptyList(),
): KeyGestureActions {
    if (mode != SymbolInputMode.LONG_PRESS || symbol.isNullOrEmpty() || onUp == null ||
        onLongPress != null || longPressDrawableIds.isNotEmpty()) return this
    val commitSymbol = onUp
    val extras = extraSymbols.filter { it.isNotEmpty() && it != symbol }.distinct()
    if (extras.isNotEmpty()) {
        val selectExtra = onLongPressSelect
        val menu = listOf(symbol) + extras
        return copy(
            onUp = if (keepSwipe) onUp else null,
            blockUpSwipe = !keepSwipe,
            longPressTimeoutMillis = timeoutMillis,
            longPressItems = menu,
            longPressCenterItems = listOf(symbol),
            onLongPress = null,
            onLongPressSelect = { chosen ->
                if (chosen == symbol) commitSymbol(symbol)
                else selectExtra?.invoke(chosen)
            },
            longPressBubbleText = null,
        )
    }
    return copy(
        onUp = if (keepSwipe) onUp else null,
        blockUpSwipe = !keepSwipe,
        longPressTimeoutMillis = timeoutMillis,
        // The timeout callback commits once; no release-time menu may commit a second value.
        longPressItems = emptyList(),
        onLongPressSelect = null,
        onLongPress = { commitSymbol(symbol) },
        longPressBubbleText = symbol,
    )
}

internal fun KeyGestureActions.withGlideCornerMenu(
    upper: String?, lower: String?, timeoutMillis: Long = DEFAULT_SYMBOL_LONG_PRESS_MS,
    extraSymbols: List<String> = emptyList(),
): KeyGestureActions {
    if (onLongPress != null || longPressDrawableIds.isNotEmpty()) return this
    val commitUpper = onUp
    val commitLower = onDown
    val selectExtra = onLongPressSelect
    val top = upper?.takeIf { it.isNotEmpty() && commitUpper != null }
    val bottom = lower?.takeIf { it.isNotEmpty() && commitLower != null && it != top }
    val extras = extraSymbols.filter { it.isNotEmpty() && it != top && it != bottom }.distinct()
    if (top == null && extras.isEmpty() && longPressItems.isNotEmpty()) return this
    val items = listOfNotNull(top, bottom) + extras
    if (items.isEmpty()) return this
    val pick: (String) -> Unit = { chosen ->
        when {
            top != null && chosen == top -> commitUpper?.invoke(top)
            bottom != null && chosen == bottom -> commitLower?.invoke(bottom)
            else -> selectExtra?.invoke(chosen)
        }
    }
    return copy(
        onUp = null, blockUpSwipe = true, onDown = null, blockDownSwipe = true,
        longPressTimeoutMillis = timeoutMillis,
        longPressItems = if (items.size > 1) items else emptyList(),
        longPressCenterItems = listOfNotNull(top ?: bottom ?: extras.firstOrNull()),
        onLongPressSelect = if (items.size > 1) pick else null,
        onLongPress = if (items.size > 1) null else ({ pick(items.single()) }),
        longPressBubbleText = items.singleOrNull(),
    )
}
