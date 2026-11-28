package com.kingzcheung.xime.ui.settings

import android.content.ClipData
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.data.CustomSymbolTabs
import com.kingzcheung.xime.data.UnifiedSymbolCatalog
import com.kingzcheung.xime.data.UnifiedTabKind
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.i18n.Text

/**
 * 符号面板配置与分类编辑页：嵌入在「按键扩展 › 符号面板」标签页，也可独立弹窗使用。
 */
@Composable
internal fun SymbolPanelTabEditor(
    showPanelToggles: Boolean = true,
) {
    val context = LocalContext.current
    var customTabs by remember { mutableStateOf(CustomSymbolTabs.load(context)) }
    var tabOrder by remember { mutableStateOf(CustomSymbolTabs.loadTabOrder(context)) }
    var tabAtBottom by remember { mutableStateOf(SettingsPreferences.isSymbolTabAtBottom(context)) }
    var returnAfterPick by remember { mutableStateOf(SettingsPreferences.isSymbolReturnAfterPickEnabled(context)) }
    var autoExpand by remember { mutableStateOf(SettingsPreferences.isSymbolAutoExpandEnabled(context)) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf(CustomSymbolTabs.TEMPLATE_CODE) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val allTabs = remember(customTabs, tabOrder) { UnifiedSymbolCatalog.allTabs(customTabs, tabOrder) }
    val customById = remember(customTabs) { customTabs.associateBy { it.id } }

    fun moveTab(index: Int, delta: Int) {
        val target = index + delta
        if (index !in allTabs.indices || target !in allTabs.indices) return
        val ids = allTabs.map { it.id }.toMutableList()
        val moved = ids.removeAt(index)
        ids.add(target, moved)
        tabOrder = ids
        CustomSymbolTabs.saveTabOrder(context, ids)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("symbol-panel-editor"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (showPanelToggles) {
            SymbolPanelToggleRow(
                title = "符号栏分类置底",
                description = "符号键盘的分类标签栏显示在底部；关闭时显示在顶部",
                checked = tabAtBottom,
                tag = "symbol-panel-tab-bottom",
            ) {
                tabAtBottom = it
                SettingsPreferences.setSymbolTabAtBottom(context, it)
            }
            SymbolPanelToggleRow(
                title = "选完符号自动返回",
                description = "在符号页点一个符号后回到打字键盘",
                checked = returnAfterPick,
                tag = "symbol-panel-auto-return",
            ) {
                returnAfterPick = it
                SettingsPreferences.setSymbolReturnAfterPickEnabled(context, it)
            }
            SymbolPanelToggleRow(
                title = "自动展开符号面板",
                description = "打开符号面板时自动拉高展开",
                checked = autoExpand,
                tag = "symbol-panel-auto-expand",
            ) {
                autoExpand = it
                SettingsPreferences.setSymbolAutoExpandEnabled(context, it)
            }
            HorizontalDivider()
        }

        Text(
            text = if (editingId != null) "正在编辑自定义分类（修改后点「保存修改」）"
            else "@title 名称，@icon 标签，@perline 每行数量(0自动)，[标题] 子分类，每行用 ; 分隔主符号与长按变体",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = code,
            onValueChange = {
                code = it
                errorText = null
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 140.dp, max = 240.dp)
                .testTag("symbol-panel-code-input"),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
            ),
            isError = errorText != null,
            supportingText = errorText?.let { msg -> { Text(msg) } },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    val clip = cm?.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(context)?.toString()
                    if (clip.isNullOrBlank()) {
                        Toast.makeText(context, "剪贴板为空", Toast.LENGTH_SHORT).show()
                    } else {
                        code = clip
                        errorText = null
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("粘贴")
            }
            OutlinedButton(
                onClick = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("CyIME symbol tab", code))
                    Toast.makeText(context, "已复制方案代码", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text("复制")
            }
            OutlinedButton(
                onClick = {
                    val targetId = editingId
                    val saved = if (targetId != null) {
                        CustomSymbolTabs.updateFromCode(context, targetId, code)
                    } else {
                        CustomSymbolTabs.addFromCode(context, code)
                    }
                    if (saved == null) {
                        errorText = "未解析到有效符号，请检查格式"
                    } else {
                        customTabs = CustomSymbolTabs.load(context)
                        editingId = null
                        Toast.makeText(
                            context,
                            if (targetId != null) "已保存「${saved.title}」" else "已添加「${saved.title}」",
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                modifier = Modifier.weight(1.3f),
            ) {
                Text(if (editingId != null) "保存修改" else "添加为新分类")
            }
        }
        if (editingId != null) {
            TextButton(onClick = {
                editingId = null
                code = CustomSymbolTabs.TEMPLATE_CODE
                errorText = null
            }) {
                Text("取消编辑，切回新建")
            }
        }

        HorizontalDivider()
        Text(
            text = "分类标签（可排序、编辑）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            allTabs.forEachIndexed { index, tab ->
                val custom = customById[tab.id]
                val count = if (custom != null) custom.sections.sumOf { it.items.size }
                else if (tab.kind == UnifiedTabKind.SYMBOLS) tab.sections.sumOf { it.items.size }
                else 0
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val titleText = buildString {
                        if (tab.label.isNotEmpty() && tab.label != tab.title) append(tab.label).append("  ")
                        append(tab.title)
                        if (count > 0) append("（").append(count).append("）")
                    }
                    Text(
                        text = titleText,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        enabled = index > 0,
                        onClick = { moveTab(index, -1) },
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "上移")
                    }
                    IconButton(
                        enabled = index < allTabs.lastIndex,
                        onClick = { moveTab(index, 1) },
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "下移")
                    }
                    if (custom != null) {
                        IconButton(
                            onClick = {
                                editingId = custom.id
                                code = CustomSymbolTabs.formatTabCode(custom.title, custom.icon, custom.sections, custom.perLine)
                                errorText = null
                            },
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "编辑分类")
                        }
                        IconButton(
                            onClick = {
                                if (editingId == custom.id) {
                                    editingId = null
                                    code = CustomSymbolTabs.TEMPLATE_CODE
                                }
                                customTabs = CustomSymbolTabs.remove(context, custom.id)
                                tabOrder = CustomSymbolTabs.loadTabOrder(context)
                            },
                        ) {
                            Icon(Icons.Outlined.Delete, contentDescription = "删除")
                        }
                    } else if (UnifiedSymbolCatalog.exportTabCode(tab) != null) {
                        IconButton(
                            onClick = {
                                editingId = null
                                code = UnifiedSymbolCatalog.exportTabCode(tab) ?: CustomSymbolTabs.TEMPLATE_CODE
                                errorText = null
                                Toast.makeText(context, "已载入「${tab.title}」到编辑框，可修改后添加为新分类", Toast.LENGTH_SHORT).show()
                            },
                        ) {
                            Icon(Icons.Outlined.Edit, contentDescription = "载入编辑")
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun SymbolPanelToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    tag: String,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, colors = settingsSwitchColors())
    }
}

@Composable
internal fun CustomSymbolTabsSettingsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义符号分类") },
        text = {
            SymbolPanelTabEditor(showPanelToggles = false)
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
    )
}
