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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.data.CustomSymbolTabs
import com.kingzcheung.xime.ui.i18n.Text

@Composable
internal fun CustomSymbolTabsSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var tabs by remember { mutableStateOf(CustomSymbolTabs.load(context)) }
    var code by remember { mutableStateOf(CustomSymbolTabs.TEMPLATE_CODE) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义符号分类") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "@title 名称，@icon 标签，@perline 每行数量(0自动)，[标题] 子分类，每行用 ; 分隔主符号与长按变体",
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
                        .heightIn(min = 140.dp, max = 210.dp),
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
                        Text("从剪贴板粘贴")
                    }
                    OutlinedButton(
                        onClick = {
                            val added = CustomSymbolTabs.addFromCode(context, code)
                            if (added == null) {
                                errorText = "未解析到有效符号，请检查格式"
                            } else {
                                tabs = CustomSymbolTabs.load(context)
                                Toast.makeText(context, "已添加「${added.title}」", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("添加为新分类")
                    }
                }
                if (tabs.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "已添加的自定义分类",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 140.dp),
                    ) {
                        items(tabs, key = { it.id }) { tab ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${tab.icon}  ${tab.title}（${tab.sections.sumOf { it.items.size }}）",
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        val exported = CustomSymbolTabs.formatTabCode(tab.title, tab.icon, tab.sections, tab.perLine)
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("CyIME symbol tab", exported))
                                        Toast.makeText(context, "已复制「${tab.title}」方案", Toast.LENGTH_SHORT).show()
                                    },
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = "复制方案")
                                }
                                IconButton(
                                    onClick = { tabs = CustomSymbolTabs.remove(context, tab.id) },
                                ) {
                                    Icon(Icons.Outlined.Delete, contentDescription = "删除")
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("完成") }
        },
    )
}
