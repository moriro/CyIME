package com.kingzcheung.xime.settings

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kingzcheung.xime.ui.keyboard.KeyGestureActions
import com.kingzcheung.xime.ui.keyboard.KeyboardKeyMetrics
import com.kingzcheung.xime.ui.keyboard.SymbolInputMode
import com.kingzcheung.xime.ui.keyboard.withSymbolInput
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], application = Application::class)
class KeySymbolConfigCodecTest {
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @After fun cleanup() {
        CustomKeySymbols.saveQwertyExtras(app, false, emptyMap(), reload = false)
        CustomKeySymbols.saveQwertyExtras(app, true, emptyMap(), reload = false)
        CustomKeySymbols.saveCharKeys(app, false, emptyMap(), reload = false)
        CustomKeySymbols.saveCharKeys(app, true, emptyMap(), reload = false)
    }

    @Test fun parsesSingleCharsDelimitedEscapesAndUnicode() {
        assertEquals(listOf("F", "_", "f"), KeySymbolConfigCodec.parseValue("F_f"))
        assertEquals(listOf("A", "a", "/", "\\", ";"), KeySymbolConfigCodec.parseValue("""A;a;/;\\;\;"""))
        assertEquals(listOf("_", "——"), KeySymbolConfigCodec.parseValue("_;——"))
        assertEquals(listOf("；", ";"), KeySymbolConfigCodec.parseValue("""；\;"""))
        assertEquals(listOf(";"), KeySymbolConfigCodec.parseValue("""\;"""))
        assertEquals(listOf(" ", "\u3000", "\t", "\n"), KeySymbolConfigCodec.parseValue("""\s\w\t\n"""))
        assertEquals(listOf("\u3000", "A", "😀"), KeySymbolConfigCodec.parseValue("""\u3000\u0041\u{1F600}"""))
        assertEquals(listOf("", "", "a", "b"), KeySymbolConfigCodec.parseValue(";;a;b"))
        assertEquals("␣", KeySymbolConfigCodec.displayLabel(" "))
        assertEquals("□", KeySymbolConfigCodec.displayLabel("\u3000"))

        val withActions = KeySymbolConfigCodec.parseValue("""c;\cyCopy;\cyPaste;\cyUndo;\cyRedo""")
        assertEquals(listOf("c", "\\cyCopy", "\\cyPaste", "\\cyUndo", "\\cyRedo"), withActions)
        assertEquals("copy", KeySymbolConfigCodec.actionIdOf(withActions[1]))
        assertEquals("复制", KeySymbolConfigCodec.displayLabel(withActions[1]))
        assertEquals("""c;\cyCopy;\cyPaste;\cyUndo;\cyRedo""", KeySymbolConfigCodec.formatValue(withActions))
        assertEquals(listOf("z", "\\cyUndo"), KeySymbolConfigCodec.parseValue("""z\cyUndo"""))
    }

    @Test fun parsesAllBuiltInPresetsWithoutErrors() {
        for (preset in KeySymbolPresets.all) {
            val code = preset.code ?: continue
            val parsed = KeySymbolConfigCodec.parseSchemeCode(code)
            assertTrue("Preset ${preset.id} had errors: ${parsed.errors}", parsed.errors.isEmpty())
            assertTrue(parsed.entries.isNotEmpty())
        }
        val zh = KeySymbolConfigCodec.parseSchemeCode(KeySymbolPresets.byId("gboard_zh_cn")!!.code!!)
        assertEquals(listOf("_", "——"), zh.entries["f"])
        assertEquals(listOf("；", ";"), zh.entries["b"])
        assertEquals(listOf("，", "、"), zh.entries[","])
        assertEquals(15, zh.entries["."]!!.size)
        assertEquals("……", zh.entries["."]!![1])
        assertEquals("——", zh.entries["."]!!.last())

        val accents = KeySymbolConfigCodec.parseSchemeCode(KeySymbolPresets.byId("gboard_alphabet_accents")!!.code!!)
        assertEquals(listOf(">", "í", "î", "ì", "ĭ", "ī", "ï", "ĩ", "ĳ", "į", "ı"), accents.entries["i"])
    }

    @Test fun roundTripsExportAndApplySchemeCode() {
        val zhPreset = KeySymbolPresets.byId("gboard_zh_cn")!!.code!!
        val parsed = KeySymbolConfigCodec.parseSchemeCode(zhPreset)
        val base = QwertySwipeSymbols.slotIds.associateWith { "" }
        val applied = CustomKeySymbols.applySchemeEntries(parsed.entries, base)

        assertEquals("～", applied.qwertyValues["up.q"])
        assertEquals("~", applied.qwertyValues["down.q"])
        assertEquals(listOf("「"), applied.letterExtras["t"])
        assertEquals(listOf("¹", "½", "⅓", "¼", "⅛"), applied.charKeys["1"])
        assertEquals(listOf("，", "、"), applied.charKeys[","])

        val exported = CustomKeySymbols.exportQwertyCode("test", applied.qwertyValues, applied.letterExtras, applied.charKeys)
        val reparsed = KeySymbolConfigCodec.parseSchemeCode(exported)
        assertTrue(reparsed.errors.isEmpty())
        assertEquals(applied.charKeys["."], reparsed.entries["."])
        assertEquals(listOf("【", "[", "「"), reparsed.entries["t"])
    }

    @Test fun multiRowGridMetricsPlaceAnchorOnBottomRowAndStepIn2D() {
        val items = listOf(">", "í", "î", "ì", "ĭ", "ī", "ï", "ĩ", "ĳ", "į", "ı")
        val cols = KeyboardKeyMetrics.longPressGridColumns(items.size)
        assertEquals(4, cols)
        val (ordered, anchorCol) = KeyboardKeyMetrics.longPressGridOrder(
            items = items, nearFirst = listOf(">"), keyCenterX = 220f, gridLeft = 100f, cellWidth = 50f, columns = cols)
        assertEquals(2, anchorCol)
        assertEquals(">", ordered[anchorCol])

        // 不动停在默认项；往上一格进第二行同一列；往左一格减一列
        assertEquals(2, KeyboardKeyMetrics.longPressGridStep(anchorCol, 0f, 0f, 50f, 44f, cols, items.size))
        assertEquals(6, KeyboardKeyMetrics.longPressGridStep(anchorCol, 0f, -44f, 50f, 44f, cols, items.size))
        assertEquals(5, KeyboardKeyMetrics.longPressGridStep(anchorCol, -50f, -44f, 50f, 44f, cols, items.size))
    }

    @Test fun longPressModeOpensPopupWhenExtrasConfigured() {
        val events = mutableListOf<String>()
        val base = KeyGestureActions(
            text = "t", onTap = {}, onPress = {}, onRelease = {}, onPreview = {},
            upText = "【", downText = "[",
            onUp = { events += "up:$it" },
            onDown = { events += "down:$it" },
            onLongPressSelect = { events += "extra:$it" },
        )
        val mapped = base.withSymbolInput(SymbolInputMode.LONG_PRESS, "【", extraSymbols = listOf("「", "{"))
        assertEquals(listOf("【", "「", "{"), mapped.longPressItems)
        mapped.onLongPressSelect!!.invoke("「")
        assertEquals(listOf("extra:「"), events)
    }

    @Test fun longPressModeIncludesDownAndHorizontalSymbols() {
        val base = KeyGestureActions(
            text = "y", onTap = {}, onPress = {}, onRelease = {}, onPreview = {},
            upText = "]", downText = "ÿ",
            onUp = {}, onDown = {}, onLongPressSelect = {},
        )
        val mapped = base.withSymbolInput(
            mode = SymbolInputMode.LONG_PRESS,
            symbol = "]",
            downSymbol = "ÿ",
            leftSymbol = "«",
            rightSymbol = "»",
            extraSymbols = listOf("ý"),
        )
        assertEquals(listOf("]", "ÿ", "«", "»", "ý"), mapped.longPressItems)
    }

    @Test fun parsesCyNoneAndFormatsFourWaySlots() {
        // 四向拂动顺序同日语假名：左、上、右、下
        val raw = """a;b;\cyNone;c;d;eve"""
        val parsed = KeySymbolConfigCodec.parseValue(raw)
        assertEquals(listOf("a", "b", "", "c", "d", "eve"), parsed)
        val slots = KeySymbolConfigCodec.toSlots4(raw)
        assertEquals("a", slots.left)
        assertEquals("b", slots.up)
        assertEquals("", slots.right)
        assertEquals("c", slots.down)
        assertEquals(listOf("d", "eve"), slots.extras)

        val formatted = KeySymbolConfigCodec.formatValue4(
            KeySymbolConfigCodec.fromSlots4(left = "a", up = "b", right = "", down = "c", extras = listOf("d", "eve")),
        )
        assertEquals("""a;b;\cyNone;c;d;eve""", formatted)
        assertEquals(slots, KeySymbolConfigCodec.toSlots4(formatted))

        val clearActions = KeySymbolConfigCodec.parseValue("""\cyClear;\cyClearAll;\cyUndoClear""")
        assertEquals("clear_composition", KeySymbolConfigCodec.actionIdOf(clearActions[0]))
        assertEquals("clear_all", KeySymbolConfigCodec.actionIdOf(clearActions[1]))
        assertEquals("undo_clear", KeySymbolConfigCodec.actionIdOf(clearActions[2]))
    }

    @Test fun userPresetCrudRoundTrip() {
        val preset = CustomKeySymbols.UserPreset(
            id = "test_preset_1",
            name = "我的测试方案",
            boardTag = "zh",
            code = "a = @;#;\\cyNone;$;á",
        )
        CustomKeySymbols.saveUserPreset(app, preset)
        val loaded = CustomKeySymbols.loadUserPresets(app, "zh")
        assertTrue(loaded.any { it.id == preset.id && it.name == preset.name && it.code == preset.code })
        CustomKeySymbols.deleteUserPreset(app, preset.id)
        assertTrue(CustomKeySymbols.loadUserPresets(app, "zh").none { it.id == preset.id })
    }
}
