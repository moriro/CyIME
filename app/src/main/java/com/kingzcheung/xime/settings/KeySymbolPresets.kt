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
            description = "恢复默认上下角标，清空额外长按符号",
            code = null,
        ),
        Preset(
            id = "vertical_flick",
            name = "上下拂动预设",
            description = "适配「上下拂动输入」：上拂常用标点/数字，下拂配对符号与快捷动作",
            code = """
# 上下拂动预设（槽位：左;上;右;下，上下拂动优先使用上/下槽位）
q = \cyNone;1;\cyNone;~
w = \cyNone;2;\cyNone;`
e = \cyNone;3;\cyNone;|
r = \cyNone;4;\cyNone;=
t = \cyNone;5;\cyNone;[
y = \cyNone;6;\cyNone;]
u = \cyNone;7;\cyNone;<
i = \cyNone;8;\cyNone;>
o = \cyNone;9;\cyNone;{
p = \cyNone;0;\cyNone;}

a = \cyNone;@;\cyNone;\cySelectAll
s = \cyNone;#;\cyNone;、
d = \cyNone;￥;\cyNone;${'$'}
f = \cyNone;_;\cyNone;——
g = \cyNone;&;\cyNone;·
h = \cyNone;-;\cyNone;—
j = \cyNone;+;\cyNone;±
k = \cyNone;（;\cyNone;(
l = \cyNone;）;\cyNone;)

z = \cyNone;*;\cyNone;\cyUndo
x = \cyNone;“;\cyNone;\cyCut
c = \cyNone;”;\cyNone;\cyCopy
v = \cyNone;：;\cyNone;\cyPaste
b = \cyNone;；;\cyNone;\;
n = \cyNone;！;\cyNone;!
m = \cyNone;？;\cyNone;?
            """.trimIndent(),
        ),
        Preset(
            id = "cross_flick",
            name = "十字拂动预设",
            description = "适配「十字拂动输入」：9 点顺时针（左、上、右、下）排布符号与常用编辑",
            code = """
# 十字拂动预设（9 点顺时针：左;上;右;下）
q = ~;1;`;！
w = @;2;、;·
e = |;3;€;…
r = =;4;≈;≠
t = [;5;【;「
y = ];6;】;」
u = <;7;《;〈
i = >;8;》;〉
o = {;9;｛;『
p = };0;｝;』

a = \cySelectAll;@;·;α
s = §;#;$;￥
d = ${'$'};￥;¥;€
f = _;—;——;\cyHome
g = &;%;‰;\cyEnd
h = -;—;–;~
j = +;±;×;÷
k = (;(;（;【
l = ););）;】

z = \cyUndo;*;×;\cyRedo
x = \cyCut;“;”;\"
c = \cyCopy;‘;’;’
v = \cyPaste;:;：;\cyPastePlain
b = \cyClipboard;\;;；;、
n = !;！;?;？
m = ?;？;…;。
            """.trimIndent(),
        ),
        Preset(
            id = "octa_flick",
            name = "米字拂动预设",
            description = "适配「米字拂动输入」：9 点顺时针 8 方位完整符号、数学与编辑动作",
            code = """
# 米字拂动预设（9 点顺时针：左;左上;上;右上;右;右下;下;左下）
q = ~;～;1;¹;`;·;!;！
w = @;、;2;²;…;·;`;~
e = |;｜;3;³;€;£;¥;￥
r = =;＝;4;⁴;≠;≈;≤;≥
t = [;【;5;⁵;「;『;〈;《
y = ];】;6;⁶;」;』;〉;》
u = <;《;7;⁷;≤;←;↑;↓
i = >;》;8;⁸;≥;→;↔;⇒
o = {;｛;9;⁹;°;℃;‰;%
p = };｝;0;⁰;∞;∅;√;π

a = \cySelectAll;@;α;β;γ;δ;·;\cyHome
s = §;#;σ;Σ;$;￥;¥;€
d = ${'$'};￥;¥;€;£;¢;°;℃
f = _;—;——;–;-;~;·;\cyEnd
g = &;%;‰;§;¶;†;‡;•
h = -;—;–;~;±;×;÷;=
j = +;±;×;÷;=;≠;≈;∞
k = (;（;[;【;{;｛;<;《
l = );）;];】;};｝;>;》

z = \cyUndo;\cyRedo;*;×;÷;±;·;\cyClear
x = \cyCut;“;”;";‘;’;';`
c = \cyCopy;\cyPastePlain;‘;’;';“;”;"
v = \cyPaste;\cyClipboard;:;：;\;;；;、;·
b = \cyClipboard;\;;；;:;：;、;，;。
n = !;！;?;？;…;——;·;~
m = ?;？;!;！;。;，;、;…
            """.trimIndent(),
        ),
        Preset(
            id = "long_press_bubble",
            name = "长按气泡预设",
            description = "适配「长按气泡」：每键汇集完整全半角标点、括号、数学符号与编辑操作",
            code = """
# 长按气泡预设（按从上到下、从左到右排列）
q = 1;~;～;¹;½;¼
w = 2;`;、;²;⅔;·
e = 3;|;｜;³;€;£
r = 4;=;＝;⁴;≠;≈;≤;≥
t = 5;[;【;「;『;⁵
y = 6;];】;」;』;⁶
u = 7;<;《;〈;←;↑;⁷
i = 8;>;》;〉;→;↓;⁸
o = 9;{;｛;°;℃;⁹
p = 0;};｝;∅;∞;⁰

a = @;\cySelectAll;\cyHome;α;β;·
s = #;§;σ;Σ;%;‰
d = ￥;${'$'};¥;€;£;¢
f = _;——;—;–;\cyEnd
g = &;%;‰;·;•;★
h = -;—;–;~;±;×
j = +;±;×;÷;=;≠
k = （;(;【;[;《;<
l = ）;);】;];》;>

z = *;\cyUndo;\cyRedo;×;÷;·
x = “;”;";\cyCut;‘;’
c = ‘;’;';\cyCopy;\cyPastePlain
v = ：;:;\cyPaste;\cyClipboard
b = ；;\;;、;，;。;…
n = ！;!;？;?;…;·
m = ？;?;！;!;。;……
            """.trimIndent(),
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
