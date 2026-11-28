package com.kingzcheung.xime.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import com.kingzcheung.xime.ui.i18n.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.*
import com.kingzcheung.xime.ui.keyboard.rememberKeyboardInputPreferences
import com.kingzcheung.xime.ui.keyboard.rememberSwipeHintsEnabled
import com.kingzcheung.xime.ui.keyboard.SideSymbolTarget
import com.kingzcheung.xime.ui.keyboard.SymbolInputMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「按键符号」：每页只有一个和键盘上一样的预览，点哪个键／哪一格就弹小框改它，改完即生效，没有保存按钮。
 * 恢复默认、布局版本收在右上角菜单（11-01 用户：原页面上下重复、说明绕、两种保存方式）。
 *
 * 26 键（用户 11-15：一个一个符号改太弱，各种情形要各有一套）：页面上方是数字行、上方角标、下方角标三个开关，
 * 开关组合出六套布局（[CornerVariant]），现在是哪种情形就编辑哪一套，和键盘上用的是同一套；
 * 「整排输入」一次改一整排，「从另一套复制」把别的情形的一套搬过来，每格可单独设「跟随全角半角」。
 */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
internal fun QwertySymbolEditor(onBack: () -> Unit, initialTarget: String? = null) {
    val context = LocalContext.current
    val inputSettings = rememberKeyboardInputPreferences()
    val reverseSwipe = inputSettings.effectiveSymbolSwipeReversed
    val topGesture = if (inputSettings.symbolInputMode == SymbolInputMode.LONG_PRESS) "长按"
        else if (reverseSwipe) "上拂" else "下拂"
    val bottomGesture = if (reverseSwipe) "下拂" else "上拂"
    val scope = rememberCoroutineScope()
    var english by rememberSaveable { mutableStateOf(false) }
    // 合并键布局按键编辑：内置 14 键（FourteenKeySymbols）或某个自建双字母布局（CustomLayoutSymbols，存布局 id）；
    // null 是 26 键。不为 null 时 english 一定是 false。
    var merged by rememberSaveable { mutableStateOf<String?>(null) }
    val fourteen = merged == FOURTEEN
    var customLayouts by remember { mutableStateOf<List<CustomKeyboardLayout>>(emptyList()) }
    val customLayout = customLayouts.firstOrNull { it.id == merged }
    // 26 键现在编辑的是哪一套：跟着本页上面三个开关（数字行、上方角标、下方角标）走，和键盘上实际用的是同一套。
    val hints = rememberSwipeHintsEnabled()
    val variant = if (merged == null) CornerVariant.of(inputSettings.numberRow, hints.up, hints.down) else CornerVariant.BOTH
    // 这一套里改过的「跟随全角半角」（格子 → 开或关），没改过的照预设。
    var followOverrides by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val follows = if (merged == null) QwertySwipeSymbols.follows(english, variant, followOverrides) else emptySet()
    var rowInput by remember { mutableStateOf(false) }
    var choosingPreset by remember { mutableStateOf(false) }
    // 正在弹框编辑的键；null 表示没有打开编辑框。
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var values by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var longPressValues by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var charKeyValues by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var swipes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var originalOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var originalValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    // 26 键之外的固定栏（九键、笔画、手写、常用符号、数字行）；null 表示正在编辑字母键。
    // 手写展开栏和手写侧栏同在「手写」一页：从全屏手写那一排点进来也落到这一页。
    var symbolPanelTab by rememberSaveable { mutableStateOf(initialTarget == SYMBOL_PANEL_TARGET) }
    var sideTarget by rememberSaveable { mutableStateOf(initialTarget?.let { key ->
        SideSymbolTarget.entries.firstOrNull { it.key == key }?.let { sideSymbolPage(it).key } }) }
    var reload by remember { mutableStateOf(0) }
    var versions by remember { mutableStateOf<Map<String, Map<String, String>>>(emptyMap()) }
    var menu by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var savingVersion by remember { mutableStateOf(false) }
    var choosingVersion by remember { mutableStateOf(false) }
    // 当前固定栏页登记的「恢复默认」。
    var sideReset by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun back() { if (!busy) onBack() }
    BackHandler { back() }
    LaunchedEffect(english, merged, variant, reload) {
        swipes = if (merged == null) LetterSwipeBindings.load(context, english) else emptyMap()
        loaded = false
        val layouts = withContext(Dispatchers.IO) {
            KeysConfigHelper.loadConfig(context)
            runCatching { CustomKeyboardLayouts.load(context).filter(CustomLayoutSymbols::editable) }.getOrDefault(emptyList())
        }
        customLayouts = layouts
        val custom = layouts.firstOrNull { it.id == merged }
        // 正在改的自建布局已经删掉或拆回单字母：回到中文26键。
        if (merged != null && merged != FOURTEEN && custom == null) { merged = null; return@LaunchedEffect }
        // Read the same effective gestures used by the keyboard, including existing YAML overrides.
        values = withContext(Dispatchers.IO) {
            if (merged == FOURTEEN) KeysConfigHelper.fourteenSymbolEditorValues(context)
            else if (custom != null) KeysConfigHelper.customLayoutSymbolEditorValues(context, custom)
            else KeysConfigHelper.qwertySymbolEditorValues(context, english, variant)
        }
        originalOverrides = if (merged == FOURTEEN) FourteenKeySymbols.load(context)
            else if (custom != null) CustomLayoutSymbols.load(context, custom)
            else QwertySwipeSymbols.load(context, english, variant)
        followOverrides = if (merged == null) QwertySwipeSymbols.loadFollows(context, english, variant) else emptyMap()
        longPressValues = withContext(Dispatchers.IO) {
            if (merged == FOURTEEN) CustomKeySymbols.loadFourteenExtras(context)
            else if (custom != null) CustomKeySymbols.loadCustomLayoutExtras(context, custom)
            else CustomKeySymbols.loadQwertyExtras(context, english)
        }
        charKeyValues = withContext(Dispatchers.IO) {
            if (merged == null) CustomKeySymbols.loadCharKeys(context, english) else emptyMap()
        }
        val boardKeys = if (merged == FOURTEEN) FourteenKeySymbols.keys
            else custom?.let(CustomLayoutSymbols::keys)
            ?: (QwertySwipeSymbols.keys.map(Char::toString) + CustomKeySymbols.numberRowDefaultKeys + CustomKeySymbols.bottomPunctuationKeys + charKeyValues.keys)
        if (editing !in boardKeys) editing = null
        versions = withContext(Dispatchers.IO) { QwertySwipeSymbols.versions(context, english) }
        originalValues = values
        loaded = true
    }
    fun changeTab(nextEnglish: Boolean, nextSide: String?, nextMerged: String? = null, nextSymbolPanel: Boolean = false) {
        if (nextEnglish == english && nextSide == sideTarget && nextMerged == merged && nextSymbolPanel == symbolPanelTab) return
        english = nextEnglish; merged = nextMerged; sideTarget = nextSide; symbolPanelTab = nextSymbolPanel; message = ""; editing = null
    }
    // 改完一个键（或载入一个版本）立刻写入，键盘上马上生效；只存和原来不同的位置，其余仍跟预设走。
    fun persist(next: Map<String, String>, nextSwipes: Map<String, String>, done: String = "",
        nextFollows: Map<String, Boolean> = followOverrides,
        nextLongPress: Map<String, List<String>> = longPressValues,
        nextCharKeys: Map<String, List<String>> = charKeyValues) {
        busy = true
        val snapshot = originalOverrides + next.filter { (key, value) -> originalValues[key] != value }
        val board = fourteen
        val custom = customLayout
        val en = english
        val kind = variant
        val longChanged = nextLongPress != longPressValues
        val charChanged = nextCharKeys != charKeyValues
        values = next; swipes = nextSwipes; followOverrides = nextFollows
        longPressValues = nextLongPress; charKeyValues = nextCharKeys
        scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                if (board) {
                    if (longChanged) CustomKeySymbols.saveFourteenExtras(context, nextLongPress, reload = false)
                    FourteenKeySymbols.save(context, snapshot)
                } else if (custom != null) {
                    if (longChanged) CustomKeySymbols.saveCustomLayoutExtras(context, custom, nextLongPress, reload = false)
                    CustomLayoutSymbols.save(context, custom, snapshot)
                } else {
                    if (longChanged) CustomKeySymbols.saveQwertyExtras(context, en, nextLongPress, reload = false)
                    if (charChanged) CustomKeySymbols.saveCharKeys(context, en, nextCharKeys, reload = false)
                    QwertySwipeSymbols.save(context, en, snapshot, nextSwipes, kind, nextFollows)
                }
            } }
                .onSuccess { originalOverrides = snapshot; originalValues = next; message = done }
                .onFailure { message = "保存失败：${it.message}" }
            busy = false
        }
    }
    // 中英文一致：恢复后立即保存。英文清掉修改即预设；中文写入预设符号（覆盖自定义 YAML）。
    fun resetLetters() {
        busy = true
        val board = fourteen
        val custom = customLayout
        val en = english
        // 自建布局没有 YAML 那一层，清掉修改就是预设。26 键只恢复现在编辑的这一套，别的情形的几套不动。
        val kind = variant
        val preset = if (en || custom != null) emptyMap() else buildMap {
            (if (board) FourteenKeySymbols.up else QwertySwipeSymbols.up(false, kind)).forEach { (k, v) -> put("up.$k", v) }
            (if (board) FourteenKeySymbols.down else QwertySwipeSymbols.down(false, kind)).forEach { (k, v) -> put("down.$k", v) }
        }
        scope.launch {
            runCatching { withContext(Dispatchers.IO) {
                if (board) {
                    CustomKeySymbols.saveFourteenExtras(context, emptyMap(), reload = false)
                    FourteenKeySymbols.save(context, preset)
                } else if (custom != null) {
                    CustomKeySymbols.saveCustomLayoutExtras(context, custom, emptyMap(), reload = false)
                    CustomLayoutSymbols.save(context, custom, preset)
                } else {
                    CustomKeySymbols.saveQwertyExtras(context, en, emptyMap(), reload = false)
                    CustomKeySymbols.saveCharKeys(context, en, emptyMap(), reload = false)
                    QwertySwipeSymbols.save(context, en, preset, emptyMap(), kind, emptyMap())
                }
            } }
                .onSuccess { message = "已恢复默认"; reload++ }
                .onFailure { message = "保存失败：${it.message}" }
            busy = false
        }
    }
    // 数字行已在 26 键预览中直接编辑，避免与旧的侧栏数字行重复冲突。
    val sideTargets = SideSymbolTarget.entries.filter {
        sideSymbolPage(it) == it && it != SideSymbolTarget.NUMBER_ROW
    }
    val side = SideSymbolTarget.entries.firstOrNull { it.key == sideTarget }?.let(::sideSymbolPage)
        ?.takeUnless { it == SideSymbolTarget.NUMBER_ROW }
    val versionsAvailable = side == null && merged == null
    val tabName = side?.let(::sideSymbolPageLabel) ?: customLayout?.name ?: if (fourteen) "中文14键"
        else "${if (english) "英文26键" else "中文26键"}（${variant.label}）"
    KeyboardSettingsScaffold("按键扩展", ::back, preview = true, actions = {
        Box {
            IconButton(onClick = { menu = true }, enabled = !busy, modifier = Modifier.testTag("symbol-menu")) {
                Icon(Icons.Default.MoreVert, "更多")
            }
            DropdownMenu(menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("恢复默认") }, enabled = side != null || loaded,
                    onClick = { menu = false; confirmReset = true })
                // 原「按键与手势」里的 Z X C V 开关（11-02 用户：和 Ctrl 的逻辑不搭，收进这里）：一次填好四个键的滑动动作，之后每个键还能单独改。
                if (side == null && merged == null) {
                    val presetOn = LetterSwipeBindings.hasEditPreset(swipes, reverseSwipe)
                    DropdownMenuItem(text = { Text(if (presetOn) "取消 Z X C V 的撤销、剪切、复制、粘贴" else "Z X C V 设为撤销、剪切、复制、粘贴") },
                        enabled = loaded, modifier = Modifier.testTag("symbol-zxcv-preset"), onClick = {
                            menu = false
                            if (presetOn) persist(values, swipes - LetterSwipeBindings.editPresetActions.keys
                                .map { "$it.${LetterSwipeBindings.upperDirection(reverseSwipe)}" }.toSet(), "Z X C V 已换回符号")
                            else persist(values, LetterSwipeBindings.withEditPreset(swipes, reverseSwipe),
                                "Z X C V ${LetterSwipeBindings.directions[LetterSwipeBindings.upperDirection(reverseSwipe)]}改为撤销、剪切、复制、粘贴")
                        })
                    // 中文才分全角半角；一次把整套设成跟随或固定，单个格子在点键弹出的小框里改。
                    if (!english) {
                        DropdownMenuItem(text = { Text("有两种写法的符号都跟随全角半角") }, enabled = loaded,
                            modifier = Modifier.testTag("symbol-follow-all"), onClick = {
                                menu = false
                                persist(values, swipes, "有全角半角两种写法的符号都已设为跟随",
                                    QwertySwipeSymbols.slotIds.associateWith { QwertySwipeSymbols.hasWidthPair(values[it].orEmpty()) })
                            })
                        DropdownMenuItem(text = { Text("所有符号都不跟随全角半角") }, enabled = loaded,
                            modifier = Modifier.testTag("symbol-follow-none"), onClick = {
                                menu = false
                                persist(values, swipes, "所有符号都已设为固定字符", QwertySwipeSymbols.slotIds.associateWith { false })
                            })
                    }
                }
                if (versionsAvailable) {
                    DropdownMenuItem(text = { Text("存为版本") }, enabled = loaded,
                        onClick = { menu = false; savingVersion = true })
                    DropdownMenuItem(text = { Text("载入版本") }, enabled = loaded && versions.isNotEmpty(),
                        onClick = { menu = false; choosingVersion = true })
                }
            }
        }
    }) { modifier ->
    Column(modifier.settingsVerticalScroll().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    val sideIndex = if (symbolPanelTab) -1 else sideTargets.indexOf(side)
    val customIndex = if (symbolPanelTab) -1 else customLayouts.indexOfFirst { it.id == merged }
    val symbolPanelIndex = 3 + customLayouts.size + sideTargets.size
    PrimaryScrollableTabRow(selectedTabIndex = if (symbolPanelTab) symbolPanelIndex
        else if (sideIndex >= 0) 3 + customLayouts.size + sideIndex
        else if (customIndex >= 0) 3 + customIndex else if (fourteen) 2 else if (english) 1 else 0,
        edgePadding = 0.dp) {
        Tab(selected = !symbolPanelTab && sideTarget == null && !english && merged == null, onClick = { changeTab(false, null) }, enabled = !busy,
            text = { Text("中文26键") })
        Tab(selected = !symbolPanelTab && sideTarget == null && english, onClick = { changeTab(true, null) }, enabled = !busy,
            text = { Text("英文26键") })
        Tab(selected = !symbolPanelTab && sideTarget == null && fourteen, onClick = { changeTab(false, null, FOURTEEN) }, enabled = !busy,
            text = { Text("中文14键") }, modifier = Modifier.testTag("symbol-target:k14"))
        // 自建的双字母布局各有一页，标签用布局自己的名字；没有合并键的自建布局按 26 键位置，在「中文26键」里改。
        customLayouts.forEach { layout ->
            Tab(selected = !symbolPanelTab && sideTarget == null && merged == layout.id, onClick = { changeTab(false, null, layout.id) }, enabled = !busy,
                text = { Text(layout.name) }, modifier = Modifier.testTag("symbol-target:${layout.id}"))
        }
        sideTargets.forEach { target ->
            Tab(selected = !symbolPanelTab && side == target, onClick = { changeTab(english, target.key, merged) }, enabled = !busy,
                text = { Text(sideSymbolPageLabel(target)) }, modifier = Modifier.testTag("symbol-target:${target.key}"))
        }
        Tab(selected = symbolPanelTab, onClick = { changeTab(english, null, merged, nextSymbolPanel = true) }, enabled = !busy,
            text = { Text("符号面板") }, modifier = Modifier.testTag("symbol-target:symbol_panel"))
    }
    if (symbolPanelTab) SymbolPanelTabEditor(showPanelToggles = true)
    else if (side != null) SideSymbolEditor(side, onResetReady = { sideReset = it })
    else {
        if (merged == null) {
            // 这三个就是键盘本身的开关（和「键盘布局」「按键与手势」里的是同一个）：切到哪种情形，下面就是那种情形的一套。
            SymbolSwitchRow("数字行", "字母上方加一排数字", inputSettings.numberRow, "symbol-switch-number-row") {
                SettingsPreferences.setNumberRowEnabled(context, it) }
            SymbolSwitchRow("上方角标提示", "显示按键右上角的小符号", hints.up, "symbol-switch-up") {
                SettingsPreferences.setSwipeUpHintsEnabled(context, it) }
            SymbolSwitchRow("下方角标提示", "显示按键左下角的小符号", hints.down, "symbol-switch-down") {
                SettingsPreferences.setSwipeDownHintsEnabled(context, it) }
            if (!english) {
                val followWidthAll = follows.isNotEmpty()
                SymbolSwitchRow("跟随全角半角", "中文模式下按当前全角/半角自动转换按键扩展符号", followWidthAll, "symbol-switch-follow-width") { on ->
                    val nextFollows = if (on) QwertySwipeSymbols.slotIds.associateWith { QwertySwipeSymbols.hasWidthPair(values[it].orEmpty()) }
                        else QwertySwipeSymbols.slotIds.associateWith { false }
                    persist(values, swipes, if (on) "已开启跟随全角半角" else "已关闭跟随全角半角", nextFollows)
                }
            }
            Text("正在编辑「${variant.label}」这一套。", modifier = Modifier.testTag("symbol-variant"),
                style = MaterialTheme.typography.bodyMedium)
        }
        Text("点按键修改，${topGesture}输入上方，${bottomGesture}输入下方" + (if (merged != null) ""
            else if (english) "。颜色淡的一边键盘上不显示，照样能滑出"
            else "。颜色淡的一边键盘上不显示，照样能滑出；带下划线的跟随全角半角"),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val boardRows = if (fourteen) FourteenKeySymbols.rows
            else customLayout?.let(CustomLayoutSymbols::rows)
            ?: QwertySwipeSymbols.rows.map { row -> row.map(Char::toString) }
        // 自建布局和键盘上一样按字母数分键宽（合并键两格宽），每排居中；26 键、14 键每键一格。
        // 打开「合并键均匀排布」时同键盘一样，合并键只比单字母键宽三分之一。
        fun width(key: String): Double = com.kingzcheung.xime.ui.keyboard.letterKeySpan(key, customLayout != null,
            inputSettings.evenMergedKeys).toDouble()
        val rowSlots = boardRows.maxOf { row -> row.sumOf(::width) }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            // 数字行按键支持点击编辑滑动与长按配置。
            if (merged == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                CustomKeySymbols.numberRowDefaultKeys.forEach { key ->
                    val configured = charKeyValues[key].orEmpty()
                    Surface(Modifier.weight(1f).height(44.dp).testTag("symbol-editor-key:$key")
                        .clickable(enabled = loaded && !busy) { editing = key; message = "" },
                        shape = RoundedCornerShape(8.dp),
                        color = if (editing == key) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (variant.numberRow) 1f else 0.55f)) {
                        Box(Modifier.fillMaxSize()) {
                            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceEvenly) {
                                Text(configured.getOrNull(0)?.let(KeySymbolConfigCodec::displayLabel).orEmpty(),
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(key, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                            if (configured.size > 1) {
                                Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(4.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape))
                            }
                        }
                    }
                }
            }
            boardRows.forEach { row ->
                val units = row.sumOf(::width)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    if (units < rowSlots - 1e-3) Spacer(Modifier.weight(((rowSlots - units) / 2).toFloat()))
                    row.forEach { key ->
                        // 设了上下滑动作的方向，预览和键盘一样写动作名（强调色）。
                        val (boundUp, boundDown) = if (merged == null) LetterSwipeBindings.cornerLabels(swipes, key, reverseSwipe)
                            else null to null
                        val hasExtraLongPress = longPressValues[key].orEmpty().isNotEmpty()
                        Surface(modifier = Modifier.weight(width(key).toFloat()).height(64.dp).testTag("symbol-editor-key:$key")
                            .clickable(enabled = loaded && !busy) { editing = key; message = "" },
                            shape = RoundedCornerShape(8.dp),
                            color = if (editing == key) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant) {
                            Box(Modifier.fillMaxSize()) {
                                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceEvenly) {
                                    Text(boundUp ?: values["up.$key"]?.let(KeySymbolConfigCodec::displayLabel).orEmpty(),
                                        style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                        modifier = Modifier.alpha(if (variant.showsUp) 1f else 0.38f),
                                        textDecoration = TextDecoration.Underline.takeIf { boundUp == null && "up.$key" in follows },
                                        color = if (boundUp != null) MaterialTheme.colorScheme.primary else Color.Unspecified)
                                    Text(key.uppercase(), style = MaterialTheme.typography.titleMedium)
                                    Text(boundDown ?: values["down.$key"]?.let(KeySymbolConfigCodec::displayLabel).orEmpty(),
                                        style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                        modifier = Modifier.alpha(if (variant.showsDown) 1f else 0.38f),
                                        textDecoration = TextDecoration.Underline.takeIf { boundDown == null && "down.$key" in follows },
                                        color = if (boundDown != null) MaterialTheme.colorScheme.primary else Color.Unspecified)
                                }
                                if (hasExtraLongPress) {
                                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(5.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape))
                                }
                            }
                        }
                    }
                    if (units < rowSlots - 1e-3) Spacer(Modifier.weight(((rowSlots - units) / 2).toFloat()))
                }
            }
            // 逗号、句号行也支持点击编辑滑动与长按配置。
            if (merged == null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CustomKeySymbols.bottomPunctuationKeys.forEach { key ->
                    val configured = charKeyValues[key].orEmpty()
                    val shownKey = if (english) key else if (key == ",") "，" else "。"
                    Surface(Modifier.weight(1f).height(46.dp).testTag("symbol-editor-key:$key")
                        .clickable(enabled = loaded && !busy) { editing = key; message = "" },
                        shape = RoundedCornerShape(8.dp),
                        color = if (editing == key) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant) {
                        Box(Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxSize().padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(shownKey, style = MaterialTheme.typography.titleMedium)
                                Text(configured.take(5).joinToString(" ") { KeySymbolConfigCodec.displayLabel(it) }
                                    .ifEmpty { "默认" },
                                    style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (configured.isNotEmpty()) {
                                Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(5.dp)
                                    .background(MaterialTheme.colorScheme.primary, CircleShape))
                            }
                        }
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            OutlinedButton(onClick = { rowInput = true; message = "" }, enabled = loaded && !busy,
                modifier = Modifier.testTag("symbol-row-input")) { Text("编辑") }
            if (merged == null) {
                OutlinedButton(onClick = { choosingPreset = true; message = "" }, enabled = loaded && !busy,
                    modifier = Modifier.testTag("symbol-presets")) { Text("预设方案") }
            }
        }
    }
    if (message.isNotEmpty()) Text(message, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    }
    editing?.takeIf { side == null && loaded }?.let { key ->
        val isLetterBoardKey = if (merged == null) key in QwertySwipeSymbols.keys.map(Char::toString) else true
        if (isLetterBoardKey) {
            KeySymbolDialog(key, values["up.$key"].orEmpty(), values["down.$key"].orEmpty(),
                longPressValues[key].orEmpty(),
                topGesture, bottomGesture, swipes.takeIf { merged == null },
                upperSlot = LetterSwipeBindings.upperDirection(reverseSwipe)
                    .takeUnless { inputSettings.symbolInputMode == SymbolInputMode.LONG_PRESS },
                lowerSlot = LetterSwipeBindings.lowerDirection(reverseSwipe),
                onDismiss = { editing = null },
                onDone = { up, down, nextExtras, nextSwipes ->
                    editing = null
                    val next = values + ("up.$key" to up) + ("down.$key" to down)
                    val keepFollow = merged == null && !english && follows.isNotEmpty()
                    val nextFollows = if (merged == null && !english) {
                        followOverrides +
                            ("up.$key" to (keepFollow && QwertySwipeSymbols.hasWidthPair(up))) +
                            ("down.$key" to (keepFollow && QwertySwipeSymbols.hasWidthPair(down)))
                    } else followOverrides
                    val nextLong = if (nextExtras.isEmpty()) longPressValues - key else longPressValues + (key to nextExtras)
                    if (next != values || nextLong != longPressValues || (nextSwipes != null && nextSwipes != swipes) || nextFollows != followOverrides)
                        persist(next, nextSwipes ?: swipes, "", nextFollows, nextLong, charKeyValues)
                })
        } else {
            CharKeyConfigDialog(
                key = key,
                currentItems = charKeyValues[key].orEmpty(),
                topGesture = topGesture,
                bottomGesture = bottomGesture,
                onDismiss = { editing = null },
                onDone = { items ->
                    editing = null
                    val nextChars = if (items.none { it.isNotEmpty() }) charKeyValues - key else charKeyValues + (key to items)
                    if (nextChars != charKeyValues) persist(values, swipes, "", followOverrides, longPressValues, nextChars)
                },
            )
        }
    }
    if (rowInput) {
        val boardRowsForCode = if (fourteen) FourteenKeySymbols.rows
            else customLayout?.let(CustomLayoutSymbols::rows)
            ?: QwertySwipeSymbols.rows.map { row -> row.map(Char::toString) }
        val initialSchemeCode = if (merged == null) {
            CustomKeySymbols.exportQwertyCode(tabName, values, longPressValues, charKeyValues)
        } else {
            CustomKeySymbols.exportBoardCode(tabName, boardRowsForCode, values, longPressValues)
        }
        KeySymbolCodeDialog(
            title = tabName,
            initialCode = initialSchemeCode,
            onDismiss = { rowInput = false },
            onApply = { parsedEntries ->
                rowInput = false
                if (merged == null) {
                    val applied = CustomKeySymbols.applySchemeEntries(parsedEntries, values)
                    persist(applied.qwertyValues, swipes, "已应用配置", followOverrides, applied.letterExtras, applied.charKeys)
                } else {
                    val validKeys = boardRowsForCode.flatten()
                    val (nextVals, nextExtras) = CustomKeySymbols.applyBoardSchemeEntries(parsedEntries, validKeys, values)
                    persist(nextVals, swipes, "已应用配置", followOverrides, nextExtras, charKeyValues)
                }
            },
        )
    }
    if (choosingPreset) KeySymbolPresetDialog(
        onDismiss = { choosingPreset = false },
        onSelect = { preset ->
            choosingPreset = false
            if (preset.code == null) {
                resetLetters()
            } else {
                val parsed = KeySymbolConfigCodec.parseSchemeCode(preset.code)
                val emptyBase = QwertySwipeSymbols.slotIds.associateWith { "" }
                val applied = CustomKeySymbols.applySchemeEntries(parsed.entries, emptyBase)
                persist(applied.qwertyValues, swipes, "已应用「${preset.name}」", followOverrides, applied.letterExtras, applied.charKeys)
            }
        },
    )
    if (confirmReset) AlertDialog(onDismissRequest = { confirmReset = false },
        title = { Text("「$tabName」恢复默认？") },
        confirmButton = { TextButton(onClick = {
            confirmReset = false
            if (side != null) sideReset?.invoke() else resetLetters()
        }) { Text("恢复") } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("取消") } })
    if (savingVersion) {
        var name by rememberSaveable { mutableStateOf("") }
        AlertDialog(onDismissRequest = { savingVersion = false }, title = { Text("存为版本") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("名称") },
                singleLine = true, modifier = Modifier.testTag("symbol-version-name")) },
            confirmButton = { TextButton(enabled = QwertySwipeSymbols.versionName(name).isNotEmpty(), onClick = {
                val clean = QwertySwipeSymbols.versionName(name)
                savingVersion = false
                runCatching { QwertySwipeSymbols.saveVersion(context, clean, values, english) }
                    .onSuccess { versions = QwertySwipeSymbols.versions(context, english); message = "已存为「$clean」" }
                    .onFailure { message = "保存失败：${it.message}" }
            }) { Text("保存") } },
            dismissButton = { TextButton(onClick = { savingVersion = false }) { Text("取消") } })
    }
    if (choosingVersion) AlertDialog(onDismissRequest = { choosingVersion = false }, title = { Text("载入版本") },
        text = {
            Column {
                versions.keys.forEach { name ->
                    Row(Modifier.fillMaxWidth().testTag("symbol-version:$name"), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f).clickable {
                            choosingVersion = false
                            persist(versions.getValue(name), swipes, "已载入「$name」")
                        }.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyLarge)
                        IconButton(onClick = {
                            runCatching { QwertySwipeSymbols.deleteVersion(context, name, english) }
                                .onSuccess { versions = QwertySwipeSymbols.versions(context, english)
                                    if (versions.isEmpty()) choosingVersion = false }
                                .onFailure { message = "删除失败：${it.message}" }
                        }) { Icon(Icons.Default.Delete, "删除「$name」") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { choosingVersion = false }) { Text("关闭") } })
}

/** [merged] 里表示内置中文 14 键；其他值是自建布局 id。 */
private val FOURTEEN = InputLayout.MERGED14.id
private const val SYMBOL_PANEL_TARGET = "symbol_panel"

/**
 * 点一个键弹出的小框：单个扩展符号输入框（首项为上方、次项为下方、其余为长按菜单），下方预览标注方向。
 */
@Composable
private fun KeySymbolDialog(key: String, up: String, down: String, longPress: List<String>,
    topGesture: String, bottomGesture: String,
    swipes: Map<String, String>?, upperSlot: String?, lowerSlot: String,
    onDismiss: () -> Unit, onDone: (String, String, List<String>, Map<String, String>?) -> Unit) {
    val initialList = remember(key, up, down, longPress) {
        val raw = mutableListOf(up, down)
        raw.addAll(longPress)
        while (raw.isNotEmpty() && raw.last().isEmpty()) raw.removeAt(raw.lastIndex)
        raw
    }
    val initialText = remember(key, initialList) { KeySymbolConfigCodec.formatValue(initialList) }
    var configText by rememberSaveable(key) { mutableStateOf(initialText) }
    val parsed = remember(configText) { KeySymbolConfigCodec.parseValue(configText) }
    val nextUp = parsed.getOrNull(0).orEmpty()
    val nextDown = parsed.getOrNull(1).orEmpty()
    val nextLong = remember(parsed) { parsed.drop(2).filter { it.isNotEmpty() }.distinct() }
    var swipeDraft by remember(key) { mutableStateOf(swipes) }
    fun shadowedBy(slot: String?): String? = slot?.let { swipeDraft?.get("${key.lowercase()}.$it") }
        ?.let { "当前已绑定「${LetterSwipeBindings.label(it)}」，清掉滑动动作后才输入符号" }
    val note = shadowedBy(upperSlot) ?: shadowedBy(lowerSlot)
    fun finish() = onDone(nextUp, nextDown, nextLong, swipeDraft)
    val changed = nextUp != up || nextDown != down || nextLong != longPress || swipeDraft != swipes
    var leaving by remember(key) { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (changed) leaving = true else onDismiss() }, modifier = Modifier.testTag("symbol-editor-dialog"),
        title = { Text(key.uppercase()) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = configText,
                    onValueChange = { configText = it },
                    singleLine = true,
                    label = { Text("扩展符号") },
                    placeholder = { Text("单字连写或 ; 分隔，支持 \\s \\w \\cyCopy 等转义") },
                    supportingText = {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(note ?: "默认单字拆分，含 ; 按 ; 分隔，\\ 转义（如 \\w 全宽空格，\\cyCopy 复制）", style = MaterialTheme.typography.bodySmall)
                            if (parsed.any { it.isNotEmpty() }) {
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    parsed.forEachIndexed { idx, sym ->
                                        if (sym.isEmpty()) return@forEachIndexed
                                        val prefix = when (idx) {
                                            0 -> "$topGesture "
                                            1 -> "$bottomGesture "
                                            else -> ""
                                        }
                                        Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                            Text(prefix + KeySymbolConfigCodec.displayLabel(sym),
                                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("symbol-editor-long-press"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KeySymbolConfigCodec.actionEscapes.forEach { act ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable {
                                configText = if (configText.isEmpty()) act.token
                                else if (configText.endsWith(";")) configText + act.token
                                else "$configText;${act.token}"
                            },
                        ) {
                            Text(
                                "${act.label} ${act.token}",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                swipeDraft?.let { current ->
                    LetterSwipeEditor(key, current) { slot, binding ->
                        swipeDraft = if (binding.isEmpty()) current - slot else current + (slot to binding)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { finish() }) { Text("完成") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
    if (leaving) UnsavedChangesDialog(onSave = { leaving = false; finish() }, onDiscard = { leaving = false; onDismiss() },
        onKeepEditing = { leaving = false })
}

@Composable
private fun CharKeyConfigDialog(
    key: String,
    currentItems: List<String>,
    topGesture: String,
    bottomGesture: String,
    onDismiss: () -> Unit,
    onDone: (List<String>) -> Unit,
) {
    val initialText = remember(key, currentItems) { KeySymbolConfigCodec.formatValue(currentItems) }
    var text by rememberSaveable(key) { mutableStateOf(initialText) }
    val parsed = remember(text) { KeySymbolConfigCodec.parseValue(text) }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("char-key-editor-dialog"),
        title = { Text("按键「$key」扩展符号") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    label = { Text("扩展符号") },
                    placeholder = { Text("如 ¹½⅓¼⅛ 或 。;……;？;！") },
                    supportingText = {
                        Text("默认单字拆分，含 ; 按 ; 分隔，\\ 转义，留空恢复默认")
                    },
                    modifier = Modifier.fillMaxWidth().testTag("char-key-editor-input"),
                )
                if (parsed.any { it.isNotEmpty() }) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        parsed.forEachIndexed { idx, sym ->
                            if (sym.isEmpty()) return@forEachIndexed
                            val prefix = when (idx) {
                                0 -> "$topGesture "
                                1 -> "$bottomGesture "
                                else -> ""
                            }
                            Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(prefix + KeySymbolConfigCodec.displayLabel(sym),
                                    Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(parsed) }) { Text("完成") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun KeySymbolCodeDialog(
    title: String,
    initialCode: String,
    onDismiss: () -> Unit,
    onApply: (Map<String, List<String>>) -> Unit,
) {
    val context = LocalContext.current
    var code by rememberSaveable(title) { mutableStateOf(initialCode) }
    val parsed = remember(code) { KeySymbolConfigCodec.parseSchemeCode(code) }
    var copiedHint by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (code != initialCode) leaving = true else onDismiss() },
        modifier = Modifier.testTag("symbol-rows-dialog"),
        title = { Text("编辑") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("每行 key = value，# 为注释。默认单字拆分，含 ; 按 ; 分隔，支持 \\\\ \\; \\s \\w \\t \\uXXXX。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it; copiedHint = false },
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                    minLines = 10,
                    maxLines = 16,
                    modifier = Modifier.fillMaxWidth().testTag("symbol-code-input"),
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("CyIME Key Symbols", code))
                        copiedHint = true
                    }) { Text(if (copiedHint) "已复制" else "复制代码") }
                    Text(
                        if (parsed.errors.isEmpty()) "已识别 ${parsed.entries.size} 个按键"
                        else parsed.errors.first(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (parsed.errors.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(enabled = parsed.errors.isEmpty(), onClick = { onApply(parsed.entries) }) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
    if (leaving) UnsavedChangesDialog(
        onSave = { leaving = false; if (parsed.errors.isEmpty()) onApply(parsed.entries) },
        onDiscard = { leaving = false; onDismiss() },
        onKeepEditing = { leaving = false },
    )
}

@Composable
private fun KeySymbolPresetDialog(
    onDismiss: () -> Unit,
    onSelect: (KeySymbolPresets.Preset) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("symbol-presets-dialog"),
        title = { Text("预设方案") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                KeySymbolPresets.all.forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth().testTag("symbol-preset:${preset.id}")
                            .clickable { onSelect(preset) },
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(preset.name, style = MaterialTheme.typography.titleSmall)
                            Text(preset.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

/**
 * 小框里改了还没点「完成」时点了框外（比如顶部的页签）或返回：不直接关掉、丢掉改的字，先问一句
 * （用户 11-19：改到一半切顶部语言，改的全没了）。点「取消」是明确不要，不问。
 */
@Composable
internal fun UnsavedChangesDialog(onSave: () -> Unit, onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AlertDialog(onDismissRequest = onKeepEditing, modifier = Modifier.testTag("symbol-unsaved-dialog"),
        title = { Text("改的还没保存") },
        text = { Text("要保存这次的修改吗？") },
        confirmButton = { TextButton(onClick = onSave, modifier = Modifier.testTag("symbol-unsaved-save")) { Text("保存") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard, modifier = Modifier.testTag("symbol-unsaved-discard")) { Text("不保存") }
                TextButton(onClick = onKeepEditing, modifier = Modifier.testTag("symbol-unsaved-keep")) { Text("接着改") }
            }
        })
}

/** 本页的开关一律是「标题 + 一行说明 + 右侧 Switch」的整行开关。 */
@Composable
private fun SymbolSwitchRow(title: String, description: String, checked: Boolean, tag: String, enabled: Boolean = true,
    onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
        .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = settingsSwitchColors())
    }
}

@Composable
private fun LetterSwipeEditor(key: String, swipes: Map<String, String>, change: (String, String) -> Unit) {
    var direction by rememberSaveable { mutableStateOf("left") }
    var chooseDirection by remember { mutableStateOf(false) }
    var chooseAction by remember { mutableStateOf(false) }
    val slot = "$key.$direction"
    val binding = swipes[slot].orEmpty()
    Text("滑动动作", style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box {
            OutlinedButton(onClick = { chooseDirection = true }) {
                Text(LetterSwipeBindings.directions.getValue(direction))
            }
            DropdownMenu(chooseDirection, onDismissRequest = { chooseDirection = false }) {
                LetterSwipeBindings.directions.forEach { (id, title) ->
                    DropdownMenuItem(text = { Text(title) }, onClick = { direction = id; chooseDirection = false })
                }
            }
        }
        Box {
            OutlinedButton(onClick = { chooseAction = true }) {
                Text(LetterSwipeBindings.actions[binding] ?: if (binding.startsWith("text:")) "输入文字" else "沿用原动作")
            }
            DropdownMenu(chooseAction, onDismissRequest = { chooseAction = false }) {
                (mapOf("" to "沿用原动作", "text:" to "输入文字") + LetterSwipeBindings.actions).forEach { (id, title) ->
                    DropdownMenuItem(text = { Text(title) }, onClick = { change(slot, id); chooseAction = false })
                }
            }
        }
    }
    if (binding.startsWith("text:")) OutlinedTextField(value = binding.removePrefix("text:"),
        onValueChange = { change(slot, "text:$it") }, label = { Text("滑动输入的文字") }, singleLine = true,
        modifier = Modifier.fillMaxWidth())
}
