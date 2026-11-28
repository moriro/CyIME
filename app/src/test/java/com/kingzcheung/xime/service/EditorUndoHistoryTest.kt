package com.kingzcheung.xime.service

import android.view.inputmethod.InputConnection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class EditorUndoHistoryTest {
    private class FakeEditor(initial: String = "") {
        val text = StringBuilder(initial)
        var cursor = initial.length
        val ic: InputConnection = mock<InputConnection>().also { m ->
            whenever(m.beginBatchEdit()).thenReturn(true)
            whenever(m.endBatchEdit()).thenReturn(true)
            whenever(m.getTextBeforeCursor(any(), any())).thenAnswer { inv ->
                val n = inv.getArgument<Int>(0)
                text.substring((cursor - n).coerceAtLeast(0), cursor)
            }
            whenever(m.getTextAfterCursor(any(), any())).thenAnswer { inv ->
                val n = inv.getArgument<Int>(0)
                text.substring(cursor, (cursor + n).coerceAtMost(text.length))
            }
            whenever(m.commitText(any(), any())).thenAnswer { inv ->
                val s = inv.getArgument<CharSequence>(0).toString()
                text.insert(cursor, s)
                cursor += s.length
                true
            }
            whenever(m.deleteSurroundingText(any(), any())).thenAnswer { inv ->
                val before = inv.getArgument<Int>(0).coerceAtMost(cursor)
                val after = inv.getArgument<Int>(1).coerceAtMost(text.length - cursor)
                text.delete(cursor - before, cursor + after)
                cursor -= before
                true
            }
        }

        fun insert(s: String, history: EditorUndoHistory, now: Long) {
            ic.commitText(s, 1)
            history.recordInsert(s, now)
        }

        fun backspace(history: EditorUndoHistory, now: Long) {
            if (cursor == 0) return
            val removed = text.substring(cursor - 1, cursor)
            ic.deleteSurroundingText(1, 0)
            history.recordDelete(removed, "", now)
        }
    }

    @Test fun undoAndRedoTrackAvailabilityAndRestoreText() {
        val history = EditorUndoHistory()
        val editor = FakeEditor()
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)

        editor.insert("你好", history, 1000L)
        editor.insert("世界", history, 2000L)
        assertEquals("你好世界", editor.text.toString())
        assertTrue(history.canUndo)
        assertFalse(history.canRedo)

        assertTrue(history.undo(editor.ic))
        assertEquals("你好", editor.text.toString())
        assertTrue(history.canUndo)
        assertTrue(history.canRedo)

        assertTrue(history.undo(editor.ic))
        assertEquals("", editor.text.toString())
        assertFalse(history.canUndo)
        assertTrue(history.canRedo)

        assertTrue(history.redo(editor.ic))
        assertEquals("你好", editor.text.toString())
        assertTrue(history.canUndo)
        assertTrue(history.canRedo)

        // 新输入会清空重做栈
        editor.insert("！", history, 3000L)
        assertEquals("你好！", editor.text.toString())
        assertFalse(history.canRedo)
    }

    @Test fun coalescesRapidAsciiWordAndRestoresDeletes() {
        val history = EditorUndoHistory()
        val editor = FakeEditor()
        "hello".forEachIndexed { idx, ch ->
            editor.insert(ch.toString(), history, 1000L + idx * 100L)
        }
        assertEquals("hello", editor.text.toString())
        assertTrue(history.undo(editor.ic))
        assertEquals("", editor.text.toString())
        assertFalse(history.canUndo)
        assertTrue(history.redo(editor.ic))
        assertEquals("hello", editor.text.toString())

        editor.backspace(history, 5000L)
        editor.backspace(history, 5100L)
        assertEquals("hel", editor.text.toString())
        assertTrue(history.undo(editor.ic))
        assertEquals("hello", editor.text.toString())
        assertTrue(history.redo(editor.ic))
        assertEquals("hel", editor.text.toString())
    }

    @Test fun externalMutationInvalidatesStaleUndoStack() {
        val history = EditorUndoHistory()
        val editor = FakeEditor()
        editor.insert("测试", history, 1000L)
        editor.text.replace(0, editor.text.length, "别的字")
        editor.cursor = editor.text.length
        assertFalse(history.undo(editor.ic))
        assertFalse(history.canUndo)
        assertFalse(history.canRedo)
    }
}
