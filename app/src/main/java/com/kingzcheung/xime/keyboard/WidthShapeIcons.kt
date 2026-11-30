package com.kingzcheung.xime.keyboard

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * 全角/半角图标与桌面版（CyIME-Windows 工具栏）一致：半角是月牙，全角是满圆，
 * 同样的 24 视框路径与描边，不用 Material 的宽度图标。
 */
private fun strokeIcon(name: String, draw: PathBuilder.() -> Unit): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).path(
        fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.8f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round, pathBuilder = draw,
    ).build()

/** 半角：M14,3 A9,9 0 1 0 21,16 A9,9 0 0 1 14,3 Z */
internal val HalfWidthIcon: ImageVector by lazy {
    strokeIcon("HalfWidth") {
        moveTo(14f, 3f)
        arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 21f, y1 = 16f)
        arcTo(9f, 9f, 0f, isMoreThanHalf = false, isPositiveArc = true, x1 = 14f, y1 = 3f)
        close()
    }
}

/** 全角：M12,3 A9,9 0 1 0 12,21 A9,9 0 1 0 12,3 */
internal val FullWidthIcon: ImageVector by lazy {
    strokeIcon("FullWidth") {
        moveTo(12f, 3f)
        arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 12f, y1 = 21f)
        arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 12f, y1 = 3f)
        close()
    }
}

/** 切换输入法：键盘外框与右下角地球仪结合的矢量图标。 */
internal val GlobeKeyboardIcon: ImageVector by lazy {
    ImageVector.Builder("GlobeKeyboard", 24.dp, 24.dp, 24f, 24f).path(
        fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.65f,
        strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
    ) {
        // 键盘外框（右下角留给地球仪）
        moveTo(11f, 17f)
        horizontalLineTo(4f)
        curveTo(2.9f, 17f, 2f, 16.1f, 2f, 15f)
        verticalLineTo(6f)
        curveTo(2f, 4.9f, 2.9f, 4f, 4f, 4f)
        horizontalLineTo(18f)
        curveTo(19.1f, 4f, 20f, 4.9f, 20f, 6f)
        verticalLineTo(10.2f)
        // 键盘内按键点阵
        moveTo(5.5f, 7.5f); horizontalLineTo(7f)
        moveTo(9.5f, 7.5f); horizontalLineTo(11f)
        moveTo(13.5f, 7.5f); horizontalLineTo(15f)
        moveTo(5.5f, 10.5f); horizontalLineTo(7f)
        moveTo(9.5f, 10.5f); horizontalLineTo(11f)
        moveTo(6f, 13.8f); horizontalLineTo(10.5f)
        // 右下角地球仪外圈（圆心 17.5, 16.5，半径 4.5）
        moveTo(17.5f, 12f)
        arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 17.5f, y1 = 21f)
        arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = true, isPositiveArc = false, x1 = 17.5f, y1 = 12f)
        close()
        // 地球仪经线与纬线
        moveTo(13.3f, 16.5f); horizontalLineTo(21.7f)
        moveTo(17.5f, 12f)
        curveTo(15.6f, 14f, 15.6f, 19f, 17.5f, 21f)
        moveTo(17.5f, 12f)
        curveTo(19.4f, 14f, 19.4f, 19f, 17.5f, 21f)
    }.build()
}
