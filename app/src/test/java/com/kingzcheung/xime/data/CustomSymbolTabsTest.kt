package com.kingzcheung.xime.data

import com.kingzcheung.xime.ui.keyboard.KeyboardKeyMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSymbolTabsTest {

    @Test
    fun parseAndFormatRoundTripPreservesPerLineSectionsAndVariants() {
        val code = """
            # 测试方案
            @title = 数字与箭头
            @icon = ↣
            @perline = 4 # 每行显示数量，0 自动分配

            [数字] # 统一用 ; 分隔
            1;¹;₁;
            2;²;₂;

            [符号与空白]
            →;⇒;➜;➤;
            \s;\w;……;——;
            \#;＃;
        """.trimIndent()

        val parsed = CustomSymbolTabs.parseTabCode(code, id = "custom_1")
        assertNotNull(parsed)
        parsed!!
        assertEquals("数字与箭头", parsed.title)
        assertEquals("↣", parsed.icon)
        assertEquals(4, parsed.perLine)
        assertEquals(2, parsed.sections.size)

        val sec0 = parsed.sections[0]
        assertEquals("数字", sec0.title)
        assertEquals(listOf("1", "2"), sec0.items.map { it.primary })
        assertEquals(listOf("1", "¹", "₁"), sec0.items[0].variants)
        assertEquals(listOf("2", "²", "₂"), sec0.items[1].variants)

        val sec1 = parsed.sections[1]
        assertEquals("符号与空白", sec1.title)
        assertEquals(listOf("→", " ", "#"), sec1.items.map { it.primary })
        assertEquals(listOf(" ", "\u3000", "……", "——"), sec1.items[1].variants)

        val formatted = CustomSymbolTabs.formatTabCode(parsed.title, parsed.icon, parsed.sections, parsed.perLine)
        val reparsed = CustomSymbolTabs.parseTabCode(formatted, id = "custom_1")
        assertEquals(parsed, reparsed)
    }

    @Test
    fun emptyOrCommentOnlyCodeReturnsNull() {
        assertNull(CustomSymbolTabs.parseTabCode("# 只有注释\n@title = 空"))
    }

    @Test
    fun jsonRoundTripPreservesTabsAndPerLine() {
        val tab = CustomSymbolTabs.parseTabCode(CustomSymbolTabs.TEMPLATE_CODE, id = "t1")!!.copy(perLine = 5)
        val json = CustomSymbolTabs.encodeJson(listOf(tab))
        val decoded = CustomSymbolTabs.decodeJson(json)
        assertEquals(listOf(tab), decoded)
    }

    @Test
    fun builtInCatalogContainsExpectedTabsAndSubcategories() {
        val tabs = UnifiedSymbolCatalog.builtInTabs
        assertEquals(
            listOf("recent", "emoji", "kaomoji", "en", "math", "zh", "ja", "ko"),
            tabs.map { it.id },
        )
        for (tab in tabs.filter { it.kind == UnifiedTabKind.SYMBOLS }) {
            assertTrue("${tab.id} 应有子分类", tab.sections.isNotEmpty())
            assertTrue("${tab.id} 每个子分类应非空", tab.sections.all { it.items.isNotEmpty() })
            val exported = UnifiedSymbolCatalog.exportTabCode(tab)
            assertNotNull("${tab.id} 应可导出方案", exported)
        }
    }

    @Test
    fun variantsForAndHasVariantsWorkConsistently() {
        assertTrue(UnifiedSymbolCatalog.hasVariants("("))
        val bracketVariants = UnifiedSymbolCatalog.variantsFor("(")
        assertTrue(bracketVariants.containsAll(listOf("(", "（", "[", "【", "{")))

        assertTrue(UnifiedSymbolCatalog.hasVariants("👍"))
        val skinTones = UnifiedSymbolCatalog.variantsFor("👍")
        assertEquals(6, skinTones.size)
        assertEquals("👍", skinTones.first())

        assertFalse(UnifiedSymbolCatalog.hasVariants("😀"))

        assertTrue(UnifiedSymbolCatalog.hasVariants("★", listOf("☆", "✦")))
        val custom = UnifiedSymbolCatalog.variantsFor("★", listOf("☆", "✦"))
        assertEquals(listOf("★", "☆", "✦"), custom)
    }

    @Test
    fun allTabsRespectsCustomOrder() {
        val custom = CustomSymbolTabs.parseTabCode(CustomSymbolTabs.TEMPLATE_CODE, id = "custom_order")!!
        val ordered = UnifiedSymbolCatalog.allTabs(listOf(custom), listOf("custom_order", UnifiedSymbolCatalog.TAB_EN, UnifiedSymbolCatalog.TAB_RECENT))
        assertEquals("custom_order", ordered[0].id)
        assertEquals(UnifiedSymbolCatalog.TAB_EN, ordered[1].id)
        assertEquals(UnifiedSymbolCatalog.TAB_RECENT, ordered[2].id)
        assertEquals(UnifiedSymbolCatalog.builtInTabs.size + 1, ordered.size)
    }

    @Test
    fun longPressNearestIndexPicksExactCellUnderFinger() {
        // 3 rows x 4 cols (10 items), left=0, top=-150, cellW=50, rowH=50
        // bottom row (indices 0..3): cy = -25; middle row (4..7): cy = -75; top row (8..9): cy = -125
        assertEquals(0, KeyboardKeyMetrics.longPressNearestIndex(25f, -25f, 0f, -150f, 50f, 50f, 4, 10))
        assertEquals(2, KeyboardKeyMetrics.longPressNearestIndex(125f, -20f, 0f, -150f, 50f, 50f, 4, 10))
        assertEquals(6, KeyboardKeyMetrics.longPressNearestIndex(125f, -75f, 0f, -150f, 50f, 50f, 4, 10))
        assertEquals(9, KeyboardKeyMetrics.longPressNearestIndex(75f, -125f, 0f, -150f, 50f, 50f, 4, 10))
        // Empty cells on top-right (cols 2..3, y=-125) fall back to nearest valid item (row 1 col 2/3 or top col 1)
        assertEquals(6, KeyboardKeyMetrics.longPressNearestIndex(125f, -110f, 0f, -150f, 50f, 50f, 4, 10))
    }

    @Test
    fun enDigitsMovedToMathTab() {
        val enTab = UnifiedSymbolCatalog.builtInTabs.first { it.id == UnifiedSymbolCatalog.TAB_EN }
        val mathTab = UnifiedSymbolCatalog.builtInTabs.first { it.id == UnifiedSymbolCatalog.TAB_MATH }
        val enPrimaries = enTab.sections.flatMap { it.items }.map { it.primary }.toSet()
        assertFalse("En 标签不应包含数字 1", "1" in enPrimaries)
        assertFalse("En 标签不应包含数字 0", "0" in enPrimaries)
        val mathDigitSec = mathTab.sections.firstOrNull { it.title == "数字" }
        assertNotNull("Σ 标签应包含数字子分类", mathDigitSec)
        assertEquals(listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"), mathDigitSec!!.items.map { it.primary })
    }

    @Test
    fun emojiSearchMatchesChineseEnglishShortcodeAndHexCode() {
        assertTrue("中文搜索「笑」应匹配到笑脸", EmojiSearchIndex.search("笑").any { it == "😀" || it == "😂" || it == "😊" })
        assertTrue("英文搜索 smile 应匹配到笑脸", EmojiSearchIndex.search("smile").any { it == "😀" || it == "😊" || it == "😄" })
        assertTrue("短码搜索 :joy: 应匹配到 😂", "😂" in EmojiSearchIndex.search(":joy:"))
        assertTrue("十六进制码位 1f600 应匹配到 😀", "😀" in EmojiSearchIndex.search("1f600"))
        assertTrue("Unicode 转义 \\u{1F600} 应匹配到 😀", "😀" in EmojiSearchIndex.search("\\u{1F600}"))
        assertTrue("直接输入 Emoji 😀 应精确匹配到 😀", "😀" in EmojiSearchIndex.search("😀"))
    }
}
