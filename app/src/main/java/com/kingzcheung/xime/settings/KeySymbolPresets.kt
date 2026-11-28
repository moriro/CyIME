package com.kingzcheung.xime.settings

/**
 * 内置按键符号预设方案，可直接一键应用或在代码编辑器里二次修改。
 */
internal object KeySymbolPresets {
    data class Preset(
        val id: String,
        val name: String,
        val description: String,
        val code: String?, // null 表示恢复 CyIME 原先默认
    )

    val all: List<Preset> = listOf(
        Preset(
            id = "cyime_default",
            name = "CyIME 默认",
            description = "恢复 CyIME 原先默认上下角标，清空额外长按符号",
            code = null,
        ),
        Preset(
            id = "gboard_alphabet",
            name = "Gboard Alphabet",
            description = "Gboard 英文符号与数字分数、句号快捷标点",
            code = """
# Gboard Alphabet
q = ~
w = `
e = |
r = =
t = [
y = ]
u = <
i = >
o = {
p = }

a = @
s = #
d = $
f = _
g = &
h = -
j = +
k = (
l = )

z = *
x = "
c = '
v = :
b = \;
n = !
m = ?

1 = ¹½⅓¼⅛
2 = ²⅔
3 = ³¾⅜
4 = ⁴
5 = ⁵⅝
6 = ⁶
7 = ⁷⅞
8 = ⁸
9 = ⁹
0 = ⁰ⁿ∅
. = ?!,\;:'"()-/@#&%+
            """.trimIndent(),
        ),
        Preset(
            id = "gboard_zh_cn",
            name = "Gboard 简体中文",
            description = "Gboard 简体中文全角/半角配对符号、数字分数与常用中文句号标点",
            code = """
# Gboard 简体中文
q = ～~
w = 、`
e = ｜|
r = =＝
t = 【[「
y = 】]」
u = 《<〈
i = 》>〉
o = ｛{『
p = ｝}』

a = @
s = #
d = ￥${'$'}¥
f = _;——
g = &、
h = -—–
j = +±
k = （(
l = ）)

z = *×
x = “”"
c = ‘’'
v = ：:
b = ；\;
n = ！!
m = ？?

# 数字行
1 = ¹½⅓¼⅛
2 = ²⅔
3 = ³¾⅜
4 = ⁴
5 = ⁵⅝
6 = ⁶
7 = ⁷⅞
8 = ⁸
9 = ⁹
0 = ⁰ⁿ∅

# 逗号句号行
, = ，、
. = 。;……;？;！;，;、;：;；;“;”;（;）;《;》;——
            """.trimIndent(),
        ),
        Preset(
            id = "gboard_alphabet_accents",
            name = "Gboard Alphabet 音节",
            description = "Gboard 英文符号 + 完整拉丁变音字母长按菜单",
            code = """
# Gboard Alphabet 音节
q = ~
w = `
e = |éèêëēėęěĕə
r = =řŕ
t = [ťþțţ
y = ]ÿý
u = <úûüùūŭůűų
i = >íîìĭīïĩĳįı
o = {óôöòœøōõőº
p = }

a = @áàâäæãåāăąª
s = #ßśšşș
d = ${'$'}ďđð
f = _
g = &ğģ
h = -ħ
j = +ĵ
k = (ķ
l = )łľĺļ

z = *žźż
x = "
c = 'çćč
v = :
b = \;
n = !ñńňņ
m = ?

1 = ¹½⅓¼⅛
2 = ²⅔
3 = ³¾⅜
4 = ⁴
5 = ⁵⅝
6 = ⁶
7 = ⁷⅞
8 = ⁸
9 = ⁹
0 = ⁰ⁿ∅
. = ?!,\;:'"()-/@#&%+
            """.trimIndent(),
        ),
    )

    fun byId(id: String): Preset? = all.firstOrNull { it.id == id }
}
