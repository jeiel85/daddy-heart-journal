package com.jeiel.daddyheartjournal.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** 굵기가 같은 선으로만 그린 아이콘. */
object AppIcons {
    private fun icon(name: String, data: String, filled: Boolean = false, mirror: Boolean = false, width: Float = 1.8f) =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirror).addPath(
            pathData = addPathNodes(data),
            fill = if (filled) SolidColor(Color.Black) else null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
        ).build()

    val More by lazy { icon("more", "M4.5 7h15M4.5 12h15M4.5 17h15") }
    val Dots by lazy { icon("dots", "M12 5.500v.1M12 12v.1M12 18.500v.1", width = 2.6f) }
    val Plus by lazy { icon("plus", "M12 5v14M5 12h14") }
    val Back by lazy { icon("back", "M15 5l-7 7 7 7", mirror = true) }
    val Forward by lazy { icon("forward", "M9 5l7 7-7 7", mirror = true) }
    val Down by lazy { icon("down", "M6 9l6 6 6-6") }
    val Close by lazy { icon("close", "M6 6l12 12M18 6L6 18") }
    val Calendar by lazy { icon("calendar", "M4 5.5h16v15H4zM4 10h16M8 3v4M16 3v4") }
    val Check by lazy { icon("check", "M5 12.500l4.500 4.500L19 7") }
    val Edit by lazy { icon("edit", "M4.500 19.500l1-4L16 5l3 3L8.500 18.500zM13.500 7.500l3 3") }
    val Trash by lazy { icon("trash", "M4.500 7h15M9.500 7V4h5v3M6.500 7l.8 13h9.400l.8-13M10.300 11v5.500M13.700 11v5.500") }
    val Letters by lazy { icon("letters", "M5 4h14v16H5zM8.500 9h7M8.500 12.500h7M8.500 16h4") }
    val Question by lazy { icon("question", "M12 3.500a8.500 8.500 0 1 0 0 17a8.500 8.500 0 0 0 0-17zM9.500 9.800a2.500 2.500 0 1 1 3.700 2.200c-.8.500-1.200.9-1.200 1.800M12 16.500v.1") }
    val Envelope by lazy { icon("envelope", "M3.500 6h17v12.500h-17zM3.500 6.500l8.500 7 8.500-7") }
    val Mic by lazy { icon("mic", "M12 3.500a2.700 2.700 0 0 1 2.700 2.700v5a2.700 2.700 0 0 1-5.400 0v-5A2.700 2.700 0 0 1 12 3.500zM6 11a6 6 0 0 0 12 0M12 17v3.500") }
    val Picture by lazy { icon("picture", "M4 5h16v14H4zM4 16l4.500-4.500 4 4 2.500-2.500 5 4.500M15 8.500v.1") }
    val Play by lazy { icon("play", "M8 5.500l10 6.500-10 6.500z", filled = true) }
    val Pause by lazy { icon("pause", "M8.500 6v12M15.500 6v12", width = 3f) }
    val Send by lazy { icon("send", "M12 15V4M8 7.500L12 3.500l4 4M5 12.500V20h14v-7.500") }
    val Search by lazy { icon("search", "M10.500 4.500a6 6 0 1 0 0 12a6 6 0 0 0 0-12zM15 15l5 5") }
    val Book by lazy { icon("book", "M5 4.500h11.500a2.500 2.500 0 0 1 2.500 2.500v13H7.500A2.500 2.500 0 0 1 5 17.500zM5 17.500A2.500 2.500 0 0 1 7.500 15H19") }
}
