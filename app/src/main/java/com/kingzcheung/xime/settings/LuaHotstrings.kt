package com.kingzcheung.xime.settings

import android.content.Context
import org.luaj.vm2.Globals
import org.luaj.vm2.LuaTable
import org.luaj.vm2.LuaValue
import org.luaj.vm2.Varargs
import org.luaj.vm2.lib.DebugLib
import org.luaj.vm2.lib.OneArgFunction
import org.luaj.vm2.lib.ZeroArgFunction
import org.luaj.vm2.lib.jse.JsePlatform
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * 基于 Lua 沙箱的热字串（Hotstring）引擎。
 *
 * 在输入编码、候选首选或直接输入（如 `@`、英文单词、含数字编码）匹配时动态生成候选词：
 * - `now` / `现在` → `2026.11.28 周六 23:30:53`
 * - `shijian` / `sj` → `23:30:53`, `23：30：53`
 * - `@` → `gmail.com`, `qq.com`
 * - `sigma` → `σ`, `Σ`
 * - `rand4` → 4 位随机数（受「数字输入开关」控制）
 *
 * 沙箱仅加载基础/字符串/表/数学库及安全宿主辅助函数，不暴露 io/os/luajava。
 */
internal object LuaHotstrings {
    const val KEY_ENABLED = "lua_hotstrings_enabled"
    const val KEY_DIGIT_INPUT = "lua_hotstrings_digit_input"
    const val KEY_SCRIPT = "lua_hotstrings_script"

    private const val MAX_RESULTS = 12
    private val secureRandom = SecureRandom()

    data class HotstringCandidate(
        val text: String,
        val comment: String = "",
    )

    data class EvaluationResult(
        val candidates: List<HotstringCandidate>,
        val error: String? = null,
    )

    val DEFAULT_SCRIPT: String = """
        -- 热字串（Lua）：输入匹配触发词时在候选栏生成动态内容
        -- 函数 expand(ctx) 参数：
        --   ctx.code        当前输入编码（如 "now", "sj", "@", "sigma", "rand4"）
        --   ctx.text        当前首选候选词（如 "现在"）
        --   ctx.before      光标前已上屏文字
        --   ctx.digit_input 「数字输入开关」是否开启（true / false）
        -- 返回字符串数组或 { text = "内容", comment = "注释" } 数组
        -- 可用内置函数：now(fmt), weekday_zh(), rand_digits(n), timestamp()

        function expand(ctx)
          local code = string.lower(ctx.code or "")
          local text = ctx.text or ""
          local before = ctx.before or ""

          if code == "now" or text == "现在" then
            return {
              { text = now("yyyy.MM.dd") .. " " .. weekday_zh() .. " " .. now("HH:mm:ss"), comment = "现在" },
            }
          end

          if code == "shijian" or code == "sj" then
            return {
              { text = now("HH:mm:ss"), comment = "时间" },
              { text = now("HH：mm：ss"), comment = "全角" },
            }
          end

          if code == "@" or string.sub(before, -1) == "@" then
            return {
              { text = "gmail.com", comment = "邮箱" },
              { text = "qq.com", comment = "邮箱" },
            }
          end

          if code == "sigma" then
            return {
              { text = "σ", comment = "sigma" },
              { text = "Σ", comment = "SIGMA" },
            }
          end

          if ctx.digit_input then
            local n = string.match(code, "^rand(%d+)$")
            if n then
              local len = tonumber(n)
              if len and len >= 1 and len <= 12 then
                return {
                  { text = rand_digits(len), comment = "随机数" },
                }
              end
            end
          end

          return nil
        end
    """.trimIndent()

    @Volatile private var cachedScript: String? = null
    @Volatile private var cachedGlobals: Globals? = null
    @Volatile private var cachedExpandFn: LuaValue? = null
    @Volatile private var cachedError: String? = null
    private val lock = Any()

    fun isEnabled(context: Context): Boolean =
        SettingsPreferences.getPrefsPublic(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        SettingsPreferences.getPrefsPublic(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isDigitInputEnabled(context: Context): Boolean =
        SettingsPreferences.getPrefsPublic(context).getBoolean(KEY_DIGIT_INPUT, true)

    fun setDigitInputEnabled(context: Context, enabled: Boolean) {
        SettingsPreferences.getPrefsPublic(context).edit().putBoolean(KEY_DIGIT_INPUT, enabled).apply()
    }

    fun loadScript(context: Context): String {
        val saved = SettingsPreferences.getPrefsPublic(context).getString(KEY_SCRIPT, null)
        return if (saved.isNullOrBlank()) DEFAULT_SCRIPT else saved
    }

    fun saveScript(context: Context, script: String) {
        val clean = script.trimEnd()
        SettingsPreferences.getPrefsPublic(context).edit().putString(KEY_SCRIPT, clean).apply()
        synchronized(lock) {
            cachedScript = null
            cachedGlobals = null
            cachedExpandFn = null
            cachedError = null
        }
    }

    fun resetScript(context: Context) {
        saveScript(context, DEFAULT_SCRIPT)
    }

    /** 在输入主路径快速求值；禁用或出错时返回空列表。 */
    fun evaluate(
        context: Context,
        code: String,
        primaryCandidate: String = "",
        before: String = "",
        nowProvider: () -> Date = { Date() },
    ): List<HotstringCandidate> {
        if (!isEnabled(context)) return emptyList()
        if (code.isEmpty() && primaryCandidate.isEmpty() && before.isEmpty()) return emptyList()
        val digitInput = isDigitInputEnabled(context)
        val script = loadScript(context)
        return evaluateScript(script, code, primaryCandidate, before, digitInput, useCache = true, nowProvider = nowProvider).candidates
    }

    /** 对任意脚本做一次沙箱编译与测试求值（设置页即时测试 / 单测使用）。 */
    fun evaluateScript(
        script: String,
        code: String,
        primaryCandidate: String = "",
        before: String = "",
        digitInput: Boolean = true,
        useCache: Boolean = false,
        nowProvider: () -> Date = { Date() },
    ): EvaluationResult = synchronized(lock) {
        try {
            val fn = if (useCache) {
                ensureCompiled(script) ?: return EvaluationResult(emptyList(), cachedError)
            } else {
                val (g, err) = compileSandbox(script, nowProvider)
                if (g == null) return EvaluationResult(emptyList(), err)
                val expand = g.get("expand")
                if (!expand.isfunction()) return EvaluationResult(emptyList(), "脚本缺少 expand(ctx) 函数")
                expand
            }
            if (useCache) {
                currentNowProvider = nowProvider
            }
            instructionCounter = 0
            val ctx = LuaTable().apply {
                set("code", LuaValue.valueOf(code))
                set("text", LuaValue.valueOf(primaryCandidate))
                set("before", LuaValue.valueOf(before))
                set("digit_input", LuaValue.valueOf(digitInput))
            }
            val ret = fn.call(ctx)
            EvaluationResult(parseResultTable(ret), null)
        } catch (e: Throwable) {
            EvaluationResult(emptyList(), e.message ?: e.javaClass.simpleName)
        } finally {
            if (useCache) {
                currentNowProvider = defaultNowProvider
            }
        }
    }

    private val defaultNowProvider: () -> Date = { Date() }
    @Volatile private var currentNowProvider: () -> Date = defaultNowProvider

    private fun ensureCompiled(script: String): LuaValue? {
        if (cachedScript == script) return cachedExpandFn
        val (g, err) = compileSandbox(script) { currentNowProvider() }
        cachedScript = script
        cachedGlobals = g
        cachedError = err
        val fn = g?.get("expand")?.takeIf { it.isfunction() }
        if (g != null && fn == null) cachedError = "脚本缺少 expand(ctx) 函数"
        cachedExpandFn = fn
        return fn
    }

    private const val MAX_INSTRUCTIONS_PER_CALL = 50_000
    @Volatile private var instructionCounter = 0

    private fun compileSandbox(script: String, nowProvider: () -> Date): Pair<Globals?, String?> {
        return try {
            instructionCounter = 0
            val globals = JsePlatform.standardGlobals().apply {
                load(object : DebugLib() {
                    override fun onInstruction(pc: Int, v: Varargs?, top: Int) {
                        if (++instructionCounter > MAX_INSTRUCTIONS_PER_CALL) {
                            throw IllegalStateException("热字串脚本指令超限（请检查是否存在死循环）")
                        }
                    }
                    override fun onCall(f: org.luaj.vm2.LuaFunction?) {}
                    override fun onCall(c: org.luaj.vm2.LuaClosure?, args: Varargs?, stack: Array<LuaValue>?) {}
                    override fun onReturn() {}
                })
                // 剥离危险库与文件/反射接口
                set("dofile", LuaValue.NIL)
                set("loadfile", LuaValue.NIL)
                set("require", LuaValue.NIL)
                set("package", LuaValue.NIL)
                set("io", LuaValue.NIL)
                set("os", LuaValue.NIL)
                set("luajava", LuaValue.NIL)
                set("debug", LuaValue.NIL)
                // 注入安全热字串辅助函数
                set("now", object : OneArgFunction() {
                    override fun call(arg: LuaValue): LuaValue {
                        val pattern = if (arg.isnil()) "yyyy.MM.dd HH:mm:ss" else arg.tojstring()
                        val formatted = runCatching {
                            SimpleDateFormat(pattern, Locale.CHINA).format(nowProvider())
                        }.getOrDefault("")
                        return LuaValue.valueOf(formatted)
                    }
                })
                set("weekday_zh", object : ZeroArgFunction() {
                    override fun call(): LuaValue {
                        val cal = Calendar.getInstance().apply { time = nowProvider() }
                        val label = when (cal.get(Calendar.DAY_OF_WEEK)) {
                            Calendar.SUNDAY -> "周日"
                            Calendar.MONDAY -> "周一"
                            Calendar.TUESDAY -> "周二"
                            Calendar.WEDNESDAY -> "周三"
                            Calendar.THURSDAY -> "周四"
                            Calendar.FRIDAY -> "周五"
                            Calendar.SATURDAY -> "周六"
                            else -> ""
                        }
                        return LuaValue.valueOf(label)
                    }
                })
                set("rand_digits", object : OneArgFunction() {
                    override fun call(arg: LuaValue): LuaValue {
                        val n = arg.optint(4).coerceIn(1, 16)
                        val sb = StringBuilder(n)
                        repeat(n) { sb.append(secureRandom.nextInt(10)) }
                        return LuaValue.valueOf(sb.toString())
                    }
                })
                set("timestamp", object : ZeroArgFunction() {
                    override fun call(): LuaValue = LuaValue.valueOf((nowProvider().time / 1000L).toString())
                })
            }
            globals.load(script, "hotstrings.lua").call()
            globals to null
        } catch (e: Throwable) {
            null to (e.message ?: e.javaClass.simpleName)
        }
    }

    private fun parseResultTable(value: LuaValue): List<HotstringCandidate> {
        if (value.isnil()) return emptyList()
        if (value.isstring()) {
            val s = value.tojstring()
            return if (s.isNotEmpty()) listOf(HotstringCandidate(s)) else emptyList()
        }
        if (!value.istable()) return emptyList()
        val out = ArrayList<HotstringCandidate>()
        val len = value.length().coerceAtMost(MAX_RESULTS)
        for (i in 1..len) {
            val item = value.get(i)
            when {
                item.isstring() -> {
                    val text = item.tojstring()
                    if (text.isNotEmpty()) out += HotstringCandidate(text)
                }
                item.istable() -> {
                    val textVal = item.get("text")
                    val text = if (textVal.isstring() || textVal.isnumber()) textVal.tojstring() else ""
                    val commentVal = item.get("comment")
                    val comment = if (commentVal.isstring() || commentVal.isnumber()) commentVal.tojstring() else ""
                    if (text.isNotEmpty()) out += HotstringCandidate(text, comment)
                }
            }
        }
        return out
    }
}
