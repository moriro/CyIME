package com.kingzcheung.xime.service

import android.view.inputmethod.InputConnection

/**
 * 当前输入框会话内的撤销 / 重做历史。
 *
 * Android InputConnection 没有提供 canUndo/canRedo 查询，靠自己记录本次会话中经由输入法产生的
 * 插入与删除，才能准确决定上栏是否显示「撤销」「重做」并在任意应用里可靠还原。
 */
internal class EditorUndoHistory(
    private val maxDepth: Int = DEFAULT_MAX_DEPTH,
) {
    sealed interface EditOp {
        val at: Long
        data class Insert(val text: String, override val at: Long) : EditOp
        data class Delete(val before: String, val after: String, override val at: Long) : EditOp
    }

    private val undoStack = ArrayDeque<EditOp>()
    private val redoStack = ArrayDeque<EditOp>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun reset() {
        undoStack.clear()
        redoStack.clear()
    }

    fun recordInsert(text: String, now: Long) {
        if (text.isEmpty()) return
        redoStack.clear()
        val prev = undoStack.lastOrNull()
        if (prev is EditOp.Insert && canCoalesceInsert(prev, text, now)) {
            undoStack.removeLast()
            undoStack.addLast(EditOp.Insert(prev.text + text, now))
        } else {
            pushUndo(EditOp.Insert(text, now))
        }
    }

    fun recordDelete(before: String, after: String = "", now: Long) {
        if (before.isEmpty() && after.isEmpty()) return
        redoStack.clear()
        val prev = undoStack.lastOrNull()
        if (prev is EditOp.Delete && after.isEmpty() && prev.after.isEmpty() &&
            before.length == 1 && prev.before.length < MAX_COALESCED_LENGTH &&
            now - prev.at <= DELETE_COALESCE_MS
        ) {
            undoStack.removeLast()
            undoStack.addLast(EditOp.Delete(before + prev.before, "", now))
        } else {
            pushUndo(EditOp.Delete(before, after, now))
        }
    }

    /** 撤销最近一次编辑；光标前内容已被外部改掉时清理失效记录并返回 false。 */
    fun undo(ic: InputConnection): Boolean {
        while (undoStack.isNotEmpty()) {
            val op = undoStack.removeLast()
            when (op) {
                is EditOp.Insert -> {
                    val before = runCatching { ic.getTextBeforeCursor(op.text.length, 0)?.toString() }.getOrNull()
                    if (before != op.text) {
                        undoStack.clear()
                        redoStack.clear()
                        return false
                    }
                    ic.beginBatchEdit()
                    val deleted = try {
                        ic.deleteSurroundingText(op.text.length, 0)
                    } finally {
                        ic.endBatchEdit()
                    }
                    if (!deleted) {
                        undoStack.clear()
                        redoStack.clear()
                        return false
                    }
                    pushRedo(op)
                    return true
                }
                is EditOp.Delete -> {
                    ic.beginBatchEdit()
                    val restored = try {
                        val combined = op.before + op.after
                        val ok = ic.commitText(combined, 1)
                        if (ok && op.after.isNotEmpty()) {
                            ic.commitTextWithCaret("", CommitCaret(caretBack = op.after.length))
                        }
                        ok
                    } finally {
                        ic.endBatchEdit()
                    }
                    if (!restored) {
                        undoStack.clear()
                        redoStack.clear()
                        return false
                    }
                    pushRedo(op)
                    return true
                }
            }
        }
        return false
    }

    /** 重做最近一次被撤销的编辑。 */
    fun redo(ic: InputConnection): Boolean {
        if (redoStack.isEmpty()) return false
        val op = redoStack.removeLast()
        when (op) {
            is EditOp.Insert -> {
                ic.beginBatchEdit()
                val ok = try {
                    ic.commitText(op.text, 1)
                } finally {
                    ic.endBatchEdit()
                }
                if (!ok) {
                    redoStack.clear()
                    return false
                }
                pushUndo(op)
                return true
            }
            is EditOp.Delete -> {
                val beforeOk = op.before.isEmpty() ||
                    runCatching { ic.getTextBeforeCursor(op.before.length, 0)?.toString() }.getOrNull() == op.before
                val afterOk = op.after.isEmpty() ||
                    runCatching { ic.getTextAfterCursor(op.after.length, 0)?.toString() }.getOrNull() == op.after
                if (!beforeOk || !afterOk) {
                    redoStack.clear()
                    return false
                }
                ic.beginBatchEdit()
                val ok = try {
                    ic.deleteSurroundingText(op.before.length, op.after.length)
                } finally {
                    ic.endBatchEdit()
                }
                if (!ok) {
                    redoStack.clear()
                    return false
                }
                pushUndo(op)
                return true
            }
        }
    }

    private fun canCoalesceInsert(prev: EditOp.Insert, next: String, now: Long): Boolean {
        if (now - prev.at > INSERT_COALESCE_MS) return false
        if (prev.text.length >= MAX_COALESCED_LENGTH) return false
        if (next.length != 1) return false
        val c = next[0]
        if (!c.isAsciiWordChar()) return false
        return prev.text.all { it.isAsciiWordChar() }
    }

    private fun pushUndo(op: EditOp) {
        if (undoStack.size >= maxDepth) undoStack.removeFirst()
        undoStack.addLast(op)
    }

    private fun pushRedo(op: EditOp) {
        if (redoStack.size >= maxDepth) redoStack.removeFirst()
        redoStack.addLast(op)
    }

    private fun Char.isAsciiWordChar(): Boolean =
        this in 'a'..'z' || this in 'A'..'Z' || this in '0'..'9'

    companion object {
        const val DEFAULT_MAX_DEPTH = 64
        const val INSERT_COALESCE_MS = 800L
        const val DELETE_COALESCE_MS = 600L
        private const val MAX_COALESCED_LENGTH = 32
    }
}
