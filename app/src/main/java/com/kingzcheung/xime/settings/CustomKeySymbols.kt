package com.kingzcheung.xime.settings

import android.content.Context

/**
 * 扩展按键滑动 / 长按符号存储：
 * - 字母键的前两项（上滑 / 下滑）继续沿用 [QwertySwipeSymbols] / [FourteenKeySymbols] / [CustomLayoutSymbols]，
 *   第 3 项起的额外长按符号存在这里；
 * - 非字母字符键（数字行 `0-9`、逗号 `,`、句号 `.` 及其他字符键）的完整配置列表（前两项上下滑 + 长按列表）存在这里。
 */
internal object CustomKeySymbols {
    private fun qwertyExtraPrefix(english: Boolean) = "qwerty_long_symbols_${if (english) "en" else "zh"}_"
    private fun nonLetterPrefix(english: Boolean) = "char_key_symbols_${if (english) "en" else "zh"}_"
    private const val FOURTEEN_EXTRA_PREFIX = "k14_long_symbols_zh_"
    private fun customExtraPrefix(layoutId: String) = "custom_layout_long_symbols_${layoutId}_"

    val numberRowDefaultKeys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    val bottomPunctuationKeys = listOf(",", ".")

    private fun loadMap(context: Context, prefix: String): Map<String, List<String>> {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        return buildMap {
            for ((k, v) in prefs.all.orEmpty()) {
                if (!k.startsWith(prefix)) continue
                val keyName = k.removePrefix(prefix)
                val raw = v as? String ?: continue
                val parsed = KeySymbolConfigCodec.parseValue(raw)
                if (parsed.any { it.isNotEmpty() }) put(keyName, parsed)
            }
        }
    }

    private fun saveMap(context: Context, prefix: String, values: Map<String, List<String>>, reload: Boolean) {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        val edit = prefs.edit()
        prefs.all.orEmpty().keys.filter { it.startsWith(prefix) }.forEach { edit.remove(it) }
        for ((rawKey, items) in values) {
            val key = KeySymbolConfigCodec.normalizeKey(rawKey)
            if (key.isEmpty()) continue
            val formatted = KeySymbolConfigCodec.formatValue(items)
            if (formatted.isNotEmpty()) edit.putString(prefix + key, formatted)
        }
        check(edit.commit()) { "无法保存按键符号配置" }
        if (reload) KeysConfigHelper.loadConfig(context)
    }

    fun loadQwertyExtras(context: Context, english: Boolean): Map<String, List<String>> =
        loadMap(context, qwertyExtraPrefix(english))

    fun saveQwertyExtras(context: Context, english: Boolean, values: Map<String, List<String>>, reload: Boolean = true) =
        saveMap(context, qwertyExtraPrefix(english), values, reload)

    fun loadCharKeys(context: Context, english: Boolean): Map<String, List<String>> =
        loadMap(context, nonLetterPrefix(english))

    fun saveCharKeys(context: Context, english: Boolean, values: Map<String, List<String>>, reload: Boolean = true) =
        saveMap(context, nonLetterPrefix(english), values, reload)

    fun loadFourteenExtras(context: Context): Map<String, List<String>> =
        loadMap(context, FOURTEEN_EXTRA_PREFIX)

    fun saveFourteenExtras(context: Context, values: Map<String, List<String>>, reload: Boolean = true) =
        saveMap(context, FOURTEEN_EXTRA_PREFIX, values, reload)

    fun loadCustomLayoutExtras(context: Context, layout: CustomKeyboardLayout): Map<String, List<String>> =
        loadMap(context, customExtraPrefix(layout.id))

    fun saveCustomLayoutExtras(context: Context, layout: CustomKeyboardLayout, values: Map<String, List<String>>, reload: Boolean = true) =
        saveMap(context, customExtraPrefix(layout.id), values, reload)

    fun clearCustomLayout(context: Context, layoutId: String) {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        val prefix = customExtraPrefix(layoutId)
        val stale = prefs.all.orEmpty().keys.filter { it.startsWith(prefix) }
        if (stale.isEmpty()) return
        val edit = prefs.edit()
        stale.forEach { edit.remove(it) }
        edit.apply()
    }

    /** 将解析出的代码方案拆分为字母键上下角标、字母键额外长按符号、非字母字符键配置。 */
    data class AppliedScheme(
        val qwertyValues: Map<String, String>,
        val letterExtras: Map<String, List<String>>,
        val charKeys: Map<String, List<String>>,
    )

    fun applySchemeEntries(
        entries: Map<String, List<String>>,
        baseQwertyValues: Map<String, String>,
    ): AppliedScheme {
        val qwertyLetters = QwertySwipeSymbols.keys.map(Char::toString).toSet()
        val nextValues = baseQwertyValues.toMutableMap()
        val nextExtras = LinkedHashMap<String, List<String>>()
        val nextChars = LinkedHashMap<String, List<String>>()
        for ((rawKey, items) in entries) {
            val key = KeySymbolConfigCodec.normalizeKey(rawKey)
            if (key in qwertyLetters) {
                nextValues["up.$key"] = items.getOrNull(0).orEmpty()
                nextValues["down.$key"] = items.getOrNull(1).orEmpty()
                val extras = items.drop(2).filter { it.isNotEmpty() }.distinct()
                if (extras.isNotEmpty()) nextExtras[key] = extras
            } else if (key.isNotEmpty()) {
                if (items.any { it.isNotEmpty() }) nextChars[key] = items
            }
        }
        return AppliedScheme(nextValues, nextExtras, nextChars)
    }

    /** 把当前 26 键完整配置导出为代码文本。 */
    fun exportQwertyCode(
        title: String,
        qwertyValues: Map<String, String>,
        letterExtras: Map<String, List<String>>,
        charKeys: Map<String, List<String>>,
    ): String {
        val qwertyLetters = QwertySwipeSymbols.keys.map(Char::toString).toSet()
        val groups = listOf(
            "第一排" to QwertySwipeSymbols.rows[0].map(Char::toString),
            "第二排" to QwertySwipeSymbols.rows[1].map(Char::toString),
            "第三排" to QwertySwipeSymbols.rows[2].map(Char::toString),
            "数字行" to numberRowDefaultKeys,
            "逗号句号" to bottomPunctuationKeys,
        )
        return KeySymbolConfigCodec.formatSchemeCode(
            title = title,
            keyOrderGroups = groups,
            itemsForKey = { key ->
                if (key in qwertyLetters) {
                    KeySymbolConfigCodec.fromSlots(
                        up = qwertyValues["up.$key"].orEmpty(),
                        down = qwertyValues["down.$key"].orEmpty(),
                        extras = letterExtras[key].orEmpty(),
                    )
                } else {
                    charKeys[key].orEmpty()
                }
            },
            extraKeys = charKeys.keys.filter { it !in numberRowDefaultKeys && it !in bottomPunctuationKeys },
        )
    }

    /** 导出 14 键 / 自定义合并键布局的整套代码方案（沿用 26 键同一语法）。 */
    fun exportBoardCode(
        title: String,
        rows: List<List<String>>,
        values: Map<String, String>,
        extras: Map<String, List<String>>,
    ): String {
        val groups = rows.mapIndexed { idx, row -> "第${idx + 1}排" to row }
        return KeySymbolConfigCodec.formatSchemeCode(
            title = title,
            keyOrderGroups = groups,
            itemsForKey = { key ->
                KeySymbolConfigCodec.fromSlots(
                    up = values["up.$key"].orEmpty(),
                    down = values["down.$key"].orEmpty(),
                    extras = extras[key].orEmpty(),
                )
            },
        )
    }

    /** 将代码方案应用到 14 键 / 自定义合并键布局。 */
    fun applyBoardSchemeEntries(
        entries: Map<String, List<String>>,
        validKeys: Collection<String>,
        baseValues: Map<String, String>,
    ): Pair<Map<String, String>, Map<String, List<String>>> {
        val valid = validKeys.map { KeySymbolConfigCodec.normalizeKey(it) }.toSet()
        val nextValues = baseValues.toMutableMap()
        val nextExtras = LinkedHashMap<String, List<String>>()
        for ((rawKey, items) in entries) {
            val key = KeySymbolConfigCodec.normalizeKey(rawKey)
            if (key !in valid) continue
            nextValues["up.$key"] = items.getOrNull(0).orEmpty()
            nextValues["down.$key"] = items.getOrNull(1).orEmpty()
            val extra = items.drop(2).filter { it.isNotEmpty() }.distinct()
            if (extra.isNotEmpty()) nextExtras[key] = extra
        }
        return nextValues to nextExtras
    }
}
