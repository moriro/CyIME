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
    private fun qwertyHorizPrefix(english: Boolean) = "qwerty_horiz_symbols_${if (english) "en" else "zh"}_"
    private fun nonLetterPrefix(english: Boolean) = "char_key_symbols_${if (english) "en" else "zh"}_"
    private const val FOURTEEN_EXTRA_PREFIX = "k14_long_symbols_zh_"
    private const val FOURTEEN_HORIZ_PREFIX = "k14_horiz_symbols_zh_"
    private fun customExtraPrefix(layoutId: String) = "custom_layout_long_symbols_${layoutId}_"
    private fun customHorizPrefix(layoutId: String) = "custom_layout_horiz_symbols_${layoutId}_"
    private const val USER_PRESETS_KEY = "key_ext_user_presets_v1"

    val numberRowDefaultKeys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
    val bottomPunctuationKeys = listOf(",", ".")
    val functionBoardKeys = listOf("shift", "delete", "symbol", "number", "space", "earth", "enter")

    data class UserPreset(
        val id: String,
        val name: String,
        val boardTag: String,
        val code: String,
    )

    fun loadUserPresets(context: Context, boardTag: String? = null): List<UserPreset> {
        val raw = SettingsPreferences.getPrefsPublic(context).getString(USER_PRESETS_KEY, null).orEmpty()
        if (raw.isEmpty()) return emptyList()
        val list = runCatching {
            val arr = org.json.JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    val tag = obj.optString("boardTag")
                    val code = obj.optString("code")
                    if (id.isNotEmpty() && name.isNotEmpty()) {
                        add(UserPreset(id, name, tag, code))
                    }
                }
            }
        }.getOrDefault(emptyList())
        return if (boardTag == null) list else list.filter { it.boardTag == boardTag }
    }

    fun saveUserPreset(context: Context, preset: UserPreset) {
        val all = loadUserPresets(context).filterNot { it.id == preset.id } + preset
        writeUserPresets(context, all)
    }

    fun deleteUserPreset(context: Context, id: String) {
        val all = loadUserPresets(context).filterNot { it.id == id }
        writeUserPresets(context, all)
    }

    private fun writeUserPresets(context: Context, list: List<UserPreset>) {
        val arr = org.json.JSONArray()
        list.forEach { item ->
            arr.put(org.json.JSONObject().apply {
                put("id", item.id)
                put("name", item.name)
                put("boardTag", item.boardTag)
                put("code", item.code)
            })
        }
        SettingsPreferences.getPrefsPublic(context).edit().putString(USER_PRESETS_KEY, arr.toString()).apply()
    }

    private fun loadStringMap(context: Context, prefix: String): Map<String, String> {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        return buildMap {
            for ((k, v) in prefs.all.orEmpty()) {
                if (!k.startsWith(prefix)) continue
                val keyName = k.removePrefix(prefix)
                val raw = v as? String ?: continue
                if (raw.isNotEmpty()) put(keyName, raw)
            }
        }
    }

    private fun saveStringMap(context: Context, prefix: String, values: Map<String, String>, reload: Boolean) {
        val prefs = SettingsPreferences.getPrefsPublic(context)
        val edit = prefs.edit()
        prefs.all.orEmpty().keys.filter { it.startsWith(prefix) }.forEach { edit.remove(it) }
        for ((k, v) in values) {
            if (k.isNotEmpty() && v.isNotEmpty()) edit.putString(prefix + k, v)
        }
        check(edit.commit()) { "无法保存左右拂动配置" }
        if (reload) KeysConfigHelper.loadConfig(context)
    }

    fun loadQwertyHorizontal(context: Context, english: Boolean): Map<String, String> =
        loadStringMap(context, qwertyHorizPrefix(english))

    fun saveQwertyHorizontal(context: Context, english: Boolean, values: Map<String, String>, reload: Boolean = true) =
        saveStringMap(context, qwertyHorizPrefix(english), values, reload)

    fun loadFourteenHorizontal(context: Context): Map<String, String> =
        loadStringMap(context, FOURTEEN_HORIZ_PREFIX)

    fun saveFourteenHorizontal(context: Context, values: Map<String, String>, reload: Boolean = true) =
        saveStringMap(context, FOURTEEN_HORIZ_PREFIX, values, reload)

    fun loadCustomLayoutHorizontal(context: Context, layout: CustomKeyboardLayout): Map<String, String> =
        loadStringMap(context, customHorizPrefix(layout.id))

    fun saveCustomLayoutHorizontal(context: Context, layout: CustomKeyboardLayout, values: Map<String, String>, reload: Boolean = true) =
        saveStringMap(context, customHorizPrefix(layout.id), values, reload)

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

    /** 将解析出的代码方案拆分为字母键上下/左右拂动、字母键额外长按符号、非字母与功能键配置。 */
    data class AppliedScheme(
        val qwertyValues: Map<String, String>,
        val letterExtras: Map<String, List<String>>,
        val charKeys: Map<String, List<String>>,
        val horizValues: Map<String, String> = emptyMap(),
    )

    fun applySchemeEntries(
        entries: Map<String, List<String>>,
        baseQwertyValues: Map<String, String>,
        fourWay: Boolean = false,
    ): AppliedScheme {
        val qwertyLetters = QwertySwipeSymbols.keys.map(Char::toString).toSet()
        val nextValues = baseQwertyValues.toMutableMap()
        val nextHoriz = LinkedHashMap<String, String>()
        val nextExtras = LinkedHashMap<String, List<String>>()
        val nextChars = LinkedHashMap<String, List<String>>()
        for ((rawKey, items) in entries) {
            val key = KeySymbolConfigCodec.normalizeKey(rawKey)
            if (key in qwertyLetters) {
                if (fourWay) {
                    val left = items.getOrNull(0).orEmpty()
                    val up = items.getOrNull(1).orEmpty()
                    val right = items.getOrNull(2).orEmpty()
                    val down = items.getOrNull(3).orEmpty()
                    nextValues["up.$key"] = up
                    nextValues["down.$key"] = down
                    if (left.isNotEmpty()) nextHoriz["left.$key"] = left
                    if (right.isNotEmpty()) nextHoriz["right.$key"] = right
                    val extras = items.drop(4).filter { it.isNotEmpty() }.distinct()
                    if (extras.isNotEmpty()) nextExtras[key] = extras
                } else {
                    nextValues["up.$key"] = items.getOrNull(0).orEmpty()
                    nextValues["down.$key"] = items.getOrNull(1).orEmpty()
                    val extras = items.drop(2).filter { it.isNotEmpty() }.distinct()
                    if (extras.isNotEmpty()) nextExtras[key] = extras
                }
            } else if (key.isNotEmpty()) {
                if (items.any { it.isNotEmpty() }) nextChars[key] = items
            }
        }
        return AppliedScheme(nextValues, nextExtras, nextChars, nextHoriz)
    }

    /** 把当前 26 键完整配置导出为代码文本。 */
    fun exportQwertyCode(
        title: String,
        qwertyValues: Map<String, String>,
        letterExtras: Map<String, List<String>>,
        charKeys: Map<String, List<String>>,
        horizValues: Map<String, String> = emptyMap(),
        fourWay: Boolean = false,
    ): String {
        val qwertyLetters = QwertySwipeSymbols.keys.map(Char::toString).toSet()
        val groups = listOf(
            "第一排" to QwertySwipeSymbols.rows[0].map(Char::toString),
            "第二排" to QwertySwipeSymbols.rows[1].map(Char::toString),
            "第三排" to QwertySwipeSymbols.rows[2].map(Char::toString),
            "数字行" to numberRowDefaultKeys,
            "逗号句号" to bottomPunctuationKeys,
            "功能键" to functionBoardKeys,
        )
        return KeySymbolConfigCodec.formatSchemeCode(
            title = title,
            keyOrderGroups = groups,
            itemsForKey = { key ->
                if (key in qwertyLetters) {
                    if (fourWay || horizValues["left.$key"] != null || horizValues["right.$key"] != null) {
                        KeySymbolConfigCodec.fromSlots4(
                            left = horizValues["left.$key"].orEmpty(),
                            up = qwertyValues["up.$key"].orEmpty(),
                            right = horizValues["right.$key"].orEmpty(),
                            down = qwertyValues["down.$key"].orEmpty(),
                            extras = letterExtras[key].orEmpty(),
                        )
                    } else {
                        KeySymbolConfigCodec.fromSlots(
                            up = qwertyValues["up.$key"].orEmpty(),
                            down = qwertyValues["down.$key"].orEmpty(),
                            extras = letterExtras[key].orEmpty(),
                        )
                    }
                } else {
                    charKeys[key].orEmpty()
                }
            },
            extraKeys = charKeys.keys.filter {
                it !in numberRowDefaultKeys && it !in bottomPunctuationKeys && it !in functionBoardKeys
            },
        )
    }

    /** 导出 14 键 / 自定义合并键布局的整套代码方案（沿用 26 键同一语法）。 */
    fun exportBoardCode(
        title: String,
        rows: List<List<String>>,
        values: Map<String, String>,
        extras: Map<String, List<String>>,
        horizValues: Map<String, String> = emptyMap(),
        fourWay: Boolean = false,
    ): String {
        val groups = rows.mapIndexed { idx, row -> "第${idx + 1}排" to row }
        return KeySymbolConfigCodec.formatSchemeCode(
            title = title,
            keyOrderGroups = groups,
            itemsForKey = { key ->
                if (fourWay || horizValues["left.$key"] != null || horizValues["right.$key"] != null) {
                    KeySymbolConfigCodec.fromSlots4(
                        left = horizValues["left.$key"].orEmpty(),
                        up = values["up.$key"].orEmpty(),
                        right = horizValues["right.$key"].orEmpty(),
                        down = values["down.$key"].orEmpty(),
                        extras = extras[key].orEmpty(),
                    )
                } else {
                    KeySymbolConfigCodec.fromSlots(
                        up = values["up.$key"].orEmpty(),
                        down = values["down.$key"].orEmpty(),
                        extras = extras[key].orEmpty(),
                    )
                }
            },
        )
    }

    /** 将代码方案应用到 14 键 / 自定义合并键布局。 */
    fun applyBoardSchemeEntries(
        entries: Map<String, List<String>>,
        validKeys: Collection<String>,
        baseValues: Map<String, String>,
        fourWay: Boolean = false,
    ): Triple<Map<String, String>, Map<String, List<String>>, Map<String, String>> {
        val valid = validKeys.map { KeySymbolConfigCodec.normalizeKey(it) }.toSet()
        val nextValues = baseValues.toMutableMap()
        val nextExtras = LinkedHashMap<String, List<String>>()
        val nextHoriz = LinkedHashMap<String, String>()
        for ((rawKey, items) in entries) {
            val key = KeySymbolConfigCodec.normalizeKey(rawKey)
            if (key !in valid) continue
            if (fourWay) {
                val left = items.getOrNull(0).orEmpty()
                val up = items.getOrNull(1).orEmpty()
                val right = items.getOrNull(2).orEmpty()
                val down = items.getOrNull(3).orEmpty()
                nextValues["up.$key"] = up
                nextValues["down.$key"] = down
                if (left.isNotEmpty()) nextHoriz["left.$key"] = left
                if (right.isNotEmpty()) nextHoriz["right.$key"] = right
                val extra = items.drop(4).filter { it.isNotEmpty() }.distinct()
                if (extra.isNotEmpty()) nextExtras[key] = extra
            } else {
                nextValues["up.$key"] = items.getOrNull(0).orEmpty()
                nextValues["down.$key"] = items.getOrNull(1).orEmpty()
                val extra = items.drop(2).filter { it.isNotEmpty() }.distinct()
                if (extra.isNotEmpty()) nextExtras[key] = extra
            }
        }
        return Triple(nextValues, nextExtras, nextHoriz)
    }
}
