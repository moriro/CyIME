package com.kingzcheung.xime.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomSymbolTabsTest {

    @Test
    fun parseAndFormatRoundTripPreservesSectionsAndVariants() {
        val code = """
            # 测试方案
            @title = 箭头与框线
            @icon = ↣

            [常用箭头]
            ←→↑↓
            →|⇒|➜|➤

            [空白与短语]
            \s;\w;……;——
        """.trimIndent()

        val parsed = CustomSymbolTabs.parseTabCode(code, id = "custom_1")
        assertNotNull(parsed)
        parsed!!
        assertEquals("箭头与框线", parsed.title)
        assertEquals("↣", parsed.icon)
        assertEquals(2, parsed.sections.size)

        val sec0 = parsed.sections[0]
        assertEquals("常用箭头", sec0.title)
        assertEquals(listOf("←", "→", "↑", "↓", "→"), sec0.items.map { it.primary })
        assertEquals(listOf("→", "⇒", "➜", "➤"), sec0.items.last().variants)

        val sec1 = parsed.sections[1]
        assertEquals("空白与短语", sec1.title)
        assertEquals(listOf(" ", "\u3000", "……", "——"), sec1.items.map { it.primary })

        val formatted = CustomSymbolTabs.formatTabCode(parsed.title, parsed.icon, parsed.sections)
        val reparsed = CustomSymbolTabs.parseTabCode(formatted, id = "custom_1")
        assertEquals(parsed, reparsed)
    }

    @Test
    fun emptyOrCommentOnlyCodeReturnsNull() {
        assertNull(CustomSymbolTabs.parseTabCode("# 只有注释\n@title = 空"))
    }

    @Test
    fun jsonRoundTripPreservesTabs() {
        val tab = CustomSymbolTabs.parseTabCode(CustomSymbolTabs.TEMPLATE_CODE, id = "t1")!!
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
    fun variantsForSupportsBothSymbolsAndEmojiSkinTones() {
        val bracketVariants = UnifiedSymbolCatalog.variantsFor("(")
        assertTrue(bracketVariants.containsAll(listOf("(", "（", "[", "【", "{")))

        val skinTones = UnifiedSymbolCatalog.variantsFor("👍")
        assertEquals(6, skinTones.size)
        assertEquals("👍", skinTones.first())

        val custom = UnifiedSymbolCatalog.variantsFor("★", listOf("☆", "✦"))
        assertEquals(listOf("★", "☆", "✦"), custom)
    }
}
