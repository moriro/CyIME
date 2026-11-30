package com.kingzcheung.xime.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Apps
import androidx.compose.material.icons.twotone.AutoAwesome
import androidx.compose.material.icons.twotone.BlurOn
import androidx.compose.material.icons.twotone.BubbleChart
import androidx.compose.material.icons.twotone.FormatSize
import androidx.compose.material.icons.twotone.Image
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.Opacity
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.Straighten
import androidx.compose.material.icons.twotone.Style
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material.icons.twotone.ViewAgenda
import androidx.compose.material.icons.twotone.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kingzcheung.xime.settings.FrostedGlassPreferences
import com.kingzcheung.xime.settings.FrostedGlassProfiles
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.keyboard.rememberKeyboardInputPreferences
import com.kingzcheung.xime.ui.theme.KeyboardColorScheme
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.viewmodel.KeyEffectSettingsViewModel
import com.kingzcheung.xime.viewmodel.ThemeSettingsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeSettingsContent(
    onBack: () -> Unit,
    onThemeChanged: () -> Unit = {},
    onOpenCandidateStyle: () -> Unit = {},
    onOpenResize: () -> Unit = {},
    onOpenToolbarArrange: () -> Unit = {},
) {
    var subPage by rememberSaveable { mutableStateOf<String?>(null) }
    val searchRequest = SettingsSearchFocus.request
    LaunchedEffect(searchRequest) {
        if (searchRequest == null || subPage != null) return@LaunchedEffect
        val keys = searchRequest.keys
        val targetSub = when {
            keys.any { it in setOf("显示模式", "材质效果", "玻璃效果", "液态玻璃", "液态玻璃强度", "透明度与模糊", "配色方案", "背景图片", "自定义图片", "用自己的图片", "浅色遮罩", "深色遮罩", "动态背景", "轮播图片", "键盘不透明度", "角标不透明度", "拼音气泡不透明度", "透明度") } -> "material_color"
            keys.any { it in setOf("视觉样式", "按键形状", "键帽字母大小写", "功能键不显示提示字") } -> "key_style"
            keys.any { it in setOf("按键动效", "键内炫光", "键缝动效") } -> "key_visual"
            keys.any { it in setOf("键盘字体", "按键字号", "候选字大小", "拼音大小", "字体与字号") } -> "font_style"
            keys.any { it in setOf("右上角标显示", "左下角标显示", "上方角标提示", "下方角标提示", "双拼键位显示", "双拼键位提示", "十字拂动轮盘显示", "米字拂动轮盘显示", "点按气泡", "点按弹出气泡", "角标与气泡") } -> "corners_wheels_bubbles"
            keys.any { it in setOf("键盘顶部样式", "键盘底部样式", "底部圆角与透明导航栏", "键盘尺寸编辑", "工具栏编辑") } -> "keyboard_shape"
            keys.any { it in setOf("应用图标", "图标设置") } -> "icons"
            else -> null
        }
        if (targetSub != null) subPage = targetSub
    }
    SettingsSubPages(subPage, onBack = { subPage = null }) { shown ->
        ThemeSettingsPage(
            subPage = shown,
            onBack = onBack,
            onThemeChanged = onThemeChanged,
            onOpenSubPage = { subPage = it },
            closeSubPage = { subPage = null },
            onOpenCandidateStyle = onOpenCandidateStyle,
            onOpenResize = onOpenResize,
            onOpenToolbarArrange = onOpenToolbarArrange,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSettingsPage(
    subPage: String?,
    onBack: () -> Unit,
    onThemeChanged: () -> Unit,
    onOpenSubPage: (String) -> Unit,
    closeSubPage: () -> Unit,
    onOpenCandidateStyle: () -> Unit,
    onOpenResize: () -> Unit,
    onOpenToolbarArrange: () -> Unit,
) {
    val viewModel: ThemeSettingsViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val glass = FrostedGlassProfiles(
        rememberKeyboardInputPreferences(false).frostedGlass,
        rememberKeyboardInputPreferences(true).frostedGlass,
    )

    if (subPage == "icons") {
        IconSettingsContent(onBack = closeSubPage, onChanged = onThemeChanged)
        return
    }

    var previewTheme by remember { mutableStateOf<KeyboardColorScheme?>(null) }
    var showGlassSettings by remember { mutableStateOf(false) }

    val imageOn = uiState.colorTheme == com.kingzcheung.xime.ui.theme.CustomImageTheme.ID
    val schemeId = if (imageOn) com.kingzcheung.xime.ui.theme.CustomImageTheme.baseFor(context, uiState.colorTheme)
    else com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(uiState.colorTheme).id
    val schemes = uiState.colorThemes.filter { it.id != com.kingzcheung.xime.ui.theme.CustomImageTheme.ID }
    fun applyScheme(theme: KeyboardColorScheme) {
        if (imageOn && com.kingzcheung.xime.ui.theme.CustomImageTheme.canUnderlay(theme)) {
            com.kingzcheung.xime.ui.theme.CustomImageTheme.setBase(context, theme.id)
            com.kingzcheung.xime.ui.theme.KeyboardThemes.reload(context)
            viewModel.refreshThemes()
            viewModel.setColorTheme(com.kingzcheung.xime.ui.theme.CustomImageTheme.ID)
        } else viewModel.setColorTheme(theme.id)
    }

    val pageTitle = when (subPage) {
        "material_color" -> "材质配色"
        "key_style" -> "按键样式"
        "key_visual" -> "按键视效"
        "font_style" -> "字体样式"
        "corners_wheels_bubbles" -> "角标轮盘与气泡"
        "keyboard_shape" -> "键盘外形样式"
        else -> "主题与外观"
    }

    KeyboardSettingsScaffold(
        title = pageTitle,
        onBack = if (subPage != null) closeSubPage else onBack,
        preview = previewTheme == null && !showGlassSettings,
    ) { modifier ->
        val listState = rememberSettingsSearchListState()
        LazyColumn(
            state = listState,
            modifier = modifier.settingsGutterScroll(listState).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = keyboardPreviewContentPadding(top = 8.dp, bottom = 16.dp),
        ) {
            when (subPage) {
                null -> {
                    item {
                        SettingsSection(title = "外观") {
                            SettingsItem(
                                icon = Icons.TwoTone.Palette,
                                title = "材质配色",
                                subtitle = "显示模式、玻璃材质、配色方案、自定义图片与透明度",
                                onClick = { onOpenSubPage("material_color") },
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.Style,
                                title = "按键样式",
                                subtitle = "视觉样式、按键形状、字母大小写与提示字",
                                onClick = { onOpenSubPage("key_style") },
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.AutoAwesome,
                                title = "按键视效",
                                subtitle = "按键动效、键内炫光与键缝动效",
                                onClick = { onOpenSubPage("key_visual") },
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.ViewAgenda,
                                title = "候选框样式",
                                subtitle = "候选栏间距、按钮、注释、编码与拼音位置",
                                onClick = onOpenCandidateStyle,
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.FormatSize,
                                title = "字体样式",
                                subtitle = "键盘字体、导入字体、按键/候选/拼音字号",
                                onClick = { onOpenSubPage("font_style") },
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.BubbleChart,
                                title = "角标轮盘与气泡",
                                subtitle = "右上/左下角标、双拼键位、十字/米字轮盘与点按气泡",
                                onClick = { onOpenSubPage("corners_wheels_bubbles") },
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.ViewQuilt,
                                title = "键盘外形样式",
                                subtitle = "键盘顶部与底部样式、键盘尺寸编辑、工具栏编辑",
                                onClick = { onOpenSubPage("keyboard_shape") },
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.Apps,
                                title = "应用图标",
                                subtitle = if (com.kingzcheung.xime.ui.theme.IconAppearance.linked) "与视觉样式同步" else "独立选择",
                                onClick = { onOpenSubPage("icons") },
                                showArrow = true,
                            )
                        }
                    }
                }

                "material_color" -> {
                    item {
                        Text(
                            text = "显示模式",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )
                    }
                    item {
                        val currentTheme = uiState.colorThemes.firstOrNull { it.id == uiState.colorTheme }
                            ?: com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(uiState.colorTheme)
                        Row(
                            modifier = Modifier.settingsSearchAnchor("显示模式", bleed = 6.dp, bleedVertical = 6.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            KeyboardThemeCard(
                                theme = currentTheme,
                                glass = glass,
                                previewAspectRatio = 1.3f,
                                isSelected = uiState.darkMode == 2,
                                onClick = { changeAppearance(context, onThemeChanged) { viewModel.setDarkMode(2) } },
                                modifier = Modifier.weight(1f),
                                title = "跟随系统",
                            )
                            KeyboardThemeCard(
                                theme = currentTheme,
                                glass = glass,
                                previewAspectRatio = 1.3f,
                                title = "浅色",
                                isSelected = uiState.darkMode == 0,
                                previewDark = false,
                                onClick = { changeAppearance(context, onThemeChanged) { viewModel.setDarkMode(0) } },
                                modifier = Modifier.weight(1f),
                            )
                            KeyboardThemeCard(
                                theme = currentTheme,
                                glass = glass,
                                previewAspectRatio = 1.3f,
                                title = "深色",
                                isSelected = uiState.darkMode == 1,
                                previewDark = true,
                                onClick = { changeAppearance(context, onThemeChanged) { viewModel.setDarkMode(1) } },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    item {
                        SettingsSection(title = "材质效果") {
                            SettingsToggleItem(
                                icon = Icons.TwoTone.BlurOn,
                                title = "玻璃效果",
                                subtitle = "键盘变成半透明玻璃，换主题时保留",
                                checked = glass.dark.enabled,
                                onCheckedChange = { enabled ->
                                    changeAppearance(context, onThemeChanged) {
                                        FrostedGlassPreferences.saveProfiles(context, glass.withEnabled(enabled))
                                        if (!enabled) SettingsPreferences.setGlassLiquid(context, false)
                                    }
                                },
                                costItem = com.kingzcheung.xime.settings.PerformanceCosts.Item.GLASS,
                            )
                            SettingsToggleItem(
                                icon = Icons.TwoTone.AutoAwesome,
                                title = "液态玻璃",
                                subtitle = "按键加亮边，按住时变亮",
                                checked = glass.dark.enabled && com.kingzcheung.xime.ui.theme.LiquidGlass.enabled(context),
                                onCheckedChange = { enabled ->
                                    changeAppearance(context, onThemeChanged) {
                                        if (enabled && !glass.dark.enabled) {
                                            FrostedGlassPreferences.saveProfiles(context, glass.withEnabled(true))
                                        }
                                        SettingsPreferences.setGlassLiquid(context, enabled)
                                    }
                                },
                                costItem = com.kingzcheung.xime.settings.PerformanceCosts.Item.LIQUID_GLASS,
                            )
                            if (glass.dark.enabled && com.kingzcheung.xime.ui.theme.LiquidGlass.enabled(context)) {
                                LiquidGlassStrengthChoice(com.kingzcheung.xime.ui.theme.LiquidGlass.strength(context)) { level ->
                                    changeAppearance(context, onThemeChanged) {
                                        SettingsPreferences.setGlassLiquidStrength(context, level.id)
                                    }
                                }
                            }
                            if (glass.dark.enabled) {
                                SettingsItem(
                                    icon = Icons.TwoTone.Opacity,
                                    title = "透明度与模糊",
                                    subtitle = "浅色、深色分开设置",
                                    showArrow = true,
                                    onClick = { showGlassSettings = true },
                                )
                            }
                        }
                    }
                    item {
                        Text(
                            text = "配色方案",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.settingsSearchAnchor("配色方案", bleed = 6.dp, bleedVertical = 4.dp).fillMaxWidth(),
                        )
                    }
                    item {
                        val shownTheme = schemes.firstOrNull { it.id == schemeId }
                            ?: com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(schemeId)
                        Text(
                            text = if (shownTheme.isDynamic) "${shownTheme.name}跟随系统壁纸取色。点击可预览。"
                            else "${shownTheme.name}在各设备上颜色相同。点击可预览。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    schemes.chunked(3).forEach { rowThemes ->
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                rowThemes.forEach { theme ->
                                    KeyboardThemeCard(
                                        theme = theme,
                                        glass = glass,
                                        isSelected = schemeId == theme.id,
                                        onClick = { previewTheme = theme },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(3 - rowThemes.size) { Spacer(modifier = Modifier.weight(1f)) }
                            }
                        }
                    }
                    item {
                        val imageTheme = (uiState.colorThemes.firstOrNull { it.id == uiState.colorTheme }
                            ?: com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(uiState.colorTheme))
                            .keyboardBackground?.type == "image"
                        CustomImageThemeSection(
                            currentThemeId = uiState.colorTheme,
                            imageTheme = imageTheme,
                            onUseImage = { on ->
                                changeAppearance(context, onThemeChanged) {
                                    if (on) {
                                        schemes.firstOrNull { it.id == schemeId }
                                            ?.takeIf(com.kingzcheung.xime.ui.theme.CustomImageTheme::canUnderlay)
                                            ?.let { com.kingzcheung.xime.ui.theme.CustomImageTheme.setBase(context, it.id) }
                                        com.kingzcheung.xime.ui.theme.KeyboardThemes.reload(context)
                                        viewModel.refreshThemes()
                                        viewModel.setColorTheme(com.kingzcheung.xime.ui.theme.CustomImageTheme.ID)
                                    } else viewModel.setColorTheme(schemeId)
                                }
                            },
                            onSaved = {
                                viewModel.refreshThemes()
                                changeAppearance(context, onThemeChanged) {
                                    viewModel.setColorTheme(com.kingzcheung.xime.ui.theme.CustomImageTheme.ID)
                                }
                            },
                            onDeleted = { baseThemeId ->
                                viewModel.refreshThemes()
                                if (uiState.colorTheme == com.kingzcheung.xime.ui.theme.CustomImageTheme.ID) {
                                    changeAppearance(context, onThemeChanged) { viewModel.setColorTheme(baseThemeId) }
                                } else onThemeChanged()
                            },
                            onImageChanged = {
                                viewModel.refreshThemes()
                                onThemeChanged()
                            },
                        )
                    }
                    item { OpacitySettingsSection(onChanged = onThemeChanged) }
                }

                "key_style" -> {
                    item {
                        VisualStylePicker(VisualStyles.current) { style ->
                            changeAppearance(context, onThemeChanged) { SettingsPreferences.setVisualStyle(context, style) }
                        }
                    }
                    item {
                        KeyShapePicker(com.kingzcheung.xime.ui.theme.KeyShapes.current) { shape ->
                            changeAppearance(context, onThemeChanged) { SettingsPreferences.setKeyShape(context, shape) }
                        }
                    }
                    item { InputExperienceSettings(setOf(InputExperiencePart.KEY_TEXT), "键盘上显示的字") }
                    item {
                        val keyPrefs = rememberKeyboardInputPreferences()
                        SettingsSection(title = "键面文字") {
                            Row(
                                modifier = Modifier
                                    .settingsSearchAnchor("功能键不显示提示字")
                                    .fillMaxWidth()
                                    .testTag("hide-function-key-hints")
                                    .toggleable(value = keyPrefs.hideFunctionKeyHints, role = Role.Switch) {
                                        keyPrefs.copy(hideFunctionKeyHints = it).save(context)
                                    }
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("功能键不显示提示字", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Text(
                                        "空格、删除、重输键上不显示提示字",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    PerformanceCostNote(com.kingzcheung.xime.settings.PerformanceCosts.Item.HIDE_FUNCTION_KEY_HINTS)
                                }
                                Switch(checked = keyPrefs.hideFunctionKeyHints, onCheckedChange = null)
                            }
                        }
                    }
                }

                "key_visual" -> {
                    item {
                        val effectViewModel: KeyEffectSettingsViewModel = viewModel()
                        val effectState by effectViewModel.uiState.collectAsStateWithLifecycle()
                        KeyVisualEffectSettings(
                            glowEnabled = effectState.keyGlowEnabled,
                            animationEnabled = effectState.keyAnimationEnabled,
                            onGlowChange = effectViewModel::setKeyGlowEnabled,
                            onAnimationChange = effectViewModel::setKeyAnimationEnabled,
                            gapLight = effectState.gapLight,
                            onGapLightChange = effectViewModel::setGapLightEnabled,
                            onGapLightConfigChange = effectViewModel::setGapLight,
                        )
                    }
                }

                "font_style" -> {
                    item { FontAndSizeSettingsSection(onChanged = onThemeChanged) }
                }

                "corners_wheels_bubbles" -> {
                    item { CornersWheelsAndBubblesSection() }
                }

                "keyboard_shape" -> {
                    item { KeyboardTopAndBottomStyleSection() }
                    item {
                        SettingsSection(title = "尺寸与工具栏") {
                            SettingsItem(
                                icon = Icons.TwoTone.Straighten,
                                title = "键盘尺寸编辑",
                                subtitle = "直接进入键盘高度、宽度与悬浮位置调整",
                                onClick = onOpenResize,
                                showArrow = true,
                            )
                            HorizontalDivider(Modifier.padding(start = 56.dp))
                            SettingsItem(
                                icon = Icons.TwoTone.Tune,
                                title = "工具栏编辑",
                                subtitle = "直接进入工具栏与菜单图标排列",
                                onClick = onOpenToolbarArrange,
                                showArrow = true,
                            )
                        }
                    }
                }
            }
        }

        previewTheme?.let { theme ->
            ThemePreviewSheet(
                theme = theme,
                onApply = {
                    changeAppearance(context, onThemeChanged) {
                        applyScheme(theme)
                        previewTheme = null
                    }
                },
                onDismiss = { previewTheme = null },
            )
        }
        if (showGlassSettings) {
            FrostedGlassSettingsSheet(
                theme = uiState.colorThemes.firstOrNull { it.id == uiState.colorTheme }
                    ?: com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(uiState.colorTheme),
                onApply = { draftGlass ->
                    changeAppearance(context, onThemeChanged) {
                        FrostedGlassPreferences.saveProfiles(context, draftGlass)
                        showGlassSettings = false
                    }
                },
                onDismiss = { showGlassSettings = false },
            )
        }
    }
}

/**
 * 主题与外观 › 角标轮盘与气泡：
 * - # 角标：右上角标显示 / 左下角标显示 / 双拼键位显示（与角标互斥）
 * - # 轮盘：十字拂动轮盘显示 / 米字拂动轮盘显示
 * - # 气泡：点按气泡
 */
@Composable
private fun CornersWheelsAndBubblesSection() {
    val context = LocalContext.current
    val keyPrefs = rememberKeyboardInputPreferences()
    val hints = com.kingzcheung.xime.ui.keyboard.rememberSwipeHintsEnabled()
    val dpOn = keyPrefs.doublePinyinKeyHints
    val upOn = hints.up && !dpOn
    val downOn = hints.down && !dpOn

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsSection(title = "角标") {
            Row(
                modifier = Modifier
                    .settingsSearchAnchor("右上角标显示")
                    .settingsSearchAnchor("上方角标提示")
                    .fillMaxWidth()
                    .testTag("corner-hint-top-right")
                    .toggleable(value = upOn, role = Role.Switch) { on ->
                        if (on && dpOn) keyPrefs.copy(doublePinyinKeyHints = false).save(context)
                        SettingsPreferences.setSwipeUpHintsEnabled(context, on)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("右上角标显示", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("在按键右上角显示扩展符号（与双拼键位互斥）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = upOn, onCheckedChange = null)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp))
            Row(
                modifier = Modifier
                    .settingsSearchAnchor("左下角标显示")
                    .settingsSearchAnchor("下方角标提示")
                    .fillMaxWidth()
                    .testTag("corner-hint-bottom-left")
                    .toggleable(value = downOn, role = Role.Switch) { on ->
                        if (on && dpOn) keyPrefs.copy(doublePinyinKeyHints = false).save(context)
                        SettingsPreferences.setSwipeDownHintsEnabled(context, on)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("左下角标显示", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("在按键左下角显示扩展符号（与双拼键位互斥）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = downOn, onCheckedChange = null)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp))
            Row(
                modifier = Modifier
                    .settingsSearchAnchor("双拼键位显示")
                    .settingsSearchAnchor("双拼键位提示")
                    .fillMaxWidth()
                    .testTag("double-pinyin-key-hints")
                    .toggleable(value = dpOn, role = Role.Switch) { on ->
                        if (on) {
                            SettingsPreferences.setSwipeUpHintsEnabled(context, false)
                            SettingsPreferences.setSwipeDownHintsEnabled(context, false)
                        }
                        keyPrefs.copy(doublePinyinKeyHints = on, doublePinyinKeyHintsWithCorners = false).save(context)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("双拼键位显示", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("用双拼时按键显示声母与韵母（与角标互斥，主字母保持对齐）", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PerformanceCostNote(com.kingzcheung.xime.settings.PerformanceCosts.Item.DOUBLE_PINYIN_KEY_HINTS)
                }
                Switch(checked = dpOn, onCheckedChange = null)
            }
        }

        SettingsSection(title = "轮盘") {
            Row(
                modifier = Modifier
                    .settingsSearchAnchor("十字拂动轮盘显示")
                    .fillMaxWidth()
                    .testTag("cross-flick-disc-toggle")
                    .toggleable(value = keyPrefs.flickDirectionDisc, role = Role.Switch) { on ->
                        keyPrefs.copy(flickDirectionDisc = on).save(context)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("十字拂动轮盘显示", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("十字拂动、12键假名与九键拂动时在键上方显示方向轮盘", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = keyPrefs.flickDirectionDisc, onCheckedChange = null)
            }
            HorizontalDivider(Modifier.padding(start = 16.dp))
            Row(
                modifier = Modifier
                    .settingsSearchAnchor("米字拂动轮盘显示")
                    .fillMaxWidth()
                    .testTag("octa-flick-disc-toggle")
                    .toggleable(value = keyPrefs.octaFlickDisc, role = Role.Switch) { on ->
                        keyPrefs.copy(octaFlickDisc = on).save(context)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("米字拂动轮盘显示", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("米字（八向）拂动时在键上方显示 8 方位轮盘", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = keyPrefs.octaFlickDisc, onCheckedChange = null)
            }
        }

        SettingsSection(title = "气泡") {
            Row(
                modifier = Modifier
                    .settingsSearchAnchor("点按气泡")
                    .settingsSearchAnchor("点按弹出气泡")
                    .fillMaxWidth()
                    .testTag("press-bubble-toggle")
                    .toggleable(value = keyPrefs.showPressBubble, role = Role.Switch) { on ->
                        SettingsPreferences.setShowPressBubble(context, on)
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("点按气泡", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                    Text("按下时在键上方显示放大的字符气泡", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    PerformanceCostNote(com.kingzcheung.xime.settings.PerformanceCosts.Item.PRESS_BUBBLE)
                }
                Switch(checked = keyPrefs.showPressBubble, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun KeyboardTopAndBottomStyleSection() {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsSection(title = "键盘顶部样式") {
            val roundedTop = com.kingzcheung.xime.ui.keyboard.rememberRoundedKeyboardTop()
            val softTopEdge = com.kingzcheung.xime.ui.keyboard.rememberGlassSoftTopEdge()
            val glassOn = rememberKeyboardInputPreferences().frostedGlass.enabled
            val topStyle = com.kingzcheung.xime.ui.keyboard.KeyboardTopStyle.of(roundedTop, softTopEdge, glassOn)
            Column(
                Modifier.settingsSearchAnchor("键盘顶部样式").fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth().choiceCardRowHeight(110.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.kingzcheung.xime.ui.keyboard.KeyboardTopStyle.entries.forEach { style ->
                        val enabled = style != com.kingzcheung.xime.ui.keyboard.KeyboardTopStyle.SOFT || glassOn
                        IllustratedChoiceCard(
                            style.label,
                            topStyle == style,
                            enabled = enabled,
                            onClick = {
                                SettingsPreferences.setRoundedKeyboardTop(context, style.roundedTop)
                                SettingsPreferences.setGlassSoftTopEdge(context, style.softTopEdge)
                            },
                            modifier = Modifier.weight(1f),
                            tag = "keyboard-top-style:${style.name}",
                        ) {
                            KeyboardTopStyleIllustration(style)
                        }
                    }
                }
                Text(
                    when (topStyle) {
                        com.kingzcheung.xime.ui.keyboard.KeyboardTopStyle.ROUNDED -> "固定键盘顶部两角是圆角。"
                        com.kingzcheung.xime.ui.keyboard.KeyboardTopStyle.SQUARE -> "固定键盘顶部是直角。"
                        com.kingzcheung.xime.ui.keyboard.KeyboardTopStyle.SOFT -> "固定键盘上沿渐变过渡。"
                    } + "悬浮键盘不受影响。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!glassOn) SettingsNote("「柔化」要先打开「材质效果 › 玻璃效果」", jumps = listOf("材质效果 › 玻璃效果"))
            }
        }
        SettingsSection(title = "键盘底部样式") {
            var rounded by remember { mutableStateOf(SettingsPreferences.roundedKeyboardBottom(context)) }
            Row(
                Modifier.settingsSearchAnchor("底部圆角与透明导航栏")
                    .fillMaxWidth()
                    .testTag("rounded-keyboard-bottom-setting")
                    .toggleable(value = rounded, role = Role.Switch, onValueChange = {
                        rounded = it
                        SettingsPreferences.setRoundedKeyboardBottom(context, it)
                    })
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("底部圆角与透明导航栏", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        if (rounded) "底部圆角，导航栏透明" else "底部直角，导航栏跟键盘同色",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(checked = rounded, onCheckedChange = null)
            }
        }
    }
}

/**
 * 自定义图片遮罩：统一 0~100%，间隔 5%，带直接输入框。
 */
@Composable
private fun CustomImageVeilSlider(dark: Boolean, onChanged: () -> Unit) {
    val context = LocalContext.current
    val title = if (dark) "深色遮罩" else "浅色遮罩"
    var veil by remember { mutableStateOf(com.kingzcheung.xime.ui.theme.CustomImageTheme.veil(context, dark)) }
    NumericSliderRow(
        title = title,
        value = veil,
        valueRange = 0f..1f,
        step = 0.05f,
        displayScale = 100f,
        unit = "%",
        onValueChange = { veil = (kotlin.math.round(it * 20f) / 20f).coerceIn(0f, 1f) },
        onValueChangeFinished = {
            changeAppearance(context, onChanged) {
                com.kingzcheung.xime.ui.theme.CustomImageTheme.setVeil(context, dark, veil)
                com.kingzcheung.xime.ui.theme.KeyboardThemes.reload(context)
            }
        },
        sliderTag = if (dark) "custom-image-veil-dark" else "custom-image-veil-light",
        modifier = Modifier.settingsSearchAnchor(title).padding(horizontal = 16.dp, vertical = 4.dp),
    )
}

@Composable
private fun CustomImageThemeSection(
    currentThemeId: String,
    imageTheme: Boolean,
    onUseImage: (Boolean) -> Unit,
    onSaved: () -> Unit,
    onDeleted: (String) -> Unit,
    onImageChanged: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasImage by remember { mutableStateOf(com.kingzcheung.xime.ui.theme.CustomImageTheme.hasImage(context)) }
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) }
    var editingSlide by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val motion = com.kingzcheung.xime.ui.theme.rememberBackgroundMotionSettings()
    val slides = remember(motion.slides) { com.kingzcheung.xime.ui.theme.CustomImageTheme.slides(context, motion.slides) }
    val imageOn = currentThemeId == com.kingzcheung.xime.ui.theme.CustomImageTheme.ID
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val base = com.kingzcheung.xime.ui.theme.CustomImageTheme.baseFor(context, currentThemeId)
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                runCatching { com.kingzcheung.xime.ui.theme.CustomImageTheme.importImage(context, uri) }
            }
            imported.onSuccess { editing = it to base }.onFailure {
                com.kingzcheung.xime.util.FileLogger.e("Appearance", "Custom background failed", it)
                com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "这张图片读不出来，换一张试试", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }
    val slidePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(com.kingzcheung.xime.settings.BackgroundMotionPreferences.MAX_SLIDES),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val added = withContext(Dispatchers.IO) { com.kingzcheung.xime.ui.theme.CustomImageTheme.addSlides(context, uris) }
            if (added < uris.size) com.kingzcheung.xime.ui.i18n.UiToast.makeText(
                context,
                if (added == 0 && slides.size >= com.kingzcheung.xime.settings.BackgroundMotionPreferences.MAX_SLIDES) {
                    "最多 ${com.kingzcheung.xime.settings.BackgroundMotionPreferences.MAX_SLIDES + 1} 张"
                } else "有 ${uris.size - added} 张没有加上",
                android.widget.Toast.LENGTH_LONG,
            ).show()
        }
    }
    fun pickOne() = picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    SettingsSection(title = "背景图片") {
        val main = if (hasImage) com.kingzcheung.xime.ui.theme.CustomImageTheme.imageSource(context) else null
        if (main == null) {
            SettingsItem(
                icon = Icons.TwoTone.Image,
                title = "自定义图片",
                subtitle = "用相册里的图片做键盘背景",
                onClick = { pickOne() },
                showArrow = true,
            )
        } else {
            SettingsToggleItem(
                icon = Icons.TwoTone.Image,
                title = "自定义图片",
                subtitle = if (imageOn) "换配色时保留背景图片" else "关着时用配色的底色",
                checked = imageOn,
                onCheckedChange = onUseImage,
            )
            BackgroundImageStrip(
                main = main,
                slides = slides,
                imageOn = imageOn,
                motionOn = motion.enabled,
                onAdjust = {
                    editing = main to com.kingzcheung.xime.ui.theme.CustomImageTheme.baseFor(
                        context,
                        com.kingzcheung.xime.ui.theme.CustomImageTheme.ID,
                    )
                },
                onReplace = { pickOne() },
                onRemoveMain = {
                    if (slides.isEmpty()) confirmDelete = true
                    else scope.launch {
                        val promoted = withContext(Dispatchers.IO) {
                            runCatching { com.kingzcheung.xime.ui.theme.CustomImageTheme.promoteNextSlide(context) }
                        }
                        promoted.onSuccess { moved ->
                            if (!moved) { confirmDelete = true; return@onSuccess }
                            com.kingzcheung.xime.ui.theme.KeyboardThemes.reload(context)
                            onImageChanged()
                        }.onFailure {
                            com.kingzcheung.xime.util.FileLogger.e("Appearance", "Custom background promote failed", it)
                            com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "没有删除成功，请重试", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onAdd = { slidePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemoveSlide = { src -> scope.launch(Dispatchers.IO) { com.kingzcheung.xime.ui.theme.CustomImageTheme.removeSlide(context, src) } },
                onAdjustSlide = { src -> editingSlide = src },
                onApplySlideToOthers = { src ->
                    scope.launch(Dispatchers.IO) {
                        val placement = com.kingzcheung.xime.ui.theme.CustomImageTheme.slidePlacement(context, src)
                        runCatching {
                            slides.filter { it != src }.forEach {
                                com.kingzcheung.xime.settings.BackgroundMotionPreferences.setSlidePlacement(context, it, placement)
                            }
                        }.onFailure { com.kingzcheung.xime.util.FileLogger.e("Appearance", "Slide placement save failed", it) }
                    }
                },
            )
            if (imageOn) {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
                    Text("遮罩", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(horizontal = 16.dp))
                    Text(
                        "越高图片越淡、字越清楚（0~100%，间隔 5%）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    CustomImageVeilSlider(dark = false, onChanged = onImageChanged)
                    CustomImageVeilSlider(dark = true, onChanged = onImageChanged)
                }
            }
        }
        if (imageTheme) BackgroundMotionSettingsItems()
    }
    editing?.let { (src, base) ->
        val existing = src == com.kingzcheung.xime.ui.theme.CustomImageTheme.imageSource(context)
        CustomImageEditorSheet(
            src = src,
            baseThemeId = base,
            initial = if (existing) com.kingzcheung.xime.ui.theme.CustomImageTheme.placement(context)
            else com.kingzcheung.xime.ui.theme.ThemeImagePlacement.DEFAULT,
            onConfirm = { placement ->
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { com.kingzcheung.xime.ui.theme.CustomImageTheme.commit(context, src, base, placement) }
                    }
                    saved.onSuccess {
                        com.kingzcheung.xime.ui.theme.KeyboardThemes.reload(context)
                        hasImage = true
                        editing = null
                        onSaved()
                    }.onFailure {
                        com.kingzcheung.xime.util.FileLogger.e("Appearance", "Custom background save failed", it)
                        com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "图片没有保存成功，请重试", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = {
                editing = null
                scope.launch(Dispatchers.IO) { com.kingzcheung.xime.ui.theme.CustomImageTheme.discard(context, src) }
            },
        )
    }
    editingSlide?.let { src ->
        CustomImageEditorSheet(
            src = src,
            baseThemeId = com.kingzcheung.xime.ui.theme.CustomImageTheme.baseFor(context, com.kingzcheung.xime.ui.theme.CustomImageTheme.ID),
            initial = remember(src) { com.kingzcheung.xime.ui.theme.CustomImageTheme.slidePlacement(context, src) },
            onConfirm = { placement ->
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        runCatching { com.kingzcheung.xime.settings.BackgroundMotionPreferences.setSlidePlacement(context, src, placement) }
                    }
                    saved.onSuccess { editingSlide = null }.onFailure {
                        com.kingzcheung.xime.util.FileLogger.e("Appearance", "Slide placement save failed", it)
                        com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "没有保存成功，请重试", android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { editingSlide = null },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("删除图片") },
            text = { Text("这是最后一张，删掉后就没有背景图片了。") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) {
                            runCatching { com.kingzcheung.xime.ui.theme.CustomImageTheme.delete(context) }
                        }
                        deleted.onSuccess { base ->
                            com.kingzcheung.xime.ui.theme.KeyboardThemes.reload(context)
                            hasImage = false
                            onDeleted(base)
                        }.onFailure {
                            com.kingzcheung.xime.util.FileLogger.e("Appearance", "Custom background delete failed", it)
                            com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "没有删除成功，请重试", android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                }) { Text("删除") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("取消") } },
        )
    }
}

/**
 * 主题与外观 › 字体样式：键盘字体、导入字体与各项字号（均带数值输入框）。
 */
@Composable
private fun FontAndSizeSettingsSection(onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fontChoice by remember { mutableStateOf(SettingsPreferences.getKeyboardFontChoice(context)) }
    val savedPrefs = rememberKeyboardInputPreferences()
    var keyTextScale by remember(savedPrefs.keyTextScale) { mutableStateOf(savedPrefs.keyTextScale) }
    val candidateDefaultSp = SettingsPreferences.DEFAULT_CANDIDATE_TEXT_SIZE
    var candidateTextSize by remember { mutableStateOf(SettingsPreferences.getCandidateTextSize(context).toFloat()) }
    var preeditScale by remember { mutableStateOf(SettingsPreferences.preeditTextScale(context)) }

    val fontPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val res = withContext(Dispatchers.IO) {
                com.kingzcheung.xime.ui.keyboard.AppFonts.importUserFont(context, uri)
            }
            res.onSuccess { name ->
                fontChoice = SettingsPreferences.getKeyboardFontChoice(context)
                onChanged()
                com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "已应用字体：$name", android.widget.Toast.LENGTH_SHORT).show()
            }.onFailure {
                com.kingzcheung.xime.ui.i18n.UiToast.makeText(context, "字体读取失败，请选择有效的 TTF/OTF 字体", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    }

    SettingsSection(title = "字体与字号") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(
                Modifier.settingsSearchAnchor("键盘字体", bleed = 16.dp, bleedVertical = 6.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("键盘字体", style = MaterialTheme.typography.titleSmall)
                val presets = listOf(
                    com.kingzcheung.xime.ui.keyboard.AppFonts.FONT_SYSTEM to "系统默认",
                    com.kingzcheung.xime.ui.keyboard.AppFonts.FONT_SANS to "无衬线",
                    com.kingzcheung.xime.ui.keyboard.AppFonts.FONT_SERIF to "衬线",
                    com.kingzcheung.xime.ui.keyboard.AppFonts.FONT_MONOSPACE to "等宽",
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    presets.forEach { (id, label) ->
                        val selected = fontChoice == id
                        androidx.compose.material3.FilterChip(
                            selected = selected,
                            onClick = {
                                fontChoice = id
                                changeAppearance(context, onChanged) {
                                    SettingsPreferences.setKeyboardFontChoice(context, id)
                                    com.kingzcheung.xime.ui.keyboard.AppFonts.applyUserFont(context)
                                }
                            },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.weight(1f).testTag("font-choice:$id"),
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { fontPicker.launch(arrayOf("font/*", "application/octet-stream", "*/*")) },
                        modifier = Modifier.testTag("font-import-button"),
                    ) {
                        Text("导入自定义字体 (.ttf / .otf)")
                    }
                    if (fontChoice.startsWith(com.kingzcheung.xime.ui.keyboard.AppFonts.FONT_CUSTOM_PREFIX)) {
                        Text(
                            text = com.kingzcheung.xime.ui.keyboard.AppFonts.customFontDisplayName(fontChoice),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            HorizontalDivider()

            Column(
                Modifier.settingsSearchAnchor("按键字号", bleed = 16.dp, bleedVertical = 6.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                androidx.compose.material3.Text(
                    text = "a b c  A B C  拼音",
                    fontSize = (16f * keyTextScale).let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) },
                    fontFamily = com.kingzcheung.xime.ui.keyboard.AppFonts.keyFontFamily,
                )
                NumericSliderRow(
                    title = "按键字号",
                    value = keyTextScale,
                    valueRange = 0.8f..1.6f,
                    step = 0.05f,
                    displayScale = 100f,
                    unit = "%",
                    sliderTag = "key-text-scale-slider",
                    onValueChange = { keyTextScale = it },
                    onValueChangeFinished = {
                        com.kingzcheung.xime.ui.keyboard.KeyboardInputPreferences.read(context)
                            .copy(keyTextScale = keyTextScale).save(context)
                    },
                )
            }

            HorizontalDivider()

            val shownSp = kotlin.math.round(candidateTextSize).toInt()
            NumericSliderRow(
                title = "候选字大小",
                subtitle = "超过 22 时候选栏会变高",
                value = candidateTextSize,
                valueRange = com.kingzcheung.xime.ui.keyboard.CANDIDATE_TEXT_SIZE_MIN_SP.toFloat()..
                    com.kingzcheung.xime.ui.keyboard.CANDIDATE_TEXT_SIZE_MAX_SP.toFloat(),
                step = 1f,
                unit = "sp",
                onValueChange = { candidateTextSize = it },
                onValueChangeFinished = {
                    SettingsPreferences.setCandidateTextSize(context, kotlin.math.round(candidateTextSize).toInt())
                },
                trailingAction = {
                    if (shownSp != candidateDefaultSp) {
                        TextButton(
                            onClick = {
                                candidateTextSize = candidateDefaultSp.toFloat()
                                SettingsPreferences.setCandidateTextSize(context, candidateDefaultSp)
                            },
                            modifier = Modifier.testTag("candidate-text-size-reset"),
                        ) { Text("恢复默认") }
                    }
                },
                modifier = Modifier.settingsSearchAnchor("候选字大小", bleed = 16.dp, bleedVertical = 6.dp),
            )

            HorizontalDivider()

            NumericSliderRow(
                title = "拼音大小",
                subtitle = "调整小标签、方块、整行与气泡中的拼音字号",
                value = preeditScale,
                valueRange = 0.75f..1.4f,
                step = 0.05f,
                displayScale = 100f,
                unit = "%",
                sliderTag = "preedit-text-scale-slider",
                onValueChange = { preeditScale = SettingsPreferences.normalizePreeditTextScale(it) },
                onValueChangeFinished = { SettingsPreferences.setPreeditTextScale(context, preeditScale) },
                modifier = Modifier.settingsSearchAnchor("拼音大小", bleed = 16.dp, bleedVertical = 6.dp),
            )
        }
    }
}

/**
 * 主题与外观 › 透明度：统一 0~100%，间隔 5%，均带数值输入框。
 */
@Composable
private fun OpacitySettingsSection(onChanged: () -> Unit) {
    val context = LocalContext.current
    val keyPrefs = rememberKeyboardInputPreferences()
    var keyboardOpacity by remember { mutableStateOf(SettingsPreferences.getKeyboardOpacity(context)) }
    var cornerOpacity by remember(keyPrefs.cornerHintOpacity) { mutableStateOf(keyPrefs.cornerHintOpacity) }
    var bubbleOpacity by remember(keyPrefs.preeditBubbleOpacity) { mutableStateOf(keyPrefs.preeditBubbleOpacity) }

    SettingsSection(title = "透明度") {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NumericSliderRow(
                title = "键盘不透明度",
                subtitle = "调低后键盘整体更透明（0~100%，间隔 5%）",
                value = keyboardOpacity,
                valueRange = 0f..1f,
                step = 0.05f,
                displayScale = 100f,
                unit = "%",
                sliderTag = "keyboard-opacity-slider",
                onValueChange = { keyboardOpacity = (kotlin.math.round(it * 20f) / 20f).coerceIn(0f, 1f) },
                onValueChangeFinished = {
                    changeAppearance(context, onChanged) {
                        SettingsPreferences.setKeyboardOpacity(context, keyboardOpacity)
                    }
                },
                modifier = Modifier.settingsSearchAnchor("键盘不透明度", bleed = 16.dp, bleedVertical = 6.dp),
            )

            HorizontalDivider()

            NumericSliderRow(
                title = "角标不透明度",
                subtitle = "0~100%，间隔 5%",
                value = cornerOpacity,
                valueRange = 0f..1f,
                step = 0.05f,
                displayScale = 100f,
                unit = "%",
                sliderTag = "corner-hint-opacity",
                onValueChange = { cornerOpacity = com.kingzcheung.xime.ui.keyboard.normalizeCornerHintOpacity(it) },
                onValueChangeFinished = {
                    com.kingzcheung.xime.ui.keyboard.KeyboardInputPreferences.read(context)
                        .copy(cornerHintOpacity = cornerOpacity).save(context)
                },
                modifier = Modifier.settingsSearchAnchor("角标不透明度", bleed = 16.dp, bleedVertical = 6.dp),
            )

            HorizontalDivider()

            NumericSliderRow(
                title = "拼音气泡不透明度",
                subtitle = "调低更透明（0~100%，间隔 5%）",
                value = bubbleOpacity,
                valueRange = 0f..1f,
                step = 0.05f,
                displayScale = 100f,
                unit = "%",
                sliderTag = "preedit-bubble-opacity-slider",
                onValueChange = { bubbleOpacity = SettingsPreferences.normalizePreeditBubbleOpacity(it) },
                onValueChangeFinished = { SettingsPreferences.setPreeditBubbleOpacity(context, bubbleOpacity) },
                modifier = Modifier.settingsSearchAnchor("拼音气泡不透明度", bleed = 16.dp, bleedVertical = 6.dp),
            )
        }
    }
}
