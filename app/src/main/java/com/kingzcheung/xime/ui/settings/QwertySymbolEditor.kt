package com.kingzcheung.xime.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.*
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.keyboard.SideSymbolTarget
import com.kingzcheung.xime.ui.keyboard.SymbolInputMode
import com.kingzcheung.xime.ui.keyboard.rememberKeyboardInputPreferences
import com.kingzcheung.xime.ui.keyboard.rememberSwipeHintsEnabled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「按键扩展」：
 * - 完整展示面板所有按键（含数字行、字母/合并键、Shift、退格、!@#、123、逗号、空格、句号、语言切换、回车）；
 * - 前 4 项对应上下左右四向拂动（空位为 `\cyNone`），第 5 项起为长按气泡；
 * - 编辑框下方提供可点选插入的动作/转义按钮与完整预览；
 * - 底部提供「编辑」（整套方案代码）与「预设方案」（CyIME 默认、保存当前为新方案、内置/自建方案的编辑与删除），无右上角多余菜单。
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
    var merged by rememberSaveable { mutableStateOf<String?>(null) }
    val fourteen = merged == FOURTEEN
    var customLayouts by remember { mutableStateOf<List<CustomKeyboardLayout>>(emptyList()) }
    val customLayout = customLayouts.firstOrNull { it.id == merged }
    val hints = rememberSwipeHintsEnabled()
    val variant = if (merged == null) CornerVariant.of(inputSettings.numberRow, hints.up, hints.down) else CornerVariant.BOTH
    var followOverrides by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    val follows = if (merged == null) QwertySwipeSymbols.follows(english, variant, followOverrides) else emptySet()
    var rowInput by remember { mutableStateOf(false) }
    var choosingPreset by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var values by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var horizValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var longPressValues by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var charKeyValues by remember { mutableStateOf<Map<String, List<String>>>(emptyMap()) }
    var swipes by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var originalOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var originalValues by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var symbolPanelTab by rememberSaveable { mutableStateOf(initialTarget == SYMBOL_PANEL_TARGET) }
    var sideTarget by rememberSaveable { mutableStateOf(initialTarget?.let { key ->
        SideSymbolTarget.entries.firstOrNull { it.key == key }?.let { sideSymbolPage(it).key } }) }
    var reload by remember { mutableStateOf(0) }
    var userPresets by remember { mutableStateOf<List<CustomKeySymbols.UserPreset>>(emptyList()) }
    var savingNewPreset by remember { mutableStateOf(false) }
    var editingUserPreset by remember { mutableStateOf<CustomKeySymbols.UserPreset?>(null) }
    var sideReset by remember { mutableStateOf<(() -> Unit)?>(null) }

    val boardTag = when {
        fourteen -> "k14"
        customLayout != null -> "custom_${customLayout.id}"
        english -> "qwerty_en"
        else -> "qwerty_zh"
    }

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
        if (merged != null && merged != FOURTEEN && custom == null) { merged = null; return@LaunchedEffect }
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
        horizValues = withContext(Dispatchers.IO) {
            if (merged == FOURTEEN) {
                // 14 键预设默认方案：合并双字母键默认左拂=左字母、右拂=右字母
                val defaults = buildMap {
                    FourteenKeySymbols.keys.filter { it.length == 2 }.forEach { pair ->
                        put("left.$pair", pair[0].toString())
                        put("right.$pair", pair[1].toString())
                    }
                }
                defaults + CustomKeySymbols.loadFourteenHorizontal(context)
            } else if (custom != null) {
                CustomKeySymbols.loadCustomLayoutHorizontal(context, custom)
            } else {
                CustomKeySymbols.loadQwertyHorizontal(context, english)
            }
        }
        charKeyValues = withContext(Dispatchers.IO) {
            CustomKeySymbols.loadCharKeys(context, english)
        }
        userPresets = withContext(Dispatchers.IO) {
            CustomKeySymbols.loadUserPresets(context, boardTag)
        }
        val boardKeys = (if (merged == FOURTEEN) FourteenKeySymbols.keys
            else custom?.let(CustomLayoutSymbols::keys)
            ?: QwertySwipeSymbols.keys.map(Char::toString)) +
            CustomKeySymbols.numberRowDefaultKeys +
            CustomKeySymbols.bottomPunctuationKeys +
            CustomKeySymbols.functionBoardKeys +
            charKeyValues.keys
        if (editing !in boardKeys) editing = null
        originalValues = values
        loaded = true
    }

    fun changeTab(nextEnglish: Boolean, nextSide: String?, nextMerged: String? = null, nextSymbolPanel: Boolean = false) {
        if (nextEnglish == english && nextSide == sideTarget && nextMerged == merged && nextSymbolPanel == symbolPanelTab) return
        english = nextEnglish; merged = nextMerged; sideTarget = nextSide; symbolPanelTab = nextSymbolPanel; message = ""; editing = null
    }

    fun persist(
        next: Map<String, String>,
        nextSwipes: Map<String, String>,
        done: String = "",
        nextFollows: Map<String, Boolean> = followOverrides,
        nextLongPress: Map<String, List<String>> = longPressValues,
        nextCharKeys: Map<String, List<String>> = charKeyValues,
        nextHoriz: Map<String, String> = horizValues,
    ) {
        busy = true
        val snapshot = originalOverrides + next.filter { (key, value) -> originalValues[key] != value }
        val board = fourteen
        val custom = customLayout
        val en = english
        val kind = variant
        val longChanged = nextLongPress != longPressValues
        val charChanged = nextCharKeys != charKeyValues
        val horizChanged = nextHoriz != horizValues
        values = next; swipes = nextSwipes; followOverrides = nextFollows
        longPressValues = nextLongPress; charKeyValues = nextCharKeys; horizValues = nextHoriz
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (board) {
                        if (longChanged) CustomKeySymbols.saveFourteenExtras(context, nextLongPress, reload = false)
                        if (horizChanged) CustomKeySymbols.saveFourteenHorizontal(context, nextHoriz, reload = false)
                        if (charChanged) CustomKeySymbols.saveCharKeys(context, false, nextCharKeys, reload = false)
                        FourteenKeySymbols.save(context, snapshot)
                    } else if (custom != null) {
                        if (longChanged) CustomKeySymbols.saveCustomLayoutExtras(context, custom, nextLongPress, reload = false)
                        if (horizChanged) CustomKeySymbols.saveCustomLayoutHorizontal(context, custom, nextHoriz, reload = false)
                        if (charChanged) CustomKeySymbols.saveCharKeys(context, false, nextCharKeys, reload = false)
                        CustomLayoutSymbols.save(context, custom, snapshot)
                    } else {
                        if (longChanged) CustomKeySymbols.saveQwertyExtras(context, en, nextLongPress, reload = false)
                        if (horizChanged) CustomKeySymbols.saveQwertyHorizontal(context, en, nextHoriz, reload = false)
                        if (charChanged) CustomKeySymbols.saveCharKeys(context, en, nextCharKeys, reload = false)
                        QwertySwipeSymbols.save(context, en, snapshot, nextSwipes, kind, nextFollows)
                    }
                }
            }
                .onSuccess { originalOverrides = snapshot; originalValues = next; message = done }
                .onFailure { message = "保存失败：${it.message}" }
            busy = false
        }
    }

    fun resetLetters() {
        busy = true
        val board = fourteen
        val custom = customLayout
        val en = english
        val kind = variant
        val preset = if (en || custom != null) emptyMap() else buildMap {
            (if (board) FourteenKeySymbols.up else QwertySwipeSymbols.up(false, kind)).forEach { (k, v) -> put("up.$k", v) }
            (if (board) FourteenKeySymbols.down else QwertySwipeSymbols.down(false, kind)).forEach { (k, v) -> put("down.$k", v) }
        }
        scope.launch {
            runCatching {
                withContext(Dispatchers.IO) {
                    if (board) {
                        CustomKeySymbols.saveFourteenExtras(context, emptyMap(), reload = false)
                        CustomKeySymbols.saveFourteenHorizontal(context, emptyMap(), reload = false)
                        FourteenKeySymbols.save(context, preset)
                    } else if (custom != null) {
                        CustomKeySymbols.saveCustomLayoutExtras(context, custom, emptyMap(), reload = false)
                        CustomKeySymbols.saveCustomLayoutHorizontal(context, custom, emptyMap(), reload = false)
                        CustomLayoutSymbols.save(context, custom, preset)
                    } else {
                        CustomKeySymbols.saveQwertyExtras(context, en, emptyMap(), reload = false)
                        CustomKeySymbols.saveQwertyHorizontal(context, en, emptyMap(), reload = false)
                        CustomKeySymbols.saveCharKeys(context, en, emptyMap(), reload = false)
                        QwertySwipeSymbols.save(context, en, preset, emptyMap(), kind, emptyMap())
                    }
                }
            }
                .onSuccess { message = "已恢复 CyIME 默认"; reload++ }
                .onFailure { message = "保存失败：${it.message}" }
            busy = false
        }
    }

    val sideTargets = SideSymbolTarget.entries.filter {
        sideSymbolPage(it) == it && it != SideSymbolTarget.NUMBER_ROW
    }
    val side = SideSymbolTarget.entries.firstOrNull { it.key == sideTarget }?.let(::sideSymbolPage)
        ?.takeUnless { it == SideSymbolTarget.NUMBER_ROW }
    val tabName = side?.let(::sideSymbolPageLabel) ?: customLayout?.name ?: if (fourteen) "中文14键"
        else "${if (english) "英文26键" else "中文26键"}（${variant.label}）"

    val boardRows = if (fourteen) FourteenKeySymbols.rows
        else customLayout?.let(CustomLayoutSymbols::rows)
        ?: QwertySwipeSymbols.rows.map { row -> row.map(Char::toString) }

    fun exportCurrentBoardCode(): String = if (merged == null) {
        CustomKeySymbols.exportQwertyCode(tabName, values, longPressValues, charKeyValues, horizValues, fourWay = true)
    } else {
        CustomKeySymbols.exportBoardCode(tabName, boardRows, values, longPressValues, horizValues, fourWay = true)
    }

    fun applyParsedEntries(parsedEntries: Map<String, List<String>>, doneMessage: String) {
        if (merged == null) {
            val applied = CustomKeySymbols.applySchemeEntries(parsedEntries, values, fourWay = true)
            persist(applied.qwertyValues, swipes, doneMessage, followOverrides, applied.letterExtras, applied.charKeys, applied.horizValues)
        } else {
            val validKeys = boardRows.flatten()
            val (nextVals, nextExtras, nextHoriz) = CustomKeySymbols.applyBoardSchemeEntries(parsedEntries, validKeys, values, fourWay = true)
            val validSet = validKeys.map(KeySymbolConfigCodec::normalizeKey).toSet()
            val extraChars = charKeyValues.toMutableMap()
            parsedEntries.forEach { (k, items) ->
                val norm = KeySymbolConfigCodec.normalizeKey(k)
                if (norm !in validSet && items.any { it.isNotEmpty() }) extraChars[norm] = items
            }
            persist(nextVals, swipes, doneMessage, followOverrides, nextExtras, extraChars, nextHoriz)
        }
    }

    // 去掉右上角多余菜单，所有操作集中在页面内的「编辑」与「预设方案」
    KeyboardSettingsScaffold("按键扩展", ::back, preview = true) { modifier ->
        Column(modifier.settingsVerticalScroll().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val sideIndex = if (symbolPanelTab) -1 else sideTargets.indexOf(side)
            val customIndex = if (symbolPanelTab) -1 else customLayouts.indexOfFirst { it.id == merged }
            val symbolPanelIndex = 3 + customLayouts.size + sideTargets.size
            PrimaryScrollableTabRow(
                selectedTabIndex = if (symbolPanelTab) symbolPanelIndex
                else if (sideIndex >= 0) 3 + customLayouts.size + sideIndex
                else if (customIndex >= 0) 3 + customIndex else if (fourteen) 2 else if (english) 1 else 0,
                edgePadding = 0.dp,
            ) {
                Tab(selected = !symbolPanelTab && sideTarget == null && !english && merged == null, onClick = { changeTab(false, null) }, enabled = !busy,
                    text = { Text("中文26键") })
                Tab(selected = !symbolPanelTab && sideTarget == null && english, onClick = { changeTab(true, null) }, enabled = !busy,
                    text = { Text("英文26键") })
                Tab(selected = !symbolPanelTab && sideTarget == null && fourteen, onClick = { changeTab(false, null, FOURTEEN) }, enabled = !busy,
                    text = { Text("中文14键") }, modifier = Modifier.testTag("symbol-target:k14"))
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

            if (symbolPanelTab) {
                SymbolPanelTabEditor(showPanelToggles = false)
            } else if (side != null) {
                SideSymbolEditor(side, onResetReady = { sideReset = it })
            } else {
                // 「显示」开关区
                Text("显示", style = MaterialTheme.typography.titleSmall)
                SymbolSwitchRow("显示数字行", "在字母上方加一排数字", inputSettings.numberRow, "symbol-switch-number-row") {
                    SettingsPreferences.setNumberRowEnabled(context, it)
                }
                if (merged == null) {
                    SymbolSwitchRow("上方角标提示", "显示按键右上角的小符号", hints.up, "symbol-switch-up") {
                        SettingsPreferences.setSwipeUpHintsEnabled(context, it)
                    }
                    SymbolSwitchRow("下方角标提示", "显示按键左下角的小符号", hints.down, "symbol-switch-down") {
                        SettingsPreferences.setSwipeDownHintsEnabled(context, it)
                    }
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

                Text(
                    "点任意按键配置四向拂动（前4位：上/下/左/右，空用 \\cyNone）与长按气泡。${topGesture}上方，${bottomGesture}下方。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                fun width(key: String): Double = com.kingzcheung.xime.ui.keyboard.letterKeySpan(
                    key, customLayout != null, inputSettings.evenMergedKeys,
                ).toDouble()
                val rowSlots = boardRows.maxOf { row -> row.sumOf(::width) }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // 完整数字行（1~0）
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        CustomKeySymbols.numberRowDefaultKeys.forEach { key ->
                            val configured = charKeyValues[key].orEmpty()
                            Surface(
                                Modifier.weight(1f).height(42.dp).testTag("symbol-editor-key:$key")
                                    .clickable(enabled = loaded && !busy) { editing = key; message = "" },
                                shape = RoundedCornerShape(8.dp),
                                color = if (editing == key) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (inputSettings.numberRow) 1f else 0.55f),
                            ) {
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

                    // 字母 / 合并键三排（第 3 排含 Shift 与 退格）
                    boardRows.forEachIndexed { rowIdx, row ->
                        val isLastLetterRow = rowIdx == boardRows.lastIndex
                        val units = row.sumOf(::width)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            if (isLastLetterRow) {
                                FunctionPreviewKey(
                                    keyId = "shift",
                                    label = "⇧",
                                    configured = charKeyValues["shift"].orEmpty(),
                                    selected = editing == "shift",
                                    enabled = loaded && !busy,
                                    onClick = { editing = "shift"; message = "" },
                                    modifier = Modifier.weight(1.35f).height(62.dp),
                                )
                            } else if (units < rowSlots - 1e-3) {
                                Spacer(Modifier.weight(((rowSlots - units) / 2).toFloat()))
                            }

                            row.forEach { key ->
                                val (boundUp, boundDown) = if (merged == null) LetterSwipeBindings.cornerLabels(swipes, key, reverseSwipe)
                                    else null to null
                                val hasExtra = longPressValues[key].orEmpty().isNotEmpty() ||
                                    !horizValues["left.$key"].isNullOrEmpty() ||
                                    !horizValues["right.$key"].isNullOrEmpty()
                                Surface(
                                    modifier = Modifier.weight(width(key).toFloat()).height(62.dp).testTag("symbol-editor-key:$key")
                                        .clickable(enabled = loaded && !busy) { editing = key; message = "" },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (editing == key) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Box(Modifier.fillMaxSize()) {
                                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceEvenly) {
                                            Text(boundUp ?: values["up.$key"]?.let(KeySymbolConfigCodec::displayLabel).orEmpty(),
                                                style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                                modifier = Modifier.alpha(if (variant.showsUp) 1f else 0.38f),
                                                textDecoration = TextDecoration.Underline.takeIf { boundUp == null && "up.$key" in follows },
                                                color = if (boundUp != null) MaterialTheme.colorScheme.primary else Color.Unspecified)
                                            Text(key.uppercase(), style = MaterialTheme.typography.titleMedium, maxLines = 1)
                                            Text(boundDown ?: values["down.$key"]?.let(KeySymbolConfigCodec::displayLabel).orEmpty(),
                                                style = MaterialTheme.typography.labelSmall, maxLines = 1,
                                                modifier = Modifier.alpha(if (variant.showsDown) 1f else 0.38f),
                                                textDecoration = TextDecoration.Underline.takeIf { boundDown == null && "down.$key" in follows },
                                                color = if (boundDown != null) MaterialTheme.colorScheme.primary else Color.Unspecified)
                                        }
                                        if (hasExtra) {
                                            Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(5.dp)
                                                .background(MaterialTheme.colorScheme.primary, CircleShape))
                                        }
                                    }
                                }
                            }

                            if (isLastLetterRow) {
                                FunctionPreviewKey(
                                    keyId = "delete",
                                    label = "⌫",
                                    configured = charKeyValues["delete"].orEmpty(),
                                    selected = editing == "delete",
                                    enabled = loaded && !busy,
                                    onClick = { editing = "delete"; message = "" },
                                    modifier = Modifier.weight(1.35f).height(62.dp),
                                )
                            } else if (units < rowSlots - 1e-3) {
                                Spacer(Modifier.weight(((rowSlots - units) / 2).toFloat()))
                            }
                        }
                    }

                    // 完整底行：!@# / 123 / 逗号 / 空格 / 句号 / 语言切换 / 回车
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        FunctionPreviewKey(
                            keyId = "symbol",
                            label = "!@#",
                            configured = charKeyValues["symbol"].orEmpty(),
                            selected = editing == "symbol",
                            enabled = loaded && !busy,
                            onClick = { editing = "symbol"; message = "" },
                            modifier = Modifier.weight(1.2f).height(46.dp),
                        )
                        FunctionPreviewKey(
                            keyId = "number",
                            label = "123",
                            configured = charKeyValues["number"].orEmpty(),
                            selected = editing == "number",
                            enabled = loaded && !busy,
                            onClick = { editing = "number"; message = "" },
                            modifier = Modifier.weight(1.1f).height(46.dp),
                        )
                        FunctionPreviewKey(
                            keyId = ",",
                            label = if (english) "," else "，",
                            configured = charKeyValues[","].orEmpty(),
                            selected = editing == ",",
                            enabled = loaded && !busy,
                            onClick = { editing = ","; message = "" },
                            modifier = Modifier.weight(0.9f).height(46.dp),
                        )
                        FunctionPreviewKey(
                            keyId = "space",
                            label = "空格",
                            configured = charKeyValues["space"].orEmpty(),
                            selected = editing == "space",
                            enabled = loaded && !busy,
                            onClick = { editing = "space"; message = "" },
                            modifier = Modifier.weight(3.1f).height(46.dp),
                        )
                        FunctionPreviewKey(
                            keyId = ".",
                            label = if (english) "." else "。",
                            configured = charKeyValues["."].orEmpty(),
                            selected = editing == ".",
                            enabled = loaded && !busy,
                            onClick = { editing = "."; message = "" },
                            modifier = Modifier.weight(0.9f).height(46.dp),
                        )
                        FunctionPreviewKey(
                            keyId = "earth",
                            label = "🌐",
                            configured = charKeyValues["earth"].orEmpty(),
                            selected = editing == "earth",
                            enabled = loaded && !busy,
                            onClick = { editing = "earth"; message = "" },
                            modifier = Modifier.weight(1.0f).height(46.dp),
                        )
                        FunctionPreviewKey(
                            keyId = "enter",
                            label = "↵",
                            configured = charKeyValues["enter"].orEmpty(),
                            selected = editing == "enter",
                            enabled = loaded && !busy,
                            onClick = { editing = "enter"; message = "" },
                            modifier = Modifier.weight(1.5f).height(46.dp),
                        )
                    }
                }

                // 「编辑」与「预设方案」
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    OutlinedButton(
                        onClick = { rowInput = true; message = "" },
                        enabled = loaded && !busy,
                        modifier = Modifier.testTag("symbol-row-input"),
                    ) { Text("编辑") }
                    OutlinedButton(
                        onClick = { choosingPreset = true; message = "" },
                        enabled = loaded && !busy,
                        modifier = Modifier.testTag("symbol-presets"),
                    ) { Text("预设方案") }
                }
            }

            if (message.isNotEmpty()) {
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    // 单个按键编辑弹窗（所有按键统一 4 向拂动 + \cyNone + 长按气泡 + 按钮列表 + 底部完整预览）
    editing?.takeIf { side == null && loaded }?.let { key ->
        val letterSet = if (merged == null) QwertySwipeSymbols.keys.map(Char::toString).toSet()
            else boardRows.flatten().toSet()
        val isLetterBoardKey = key in letterSet
        val initialItems = if (isLetterBoardKey) {
            KeySymbolConfigCodec.fromSlots4(
                up = values["up.$key"].orEmpty(),
                down = values["down.$key"].orEmpty(),
                left = horizValues["left.$key"].orEmpty(),
                right = horizValues["right.$key"].orEmpty(),
                extras = longPressValues[key].orEmpty(),
            )
        } else {
            charKeyValues[key].orEmpty()
        }
        KeySymbolDialog(
            key = key,
            keyTitle = keyDisplayTitle(key, english),
            initialItems = initialItems,
            onDismiss = { editing = null },
            onDone = { parsedItems ->
                editing = null
                if (isLetterBoardKey) {
                    val up = parsedItems.getOrNull(0).orEmpty()
                    val down = parsedItems.getOrNull(1).orEmpty()
                    val left = parsedItems.getOrNull(2).orEmpty()
                    val right = parsedItems.getOrNull(3).orEmpty()
                    val extras = parsedItems.drop(4).filter { it.isNotEmpty() }.distinct()
                    val nextValues = values + ("up.$key" to up) + ("down.$key" to down)
                    val nextHoriz = horizValues.toMutableMap().apply {
                        if (left.isEmpty()) remove("left.$key") else put("left.$key", left)
                        if (right.isEmpty()) remove("right.$key") else put("right.$key", right)
                    }
                    val keepFollow = merged == null && !english && follows.isNotEmpty()
                    val nextFollows = if (merged == null && !english) {
                        followOverrides +
                            ("up.$key" to (keepFollow && QwertySwipeSymbols.hasWidthPair(up))) +
                            ("down.$key" to (keepFollow && QwertySwipeSymbols.hasWidthPair(down)))
                    } else followOverrides
                    val nextLong = if (extras.isEmpty()) longPressValues - key else longPressValues + (key to extras)
                    persist(nextValues, swipes, "", nextFollows, nextLong, charKeyValues, nextHoriz)
                } else {
                    val cleaned = parsedItems.dropLastWhile { it.isEmpty() }
                    val nextChars = if (cleaned.none { it.isNotEmpty() }) charKeyValues - key else charKeyValues + (key to cleaned)
                    if (nextChars != charKeyValues) {
                        persist(values, swipes, "", followOverrides, longPressValues, nextChars, horizValues)
                    }
                }
            },
        )
    }

    if (rowInput) {
        val initialSchemeCode = exportCurrentBoardCode()
        KeySymbolCodeDialog(
            title = tabName,
            initialCode = initialSchemeCode,
            onDismiss = { rowInput = false },
            onApply = { parsedEntries ->
                rowInput = false
                applyParsedEntries(parsedEntries, "已应用配置")
            },
        )
    }

    if (choosingPreset) {
        KeySymbolPresetDialog(
            showQwertyBuiltIns = merged == null,
            userPresets = userPresets,
            onDismiss = { choosingPreset = false },
            onSelectDefault = {
                choosingPreset = false
                resetLetters()
            },
            onSaveCurrentAsNew = {
                choosingPreset = false
                savingNewPreset = true
            },
            onSelectBuiltIn = { preset ->
                choosingPreset = false
                if (preset.code == null) {
                    resetLetters()
                } else {
                    val parsed = KeySymbolConfigCodec.parseSchemeCode(preset.code)
                    val emptyBase = QwertySwipeSymbols.slotIds.associateWith { "" }
                    val applied = CustomKeySymbols.applySchemeEntries(parsed.entries, emptyBase, fourWay = false)
                    persist(applied.qwertyValues, swipes, "已应用「${preset.name}」", followOverrides, applied.letterExtras, applied.charKeys, emptyMap())
                }
            },
            onSelectUserPreset = { preset ->
                choosingPreset = false
                val parsed = KeySymbolConfigCodec.parseSchemeCode(preset.code)
                applyParsedEntries(parsed.entries, "已应用「${preset.name}」")
            },
            onEditUserPreset = { preset ->
                choosingPreset = false
                editingUserPreset = preset
            },
            onDeleteUserPreset = { preset ->
                CustomKeySymbols.deleteUserPreset(context, preset.id)
                userPresets = CustomKeySymbols.loadUserPresets(context, boardTag)
                message = "已删除方案「${preset.name}」"
            },
        )
    }

    if (savingNewPreset) {
        var presetName by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { savingNewPreset = false },
            title = { Text("保存当前为新方案") },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text("方案名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("symbol-new-preset-name"),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = presetName.trim().isNotEmpty(),
                    onClick = {
                        val clean = presetName.trim()
                        val created = CustomKeySymbols.UserPreset(
                            id = "user_${System.currentTimeMillis()}",
                            name = clean,
                            boardTag = boardTag,
                            code = exportCurrentBoardCode(),
                        )
                        CustomKeySymbols.saveUserPreset(context, created)
                        userPresets = CustomKeySymbols.loadUserPresets(context, boardTag)
                        savingNewPreset = false
                        message = "已保存方案「$clean」"
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { savingNewPreset = false }) { Text("取消") }
            },
        )
    }

    editingUserPreset?.let { preset ->
        var editName by remember(preset.id) { mutableStateOf(preset.name) }
        var editCode by remember(preset.id) { mutableStateOf(preset.code) }
        val parsed = remember(editCode) { KeySymbolConfigCodec.parseSchemeCode(editCode) }
        AlertDialog(
            onDismissRequest = { editingUserPreset = null },
            title = { Text("编辑方案") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("方案名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = editCode,
                        onValueChange = { editCode = it },
                        label = { Text("方案代码") },
                        textStyle = TextStyle(fontFamily = FontFamily.Monospace),
                        minLines = 8,
                        maxLines = 14,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (parsed.errors.isNotEmpty()) {
                        Text(parsed.errors.first(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editName.trim().isNotEmpty() && parsed.errors.isEmpty(),
                    onClick = {
                        val updated = preset.copy(name = editName.trim(), code = editCode)
                        CustomKeySymbols.saveUserPreset(context, updated)
                        userPresets = CustomKeySymbols.loadUserPresets(context, boardTag)
                        editingUserPreset = null
                        message = "已更新方案「${updated.name}」"
                    },
                ) { Text("保存") }
            },
            dismissButton = {
                TextButton(onClick = { editingUserPreset = null }) { Text("取消") }
            },
        )
    }
}

private val FOURTEEN = InputLayout.MERGED14.id
private const val SYMBOL_PANEL_TARGET = "symbol_panel"

private fun keyDisplayTitle(key: String, english: Boolean): String = when (key) {
    "shift" -> "Shift 键 (⇧)"
    "delete" -> "退格/删除键 (⌫)"
    "symbol" -> "符号键 (!@#)"
    "number" -> "数字键 (123)"
    "space" -> "空格键"
    "earth" -> "语言切换键 (🌐)"
    "enter" -> "回车键 (↵)"
    "," -> if (english) "逗号键 (,)" else "逗号键 (，)"
    "." -> if (english) "句号键 (.)" else "句号键 (。)"
    else -> key.uppercase()
}

@Composable
private fun FunctionPreviewKey(
    keyId: String,
    label: String,
    configured: List<String>,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .testTag("symbol-editor-key:$keyId")
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(
                Modifier.fillMaxSize().padding(horizontal = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
                val hint = configured.firstOrNull { it.isNotEmpty() }?.let(KeySymbolConfigCodec::displayLabel)
                if (!hint.isNullOrEmpty()) {
                    Text(
                        hint,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            if (configured.any { it.isNotEmpty() }) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .padding(3.dp)
                        .size(4.dp)
                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                )
            }
        }
    }
}

/**
 * 统一按键扩展编辑弹窗：
 * - 前 4 项为上拂、下拂、左拂、右拂，空位为 `\cyNone`，第 5 项起为长按气泡；
 * - 按钮列表点击即插入转义/动作；
 * - 最下方完整预览：`上拂 a` `下拂 b` `左拂 \cyNone` `右拂 c` `d` `eve`。
 */
@Composable
private fun KeySymbolDialog(
    key: String,
    keyTitle: String,
    initialItems: List<String>,
    onDismiss: () -> Unit,
    onDone: (List<String>) -> Unit,
) {
    val initialText = remember(key, initialItems) { KeySymbolConfigCodec.formatValue4(initialItems) }
    var configText by rememberSaveable(key) { mutableStateOf(initialText) }
    val parsed = remember(configText) { KeySymbolConfigCodec.parseValue(configText) }
    val changed = configText != initialText
    var leaving by remember(key) { mutableStateOf(false) }

    fun insertToken(token: String) {
        configText = when {
            configText.isEmpty() -> token
            configText.endsWith(";") -> configText + token
            else -> "$configText;$token"
        }
    }

    AlertDialog(
        onDismissRequest = { if (changed) leaving = true else onDismiss() },
        modifier = Modifier.testTag("symbol-editor-dialog"),
        title = { Text(keyTitle) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = configText,
                    onValueChange = { configText = it },
                    singleLine = true,
                    label = { Text("扩展配置") },
                    placeholder = { Text("a;b;\\cyNone;c;d;eve（前4位上下左右，空为 \\cyNone）") },
                    supportingText = {
                        Text("默认单字拆分，含 ; 按 ; 分隔，\\ 转义；前4项为上拂/下拂/左拂/右拂，其余为长按气泡", style = MaterialTheme.typography.bodySmall)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("symbol-editor-long-press"),
                )

                Text("点击插入操作 / 特殊字符", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val quickInserts = remember {
                    buildList {
                        KeySymbolConfigCodec.actionEscapes.forEach { add(it.label to it.token) }
                        add("半角空格" to "\\s")
                        add("全宽空格" to "\\w")
                        add("缩进" to "\\t")
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickInserts.chunked(4).forEach { chunk ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            chunk.forEach { (label, token) ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.weight(1f).clickable { insertToken(token) },
                                ) {
                                    Text(
                                        text = label,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                            repeat(4 - chunk.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }

                // 最下方完整预览：上拂 / 下拂 / 左拂 / 右拂 + 长按气泡项
                if (parsed.isNotEmpty()) {
                    HorizontalDivider()
                    Text("预览", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val directionNames = listOf("上拂", "下拂", "左拂", "右拂")
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val previewCount = maxOf(parsed.size, if (parsed.size > 2) 4 else parsed.size)
                        for (idx in 0 until previewCount) {
                            val rawSym = parsed.getOrNull(idx).orEmpty()
                            val shown = if (rawSym.isEmpty()) KeySymbolConfigCodec.NONE_TOKEN
                                else KeySymbolConfigCodec.displayLabel(rawSym)
                            val label = if (idx < directionNames.size) "${directionNames[idx]} $shown" else shown
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (rawSym.isEmpty()) MaterialTheme.colorScheme.surfaceVariant
                                else MaterialTheme.colorScheme.secondaryContainer,
                            ) {
                                Text(
                                    text = label,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (rawSym.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
                                    else MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onDone(parsed) }) { Text("完成") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
    if (leaving) UnsavedChangesDialog(
        onSave = { leaving = false; onDone(parsed) },
        onDiscard = { leaving = false; onDismiss() },
        onKeepEditing = { leaving = false },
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
                Text("每行 key = value，# 为注释。前 4 项对应上/下/左/右拂动（空位用 \\cyNone），其余为长按气泡。",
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
    showQwertyBuiltIns: Boolean,
    userPresets: List<CustomKeySymbols.UserPreset>,
    onDismiss: () -> Unit,
    onSelectDefault: () -> Unit,
    onSaveCurrentAsNew: () -> Unit,
    onSelectBuiltIn: (KeySymbolPresets.Preset) -> Unit,
    onSelectUserPreset: (CustomKeySymbols.UserPreset) -> Unit,
    onEditUserPreset: (CustomKeySymbols.UserPreset) -> Unit,
    onDeleteUserPreset: (CustomKeySymbols.UserPreset) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("symbol-presets-dialog"),
        title = { Text("预设方案") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().testTag("symbol-preset:cyime_default")
                        .clickable(onClick = onSelectDefault),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("CyIME 默认", style = MaterialTheme.typography.titleSmall)
                        Text("恢复当前面板默认方案", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                OutlinedButton(
                    onClick = onSaveCurrentAsNew,
                    modifier = Modifier.fillMaxWidth().testTag("symbol-preset:save_current"),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("保存当前为新方案")
                }

                if (userPresets.isNotEmpty()) {
                    Text("已保存的方案", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    userPresets.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().testTag("symbol-user-preset:${preset.id}")
                                .clickable { onSelectUserPreset(preset) },
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(preset.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                IconButton(onClick = { onEditUserPreset(preset) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "编辑方案")
                                }
                                IconButton(onClick = { onDeleteUserPreset(preset) }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "删除方案")
                                }
                            }
                        }
                    }
                }

                if (showQwertyBuiltIns) {
                    Text("内置方案", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    KeySymbolPresets.all.filter { it.code != null }.forEach { preset ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth().testTag("symbol-preset:${preset.id}")
                                .clickable { onSelectBuiltIn(preset) },
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(preset.name, style = MaterialTheme.typography.titleSmall)
                                Text(preset.description, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
internal fun UnsavedChangesDialog(onSave: () -> Unit, onDiscard: () -> Unit, onKeepEditing: () -> Unit) {
    AlertDialog(
        onDismissRequest = onKeepEditing,
        modifier = Modifier.testTag("symbol-unsaved-dialog"),
        title = { Text("改的还没保存") },
        text = { Text("要保存这次的修改吗？") },
        confirmButton = { TextButton(onClick = onSave, modifier = Modifier.testTag("symbol-unsaved-save")) { Text("保存") } },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard, modifier = Modifier.testTag("symbol-unsaved-discard")) { Text("不保存") }
                TextButton(onClick = onKeepEditing, modifier = Modifier.testTag("symbol-unsaved-keep")) { Text("接着改") }
            }
        },
    )
}

@Composable
private fun SymbolSwitchRow(
    title: String,
    description: String,
    checked: Boolean,
    tag: String,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled, colors = settingsSwitchColors())
    }
}
