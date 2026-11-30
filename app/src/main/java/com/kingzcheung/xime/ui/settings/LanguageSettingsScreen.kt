package com.kingzcheung.xime.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.twotone.Abc
import androidx.compose.material.icons.twotone.Download
import androidx.compose.material.icons.twotone.FolderOpen
import androidx.compose.material.icons.twotone.Inventory
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.Translate
import androidx.compose.material.icons.twotone.ViewModule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.kingzcheung.xime.settings.*
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.menubar.dragOrderItem
import com.kingzcheung.xime.ui.menubar.rememberDragOrder
import com.kingzcheung.xime.ui.theme.MaterialLevel
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.ui.theme.visualMaterial
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface LanguagePage {
    data object List : LanguagePage
    data object AddLanguage : LanguagePage
    data class Detail(
        val language: InputLanguage,
        val addedNow: Boolean = false,
        val previousSchemaId: String? = null,
    ) : LanguagePage
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguageSettingsContent(
    onOpenSchemaResources: () -> Unit = {},
    onOpenDoublePinyin: () -> Unit = {},
    onOpenChineseInput: () -> Unit = {},
    onOpenEnglishInput: () -> Unit = {},
    onImportSchema: () -> Unit = {},
    onOpenRimeFileBrowser: () -> Unit = {},
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var languages by remember { mutableStateOf(LanguagePreferences.enabled(context)) }
    var orderedLanguages by remember { mutableStateOf(InputModes.languageOrder(context)) }
    var saving by remember { mutableStateOf(false) }
    var editMode by rememberSaveable { mutableStateOf(false) }
    var page by remember { mutableStateOf<LanguagePage>(LanguagePage.List) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val profilesModel: com.kingzcheung.xime.viewmodel.SchemaSettingsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val profilesState by profilesModel.uiState.collectAsState()
    var remembered by remember { mutableStateOf(InputModes.rememberedModes(context)) }
    val availableProfiles = InputModes.ordered(
        context,
        profilesState.allSchemas
            .filter { it.schemaId in profilesState.enabledSchemas }
            .map { it.toSchemaInfo() },
    )
    // 键盘里的方案面板用同一个 [SchemaPicking.offered]，两边列的方案一样（11-22）。
    val pickableProfiles = InputModes.ordered(
        context,
        SchemaPicking.offered(profilesState.allSchemas.map { it.toSchemaInfo() }, profilesState.enabledSchemas),
    )
    val dragOrder = rememberDragOrder(orderedLanguages.map { it.id }) { ids ->
        InputModes.saveLanguageOrder(context, ids)
        orderedLanguages = InputModes.languageOrder(context)
    }

    fun reloadAll() {
        languages = LanguagePreferences.enabled(context)
        orderedLanguages = InputModes.languageOrder(context)
        profilesModel.refresh()
        remembered = InputModes.rememberedModes(context)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        reloadAll()
    }
    DisposableEffect(Unit) {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == LanguagePreferences.SCHEMAS_READY_KEY ||
                key == com.kingzcheung.xime.rime.RimeConfigHelper.DEPLOYMENT_REVISION ||
                key == LanguagePreferences.KEY
            ) {
                reloadAll()
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    fun applyProfileSelection(language: InputLanguage, entry: SchemaInfo) {
        InputModes.selectProfile(context, entry)
        remembered = remembered + (language to entry.schemaId)
        val current = SettingsPreferences.getCurrentSchema(context)
        val active = current.isNotBlank() &&
            !com.kingzcheung.xime.ui.keyboard.isHandwritingSchema(current) &&
            InputModes.languageOf(current, availableProfiles) == language
        if (entry.schemaId == InputModes.ENGLISH) {
            message = "已保存：${language.displayName} · ${entry.selectionLabel}，下次切换到该语言时使用"
        } else if (entry.schemaId in profilesState.enabledSchemas) {
            if (active) {
                SettingsPreferences.setCurrentSchema(context, entry.schemaId, language)
                ImeSchemaRequests.pick(entry.schemaId)
            }
            message = "已保存：${language.displayName} · ${entry.selectionLabel}，" +
                if (active) "键盘跟着换" else "下次切换到该语言时使用"
        } else if (!saving) {
            scope.launch {
                saving = true
                try {
                    withContext(Dispatchers.IO) { SchemaPicking.enable(context, entry.schemaId) }
                    profilesModel.refresh()
                    profilesModel.deploySchema {
                        if (active) {
                            SettingsPreferences.setCurrentSchema(context, entry.schemaId, language)
                            ImeSchemaRequests.pick(entry.schemaId)
                        }
                    }
                    message = "已打开：${language.displayName} · ${entry.selectionLabel}，" +
                        if (active) "几秒后键盘自动换上" else "下次切换到该语言时使用"
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    message = error.message ?: "打开方案失败，请稍后再试"
                } finally {
                    saving = false
                }
            }
        }
    }

    fun setLanguageEnabled(language: InputLanguage, enabled: Boolean, onDone: () -> Unit = {}) {
        if (saving || language == InputLanguage.ENGLISH && !enabled) return
        scope.launch {
            saving = true
            try {
                withContext(Dispatchers.IO) { LanguagePreferences.save(context, language, enabled) }
                reloadAll()
                message = if (enabled) "已添加${language.displayName}" else "已移除${language.displayName}，已下载词库保留"
                onDone()
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message = error.message ?: "保存失败，请稍后再试"
            } finally {
                saving = false
            }
        }
    }

    BackHandler(enabled = page !is LanguagePage.List) {
        page = LanguagePage.List
    }

    when (val current = page) {
        LanguagePage.List -> {
            KeyboardSettingsScaffold(
                title = "语言与方案",
                onBack = onBack,
                preview = true,
                modifier = Modifier.testTag("language-settings"),
                actions = {
                    IconButton(
                        onClick = { editMode = !editMode },
                        modifier = Modifier.testTag("language-edit-toggle"),
                    ) {
                        Icon(
                            imageVector = if (editMode) Icons.Default.Check else Icons.Default.Edit,
                            contentDescription = if (editMode) "完成排序与管理" else "编辑语言顺序与移除",
                        )
                    }
                },
            ) { modifier ->
                SettingsSearchAutoScroll(dragOrder.list)
                // 只列当前真启用的语言，按拖动顺序排，避免 LazyColumn 重复 key。
                val enabledIds = (dragOrder.order + orderedLanguages.map { it.id })
                    .distinct()
                    .filter { id -> languages.any { it.id == id } }
                LazyColumn(
                    modifier = modifier
                        .settingsGutterScroll(dragOrder.list)
                        .testTag("language-settings-list")
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    state = dragOrder.list,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = keyboardPreviewContentPadding(),
                ) {
                    item(key = "languages-header") {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "键盘语言和布局",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                if (editMode) "按住拖动调整顺序，点右侧图标可移除语言"
                                else "点开语言配置布局、方案与专属设置",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    items(enabledIds, key = { it }) { id ->
                        val language = InputLanguage.entries.first { it.id == id }
                        val selected = InputProfileSelection.preferred(
                            availableProfiles,
                            language,
                            remembered[language],
                            profilesState.currentSchema,
                        )
                        val canRemove = language != InputLanguage.ENGLISH && !saving
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("language-drag:${language.id}")
                                .then(dragOrderItem(dragOrder, id, enabledIds.size > 1 && !saving)),
                            shape = RoundedCornerShape(12.dp),
                            border = if (dragOrder.dragging == id) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            color = if (dragOrder.dragging == id) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("language-${language.id}")
                                    .visualMaterial(VisualStyles.current, 12.dp, level = MaterialLevel.RAISED)
                                    .heightIn(min = 68.dp)
                                    .clickable(enabled = !editMode) {
                                        page = LanguagePage.Detail(
                                            language = language,
                                            addedNow = false,
                                            previousSchemaId = selected?.schemaId,
                                        )
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f).padding(end = 12.dp)) {
                                    Text(language.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        selected?.selectionLabel ?: "正在准备可用组合",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (editMode) {
                                    if (canRemove) {
                                        IconButton(
                                            onClick = { setLanguageEnabled(language, false) },
                                            modifier = Modifier.testTag("language-remove:${language.id}"),
                                        ) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "移除${language.displayName}",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                    Icon(
                                        Icons.Default.DragHandle,
                                        contentDescription = "拖动调整顺序",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "配置${language.displayName}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    item(key = "add-keyboard-button") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.Start,
                        ) {
                            FilledTonalButton(
                                onClick = {
                                    searchQuery = ""
                                    page = LanguagePage.AddLanguage
                                },
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier.testTag("language-add-button"),
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("添加键盘")
                            }
                        }
                    }

                    item(key = "schema-and-config") {
                        SettingsSection(title = "方案与配置") {
                            SettingsItem(
                                Icons.TwoTone.Inventory,
                                "方案列表",
                                "导入、启用、停用和排序输入方案",
                                onClick = onOpenSchemaResources,
                                showArrow = true,
                            )
                            HorizontalDivider()
                            SettingsItem(
                                Icons.TwoTone.FolderOpen,
                                "RIME 配置文件",
                                "查看、编辑或管理 Rime 配置文件",
                                onClick = onOpenRimeFileBrowser,
                                showArrow = true,
                            )
                            HorizontalDivider()
                            SettingsItem(
                                Icons.TwoTone.Refresh,
                                "重新部署",
                                if (profilesState.isDeploying) "正在重新部署 Rime 方案，请稍候..."
                                else "重新编译当前 Rime 方案与配置",
                                status = if (profilesState.isDeploying) "部署中" else null,
                                onClick = {
                                    if (!profilesState.isDeploying) {
                                        message = "正在重新部署..."
                                        profilesModel.deploySchema {
                                            reloadAll()
                                            message = "重新部署完成"
                                        }
                                    }
                                },
                            )
                            HorizontalDivider()
                            SettingsItem(
                                Icons.TwoTone.ViewModule,
                                "双拼方案",
                                "选择双拼方案，或自建方案",
                                onClick = onOpenDoublePinyin,
                                showArrow = true,
                            )
                        }
                    }

                    // 没写语言的导入方案（声笔等，GitHub #86）：在这里选一次语言，字母布局、语音、手写跟着走。
                    val unlabeled = profilesState.allSchemas.filter { it.languageAssignable }
                    if (unlabeled.isNotEmpty()) {
                        item(key = "imported-schema-language") {
                            var picking by remember { mutableStateOf<SchemaMeta?>(null) }
                            SettingsSection(title = "导入方案的语言") {
                                unlabeled.forEachIndexed { index, schema ->
                                    if (index > 0) HorizontalDivider()
                                    SettingsItem(
                                        Icons.TwoTone.Translate,
                                        schema.name,
                                        "方案没标语言，点开选择",
                                        onClick = { picking = schema },
                                        showArrow = true,
                                        status = if (schema.languageChosen || schema.language == InputLanguage.UNSPECIFIED) {
                                            schema.language.displayName
                                        } else {
                                            "${schema.language.displayName}(自动)"
                                        },
                                        searchKey = "导入方案的语言:${schema.schemaId}",
                                    )
                                }
                            }
                            picking?.let { target ->
                                SchemaLanguageDialog(
                                    target,
                                    onChosen = { language ->
                                        picking = null
                                        profilesModel.setSchemaLanguage(target.schemaId, language) {
                                            reloadAll()
                                            message = if (language == null) "已改回未标注语言"
                                            else "已设为${language.displayName}，切到这个方案时生效"
                                        }
                                    },
                                    onDismiss = { picking = null },
                                )
                            }
                        }
                    }

                    val reportText = profilesState.deployReport?.takeIf { it.isNotBlank() } ?: message
                    if (reportText.isNotEmpty()) {
                        item(key = "status-message") {
                            Text(
                                reportText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }

        LanguagePage.AddLanguage -> {
            KeyboardSettingsScaffold(
                title = "添加键盘",
                onBack = { page = LanguagePage.List },
                preview = false,
                modifier = Modifier.testTag("language-add-screen"),
            ) { modifier ->
                val trimmed = searchQuery.trim()
                val suggested = remember(languages) {
                    val priority = listOf(
                        InputLanguage.CHINESE,
                        InputLanguage.JAPANESE,
                        InputLanguage.KOREAN,
                        InputLanguage.ENGLISH,
                    )
                    val disabled = InputLanguage.supported.filter { it !in languages }
                    (priority.filter { it in disabled } + disabled).distinct().take(3)
                }
                val filtered = remember(trimmed) {
                    if (trimmed.isEmpty()) InputLanguage.supported
                    else InputLanguage.supported.filter {
                        it.displayName.contains(trimmed, ignoreCase = true) ||
                            it.id.contains(trimmed, ignoreCase = true)
                    }
                }
                LazyColumn(
                    modifier = modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "search-bar") {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth().testTag("language-search-input"),
                            placeholder = { Text("搜索语言") },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "清除")
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                        )
                    }

                    if (trimmed.isEmpty() && suggested.isNotEmpty()) {
                        item(key = "suggested-header") {
                            Text(
                                "建议的语言",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                            )
                        }
                        items(suggested, key = { "suggested:${it.id}" }) { language ->
                            AddLanguageRow(
                                language = language,
                                enabled = language in languages,
                                busy = saving,
                                onClick = {
                                    setLanguageEnabled(language, true) {
                                        page = LanguagePage.Detail(language, addedNow = true, previousSchemaId = null)
                                    }
                                },
                            )
                        }
                    }

                    item(key = "all-header") {
                        Text(
                            "所有语言",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
                        )
                    }

                    items(filtered, key = { "all:${it.id}" }) { language ->
                        val alreadyEnabled = language in languages
                        AddLanguageRow(
                            language = language,
                            enabled = alreadyEnabled,
                            busy = saving,
                            onClick = {
                                if (alreadyEnabled) {
                                    page = LanguagePage.Detail(
                                        language = language,
                                        addedNow = false,
                                        previousSchemaId = remembered[language],
                                    )
                                } else {
                                    setLanguageEnabled(language, true) {
                                        page = LanguagePage.Detail(language, addedNow = true, previousSchemaId = null)
                                    }
                                }
                            },
                        )
                    }

                    if (filtered.isEmpty()) {
                        item(key = "no-match") {
                            Text(
                                "没有找到匹配的语言",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }

        is LanguagePage.Detail -> {
            val language = current.language
            val selected = InputProfileSelection.preferred(
                availableProfiles,
                language,
                remembered[language],
                profilesState.currentSchema,
            )
            KeyboardSettingsScaffold(
                title = language.displayName,
                onBack = { page = LanguagePage.List },
                preview = true,
                modifier = Modifier.testTag("language-detail:${language.id}"),
            ) { modifier ->
                Column(modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = keyboardPreviewContentPadding(),
                    ) {
                        item(key = "profile-selector-card") {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .visualMaterial(VisualStyles.current, 12.dp, level = MaterialLevel.RAISED)
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        selected?.let { "${it.profile.layout.displayName} - ${it.schemeLabel}" } ?: "布局与方案",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    if (selected != null) {
                                        InputProfileSelectors(pickableProfiles, selected) { entry ->
                                            applyProfileSelection(language, entry)
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                            )
                                            Text(
                                                "正在准备可用组合...",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (language == InputLanguage.JAPANESE) {
                                        JapanesePackStatus()
                                    }
                                    LetterLanguage.of(language)?.let {
                                        WordListStatus(it)
                                    }
                                }
                            }
                        }

                        if (language == InputLanguage.CHINESE) {
                            item(key = "chinese-language-settings") {
                                SettingsSection(title = "语言设置") {
                                    SettingsItem(
                                        Icons.TwoTone.Translate,
                                        "中文输入",
                                        "繁体、生僻字、拼音纠错、模糊音",
                                        onClick = onOpenChineseInput,
                                        showArrow = true,
                                    )
                                    HorizontalDivider()
                                    SettingsItem(
                                        Icons.TwoTone.ViewModule,
                                        "双拼方案",
                                        "选择双拼方案，或自建方案",
                                        onClick = onOpenDoublePinyin,
                                        showArrow = true,
                                    )
                                }
                            }
                        } else if (language == InputLanguage.ENGLISH) {
                            item(key = "english-layout-variant") {
                                var variant by remember { mutableStateOf(SettingsPreferences.getEnglishLayoutVariant(context)) }
                                SettingsSection(title = "布局与方案") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        listOf("qwerty" to "QWERTY", "pc" to "PC").forEach { (id, label) ->
                                            FilterChip(
                                                selected = variant == id,
                                                onClick = {
                                                    variant = id
                                                    SettingsPreferences.setEnglishLayoutVariant(context, id)
                                                    if (id == "pc") {
                                                        SettingsPreferences.setNumberRowEnabled(context, true)
                                                    }
                                                },
                                                label = { Text(label) },
                                                modifier = Modifier.weight(1f).testTag("english-layout:$id"),
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    SettingsItem(
                                        Icons.TwoTone.Abc,
                                        "英文输入",
                                        "自动切英文、自动加空格、邮箱后缀",
                                        onClick = onOpenEnglishInput,
                                        showArrow = true,
                                    )
                                }
                            }
                        } else if (language == InputLanguage.JAPANESE) {
                            item(key = "japanese-layout-settings") {
                                var half12 by remember { mutableStateOf(SettingsPreferences.isJapaneseHalfWidthSpace(context, "12key")) }
                                var swapStarHash by remember { mutableStateOf(SettingsPreferences.isJapaneseSwapStarHash(context)) }
                                var halfQwerty by remember { mutableStateOf(SettingsPreferences.isJapaneseHalfWidthSpace(context, "qwerty")) }
                                var halfGodan by remember { mutableStateOf(SettingsPreferences.isJapaneseHalfWidthSpace(context, "godan")) }
                                var halfGojuon by remember { mutableStateOf(SettingsPreferences.isJapaneseHalfWidthSpace(context, "gojuon")) }
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SettingsSection(title = "布局 - 12键假名") {
                                        SettingsToggleItem(
                                            icon = Icons.TwoTone.Translate,
                                            title = "使用半角空格",
                                            subtitle = "12键假名下按空格输入半角空格",
                                            checked = half12,
                                            onCheckedChange = {
                                                half12 = it
                                                SettingsPreferences.setJapaneseHalfWidthSpace(context, "12key", it)
                                            },
                                            searchKey = "12键假名使用半角空格",
                                        )
                                        HorizontalDivider()
                                        SettingsToggleItem(
                                            icon = Icons.TwoTone.ViewModule,
                                            title = "*#互换",
                                            subtitle = "交换 12键假名底排符号键位置",
                                            checked = swapStarHash,
                                            onCheckedChange = {
                                                swapStarHash = it
                                                SettingsPreferences.setJapaneseSwapStarHash(context, it)
                                            },
                                        )
                                    }
                                    SettingsSection(title = "布局 - 26键QWERTY") {
                                        SettingsToggleItem(
                                            icon = Icons.TwoTone.Translate,
                                            title = "使用半角空格",
                                            subtitle = "26键QWERTY 日语下按空格输入半角空格",
                                            checked = halfQwerty,
                                            onCheckedChange = {
                                                halfQwerty = it
                                                SettingsPreferences.setJapaneseHalfWidthSpace(context, "qwerty", it)
                                            },
                                            searchKey = "26键日语使用半角空格",
                                        )
                                    }
                                    SettingsSection(title = "布局 - GODAN") {
                                        SettingsToggleItem(
                                            icon = Icons.TwoTone.Translate,
                                            title = "使用半角空格",
                                            subtitle = "GODAN 布局下按空格输入半角空格",
                                            checked = halfGodan,
                                            onCheckedChange = {
                                                halfGodan = it
                                                SettingsPreferences.setJapaneseHalfWidthSpace(context, "godan", it)
                                            },
                                            searchKey = "GODAN使用半角空格",
                                        )
                                    }
                                    SettingsSection(title = "布局 - 五十音") {
                                        SettingsToggleItem(
                                            icon = Icons.TwoTone.Translate,
                                            title = "使用半角空格",
                                            subtitle = "五十音布局下按空格输入半角空格",
                                            checked = halfGojuon,
                                            onCheckedChange = {
                                                halfGojuon = it
                                                SettingsPreferences.setJapaneseHalfWidthSpace(context, "gojuon", it)
                                            },
                                            searchKey = "五十音使用半角空格",
                                        )
                                    }
                                }
                            }
                        }

                        if (language != InputLanguage.ENGLISH) {
                            item(key = "remove-language-action") {
                                OutlinedButton(
                                    onClick = {
                                        setLanguageEnabled(language, false) {
                                            page = LanguagePage.List
                                        }
                                    },
                                    enabled = !saving,
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error,
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("language-detail-remove"),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("移除此语言")
                                }
                            }
                        }

                        if (message.isNotEmpty()) {
                            item(key = "detail-message") {
                                Text(
                                    message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // Gboard 风格底栏：当前选择 + 取消 / 完成
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            HorizontalDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    selected?.selectionLabel ?: language.displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = {
                                        if (current.addedNow) {
                                            setLanguageEnabled(language, false) {
                                                page = LanguagePage.List
                                            }
                                        } else {
                                            val prevId = current.previousSchemaId
                                            if (prevId != null && prevId != selected?.schemaId) {
                                                pickableProfiles.firstOrNull { it.schemaId == prevId }?.let { prev ->
                                                    applyProfileSelection(language, prev)
                                                }
                                            }
                                            page = LanguagePage.List
                                        }
                                    },
                                    enabled = !saving,
                                ) {
                                    Text("取消")
                                }
                                Button(
                                    onClick = { page = LanguagePage.List },
                                    enabled = !saving,
                                ) {
                                    Text("完成")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddLanguageRow(
    language: InputLanguage,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("language-add-item:${language.id}"),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .visualMaterial(VisualStyles.current, 12.dp, level = MaterialLevel.RAISED)
                .heightIn(min = 56.dp)
                .clickable(enabled = !busy, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                language.displayName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (enabled) {
                Text(
                    "已添加",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "添加${language.displayName}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal const val MORE_LANGUAGES_ROW = "more-languages"

/** 收进「更多语言」的：没开启的字母类语言（西、德、法、意、俄、韩语）。开着的、中文、日语照常列出。 */
internal fun foldedLanguages(rows: List<String>, enabled: Set<InputLanguage>): List<String> =
    rows.filter { id -> enabled.none { it.id == id } && InputLanguage.fromId(id)?.let { LetterLanguage.of(it) } != null }

/** 实际列出的行：收起时只到「更多语言」那一行，展开时它下面接着列这些语言。 */
internal fun languageListRows(rows: List<String>, enabled: Set<InputLanguage>, moreOpen: Boolean): List<String> {
    val folded = foldedLanguages(rows, enabled)
    if (folded.isEmpty()) return rows
    return rows.filterNot { it in folded } + MORE_LANGUAGES_ROW + (if (moreOpen) folded else emptyList())
}

@Composable
private fun MoreLanguagesRow(folded: List<String>, open: Boolean, onToggle: () -> Unit) {
    val names = folded.mapNotNull { InputLanguage.fromId(it)?.displayName }.joinToString("、")
    Surface(modifier = Modifier.fillMaxWidth().testTag("language-more"), shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().visualMaterial(VisualStyles.current, 12.dp, level = MaterialLevel.RAISED)
            .heightIn(min = 72.dp).clickable(onClick = onToggle).padding(16.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Text("更多语言", style = MaterialTheme.typography.titleMedium)
                Text(names, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, if (open) "收起更多语言" else "展开更多语言")
        }
    }
}

/** 语言卡片的顺序：启用的按拖动顺序，后面是没启用的；每种语言只出现一次（LazyColumn 的 key 不能重复）。 */
internal fun languageRows(enabledOrder: List<String>, enabled: Set<InputLanguage>): List<String> {
    val head = enabledOrder.distinct().filter { id -> enabled.any { it.id == id } }
    return head + InputLanguage.supported.map { it.id }.filterNot { it in head }
}
