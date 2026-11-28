package com.kingzcheung.xime.ui.keyboard

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.outlined.KeyboardReturn
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kingzcheung.xime.clipboard.ClipboardManager
import com.kingzcheung.xime.data.CustomSymbolTab
import com.kingzcheung.xime.data.CustomSymbolTabs
import com.kingzcheung.xime.data.EmojiCategory
import com.kingzcheung.xime.data.EmojiData
import com.kingzcheung.xime.data.EmojiSearchIndex
import com.kingzcheung.xime.data.KaomojiData
import com.kingzcheung.xime.data.RecentUsageStore
import com.kingzcheung.xime.data.SymbolEntry
import com.kingzcheung.xime.data.SymbolSection
import com.kingzcheung.xime.data.UnifiedSymbolCatalog
import com.kingzcheung.xime.data.UnifiedSymbolTab
import com.kingzcheung.xime.data.UnifiedTabKind
import com.kingzcheung.xime.keyboard.modeSlotOrder
import com.kingzcheung.xime.plugin.ExtensionManager
import com.kingzcheung.xime.settings.KeySymbolConfigCodec
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.common.CompactMenuStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * 统一的符号与表情面板（Gboard 风格）：
 * - 底行与主键盘保持相同布局与键位，仅将 `!@#` 改为「返回」、语言切换键改为「退格」；
 * - 默认打开「最近」标签（Emoji / 颜文字 / 符号各最多 4 行）；
 * - 颜文字固定每行 4 个；
 * - 长按带变体的符号/Emoji 弹出点按气泡，点选气泡项上屏；
 * - 设置齿轮左侧提供 Emoji 搜索入口（支持英文、中文、shortcode、Unicode 码点）；
 * - 齿轮设置内可切换标签位置、选完符号自动返回、自动展开符号面板以及标签排序。
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun UnifiedSymbolKeyboardLayout(
    onSelect: (String) -> Unit,
    onSelectExact: (String) -> Unit,
    onImageEmojiSelect: ((String) -> Unit)? = null,
    onBack: () -> Unit,
    onEnter: () -> Unit = { onSelect("enter") },
    onSwitchNumber: () -> Unit = { onSelect("number") },
    onOpenEmojiSearch: (() -> Unit)? = null,
    onOpenSymbolSettings: (() -> Unit)? = null,
    onKeyPressDown: ((String) -> Unit)? = null,
    onKeyRelease: ((String) -> Unit)? = null,
    onDeleteFace: ((String?) -> String?)? = null,
    pickedKaomoji: ArrayDeque<String> = remember { ArrayDeque() },
    initialTabId: String = UnifiedSymbolCatalog.TAB_RECENT,
    isAsciiMode: Boolean = false,
    enterKeyText: String = "",
    keyBackgroundColor: Color = Color.Unspecified,
    specialKeyBackgroundColor: Color = Color.Unspecified,
    backgroundColor: Color,
    textColor: Color,
    accentColor: Color,
    bottomPaddingDp: Int = 0,
    modifier: Modifier = Modifier,
    onHapticFeedback: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val enterColors = LocalEnterKeyColors.current
    val functionColors = LocalFunctionKeyColors.current
    val expansion = LocalClipboardPanelExpansion.current

    var customTabs by remember { mutableStateOf(CustomSymbolTabs.load(context)) }
    var tabOrder by remember { mutableStateOf(CustomSymbolTabs.loadTabOrder(context)) }
    var tabAtBottom by remember { mutableStateOf(SettingsPreferences.isSymbolTabAtBottom(context)) }
    var returnAfterPick by remember { mutableStateOf(SettingsPreferences.isSymbolReturnAfterPickEnabled(context)) }
    var autoExpand by remember { mutableStateOf(SettingsPreferences.isSymbolAutoExpandEnabled(context)) }

    var recentSymbols by remember {
        mutableStateOf(RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS))
    }
    var recentEmojis by remember {
        mutableStateOf(RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_EMOJIS))
    }
    var recentKaomoji by remember {
        mutableStateOf(RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_KAOMOJI))
    }

    LaunchedEffect(autoExpand, expansion) {
        if (autoExpand && expansion?.canExpand == true) {
            expansion.setExpanded(true)
        }
    }

    val tabs = remember(customTabs, tabOrder) { UnifiedSymbolCatalog.allTabs(customTabs, tabOrder) }
    val initialIndex = remember(initialTabId, tabs) {
        tabs.indexOfFirst { it.id == initialTabId }.takeIf { it >= 0 } ?: 0
    }
    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0)),
        pageCount = { tabs.size },
    )
    val tabRowState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LaunchedEffect(initialTabId) {
        val idx = tabs.indexOfFirst { it.id == initialTabId }
        if (idx >= 0 && pagerState.currentPage != idx) {
            pagerState.scrollToPage(idx)
        }
    }

    var variantPicker by remember { mutableStateOf<SymbolVariantPicker?>(null) }
    var showTabManager by remember { mutableStateOf(false) }
    var inlineSearchOpen by remember { mutableStateOf(false) }
    var inlineSearchQuery by remember { mutableStateOf("") }
    val panelCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    var measuredWidthDp by remember { mutableIntStateOf(360) }

    LaunchedEffect(pagerState.currentPage, tabs.size) {
        variantPicker = null
        val target = pagerState.currentPage.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
        if (tabRowState.layoutInfo.visibleItemsInfo.isNotEmpty() &&
            tabRowState.layoutInfo.visibleItemsInfo.none { it.index == target }
        ) {
            tabRowState.animateScrollToItem(target)
        }
    }

    val onRecentPage = tabs.getOrNull(pagerState.settledPage)?.kind == UnifiedTabKind.RECENT
    LaunchedEffect(onRecentPage) {
        if (!onRecentPage) {
            recentSymbols = RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS)
            recentEmojis = RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_EMOJIS)
            recentKaomoji = RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_KAOMOJI)
        }
    }

    val currentTab = tabs.getOrNull(pagerState.currentPage)

    fun commitSymbol(symbol: String, preserveWidth: Boolean) {
        if (onKeyPressDown != null) onKeyPressDown(symbol) else onHapticFeedback?.invoke()
        val updated = RecentUsageStore.record(context, RecentUsageStore.KEY_RECENT_SYMBOLS, symbol)
        if (!onRecentPage) recentSymbols = updated
        if (preserveWidth) onSelectExact(symbol) else onSelect(symbol)
        if (returnAfterPick) onBack()
    }

    fun commitEmoji(emoji: String) {
        onHapticFeedback?.invoke()
        val updated = RecentUsageStore.record(context, RecentUsageStore.KEY_RECENT_EMOJIS, emoji)
        if (!onRecentPage) recentEmojis = updated
        onSelectExact(emoji)
        if (returnAfterPick) onBack()
    }

    fun commitKaomoji(face: String) {
        onHapticFeedback?.invoke()
        val updated = RecentUsageStore.record(context, RecentUsageStore.KEY_RECENT_KAOMOJI, face)
        if (!onRecentPage) recentKaomoji = updated
        if (pickedKaomoji.size >= 32) pickedKaomoji.removeFirst()
        pickedKaomoji.addLast(face)
        onSelectExact(face)
        if (returnAfterPick) onBack()
    }

    fun openVariantPicker(
        variants: List<String>,
        isEmoji: Boolean,
        preserveWidth: Boolean,
        cell: LayoutCoordinates,
    ) {
        val panel = panelCoords[0]
        if (panel != null && panel.isAttached && cell.isAttached && variants.size > 1) {
            onHapticFeedback?.invoke()
            variantPicker = SymbolVariantPicker(
                variants = variants,
                anchor = panel.localBoundingBoxOf(cell, false),
                isEmoji = isEmoji,
                preserveWidth = preserveWidth,
            )
        }
    }

    fun moveTab(index: Int, delta: Int) {
        val target = index + delta
        if (index !in tabs.indices || target !in tabs.indices) return
        val currentId = tabs.getOrNull(pagerState.currentPage)?.id
        val ids = tabs.map { it.id }.toMutableList()
        val moved = ids.removeAt(index)
        ids.add(target, moved)
        tabOrder = ids
        CustomSymbolTabs.saveTabOrder(context, ids)
        if (currentId != null) {
            val newIdx = ids.indexOf(currentId)
            if (newIdx >= 0 && newIdx != pagerState.currentPage) {
                scope.launch { pagerState.scrollToPage(newIdx) }
            }
        }
    }

    val inheritBackground = modifier.inheritsKeyboardBackground()
    val canExpand = expansion?.canExpand == true

    val tabBar: @Composable () -> Unit = {
        UnifiedSymbolTabBar(
            tabs = tabs,
            selectedIndex = pagerState.currentPage,
            tabRowState = tabRowState,
            textColor = textColor,
            accentColor = accentColor,
            showTopPill = canExpand && !tabAtBottom,
            onSelectTab = { index ->
                onHapticFeedback?.invoke()
                scope.launch { pagerState.animateScrollToPage(index) }
            },
            onLongPressTab = { _ ->
                onHapticFeedback?.invoke()
                showTabManager = true
            },
            onOpenSearch = {
                onHapticFeedback?.invoke()
                if (onOpenEmojiSearch != null) {
                    onOpenEmojiSearch()
                } else {
                    inlineSearchOpen = !inlineSearchOpen
                }
            },
            onOpenSettings = {
                onHapticFeedback?.invoke()
                showTabManager = true
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .inheritKeyboardBackground(inheritBackground)
            .keyboardPanelBackground(backgroundColor)
            .padding(bottom = bottomPaddingDp.dp)
            .onPlaced { panelCoords[0] = it }
            .onSizeChanged { size ->
                val wDp = (size.width / density.density).roundToInt().coerceAtLeast(180)
                if (wDp != measuredWidthDp) measuredWidthDp = wDp
            }
            .testTag("unified-symbol-panel"),
    ) {
        Column(Modifier.fillMaxSize()) {
            if (!tabAtBottom) {
                tabBar()
            } else if (canExpand) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clipboardPanelExpandGesture()
                        .testTag("unified-symbol-drag-handle"),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(32.dp)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(textColor.copy(alpha = 0.22f)),
                    )
                }
            }

            val panelWidthDp = measuredWidthDp.toFloat()
            val columns = (panelWidthDp / 44f).toInt().coerceIn(6, 10)
            val cellHeightDp = 42f
            val symbolFontSize = keyLabelSizeSp(
                "中",
                KeyboardKeyMetrics.LabelSize.value,
                panelWidthDp / columns,
                cellHeightDp,
                density.fontScale,
                LocalKeyboardInputPreferences.current.keyTextScale,
            ).sp

            if (inlineSearchOpen) {
                InlineEmojiSearchPanel(
                    query = inlineSearchQuery,
                    onQueryChange = { inlineSearchQuery = it },
                    onClose = { inlineSearchOpen = false; inlineSearchQuery = "" },
                    columns = columns,
                    cellHeightDp = cellHeightDp,
                    textColor = textColor,
                    accentColor = accentColor,
                    onEmojiClick = { commitEmoji(it) },
                    onEmojiLongPress = { emoji, cell ->
                        val variants = UnifiedSymbolCatalog.variantsFor(emoji)
                        openVariantPicker(variants, isEmoji = true, preserveWidth = true, cell = cell)
                    },
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 0,
                    userScrollEnabled = variantPicker == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("unified-symbol-pages"),
                ) { page ->
                    val tab = tabs.getOrNull(page) ?: return@HorizontalPager
                    val listState = rememberLazyListState()
                    val collapseModifier = Modifier.clipboardPanelCollapseGesture(
                        enabled = variantPicker == null && !showTabManager,
                    ) { !listState.canScrollBackward }

                    when (tab.kind) {
                        UnifiedTabKind.RECENT -> RecentUnifiedPage(
                            recentEmojis = recentEmojis,
                            recentKaomoji = recentKaomoji,
                            recentSymbols = recentSymbols,
                            columns = columns,
                            cellHeightDp = cellHeightDp,
                            symbolFontSize = symbolFontSize,
                            textColor = textColor,
                            listState = listState,
                            modifier = collapseModifier,
                            onSymbolClick = { commitSymbol(it, preserveWidth = false) },
                            onSymbolLongPress = { sym, cell ->
                                val variants = UnifiedSymbolCatalog.variantsFor(sym)
                                openVariantPicker(variants, isEmoji = false, preserveWidth = false, cell = cell)
                            },
                            onEmojiClick = { commitEmoji(it) },
                            onEmojiLongPress = { emoji, cell ->
                                val variants = UnifiedSymbolCatalog.variantsFor(emoji)
                                openVariantPicker(variants, isEmoji = true, preserveWidth = true, cell = cell)
                            },
                            onKaomojiClick = { commitKaomoji(it) },
                        )

                        UnifiedTabKind.EMOJI -> EmojiUnifiedPage(
                            columns = columns,
                            cellHeightDp = cellHeightDp,
                            backgroundColor = backgroundColor,
                            textColor = textColor,
                            onEmojiClick = { commitEmoji(it) },
                            onEmojiLongPress = { emoji, cell ->
                                val variants = UnifiedSymbolCatalog.variantsFor(emoji)
                                openVariantPicker(variants, isEmoji = true, preserveWidth = true, cell = cell)
                            },
                            onImageEmojiSelect = onImageEmojiSelect,
                            listState = listState,
                            modifier = collapseModifier,
                        )

                        UnifiedTabKind.KAOMOJI -> KaomojiUnifiedPage(
                            textColor = textColor,
                            listState = listState,
                            modifier = collapseModifier,
                            onKaomojiClick = { commitKaomoji(it) },
                        )

                        UnifiedTabKind.SYMBOLS, UnifiedTabKind.CUSTOM -> SectionsSymbolPage(
                            tabId = tab.id,
                            sections = tab.sections,
                            columns = if (tab.perLine > 0) tab.perLine.coerceIn(1, 12) else columns,
                            perLineOverride = tab.perLine,
                            panelWidthDp = panelWidthDp,
                            cellHeightDp = cellHeightDp,
                            symbolFontSize = symbolFontSize,
                            preserveWidth = tab.preserveWidth,
                            textColor = textColor,
                            listState = listState,
                            modifier = collapseModifier,
                            onSymbolClick = { commitSymbol(it, preserveWidth = tab.preserveWidth) },
                            onSymbolLongPress = { entry, cell ->
                                val variants = UnifiedSymbolCatalog.variantsFor(entry.primary, entry.variants)
                                openVariantPicker(
                                    variants = variants,
                                    isEmoji = false,
                                    preserveWidth = tab.preserveWidth,
                                    cell = cell,
                                )
                            },
                        )
                    }
                }
            }

            if (tabAtBottom) {
                tabBar()
            }

            val resolvedKeyBg = if (keyBackgroundColor != Color.Unspecified) keyBackgroundColor else textColor.copy(alpha = 0.08f)
            val resolvedSpecialBg = if (specialKeyBackgroundColor != Color.Unspecified) specialKeyBackgroundColor
                else functionColors?.background ?: textColor.copy(alpha = 0.12f)
            val resolvedSpecialFg = functionColors?.foreground ?: textColor

            // 底行与主键盘保持相同布局与位置：仅 !@# 改为「返回」，语言切换键改为「退格」
            UnifiedSymbolBottomBar(
                isAsciiMode = isAsciiMode,
                enterKeyText = enterKeyText,
                keyBackground = resolvedKeyBg,
                specialKeyBackground = resolvedSpecialBg,
                specialKeyForeground = resolvedSpecialFg,
                textColor = textColor,
                enterBackground = enterColors?.background ?: accentColor,
                enterForeground = enterColors?.foreground ?: textColor,
                onBack = {
                    onHapticFeedback?.invoke()
                    onBack()
                },
                onSwitchNumber = {
                    onHapticFeedback?.invoke()
                    onSwitchNumber()
                },
                onComma = { commitSymbol(if (isAsciiMode) "," else "，", preserveWidth = false) },
                onSpace = {
                    onHapticFeedback?.invoke()
                    onSelectExact(" ")
                },
                onPeriod = { commitSymbol(if (isAsciiMode) "." else "。", preserveWidth = false) },
                onDeletePress = {
                    if (onKeyPressDown != null) onKeyPressDown("delete") else onHapticFeedback?.invoke()
                },
                onDeleteRelease = { onKeyRelease?.invoke("delete") },
                onDeleteTick = {
                    if (currentTab?.kind == UnifiedTabKind.KAOMOJI && onDeleteFace != null && pickedKaomoji.isNotEmpty()) {
                        val last = pickedKaomoji.lastOrNull()
                        val removed = onDeleteFace(last)
                        if (last != null && removed == last) pickedKaomoji.removeLast() else pickedKaomoji.clear()
                    } else {
                        pickedKaomoji.clear()
                        onSelect("delete")
                    }
                },
                onEnter = {
                    onHapticFeedback?.invoke()
                    onEnter()
                },
            )
        }

        variantPicker?.let { picker ->
            SymbolVariantPickerOverlay(
                picker = picker,
                textColor = textColor,
                onPick = { chosen ->
                    variantPicker = null
                    if (picker.isEmoji) commitEmoji(chosen)
                    else commitSymbol(chosen, preserveWidth = picker.preserveWidth)
                },
                onDismiss = { variantPicker = null },
            )
        }

        if (showTabManager) {
            SymbolPanelSettingsOverlay(
                tabs = tabs,
                customTabs = customTabs,
                tabAtBottom = tabAtBottom,
                returnAfterPick = returnAfterPick,
                autoExpand = autoExpand,
                accentColor = accentColor,
                onToggleTabPosition = {
                    val next = !tabAtBottom
                    tabAtBottom = next
                    SettingsPreferences.setSymbolTabAtBottom(context, next)
                },
                onToggleReturnAfterPick = {
                    val next = !returnAfterPick
                    returnAfterPick = next
                    SettingsPreferences.setSymbolReturnAfterPickEnabled(context, next)
                },
                onToggleAutoExpand = {
                    val next = !autoExpand
                    autoExpand = next
                    SettingsPreferences.setSymbolAutoExpandEnabled(context, next)
                    if (expansion?.canExpand == true) {
                        expansion.setExpanded(next)
                    }
                },
                onMoveTab = ::moveTab,
                onEditCustomTab = { tab ->
                    if (onOpenSymbolSettings != null) {
                        showTabManager = false
                        onOpenSymbolSettings()
                    } else {
                        Toast.makeText(context, "请在设置 › 按键扩展 › 符号面板编辑「${tab.title}」", Toast.LENGTH_SHORT).show()
                    }
                },
                onDeleteCustomTab = { id ->
                    customTabs = CustomSymbolTabs.remove(context, id)
                    tabOrder = CustomSymbolTabs.loadTabOrder(context)
                    val maxPage = (UnifiedSymbolCatalog.allTabs(customTabs, tabOrder).size - 1).coerceAtLeast(0)
                    if (pagerState.currentPage > maxPage) {
                        scope.launch { pagerState.scrollToPage(maxPage) }
                    }
                },
                onOpenFullEditor = onOpenSymbolSettings?.let { open ->
                    {
                        showTabManager = false
                        open()
                    }
                },
                onDismiss = { showTabManager = false },
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun UnifiedSymbolTabBar(
    tabs: List<UnifiedSymbolTab>,
    selectedIndex: Int,
    tabRowState: androidx.compose.foundation.lazy.LazyListState,
    textColor: Color,
    accentColor: Color,
    showTopPill: Boolean,
    onSelectTab: (Int) -> Unit,
    onLongPressTab: (UnifiedSymbolTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clipboardPanelExpandGesture()
            .testTag("unified-symbol-tab-bar"),
    ) {
        if (showTopPill) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier
                        .width(32.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(textColor.copy(alpha = 0.22f)),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LazyRow(
                state = tabRowState,
                modifier = Modifier
                    .weight(1f)
                    .testTag("unified-symbol-tabs"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                itemsIndexed(tabs, key = { _, tab -> tab.id }) { index, tab ->
                    val chosen = index == selectedIndex
                    val chipShape = if (tab.label.length <= 2) CircleShape else RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .widthIn(min = 34.dp)
                            .clip(chipShape)
                            .background(if (chosen) accentColor.copy(alpha = 0.26f) else Color.Transparent)
                            .combinedClickable(
                                role = Role.Tab,
                                onClick = { onSelectTab(index) },
                                onLongClick = { onLongPressTab(tab) },
                            )
                            .semantics {
                                selected = chosen
                                contentDescription = tab.title
                            }
                            .padding(horizontal = if (tab.label.length <= 1) 0.dp else 9.dp)
                            .testTag("unified-tab:${tab.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        val contentTint = if (chosen) textColor else textColor.copy(alpha = 0.65f)
                        when (tab.kind) {
                            UnifiedTabKind.RECENT -> Icon(
                                imageVector = Icons.Outlined.Schedule,
                                contentDescription = tab.title,
                                tint = contentTint,
                                modifier = Modifier.size(18.dp),
                            )
                            UnifiedTabKind.EMOJI -> Icon(
                                imageVector = Icons.Outlined.EmojiEmotions,
                                contentDescription = tab.title,
                                tint = contentTint,
                                modifier = Modifier.size(18.dp),
                            )
                            else -> Text(
                                text = tab.label,
                                color = contentTint,
                                fontSize = if (tab.label.length >= 3) 12.sp else 14.sp,
                                fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Emoji 搜索框入口（位于设置齿轮左侧）
            Row(
                modifier = Modifier
                    .height(30.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(textColor.copy(alpha = 0.08f))
                    .tolerantClick(onClick = onOpenSearch)
                    .padding(horizontal = 8.dp)
                    .semantics { contentDescription = "搜索 Emoji" }
                    .testTag("unified-symbol-search"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "搜索",
                    color = textColor.copy(alpha = 0.64f),
                    fontSize = 11.sp,
                    maxLines = 1,
                )
            }

            // 面板设置入口（齿轮图标）
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .tolerantClick(onClick = onOpenSettings)
                    .semantics { contentDescription = "符号面板设置" }
                    .testTag("unified-symbol-manage"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.72f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun InlineEmojiSearchPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    columns: Int,
    cellHeightDp: Float,
    textColor: Color,
    accentColor: Color,
    onEmojiClick: (String) -> Unit,
    onEmojiLongPress: (String, LayoutCoordinates) -> Unit,
    modifier: Modifier = Modifier,
) {
    val results = remember(query) { EmojiSearchIndex.search(query) }
    val rows = remember(results, columns) { results.chunked(columns) }
    Column(modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text("英文 / 中文 / 代码，如 笑、smile、1f600", fontSize = 12.sp) },
                modifier = Modifier.weight(1f).testTag("inline-emoji-search-input"),
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Close, contentDescription = "关闭搜索", tint = textColor)
            }
        }
        if (query.isBlank()) {
            PanelEmptyHint("输入关键词搜索 Emoji", textColor, Modifier.fillMaxSize())
        } else if (rows.isEmpty()) {
            PanelEmptyHint("暂无匹配 Emoji", textColor, Modifier.fillMaxSize())
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = 4.dp)) {
                itemsIndexed(rows, key = { idx, _ -> "es_$idx" }, contentType = { _, _ -> "emoji_row" }) { _, row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { emoji ->
                            val hasVariants = UnifiedSymbolCatalog.hasVariants(emoji)
                            BorderlessEmojiCell(
                                emoji = emoji,
                                cellHeightDp = cellHeightDp,
                                textColor = textColor,
                                hasVariants = hasVariants,
                                onClick = { onEmojiClick(emoji) },
                                onLongPress = if (hasVariants) { coords -> onEmojiLongPress(emoji, coords) } else null,
                                modifier = Modifier.weight(1f).height(cellHeightDp.dp),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/**
 * 符号面板底行：与主键盘底行位置、权重完全一致，仅将 `!@#` 替换为「返回」、语言切换键替换为「退格」。
 */
@Composable
private fun UnifiedSymbolBottomBar(
    isAsciiMode: Boolean,
    enterKeyText: String,
    keyBackground: Color,
    specialKeyBackground: Color,
    specialKeyForeground: Color,
    textColor: Color,
    enterBackground: Color,
    enterForeground: Color,
    onBack: () -> Unit,
    onSwitchNumber: () -> Unit,
    onComma: () -> Unit,
    onSpace: () -> Unit,
    onPeriod: () -> Unit,
    onDeletePress: () -> Unit,
    onDeleteRelease: () -> Unit,
    onDeleteTick: () -> Unit,
    onEnter: () -> Unit,
) {
    val prefs = LocalKeyboardInputPreferences.current
    val bottom = QwertyBottomRowWeights.Standard
    val cornerRadius = LocalKeyCornerRadius.current
    val keyPadding = scaledKeyVisualPadding()
    val keyShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val keyFontFamily = AppFonts.keyFontFamily
    val resolvedKeyBg = frostedKeyColor(
        keyBackground, textColor, prefs.frostedGlass,
        legacyStateColor = keyBackground,
        opacityScale = glassFunctionKeyScale(keyBackground),
        functionDepth = glassFunctionKeyDepth(keyBackground),
    )
    val resolvedSpecialBg = frostedKeyColor(
        specialKeyBackground, textColor, prefs.frostedGlass,
        legacyStateColor = specialKeyBackground,
        opacityScale = glassFunctionKeyScale(specialKeyBackground),
        functionDepth = glassFunctionKeyDepth(specialKeyBackground),
    )
    val resolvedEnterBg = frostedKeyColor(
        enterBackground, enterForeground, prefs.frostedGlass,
        legacyStateColor = enterBackground,
        opacityScale = glassFunctionKeyScale(enterBackground),
        functionDepth = glassFunctionKeyDepth(enterBackground),
    )
    val showComma = prefs.qwertyCommaKey
    val showPeriod = prefs.qwertyPeriodKey
    val spaceWeight = bottom.space +
        (if (!showComma) bottom.punctuation else 0f) +
        (if (!showPeriod) bottom.punctuation else 0f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .padding(bottom = KeyboardGridBottomMargin)
            .testTag("unified-symbol-bottom-bar"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 与主键盘底排 modeSlotOrder 一致（1 = !@#，2 = 123）：slot 1 改为「返回」，slot 2 保持 123
        for (slot in modeSlotOrder(prefs.swapModeKeys)) {
            val isSymbolSlot = slot == 1
            Box(
                modifier = Modifier
                    .weight(bottom.mode)
                    .fillMaxHeight()
                    .padding(keyPadding)
                    .clip(keyShape)
                    .background(resolvedSpecialBg)
                    .tolerantClick(onClick = if (isSymbolSlot) onBack else onSwitchNumber)
                    .semantics { contentDescription = if (isSymbolSlot) "返回键盘" else "数字面板" }
                    .testTag(if (isSymbolSlot) "unified-symbol-back" else "unified-symbol-number"),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isSymbolSlot) "返回" else "123",
                    color = specialKeyForeground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = keyFontFamily,
                    maxLines = 1,
                )
            }
        }

        if (showComma) {
            Box(
                modifier = Modifier
                    .weight(bottom.punctuation)
                    .fillMaxHeight()
                    .padding(keyPadding)
                    .clip(keyShape)
                    .background(resolvedKeyBg)
                    .tolerantClick(onClick = onComma),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isAsciiMode) "," else "，",
                    color = textColor,
                    fontSize = 18.sp,
                    fontFamily = keyFontFamily,
                    maxLines = 1,
                )
            }
        }

        // 空格
        Box(
            modifier = Modifier
                .weight(spaceWeight)
                .fillMaxHeight()
                .padding(keyPadding)
                .clip(keyShape)
                .background(resolvedKeyBg)
                .tolerantClick(onClick = onSpace)
                .semantics { contentDescription = "空格" }
                .testTag("unified-symbol-space"),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "␣",
                color = textColor.copy(alpha = 0.72f),
                fontSize = 16.sp,
                fontFamily = keyFontFamily,
                maxLines = 1,
            )
        }

        if (showPeriod) {
            Box(
                modifier = Modifier
                    .weight(bottom.punctuation)
                    .fillMaxHeight()
                    .padding(keyPadding)
                    .clip(keyShape)
                    .background(resolvedKeyBg)
                    .tolerantClick(onClick = onPeriod),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (isAsciiMode) "." else "。",
                    color = textColor,
                    fontSize = 18.sp,
                    fontFamily = keyFontFamily,
                    maxLines = 1,
                )
            }
        }

        // 原语言切换键位置改为退格
        RepeatingDeleteButton(
            backgroundColor = resolvedSpecialBg,
            iconColor = specialKeyForeground,
            keyShape = keyShape,
            onPress = onDeletePress,
            onRelease = onDeleteRelease,
            onTick = onDeleteTick,
            modifier = Modifier
                .weight(bottom.language)
                .fillMaxHeight()
                .padding(keyPadding),
        )

        // 右下角回车键保持原位
        Box(
            modifier = Modifier
                .weight(bottom.enter)
                .fillMaxHeight()
                .padding(keyPadding)
                .clip(keyShape)
                .background(resolvedEnterBg)
                .tolerantClick(onClick = onEnter)
                .semantics { contentDescription = "回车" }
                .testTag("unified-symbol-enter"),
            contentAlignment = Alignment.Center,
        ) {
            if (enterKeyText.isNotEmpty() && enterKeyText != "换行") {
                Text(
                    text = enterKeyText,
                    color = enterForeground,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = keyFontFamily,
                    maxLines = 1,
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardReturn,
                    contentDescription = null,
                    tint = enterForeground,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun RepeatingDeleteButton(
    backgroundColor: Color,
    iconColor: Color,
    keyShape: RoundedCornerShape,
    onPress: () -> Unit,
    onRelease: () -> Unit,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .clip(keyShape)
            .background(if (pressed) backgroundColor.copy(alpha = (backgroundColor.alpha + 0.14f).coerceAtMost(1f)) else backgroundColor)
            .pointerInput(onTick) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        onPress()
                        onTick()
                        val repeatJob = scope.launch {
                            delay(420L)
                            while (true) {
                                onPress()
                                onTick()
                                delay(65L)
                            }
                        }
                        tryAwaitRelease()
                        repeatJob.cancel()
                        pressed = false
                        onRelease()
                    },
                )
            }
            .semantics { contentDescription = "删除" }
            .testTag("unified-symbol-delete"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun SectionHeader(title: String, textColor: Color) {
    if (title.isBlank()) return
    Text(
        text = title,
        color = textColor.copy(alpha = 0.52f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 2.dp),
    )
}

@Composable
private fun RecentUnifiedPage(
    recentEmojis: List<String>,
    recentKaomoji: List<String>,
    recentSymbols: List<String>,
    columns: Int,
    cellHeightDp: Float,
    symbolFontSize: TextUnit,
    textColor: Color,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    onSymbolClick: (String) -> Unit,
    onSymbolLongPress: (String, LayoutCoordinates) -> Unit,
    onEmojiClick: (String) -> Unit,
    onEmojiLongPress: (String, LayoutCoordinates) -> Unit,
    onKaomojiClick: (String) -> Unit,
) {
    if (recentEmojis.isEmpty() && recentKaomoji.isEmpty() && recentSymbols.isEmpty()) {
        PanelEmptyHint("暂无最近使用", textColor, Modifier.fillMaxSize())
        return
    }
    // 顺序：Emoji（最多 4 行）→ 颜文字（最多 4 行，每行固定 4 个）→ 符号（最多 4 行）
    val emojiRows = remember(recentEmojis, columns) { recentEmojis.take(columns * 4).chunked(columns) }
    val kaoRows = remember(recentKaomoji) { recentKaomoji.take(16).chunked(4) }
    val symRows = remember(recentSymbols, columns) { recentSymbols.take(columns * 4).chunked(columns) }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("unified-grid:recent"),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
        if (emojiRows.isNotEmpty()) {
            item(key = "hdr_emoji", contentType = "hdr") { SectionHeader("Emoji", textColor) }
            itemsIndexed(emojiRows, key = { idx, _ -> "re_$idx" }, contentType = { _, _ -> "emoji_row" }) { _, row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { emoji ->
                        val hasVariants = UnifiedSymbolCatalog.hasVariants(emoji)
                        BorderlessEmojiCell(
                            emoji = emoji,
                            cellHeightDp = cellHeightDp,
                            textColor = textColor,
                            hasVariants = hasVariants,
                            onClick = { onEmojiClick(emoji) },
                            onLongPress = if (hasVariants) { coords -> onEmojiLongPress(emoji, coords) } else null,
                            modifier = Modifier.weight(1f).height(cellHeightDp.dp),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (kaoRows.isNotEmpty()) {
            item(key = "hdr_kao", contentType = "hdr") { SectionHeader("颜文字", textColor) }
            itemsIndexed(kaoRows, key = { idx, _ -> "rk_$idx" }, contentType = { _, _ -> "kao_row" }) { _, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    row.forEach { face ->
                        WideSymbolChip(
                            text = face,
                            textColor = textColor,
                            onClick = { onKaomojiClick(face) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (symRows.isNotEmpty()) {
            item(key = "hdr_sym", contentType = "hdr") { SectionHeader("符号", textColor) }
            itemsIndexed(symRows, key = { idx, _ -> "rs_$idx" }, contentType = { _, _ -> "sym_row" }) { _, row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { sym ->
                        val hasVariants = UnifiedSymbolCatalog.hasVariants(sym)
                        BorderlessSymbolCell(
                            label = KeySymbolConfigCodec.displayLabel(sym),
                            fontSize = symbolFontSize,
                            textColor = textColor,
                            hasVariants = hasVariants,
                            onClick = { onSymbolClick(sym) },
                            onLongPress = if (hasVariants) { coords -> onSymbolLongPress(sym, coords) } else null,
                            modifier = Modifier.weight(1f).height(cellHeightDp.dp),
                        )
                    }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

private data class PreparedEmojiCategory(
    val category: EmojiCategory,
    val emojiRows: List<List<String>>,
    val pluginRows: List<List<com.kingzcheung.xime.plugin.core.api.PluginResultItem>>,
    val pluginCols: Int,
    val pluginItemHeight: Int,
)

@Composable
private fun EmojiUnifiedPage(
    columns: Int,
    cellHeightDp: Float,
    backgroundColor: Color,
    textColor: Color,
    onEmojiClick: (String) -> Unit,
    onEmojiLongPress: (String, LayoutCoordinates) -> Unit,
    onImageEmojiSelect: ((String) -> Unit)?,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val flowCategories by ExtensionManager.emojiCategoriesFlow.collectAsStateWithLifecycle()
    val categories = remember(flowCategories) {
        if (flowCategories.isNotEmpty()) flowCategories else EmojiData.drawableCategoriesFast()
    }
    val prepared = remember(categories, columns) {
        val ordered = categories.filter { !it.isPlugin } + categories.filter { it.isPlugin }
        ordered.map { cat ->
            val pluginItems = cat.emojiItems
            if (cat.isPlugin && pluginItems != null && pluginItems.isNotEmpty()) {
                val hasImages = pluginItems.any { it.imageUrl != null }
                val cols = if (cat.layoutColumns > 0) cat.layoutColumns
                else if (hasImages) (columns / 2).coerceAtLeast(3) else columns
                val itemHeight = if (cat.layoutItemHeightDp > 0) cat.layoutItemHeightDp
                else if (hasImages) 58 else 40
                PreparedEmojiCategory(cat, emptyList(), pluginItems.chunked(cols), cols, itemHeight)
            } else {
                PreparedEmojiCategory(cat, cat.emojis.chunked(columns), emptyList(), columns, 40)
            }
        }
    }
    if (prepared.isEmpty()) {
        PanelEmptyHint("暂无表情", textColor, Modifier.fillMaxSize())
        return
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("unified-grid:emoji"),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
        prepared.forEachIndexed { catIdx, item ->
            val category = item.category
            if (item.pluginRows.isNotEmpty()) {
                item(key = "plugin_hdr_$catIdx", contentType = "hdr") { SectionHeader(category.name, textColor) }
                items(
                    item.pluginRows,
                    key = { "p_${catIdx}_${it.firstOrNull()?.id ?: it.hashCode()}" },
                    contentType = { "plugin_row" },
                ) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        row.forEach { pluginItem ->
                            PluginEmojiButton(
                                emojiItem = pluginItem,
                                onClick = {
                                    val imageUrl = pluginItem.imageUrl
                                    when {
                                        imageUrl != null && onImageEmojiSelect != null -> onImageEmojiSelect(imageUrl)
                                        imageUrl != null -> {
                                            val ok = ClipboardManager.getInstance(context)
                                                .copyImageToSystemClipboard(imageUrl, pluginItem.text)
                                            Toast.makeText(
                                                context,
                                                if (ok) "已复制表情，可粘贴发送" else "复制失败",
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                        else -> onEmojiClick(pluginItem.insertText ?: pluginItem.text)
                                    }
                                },
                                defaultHeightDp = item.pluginItemHeight,
                                backgroundColor = backgroundColor,
                                textColor = textColor,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(item.pluginCols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            } else if (item.emojiRows.isNotEmpty()) {
                item(key = "emoji_hdr_$catIdx", contentType = "hdr") { SectionHeader(category.name, textColor) }
                itemsIndexed(item.emojiRows, key = { rIdx, _ -> "e_${catIdx}_$rIdx" }, contentType = { _, _ -> "emoji_row" }) { _, row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { emoji ->
                            val hasVariants = UnifiedSymbolCatalog.hasVariants(emoji)
                            BorderlessEmojiCell(
                                emoji = emoji,
                                cellHeightDp = cellHeightDp,
                                textColor = textColor,
                                hasVariants = hasVariants,
                                onClick = { onEmojiClick(emoji) },
                                onLongPress = if (hasVariants) { coords -> onEmojiLongPress(emoji, coords) } else null,
                                modifier = Modifier.weight(1f).height(cellHeightDp.dp),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun KaomojiUnifiedPage(
    textColor: Color,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    onKaomojiClick: (String) -> Unit,
) {
    val cols = 4
    val prepared = remember {
        KaomojiData.categories.map { category ->
            category.name to category.faces.chunked(cols)
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("unified-grid:kaomoji"),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
        prepared.forEachIndexed { catIdx, (name, rows) ->
            item(key = "kao_hdr_$catIdx", contentType = "hdr") { SectionHeader(name, textColor) }
            itemsIndexed(rows, key = { rIdx, _ -> "k_${catIdx}_$rIdx" }, contentType = { _, _ -> "kao_row" }) { _, row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 1.5.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    row.forEach { face ->
                        WideSymbolChip(
                            text = face,
                            textColor = textColor,
                            onClick = { onKaomojiClick(face) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(cols - row.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class PreparedSymbolSection(
    val title: String,
    val wide: Boolean,
    val wideRows: List<List<Pair<SymbolEntry, Int>>>,
    val gridRows: List<List<SymbolEntry>>,
)

@Composable
private fun SectionsSymbolPage(
    tabId: String,
    sections: List<SymbolSection>,
    columns: Int,
    perLineOverride: Int,
    panelWidthDp: Float,
    cellHeightDp: Float,
    symbolFontSize: TextUnit,
    preserveWidth: Boolean,
    textColor: Color,
    listState: androidx.compose.foundation.lazy.LazyListState,
    modifier: Modifier = Modifier,
    onSymbolClick: (String) -> Unit,
    onSymbolLongPress: (SymbolEntry, LayoutCoordinates) -> Unit,
) {
    val wideCols = if (perLineOverride > 0) perLineOverride.coerceIn(1, 12)
        else (panelWidthDp / 86f).toInt().coerceIn(4, 6)
    val prepared = remember(sections, columns, wideCols, perLineOverride) {
        sections.filter { it.items.isNotEmpty() }.map { section ->
            val useWide = perLineOverride == 0 && section.wide
            PreparedSymbolSection(
                title = section.title,
                wide = useWide,
                wideRows = if (useWide) packWideEntries(section.items, wideCols) else emptyList(),
                gridRows = if (useWide) emptyList() else section.items.chunked(columns),
            )
        }
    }
    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .testTag("unified-grid:$tabId"),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
    ) {
        prepared.forEachIndexed { secIdx, section ->
            item(key = "sec_hdr_${tabId}_$secIdx", contentType = "hdr") { SectionHeader(section.title, textColor) }
            if (section.wide) {
                itemsIndexed(section.wideRows, key = { rIdx, _ -> "w_${tabId}_${secIdx}_$rIdx" }, contentType = { _, _ -> "wide_row" }) { _, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 1.5.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        var used = 0
                        row.forEach { (entry, span) ->
                            used += span
                            val hasVariants = UnifiedSymbolCatalog.hasVariants(entry.primary, entry.variants)
                            WideSymbolChip(
                                text = KeySymbolConfigCodec.displayLabel(entry.primary),
                                textColor = textColor,
                                hasVariants = hasVariants,
                                onClick = { onSymbolClick(entry.primary) },
                                onLongPress = if (hasVariants) { coords -> onSymbolLongPress(entry, coords) } else null,
                                modifier = Modifier.weight(span.toFloat()),
                            )
                        }
                        if (used < wideCols) Spacer(Modifier.weight((wideCols - used).toFloat()))
                    }
                }
            } else {
                itemsIndexed(section.gridRows, key = { rIdx, _ -> "s_${tabId}_${secIdx}_$rIdx" }, contentType = { _, _ -> "sym_row" }) { _, row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { entry ->
                            val hasVariants = UnifiedSymbolCatalog.hasVariants(entry.primary, entry.variants)
                            val rawLabel = KeySymbolConfigCodec.displayLabel(entry.primary)
                            val display = if (preserveWidth || rawLabel != entry.primary) rawLabel
                                else punctuationKeyLabel(entry.primary)
                            BorderlessSymbolCell(
                                label = display,
                                fontSize = symbolFontSize,
                                textColor = textColor,
                                hasVariants = hasVariants,
                                onClick = { onSymbolClick(entry.primary) },
                                onLongPress = if (hasVariants) { coords -> onSymbolLongPress(entry, coords) } else null,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(cellHeightDp.dp)
                                    .testTag("unified-symbol:${entry.primary}"),
                            )
                        }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BorderlessSymbolCell(
    label: String,
    fontSize: TextUnit,
    textColor: Color,
    hasVariants: Boolean,
    onClick: () -> Unit,
    onLongPress: ((LayoutCoordinates) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val adjustedFontSize = if (label.length >= 3) 13.sp else fontSize
    val cellMod = if (hasVariants && onLongPress != null) {
        val cellCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
        modifier
            .onPlaced { cellCoords[0] = it }
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { cellCoords[0]?.let(onLongPress) },
            )
    } else {
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    }
    Box(modifier = cellMod, contentAlignment = Alignment.Center) {
        Text(
            text = label,
            fontSize = adjustedFontSize,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = 1,
            fontFamily = AppFonts.keyFontFamily,
        )
        if (hasVariants) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 5.dp)
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(textColor.copy(alpha = 0.28f)),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BorderlessEmojiCell(
    emoji: String,
    cellHeightDp: Float,
    textColor: Color,
    hasVariants: Boolean,
    onClick: () -> Unit,
    onLongPress: ((LayoutCoordinates) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val cellMod = if (hasVariants && onLongPress != null) {
        val cellCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
        modifier
            .onPlaced { cellCoords[0] = it }
            .clip(RoundedCornerShape(8.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { cellCoords[0]?.let(onLongPress) },
            )
    } else {
        modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
    }
    Box(modifier = cellMod, contentAlignment = Alignment.Center) {
        Text(
            text = emoji,
            fontSize = (cellHeightDp * 0.50f).coerceIn(21f, 30f).sp,
            textAlign = TextAlign.Center,
        )
        if (hasVariants) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 5.dp, bottom = 5.dp)
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(textColor.copy(alpha = 0.28f)),
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun WideSymbolChip(
    text: String,
    textColor: Color,
    hasVariants: Boolean = false,
    onClick: () -> Unit,
    onLongPress: ((LayoutCoordinates) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val chipFontSize = when {
        text.length <= 5 -> 13.sp
        text.length <= 8 -> 11.5.sp
        text.length <= 12 -> 10.sp
        else -> 9.sp
    }
    val cellMod = if (hasVariants && onLongPress != null) {
        val cellCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
        modifier
            .height(34.dp)
            .onPlaced { cellCoords[0] = it }
            .clip(RoundedCornerShape(6.dp))
            .background(textColor.copy(alpha = 0.06f))
            .combinedClickable(
                onClick = onClick,
                onLongClick = { cellCoords[0]?.let(onLongPress) },
            )
            .padding(horizontal = 3.dp, vertical = 2.dp)
    } else {
        modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(textColor.copy(alpha = 0.06f))
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 2.dp)
    }
    Box(modifier = cellMod, contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = textColor,
            fontSize = chipFontSize,
            lineHeight = 16.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (hasVariants) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(3.dp)
                    .clip(CircleShape)
                    .background(textColor.copy(alpha = 0.28f)),
            )
        }
    }
}

private data class SymbolVariantPicker(
    val variants: List<String>,
    val anchor: Rect,
    val isEmoji: Boolean,
    val preserveWidth: Boolean,
)

/**
 * 符号面板点按气泡：长按后弹出，点按其中任意变体上屏，点外部关闭。
 */
@Composable
private fun SymbolVariantPickerOverlay(
    picker: SymbolVariantPicker,
    textColor: Color,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = keyboardCardColors()
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val cardPadding = 6.dp
        val maxCols = 6
        val rows = picker.variants.chunked(maxCols)
        val colCount = rows.maxOf { it.size }.coerceAtLeast(1)
        val fitWidth = (maxWidth - cardPadding * 2 - 16.dp) / colCount
        val itemSize = with(density) { picker.anchor.height.toDp() }
            .coerceIn(38.dp, 50.dp)
            .coerceAtMost(fitWidth)
        val anchor = picker.anchor

        Layout(
            content = {
                Box(
                    Modifier
                        .fillMaxSize()
                        .testTag("unified-variant-dismiss")
                        .pointerInput(Unit) { detectTapGestures { onDismiss() } },
                )
                Column(
                    modifier = Modifier
                        .shadow(CompactMenuStyle.Elevation, CompactMenuStyle.Shape)
                        .clip(CompactMenuStyle.Shape)
                        .background(colors.card)
                        .border(0.5.dp, textColor.copy(alpha = 0.14f), CompactMenuStyle.Shape)
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(cardPadding)
                        .testTag("unified-variant-picker"),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    rows.forEachIndexed { rIdx, rowItems ->
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            rowItems.forEachIndexed { cIdx, variant ->
                                val flatIndex = rIdx * maxCols + cIdx
                                Box(
                                    modifier = Modifier
                                        .size(itemSize)
                                        .clip(CircleShape)
                                        .clickable { onPick(variant) }
                                        .testTag("unified-variant:$flatIndex"),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = if (picker.isEmoji) variant else KeySymbolConfigCodec.displayLabel(variant),
                                        color = colors.text,
                                        fontSize = if (picker.isEmoji) (itemSize.value * 0.55f).coerceIn(20f, 28f).sp else 18.sp,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val scrim = measurables[0].measure(Constraints.fixed(width, height))
            val card = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
            val gap = 6.dp.roundToPx()
            val x = (anchor.center.x - card.width / 2f).roundToInt()
                .coerceIn(4, (width - card.width - 4).coerceAtLeast(4))
            val above = anchor.top - gap - card.height
            val y = (if (above >= 0f) above else anchor.bottom + gap).roundToInt()
                .coerceIn(4, (height - card.height - 4).coerceAtLeast(4))
            layout(width, height) {
                scrim.place(0, 0)
                card.place(x, y)
            }
        }
    }
}

@Composable
private fun SymbolPanelSettingsOverlay(
    tabs: List<UnifiedSymbolTab>,
    customTabs: List<CustomSymbolTab>,
    tabAtBottom: Boolean,
    returnAfterPick: Boolean,
    autoExpand: Boolean,
    accentColor: Color,
    onToggleTabPosition: () -> Unit,
    onToggleReturnAfterPick: () -> Unit,
    onToggleAutoExpand: () -> Unit,
    onMoveTab: (Int, Int) -> Unit,
    onEditCustomTab: (CustomSymbolTab) -> Unit,
    onDeleteCustomTab: (String) -> Unit,
    onOpenFullEditor: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val colors = keyboardCardColors()
    val customById = remember(customTabs) { customTabs.associateBy { it.id } }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.scrim)
            .pointerInput(Unit) { detectTapGestures { onDismiss() } }
            .padding(10.dp)
            .testTag("unified-tab-manager"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(CompactMenuStyle.Elevation, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(colors.card)
                .border(0.5.dp, colors.text.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                .pointerInput(Unit) { detectTapGestures { } }
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "符号面板设置",
                    color = colors.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (onOpenFullEditor != null) {
                        Text(
                            text = "详细编辑",
                            color = accentColor,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onOpenFullEditor() }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        )
                    }
                    Text(
                        text = "关闭",
                        color = accentColor,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onDismiss() }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ManagerActionChip(
                    icon = Icons.Outlined.SwapVert,
                    label = if (tabAtBottom) "标签：底部" else "标签：顶部",
                    textColor = colors.text,
                    accentColor = accentColor,
                    highlighted = tabAtBottom,
                    onClick = onToggleTabPosition,
                    modifier = Modifier.weight(1f),
                )
                ManagerActionChip(
                    icon = Icons.AutoMirrored.Outlined.KeyboardReturn,
                    label = "选完符号自动返回",
                    textColor = colors.text,
                    accentColor = accentColor,
                    highlighted = returnAfterPick,
                    onClick = onToggleReturnAfterPick,
                    modifier = Modifier.weight(1f),
                )
            }

            ManagerActionChip(
                icon = Icons.Outlined.OpenInFull,
                label = "自动展开符号面板",
                textColor = colors.text,
                accentColor = accentColor,
                highlighted = autoExpand,
                onClick = onToggleAutoExpand,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(
                text = "标签排序",
                color = colors.text.copy(alpha = 0.68f),
                fontSize = 12.sp,
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 150.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                itemsIndexed(tabs, key = { _, t -> t.id }) { index, tab ->
                    val custom = customById[tab.id]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.text.copy(alpha = 0.06f))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (tab.label.isNotEmpty() && tab.label != tab.title) "${tab.label}  ${tab.title}" else tab.title,
                            color = colors.text,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "上移",
                            tint = colors.text.copy(alpha = if (index > 0) 0.75f else 0.22f),
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable(enabled = index > 0) { onMoveTab(index, -1) }
                                .padding(4.dp),
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "下移",
                            tint = colors.text.copy(alpha = if (index < tabs.lastIndex) 0.75f else 0.22f),
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable(enabled = index < tabs.lastIndex) { onMoveTab(index, 1) }
                                .padding(4.dp),
                        )
                        if (custom != null) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "编辑分类",
                                tint = colors.text.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable { onEditCustomTab(custom) }
                                    .padding(4.dp),
                            )
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "删除分类",
                                tint = colors.text.copy(alpha = 0.75f),
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .clickable { onDeleteCustomTab(custom.id) }
                                    .padding(4.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManagerActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    textColor: Color,
    accentColor: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (highlighted) accentColor.copy(alpha = 0.22f) else textColor.copy(alpha = 0.08f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) accentColor else textColor.copy(alpha = 0.8f),
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            color = textColor,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun estimateWideSpan(text: String, maxCols: Int): Int {
    val span = ceil(text.length / 9.0).toInt().coerceAtLeast(1)
    return span.coerceAtMost(maxCols)
}

private fun packWideEntries(items: List<SymbolEntry>, maxCols: Int): List<List<Pair<SymbolEntry, Int>>> {
    val rows = mutableListOf<List<Pair<SymbolEntry, Int>>>()
    var current = mutableListOf<Pair<SymbolEntry, Int>>()
    var used = 0
    for (item in items) {
        val span = estimateWideSpan(item.primary, maxCols)
        if (used + span > maxCols && current.isNotEmpty()) {
            rows += current
            current = mutableListOf()
            used = 0
        }
        current += item to span
        used += span
    }
    if (current.isNotEmpty()) rows += current
    return rows
}
