package com.kingzcheung.xime.data

enum class UnifiedTabKind {
    RECENT,
    EMOJI,
    KAOMOJI,
    SYMBOLS,
    CUSTOM,
}

data class UnifiedSymbolTab(
    val id: String,
    val title: String,
    val label: String,
    val kind: UnifiedTabKind,
    val preserveWidth: Boolean = false,
    val sections: List<SymbolSection> = emptyList(),
    val perLine: Int = 0,
)

/**
 * 统一符号与表情面板的内置分类目录与长按变体表。
 * 分类顺序：最近、Emoji、颜文字、En、Σ、中、日、韩，后接用户自定义分类。
 */
object UnifiedSymbolCatalog {
    const val TAB_RECENT = "recent"
    const val TAB_EMOJI = "emoji"
    const val TAB_KAOMOJI = "kaomoji"
    const val TAB_EN = "en"
    const val TAB_MATH = "math"
    const val TAB_ZH = "zh"
    const val TAB_JA = "ja"
    const val TAB_KO = "ko"

    private fun byId(id: String): List<String> =
        SymbolData.categories.firstOrNull { it.id == id }?.symbols.orEmpty()

    private fun entriesOf(symbols: List<String>): List<SymbolEntry> =
        symbols.map { SymbolEntry(it) }

    val builtInTabs: List<UnifiedSymbolTab> by lazy {
        val enRaw = byId("englishSymbols")
        val mathDigits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
        val enCommon = listOf(
            "!", "@", "#", "$", "%", "^",
            "&", "*", "(", ")", "'", "\"", "=", "_",
            "`", ":", ";", "?", "~", "|", "+", "-",
            "\\", "/", "[", "]", "{", "}", "<", ">",
            ",", ".",
        )
        val enRest = enRaw.filterNot { it in enCommon || it in mathDigits }
        val currency = byId("currencySymbols")
        val latinFancy = byId("englishLetters")
        val ipa = byId("musicSymbols")

        val mathAll = byId("mathematicalSymbols")
        val mathBasic = listOf(
            "+", "-", "×", "÷", "=", "≠", "≈", "±",
            "<", ">", "≤", "≥", "∞", "√", "∛", "%",
            "‰", "°", "π", "∑", "∏", "∫", "∂", "∆",
        )
        val mathRest = mathAll.filterNot { it in mathBasic }
        val greek = byId("greekAlphabet")
        val supSub = byId("superscriptSubscript")
        val arrows = byId("arrowSymbols")
        val numbers = byId("numericSymbols")
        val units = byId("unitSymbols")

        val zhAll = byId("punctuationSymbols")
        val zhCommon = zhAll.take(35)
        val zhRest = zhAll.drop(35)
        val pinyin = byId("pinyinSymbols")
        val graphic = byId("graphicalSymbols")
        val zodiac = byId("zodiacSymbols")

        val jaAll = byId("japaneseSymbols")
        val jaPunct = listOf(
            "、", "。", "「", "」", "『", "』", "・", "ー",
            "〜", "々", "〆", "〇", "〒", "〶", "※", "㈱",
            "㈲", "℡", "㍿", "㍻", "㍼", "㍽", "㍾", "㋿",
            "ゝ", "ゞ", "ヽ", "ヾ", "゛", "゜",
        )
        val hiragana = jaAll.filter { s -> s.length == 1 && s[0] in '\u3041'..'\u3096' }
        val katakana = jaAll.filter { s -> s.length == 1 && s[0] in '\u30A1'..'\u30FA' }
        val circled = byId("circledChinese")

        val korean = byId("koreanSymbols")

        listOf(
            UnifiedSymbolTab(
                id = TAB_RECENT,
                title = "最近",
                label = "",
                kind = UnifiedTabKind.RECENT,
            ),
            UnifiedSymbolTab(
                id = TAB_EMOJI,
                title = "Emoji",
                label = "",
                kind = UnifiedTabKind.EMOJI,
            ),
            UnifiedSymbolTab(
                id = TAB_KAOMOJI,
                title = "颜文字",
                label = "^_^",
                kind = UnifiedTabKind.KAOMOJI,
            ),
            UnifiedSymbolTab(
                id = TAB_EN,
                title = "En",
                label = "En",
                kind = UnifiedTabKind.SYMBOLS,
                preserveWidth = true,
                sections = listOf(
                    SymbolSection("常用", entriesOf(enCommon)),
                    SymbolSection("标点与扩展", entriesOf(enRest)),
                    SymbolSection("货币", entriesOf(currency)),
                    SymbolSection("花体字母", entriesOf(latinFancy)),
                    SymbolSection("国际音标", entriesOf(ipa)),
                ),
            ),
            UnifiedSymbolTab(
                id = TAB_MATH,
                title = "Σ",
                label = "Σ",
                kind = UnifiedTabKind.SYMBOLS,
                preserveWidth = true,
                sections = listOf(
                    SymbolSection("数字", entriesOf(mathDigits)),
                    SymbolSection("常用运算", entriesOf(mathBasic)),
                    SymbolSection("数学与集合", entriesOf(mathRest)),
                    SymbolSection("希腊字母", entriesOf(greek)),
                    SymbolSection("上下标", entriesOf(supSub)),
                    SymbolSection("箭头", entriesOf(arrows)),
                    SymbolSection("序号数字", entriesOf(numbers)),
                    SymbolSection("计量单位", entriesOf(units)),
                ),
            ),
            UnifiedSymbolTab(
                id = TAB_ZH,
                title = "中",
                label = "中",
                kind = UnifiedTabKind.SYMBOLS,
                preserveWidth = false,
                sections = listOf(
                    SymbolSection("中文标点", entriesOf(zhCommon)),
                    SymbolSection("括号与扩展", entriesOf(zhRest)),
                    SymbolSection("拼音与注音", entriesOf(pinyin)),
                    SymbolSection("图形与装饰", entriesOf(graphic)),
                    SymbolSection("星座", entriesOf(zodiac)),
                ),
            ),
            UnifiedSymbolTab(
                id = TAB_JA,
                title = "日",
                label = "日",
                kind = UnifiedTabKind.SYMBOLS,
                preserveWidth = true,
                sections = listOf(
                    SymbolSection("日文符号", entriesOf(jaPunct)),
                    SymbolSection("平假名", entriesOf(hiragana)),
                    SymbolSection("片假名", entriesOf(katakana)),
                    SymbolSection("带圈文字", entriesOf(circled)),
                ),
            ),
            UnifiedSymbolTab(
                id = TAB_KO,
                title = "韩",
                label = "한",
                kind = UnifiedTabKind.SYMBOLS,
                preserveWidth = true,
                sections = listOf(
                    SymbolSection("韩文字母", entriesOf(korean)),
                ),
            ),
        )
    }

    fun allTabs(
        customTabs: List<CustomSymbolTab>,
        tabOrder: List<String> = emptyList(),
    ): List<UnifiedSymbolTab> {
        val combined = builtInTabs + customTabs.map { custom ->
            UnifiedSymbolTab(
                id = custom.id,
                title = custom.title,
                label = custom.icon,
                kind = UnifiedTabKind.CUSTOM,
                preserveWidth = true,
                sections = custom.sections,
                perLine = custom.perLine,
            )
        }
        if (tabOrder.isEmpty()) return combined
        val byId = combined.associateBy { it.id }
        val ordered = mutableListOf<UnifiedSymbolTab>()
        val seen = HashSet<String>(combined.size)
        for (id in tabOrder) {
            val tab = byId[id]
            if (tab != null && seen.add(id)) ordered += tab
        }
        for (tab in combined) {
            if (seen.add(tab.id)) ordered += tab
        }
        return ordered
    }

    /** 后台预热符号目录、Emoji 字体检测与最近记录缓存，避免首次打开符号面板主线程卡顿。 */
    fun prewarm(context: android.content.Context) {
        builtInTabs
        KaomojiData.categories
        EmojiData.drawableCategories
        EmojiSearchIndex.prewarm()
        CustomSymbolTabs.load(context)
        CustomSymbolTabs.loadTabOrder(context)
        RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_EMOJIS)
        RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_KAOMOJI)
        RecentUsageStore.get(context, RecentUsageStore.KEY_RECENT_SYMBOLS)
    }

    fun exportTabCode(tab: UnifiedSymbolTab): String? {
        val sections = when (tab.kind) {
            UnifiedTabKind.SYMBOLS, UnifiedTabKind.CUSTOM -> tab.sections
            UnifiedTabKind.KAOMOJI -> KaomojiData.categories.map { cat ->
                SymbolSection(cat.name, cat.faces.map { SymbolEntry(it) }, wide = true)
            }
            else -> return null
        }
        val perLine = if (tab.kind == UnifiedTabKind.KAOMOJI && tab.perLine == 0) 4 else tab.perLine
        return CustomSymbolTabs.formatTabCode(tab.title, tab.label.ifBlank { tab.title.take(2) }, sections, perLine)
    }

    /** 快速判断是否存在长按变体（零分配，供高频网格渲染使用）。 */
    fun hasVariants(symbol: String, customVariants: List<String> = emptyList()): Boolean {
        if (customVariants.size > 1) return true
        if (customVariants.size == 1 && customVariants[0] != symbol) return true
        if (SYMBOL_VARIANTS.containsKey(symbol)) return true
        return EmojiSkinTone.hasModifierBase(symbol)
    }

    /** 长按符号或表情时可选的变体；没有变体时返回空表。 */
    fun variantsFor(symbol: String, customVariants: List<String> = emptyList()): List<String> {
        if (customVariants.isNotEmpty()) {
            val merged = (listOf(symbol) + customVariants).distinct()
            if (merged.size > 1) return merged
        }
        val tones = EmojiSkinTone.variants(symbol)
        if (tones.isNotEmpty()) return tones
        return SYMBOL_VARIANTS[symbol].orEmpty()
    }

    private val SYMBOL_VARIANTS: Map<String, List<String>> = mapOf(
        "(" to listOf("(", "（", "[", "【", "{", "「", "『", "《", "<", "〈"),
        ")" to listOf(")", "）", "]", "】", "}", "」", "』", "》", ">", "〉"),
        "（" to listOf("（", "(", "【", "[", "「", "『", "《", "〈", "｛", "〔"),
        "）" to listOf("）", ")", "】", "]", "」", "』", "》", "〉", "｝", "〕"),
        "[" to listOf("[", "【", "「", "『", "〔", "〖", "［"),
        "]" to listOf("]", "】", "」", "』", "〕", "〗", "］"),
        "{" to listOf("{", "｛", "〖", "【", "「"),
        "}" to listOf("}", "｝", "〗", "】", "」"),
        "<" to listOf("<", "≤", "≪", "《", "〈", "‹", "«"),
        ">" to listOf(">", "≥", "≫", "》", "〉", "›", "»"),
        "'" to listOf("'", "‘", "’", "′", "`", "´", "‚"),
        "\"" to listOf("\"", "“", "”", "″", "«", "»", "「", "」", "『", "』"),
        "“" to listOf("“", "”", "\"", "「", "」", "『", "』", "《", "》"),
        "-" to listOf("-", "—", "–", "―", "−", "~", "～", "_", "－"),
        "—" to listOf("—", "——", "-", "–", "―", "～", "_"),
        "=" to listOf("=", "≠", "≈", "≡", "≤", "≥", "±", "∞", "≔"),
        "+" to listOf("+", "±", "×", "÷", "∑", "∏", "＋"),
        "*" to listOf("*", "×", "·", "•", "★", "☆", "※", "＊"),
        "/" to listOf("/", "\\", "÷", "|", "‖", "⁄", "／"),
        "\\" to listOf("\\", "/", "|", "‖", "﹨"),
        "$" to listOf("$", "¥", "￥", "€", "£", "₩", "¢", "฿", "₽", "₹"),
        "¥" to listOf("¥", "￥", "$", "€", "£", "₩", "¢"),
        "￥" to listOf("￥", "¥", "$", "€", "£", "₩", "¢"),
        "?" to listOf("?", "？", "¿", "‽", "⁈", "⁉"),
        "？" to listOf("？", "?", "¿", "‽", "⁈", "⁉"),
        "!" to listOf("!", "！", "¡", "‼", "⁉", "⁈"),
        "！" to listOf("！", "!", "¡", "‼", "⁉", "⁈"),
        "." to listOf(".", "。", "…", "……", "·", "•", "°", "※"),
        "。" to listOf("。", ".", "…", "……", "·", "•", "°"),
        "," to listOf(",", "，", "、", "‚", "„"),
        "，" to listOf("，", ",", "、", "；", "："),
        ":" to listOf(":", "：", "∶", "∷", "≔"),
        "：" to listOf("：", ":", "∶", "∷", "；"),
        ";" to listOf(";", "；", ";", ":"),
        "；" to listOf("；", ";", "：", "，"),
        "%" to listOf("%", "‰", "‱", "℃", "℉", "°"),
        "~" to listOf("~", "～", "〜", "≈", "∽", "〰"),
        "～" to listOf("～", "~", "〜", "≈", "—"),
        "0" to listOf("0", "⁰", "₀", "⓿", "〇", "零"),
        "1" to listOf("1", "¹", "₁", "①", "❶", "Ⅰ", "一"),
        "2" to listOf("2", "²", "₂", "②", "❷", "Ⅱ", "二"),
        "3" to listOf("3", "³", "₃", "③", "❸", "Ⅲ", "三"),
        "4" to listOf("4", "⁴", "₄", "④", "❹", "Ⅳ", "四"),
        "5" to listOf("5", "⁵", "₅", "⑤", "❺", "Ⅴ", "五"),
        "6" to listOf("6", "⁶", "₆", "⑥", "❻", "Ⅵ", "六"),
        "7" to listOf("7", "⁷", "₇", "⑦", "❼", "Ⅶ", "七"),
        "8" to listOf("8", "⁸", "₈", "⑧", "❽", "Ⅷ", "八"),
        "9" to listOf("9", "⁹", "₉", "⑨", "❾", "Ⅸ", "九"),
        "←" to listOf("←", "⇐", "⬅", "⟵", "↩", "↔", "⇄"),
        "→" to listOf("→", "⇒", "➡", "➜", "➤", "⟶", "↪", "↔"),
        "↑" to listOf("↑", "⇑", "⬆", "↕", "↗", "↖"),
        "↓" to listOf("↓", "⇓", "⬇", "↕", "↘", "↙"),
        "★" to listOf("★", "☆", "✦", "✧", "✪", "✫", "✯", "✰"),
        "♥" to listOf("♥", "♡", "❤", "❥", "❣", "ღ"),
        "✔" to listOf("✔", "✓", "☑", "✘", "✖", "✗", "☒"),
    )
}
