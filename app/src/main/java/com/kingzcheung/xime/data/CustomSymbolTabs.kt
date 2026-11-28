package com.kingzcheung.xime.data

import android.content.Context
import com.kingzcheung.xime.settings.KeySymbolConfigCodec
import org.json.JSONArray
import org.json.JSONObject

data class SymbolEntry(
    val primary: String,
    val variants: List<String> = emptyList(),
)

data class SymbolSection(
    val title: String,
    val items: List<SymbolEntry>,
    val wide: Boolean = false,
)

data class CustomSymbolTab(
    val id: String,
    val title: String,
    val icon: String,
    val sections: List<SymbolSection>,
    /** 每行显示数量，0 表示自动分配。 */
    val perLine: Int = 0,
)

/**
 * 自定义符号分类的方案文本编解码与本地存储。
 *
 * 方案格式：
 * ```
 * @title = 常用
 * @icon = ★
 * @perline = 0    # 每行显示数量，0 自动分配
 *
 * [子分类1] # 统一用 ; 分隔，首项为主符号，其余为长按变体
 * 1;¹;₁;
 * 2;²;₂;
 * ```
 */
object CustomSymbolTabs {
    private const val PREFS_NAME = "custom_symbol_tabs_prefs"
    private const val KEY_TABS_JSON = "custom_symbol_tabs_v1"
    private const val KEY_TAB_ORDER_JSON = "symbol_tab_order_v1"

    @Volatile private var cachedTabs: List<CustomSymbolTab>? = null
    @Volatile private var cachedTabOrder: List<String>? = null

    const val TEMPLATE_CODE =
        "@title = 自定义\n" +
        "@icon = ★\n" +
        "@perline = 0 # 每行显示数量，0 自动分配\n\n" +
        "[数字变体]\n" +
        "1;¹;₁;①;\n" +
        "2;²;₂;②;\n" +
        "3;³;₃;③;\n\n" +
        "[箭头与符号]\n" +
        "→;⇒;➜;➤;\n" +
        "★;☆;✦;✧;\n" +
        "……;——;\\u3000;"

    fun parseTabCode(
        code: String,
        id: String = "custom_${System.currentTimeMillis()}",
    ): CustomSymbolTab? {
        var title = ""
        var icon = ""
        var perLine = 0
        var currentSection = ""
        val sectionOrder = mutableListOf<String>()
        val sectionItems = linkedMapOf<String, MutableList<SymbolEntry>>()

        fun addEntry(entry: SymbolEntry) {
            val bucket = sectionItems.getOrPut(currentSection) {
                sectionOrder += currentSection
                mutableListOf()
            }
            bucket += entry
        }

        for (rawLine in code.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) continue

            val headerCandidate = stripTrailingComment(trimmed)
            if (headerCandidate.startsWith("[") && headerCandidate.endsWith("]") && headerCandidate.length >= 2) {
                currentSection = headerCandidate.substring(1, headerCandidate.length - 1).trim()
                continue
            }

            if (trimmed.startsWith("@")) {
                val eq = headerCandidate.indexOf('=')
                if (eq > 0) {
                    val key = headerCandidate.substring(0, eq).trim().lowercase()
                    val value = headerCandidate.substring(eq + 1).trim()
                    when (key) {
                        "@title", "@name" -> {
                            if (value.isNotEmpty()) title = value
                            continue
                        }
                        "@icon", "@label" -> {
                            if (value.isNotEmpty()) icon = value
                            continue
                        }
                        "@perline" -> {
                            perLine = value.toIntOrNull()?.coerceIn(0, 12) ?: 0
                            continue
                        }
                    }
                }
            }

            val parts = splitUnescapedSemicolon(trimmed)
                .map { decodeToken(it) }
                .filter { it.isNotEmpty() }
            if (parts.isNotEmpty()) {
                val primary = parts.first()
                val variants = parts.distinct()
                addEntry(SymbolEntry(primary, if (variants.size > 1) variants else emptyList()))
            }
        }

        val sections = sectionOrder.mapNotNull { secTitle ->
            val items = sectionItems[secTitle].orEmpty()
            if (items.isEmpty()) null
            else SymbolSection(
                title = secTitle.ifEmpty { "常用" },
                items = items,
                wide = perLine == 0 && items.any { it.primary.length >= 4 },
            )
        }
        if (sections.isEmpty()) return null

        val resolvedTitle = title.ifBlank { sections.first().title.ifBlank { "自定义" } }
        val resolvedIcon = icon.ifBlank { resolvedTitle.take(2) }
        return CustomSymbolTab(
            id = id,
            title = resolvedTitle,
            icon = resolvedIcon,
            sections = sections,
            perLine = perLine,
        )
    }

    fun formatTabCode(
        title: String,
        icon: String,
        sections: List<SymbolSection>,
        perLine: Int = 0,
    ): String {
        val sb = StringBuilder()
        sb.append("@title = ").append(title).append('\n')
        sb.append("@icon = ").append(icon).append('\n')
        sb.append("@perline = ").append(perLine.coerceIn(0, 12)).append('\n')
        for (section in sections) {
            if (section.items.isEmpty()) continue
            sb.append('\n')
            if (section.title.isNotBlank()) {
                sb.append('[').append(section.title).append("]\n")
            }
            for (entry in section.items) {
                val parts = if (entry.variants.size > 1) {
                    (listOf(entry.primary) + entry.variants).distinct()
                } else {
                    listOf(entry.primary)
                }
                sb.append(
                    parts.mapIndexed { idx, part -> encodeToken(part, lineStart = idx == 0) }
                        .joinToString(";")
                ).append(";\n")
            }
        }
        return sb.toString().trimEnd()
    }

    fun load(context: Context): List<CustomSymbolTab> {
        cachedTabs?.let { return it }
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TABS_JSON, null) ?: return emptyList<CustomSymbolTab>().also { cachedTabs = it }
        return decodeJson(raw).also { cachedTabs = it }
    }

    fun save(context: Context, tabs: List<CustomSymbolTab>) {
        cachedTabs = tabs
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TABS_JSON, encodeJson(tabs))
            .apply()
    }

    fun addFromCode(context: Context, code: String): CustomSymbolTab? {
        val parsed = parseTabCode(code) ?: return null
        val current = load(context)
        save(context, current + parsed)
        return parsed
    }

    fun updateFromCode(context: Context, id: String, code: String): CustomSymbolTab? {
        val parsed = parseTabCode(code, id = id) ?: return null
        val current = load(context)
        val idx = current.indexOfFirst { it.id == id }
        val updated = if (idx >= 0) {
            current.toMutableList().apply { this[idx] = parsed }
        } else {
            current + parsed
        }
        save(context, updated)
        return parsed
    }

    fun remove(context: Context, id: String): List<CustomSymbolTab> {
        val updated = load(context).filterNot { it.id == id }
        save(context, updated)
        val order = loadTabOrder(context)
        if (id in order) saveTabOrder(context, order.filterNot { it == id })
        return updated
    }

    fun loadTabOrder(context: Context): List<String> {
        cachedTabOrder?.let { return it }
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TAB_ORDER_JSON, null) ?: return emptyList<String>().also { cachedTabOrder = it }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }.distinct()
        }.getOrDefault(emptyList())
        cachedTabOrder = parsed
        return parsed
    }

    fun saveTabOrder(context: Context, order: List<String>) {
        val clean = order.filter { it.isNotEmpty() }.distinct()
        cachedTabOrder = clean
        val arr = JSONArray()
        clean.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_TAB_ORDER_JSON, arr.toString())
            .apply()
    }

    internal fun clearCache() {
        cachedTabs = null
        cachedTabOrder = null
    }

    internal fun encodeJson(tabs: List<CustomSymbolTab>): String {
        val arr = JSONArray()
        for (tab in tabs) {
            val obj = JSONObject()
            obj.put("id", tab.id)
            obj.put("title", tab.title)
            obj.put("icon", tab.icon)
            obj.put("perLine", tab.perLine)
            val secs = JSONArray()
            for (sec in tab.sections) {
                val secObj = JSONObject()
                secObj.put("title", sec.title)
                secObj.put("wide", sec.wide)
                val itemsArr = JSONArray()
                for (entry in sec.items) {
                    val itemObj = JSONObject()
                    itemObj.put("p", entry.primary)
                    if (entry.variants.isNotEmpty()) {
                        val vArr = JSONArray()
                        entry.variants.forEach { vArr.put(it) }
                        itemObj.put("v", vArr)
                    }
                    itemsArr.put(itemObj)
                }
                secObj.put("items", itemsArr)
                secs.put(secObj)
            }
            obj.put("sections", secs)
            arr.put(obj)
        }
        return arr.toString()
    }

    internal fun decodeJson(raw: String): List<CustomSymbolTab> {
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").takeIf { it.isNotEmpty() } ?: continue
                    val title = obj.optString("title").ifBlank { "自定义" }
                    val icon = obj.optString("icon").ifBlank { title.take(2) }
                    val perLine = obj.optInt("perLine", 0).coerceIn(0, 12)
                    val secsArr = obj.optJSONArray("sections") ?: continue
                    val sections = buildList {
                        for (j in 0 until secsArr.length()) {
                            val secObj = secsArr.optJSONObject(j) ?: continue
                            val secTitle = secObj.optString("title")
                            val wide = secObj.optBoolean("wide", false)
                            val itemsArr = secObj.optJSONArray("items") ?: continue
                            val entries = buildList {
                                for (k in 0 until itemsArr.length()) {
                                    val itemObj = itemsArr.optJSONObject(k) ?: continue
                                    val primary = itemObj.optString("p")
                                    if (primary.isEmpty()) continue
                                    val vArr = itemObj.optJSONArray("v")
                                    val variants = if (vArr != null) {
                                        buildList {
                                            for (m in 0 until vArr.length()) {
                                                val v = vArr.optString(m)
                                                if (v.isNotEmpty()) add(v)
                                            }
                                        }
                                    } else emptyList()
                                    add(SymbolEntry(primary, variants))
                                }
                            }
                            if (entries.isNotEmpty()) add(SymbolSection(secTitle, entries, wide))
                        }
                    }
                    if (sections.isNotEmpty()) add(CustomSymbolTab(id, title, icon, sections, perLine))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun stripTrailingComment(line: String): String {
        var i = 0
        while (i < line.length) {
            if (line[i] == '\\' && i + 1 < line.length) {
                i += 2
                continue
            }
            if (line[i] == '#' && (i == 0 || line[i - 1].isWhitespace())) {
                return line.substring(0, i).trimEnd()
            }
            i++
        }
        return line
    }

    private fun splitUnescapedSemicolon(s: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                cur.append(c).append(s[i + 1])
                i += 2
            } else if (c == ';') {
                result += cur.toString()
                cur.clear()
                i++
            } else {
                cur.append(c)
                i++
            }
        }
        result += cur.toString()
        return result
    }

    private fun decodeToken(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        return KeySymbolConfigCodec.parseValue("$trimmed;").firstOrNull().orEmpty()
    }

    private fun encodeToken(value: String, lineStart: Boolean = false): String {
        val sb = StringBuilder()
        val escapeLeading = lineStart && (
            value.startsWith("#") ||
            value.startsWith("@") ||
            value.startsWith("[") ||
            value.startsWith("//")
        )
        for (i in value.indices) {
            val c = value[i]
            if (i == 0 && escapeLeading) {
                sb.append('\\').append(c)
                continue
            }
            when (c) {
                '\\' -> sb.append("\\\\")
                ';' -> sb.append("\\;")
                ' ' -> sb.append("\\s")
                '\u3000' -> sb.append("\\w")
                '\t' -> sb.append("\\t")
                '\n' -> sb.append("\\n")
                else -> sb.append(c)
            }
        }
        return sb.toString()
    }
}
