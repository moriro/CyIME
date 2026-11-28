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
)

/**
 * 自定义符号分类的方案文本编解码与本地存储。
 *
 * 方案格式示例：
 * ```
 * @title = 常用箭头
 * @icon = ↣
 *
 * [基础]
 * ←→↑↓↔↕
 *
 * [长按变体]
 * →|⇒|➜|➤
 * ```
 */
object CustomSymbolTabs {
    private const val PREFS_NAME = "custom_symbol_tabs_prefs"
    private const val KEY_TABS_JSON = "custom_symbol_tabs_v1"

    const val TEMPLATE_CODE =
        "@title = 自定义\n" +
        "@icon = ★\n\n" +
        "[常用]\n" +
        "★☆✦✧♡♥\n" +
        "→|⇒|➜|➤\n\n" +
        "[短语]\n" +
        "……;——;\\u3000"

    fun parseTabCode(
        code: String,
        id: String = "custom_${System.currentTimeMillis()}",
    ): CustomSymbolTab? {
        var title = ""
        var icon = ""
        var currentSection = ""
        val sectionOrder = mutableListOf<String>()
        val sectionItems = linkedMapOf<String, MutableList<SymbolEntry>>()

        fun addEntries(entries: List<SymbolEntry>) {
            if (entries.isEmpty()) return
            val bucket = sectionItems.getOrPut(currentSection) {
                sectionOrder += currentSection
                mutableListOf()
            }
            bucket.addAll(entries)
        }

        for (rawLine in code.lineSequence()) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("//")) continue
            if (trimmed.startsWith("[") && trimmed.endsWith("]") && trimmed.length >= 2) {
                currentSection = trimmed.substring(1, trimmed.length - 1).trim()
                continue
            }
            val metaEq = trimmed.indexOf('=')
            if (metaEq > 0) {
                val key = trimmed.substring(0, metaEq).trim().lowercase()
                val value = trimmed.substring(metaEq + 1).trim()
                when (key) {
                    "@title", "title", "@name", "name" -> {
                        if (value.isNotEmpty()) title = value
                        continue
                    }
                    "@icon", "icon", "@label", "label" -> {
                        if (value.isNotEmpty()) icon = value
                        continue
                    }
                }
            }
            if (containsUnescapedPipe(trimmed)) {
                val parts = splitUnescapedPipe(trimmed)
                    .map { decodePipeSegment(it) }
                    .filter { it.isNotEmpty() }
                if (parts.isNotEmpty()) {
                    val primary = parts.first()
                    val variants = parts.distinct()
                    addEntries(listOf(SymbolEntry(primary, if (variants.size > 1) variants else emptyList())))
                }
            } else {
                val symbols = KeySymbolConfigCodec.parseValue(trimmed)
                addEntries(symbols.map { SymbolEntry(it) })
            }
        }

        val sections = sectionOrder.mapNotNull { secTitle ->
            val items = sectionItems[secTitle].orEmpty()
            if (items.isEmpty()) null
            else SymbolSection(
                title = secTitle.ifEmpty { "常用" },
                items = items,
                wide = items.any { it.primary.length >= 4 },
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
        )
    }

    fun formatTabCode(title: String, icon: String, sections: List<SymbolSection>): String {
        val sb = StringBuilder()
        sb.append("@title = ").append(title).append('\n')
        sb.append("@icon = ").append(icon).append('\n')
        for (section in sections) {
            if (section.items.isEmpty()) continue
            sb.append('\n')
            if (section.title.isNotBlank()) {
                sb.append('[').append(section.title).append("]\n")
            }
            val plainBuffer = mutableListOf<String>()
            fun flushPlain() {
                if (plainBuffer.isEmpty()) return
                sb.append(KeySymbolConfigCodec.formatValue(plainBuffer)).append('\n')
                plainBuffer.clear()
            }
            for (entry in section.items) {
                if (entry.variants.size > 1) {
                    flushPlain()
                    val parts = (listOf(entry.primary) + entry.variants).distinct()
                    sb.append(parts.joinToString("|") { encodePipeSegment(it) }).append('\n')
                } else {
                    plainBuffer += entry.primary
                }
            }
            flushPlain()
        }
        return sb.toString().trimEnd()
    }

    fun load(context: Context): List<CustomSymbolTab> {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TABS_JSON, null) ?: return emptyList()
        return decodeJson(raw)
    }

    fun save(context: Context, tabs: List<CustomSymbolTab>) {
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

    fun remove(context: Context, id: String): List<CustomSymbolTab> {
        val updated = load(context).filterNot { it.id == id }
        save(context, updated)
        return updated
    }

    internal fun encodeJson(tabs: List<CustomSymbolTab>): String {
        val arr = JSONArray()
        for (tab in tabs) {
            val obj = JSONObject()
            obj.put("id", tab.id)
            obj.put("title", tab.title)
            obj.put("icon", tab.icon)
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
                    if (sections.isNotEmpty()) add(CustomSymbolTab(id, title, icon, sections))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun containsUnescapedPipe(s: String): Boolean {
        var i = 0
        while (i < s.length) {
            when (s[i]) {
                '\\' -> i += 2
                '|' -> return true
                else -> i++
            }
        }
        return false
    }

    private fun splitUnescapedPipe(s: String): List<String> {
        val result = mutableListOf<String>()
        val cur = StringBuilder()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                cur.append(c).append(s[i + 1])
                i += 2
            } else if (c == '|') {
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

    private fun decodePipeSegment(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val normalized = trimmed.replace("\\|", "|").replace(";", "\\;")
        return KeySymbolConfigCodec.parseValue("$normalized;").firstOrNull().orEmpty()
    }

    private fun encodePipeSegment(value: String): String {
        val sb = StringBuilder()
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '|' -> sb.append("\\|")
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
