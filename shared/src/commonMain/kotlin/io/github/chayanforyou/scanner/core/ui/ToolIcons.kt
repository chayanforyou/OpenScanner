package io.github.chayanforyou.scanner.core.ui

import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Filled icons on a 24 dp grid. The coloured ones must be drawn without a tint. */
object ToolIcons {
    private const val PAGE = "M4.2 1.5h12.6L21 5.7v15.6a1.2 1.2 0 0 1-1.2 1.2H4.2A1.2 1.2 0 0 1 3 21.3V2.7a1.2 1.2 0 0 1 1.2-1.2z"
    private const val PAGE_FOLD = "M16.8 1.5L21 5.7h-3.2a1 1 0 0 1-1-1z"
    private const val FOLDER_TAB = "M1.5 3.7a1 1 0 0 1 1-1H8L10.5 5v3h-9z"
    private const val FOLDER = "M1.5 4.7h20a1 1 0 0 1 1 1v14.8a1 1 0 0 1-1 1h-19a1 1 0 0 1-1-1z"
    private const val PICTURE = "M3 3.5h18a1 1 0 0 1 1 1v15a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-15a1 1 0 0 1 1-1z"
    private const val TILE = "M4.2 0h15.6A4.2 4.2 0 0 1 24 4.2v15.6a4.2 4.2 0 0 1-4.2 4.2H4.2A4.2 4.2 0 0 1 0 19.8V4.2A4.2 4.2 0 0 1 4.2 0z"
    private const val SUN = "M7 6a2 2 0 1 0 0 4 2 2 0 0 0 0-4z"
    private const val REPLY_ARROW = "M7 13.3l5.5-4.8v2.8c3.7.2 5.7 2.3 6.2 6-1.7-1.9-3.5-2.5-6.2-2.5v3.2z"
    private const val UPPER_LEFT = "M3 2h7a1 1 0 0 1 1 1v7a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1V3a1 1 0 0 1 1-1z"
    private const val UPPER_RIGHT = "M17.9 2.2l3.9 3.9a1 1 0 0 1 0 1.4l-3.9 3.9a1 1 0 0 1-1.4 0l-3.9-3.9a1 1 0 0 1 0-1.4l3.9-3.9a1 1 0 0 1 1.4 0z"
    private const val LOWER_LEFT = "M3 13.2h7a1 1 0 0 1 1 1v7a1 1 0 0 1-1 1H3a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1z"
    private const val LOWER_RIGHT = "M14 13.2h7a1 1 0 0 1 1 1v7a1 1 0 0 1-1 1h-7a1 1 0 0 1-1-1v-7a1 1 0 0 1 1-1z"

    private const val LEFT_DISC = "M8 5a7 7 0 1 0 0 14A7 7 0 0 0 8 5z"
    private const val RIGHT_DISC = "M16 5a7 7 0 1 0 0 14 7 7 0 0 0 0-14z"

    val SmartScan by icon {
        line("M2 7V2h5.5M16.5 2H22v5M22 17v5h-5.5M7.5 22H2v-5", Palette.ToolTeal, 1.9f, StrokeCap.Butt)
        fill("M6 6h8.5L18 9.5V18H6z", Palette.ToolTeal)
        fill("M6 9.8h12v.9H6zM6 13.2h12v.9H6z", Palette.White)
        fill("M0 11h24v2H0z", Palette.ToolTeal)
    }
    val PdfTools by icon {
        page(Palette.ToolRed)
        line("M8 11h8M8 14.5h8M8 18h5", Palette.White, 1.8f)
    }
    val ImportImages by icon {
        fill(PICTURE, Palette.ToolBlue)
        fill(SUN, Palette.White)
        fill("M4 18L9.3 10.8 14.5 18z", Palette.White.copy(alpha = 0.5f))
        fill("M9 18l5.5-8 5.5 8z", Palette.White)
    }
    val FileManager by icon {
        fill(TILE, Palette.FileTile)
        fill("M7.1 4h9.8a1.1 1.1 0 0 1 1.1 1.1v13.7a1.1 1.1 0 0 1-1.1 1.1H7.1A1.1 1.1 0 0 1 6 18.8V5.1A1.1 1.1 0 0 1 7.1 4z", Palette.White)
        fill("M7.8 5.4h8.4a.5.5 0 0 1 .5.5v12.2a.5.5 0 0 1-.5.5H7.8a.5.5 0 0 1-.5-.5V5.9a.5.5 0 0 1 .5-.5z", Palette.FileTileScreen)
        line("M10.7 16.9h2.6", Palette.White, 1f)
    }
    val PhotoLibrary by icon {
        fill(TILE, Palette.PhotoTile)
        fill("M5.8 6h12.4a.8.8 0 0 1 .8.8v10.4a.8.8 0 0 1-.8.8H5.8a.8.8 0 0 1-.8-.8V6.8a.8.8 0 0 1 .8-.8z", Palette.White)
        fill("M8.9 7.9a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4zM7 15.9l2.7-3.8 1.6 2 2.7-3.3 3.6 5.1z", Palette.PhotoTile)
    }
    val ImportPictures by icon {
        fill(PICTURE, Palette.ToolTeal)
        fill(SUN, Palette.White)
        fill("M4 18l5-6.5 3 3.2 3.5-4.7 5 8z", Palette.White)
    }
    val ImportFiles by icon {
        folder()
        fill(REPLY_ARROW, Palette.White)
    }
    val ImportSeparately by icon {
        folder()
        fill("M6 9.3h3.6l1.6 1.6v6.1H6zM12.9 9.3h3.6l1.6 1.6v6.1h-5.2z", Palette.White)
    }
    val CreateFolder by icon {
        folder()
        line("M12 9.2v8M8 13.2h8", Palette.White, 2f, StrokeCap.Butt)
    }
    val FolderLarge by icon {
        fill("M3 5a1 1 0 0 1 1-1h7l2.5 1.5H20a1 1 0 0 1 1 1V19a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1z", Palette.Brand)
        fill("M5 7h14v1.5H5z", Palette.White.copy(alpha = 0.6f))
    }
    val IdCards by icon {
        fill("M2.5 3.3h19a1 1 0 0 1 1 1v15.4a1 1 0 0 1-1 1h-19a1 1 0 0 1-1-1V4.3a1 1 0 0 1 1-1z", Palette.ToolTeal)
        fill("M17.5 7a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z", Palette.White)
        line("M4 8.3h7M4 11.3h4M4 17.2h16", Palette.White, 1.9f, StrokeCap.Butt)
    }
    val ExtractText by icon {
        page(Palette.ToolTeal)
        fill("M6 8.3h12v3h-1.5l-.5-1h-2.7v7l1.2.4v1.2h-5v-1.2l1.2-.4v-7H8l-.5 1H6z", Palette.White)
    }
    val Book by icon {
        fill("M2 4.5h8a2 2 0 0 1 1.5.7V21a2 2 0 0 0-1.5-.7H2zM22 4.5h-8a2 2 0 0 0-1.5.7V21a2 2 0 0 1 1.5-.7h8z", Palette.ToolTeal)
        line("M4.5 9h4.5M4.5 12.5h4.5M15 9h4.5M15 12.5h4.5", Palette.White, 1.4f)
    }
    val All by icon {
        fill(UPPER_LEFT, Palette.ToolGreen)
        fill(UPPER_RIGHT, Palette.ToolBlue)
        fill(LOWER_LEFT, Palette.ToolTeal)
        fill(LOWER_RIGHT, Palette.ToolCyan)
    }

    val FilterOriginal by icon {
        fill("M5 2h14a1.5 1.5 0 0 1 1.5 1.5v17A1.5 1.5 0 0 1 19 22H5a1.5 1.5 0 0 1-1.5-1.5v-17A1.5 1.5 0 0 1 5 2z", Palette.White)
        fill("M6.5 5.5h5v5h-5z", Palette.ToolBlue)
        line("M14.2 6.3h3.3M14.2 9.7h3.3M6.8 14h10.7M6.8 17.7h7", Palette.ToolBlue, 1.7f)
    }
    val FilterLighten by icon {
        fill("M12 6a6 6 0 1 0 0 12 6 6 0 0 0 0-12z", Palette.ToolAmber)
        line("M12 1.5v1.5M12 21v1.5M1.5 12H3M21 12h1.5M4.6 4.6l1 1M18.4 18.4l1 1M4.6 19.4l1-1M18.4 5.6l1-1", Palette.ToolAmber, 1.3f)
        fill("M12.8 8.4l-3.4 4.4h2.2l-.6 2.9 3.5-4.4h-2.3z", Palette.Ink)
    }
    val FilterEnhance by icon {
        fill("M15.8 9.2l6.4 9.6a1 1 0 0 1-.8 1.6H12z", Palette.ToolBlueDark)
        fill("M10.2 5.5l7.4 13.3a1.1 1.1 0 0 1-1 1.6H2.4a1.1 1.1 0 0 1-1-1.6L8.3 5.5a1.1 1.1 0 0 1 1.9 0z", Palette.ToolBlue)
        fill("M19.5 2.5l.8 1.9 1.9.8-1.9.8-.8 1.9-.8-1.9-1.9-.8 1.9-.8z", Palette.White)
    }
    val FilterMagicPro by icon {
        line("M3.5 20.5L13 11", Palette.ToolTeal, 3f)
        fill("M16.5 2.5l1.4 3.6 3.6 1.4-3.6 1.4-1.4 3.6-1.4-3.6-3.6-1.4 3.6-1.4z", Palette.ToolBlue)
        fill("M19 14l.8 2.2 2.2.8-2.2.8-.8 2.2-.8-2.2-2.2-.8 2.2-.8z", Palette.ToolTeal)
        fill("M7 4l.6 1.7 1.7.6-1.7.6L7 8.6l-.6-1.7-1.7-.6 1.7-.6z", Palette.ToolTeal)
    }
    val FilterNoWatermark by icon {
        listOf(5, 11, 17).forEach { y -> line("M2 ${y}c3.3 2.7 6 1.5 9 0s6-2.5 9 0", Palette.ToolBlue, 1.6f) }
        noSign()
    }
    val FilterNoHandwriting by icon {
        line("M3 19.5C5 11 9.5 3 13 3s-1 9.5 0 10 5-4.5 6-3.5-1.5 4-.5 5", Palette.ToolBlue, 1.6f)
        noSign()
    }
    val FilterNoShadow by icon {
        line("M3.5 2.5h15v19h-15zM3.5 15l6 6.5M3.5 9l11 12.5M3.5 3l15 17M9 2.5l9.5 10.8M14.5 2.5l4 4.5", Palette.InkSoft, 1.2f)
        noSign()
    }
    val FilterBlackWhite by icon {
        fill(LEFT_DISC, Palette.Black)
        fill(RIGHT_DISC, Palette.White)
    }
    val FilterEco by icon {
        line(LEFT_DISC, Palette.Black, 1.3f)
        fill(RIGHT_DISC, Palette.White)
    }
    val FilterGrayscale by icon {
        fill(LEFT_DISC, Palette.Night0)
        fill(RIGHT_DISC, Palette.InkSoft)
    }
    val FilterInvert by icon {
        fill(LEFT_DISC, Palette.Black)
        line(RIGHT_DISC, Palette.White, 1.5f)
        fill("M12 7a7 7 0 0 0 0 10 7 7 0 0 0 0-10z", Palette.White)
    }

    // One colour, tinted where they are used.
    val Home by icon { cut("M12 2.7l8 7.6a.8.8 0 0 1-.5 1.4H19V21H5v-9.3h-.5a.8.8 0 0 1-.5-1.4zM11 15.2v4h2v-4z") }
    val Files by icon { cut("M5 3h14a1 1 0 0 1 1 1v16a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1zM8 9v1.8h8V9zM8 13.2V15h4v-1.8z") }
    val Tools by icon {
        fill("M4.5 3.5h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z", Palette.Black)
        fill("M17.2 3.7l2.9 2.9a1 1 0 0 1 0 1.4l-2.9 2.9a1 1 0 0 1-1.4 0l-2.9-2.9a1 1 0 0 1 0-1.4l2.9-2.9a1 1 0 0 1 1.4 0z", Palette.Black)
        fill("M4.5 12.5h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z", Palette.Black)
        fill("M13.5 12.5h6a1 1 0 0 1 1 1v6a1 1 0 0 1-1 1h-6a1 1 0 0 1-1-1v-6a1 1 0 0 1 1-1z", Palette.Black)
    }
    val Settings by icon {
        cut(
            "M10.03 4.66L10.32 1.94L13.68 1.94L13.97 4.66L15.80 5.42L17.92 3.70L20.30 6.08L18.58 8.20L19.34 10.03L22.06 10.32L22.06 13.68L19.34" +
                " 13.97L18.58 15.80L20.30 17.92L17.92 20.30L15.80 18.58L13.97 19.34L13.68 22.06L10.32 22.06L10.03 19.34L8.20 18.58L6.08 20.30L3.70 " +
                "17.92L5.42 15.80L4.66 13.97L1.94 13.68L1.94 10.32L4.66 10.03L5.42 8.20L3.70 6.08L6.08 3.70L8.20 5.42zM12 8.6a3.4 3.4 0 1 0 0 6.8 3.4 3.4 0 0 0 0-6.8z",
        )
    }
    val Camera by icon {
        cut(
            "M3 5.5h4.8l1.2-2h6l1.2 2H21a1.3 1.3 0 0 1 1.3 1.3v12.4a1.3 1.3 0 0 1-1.3 1.3H3a1.3 1.3 0 0 1-1.3-1.3V6.8A1.3 1.3 0 0 1 3 5.5z" +
                "M12 7.7a5.2 5.2 0 1 0 0 10.4 5.2 5.2 0 0 0 0-10.4zM12 9.7a3.2 3.2 0 1 1 0 6.4 3.2 3.2 0 0 1 0-6.4z" +
                "M18.6 7.8a1 1 0 1 0 0 2 1 1 0 0 0 0-2z",
        )
        fill("M4.3 3.5h2.7v1.2H4.3z", Palette.Black)
    }
    val ModeScan by icon {
        cut("M7.5 1.8h11.7A1.8 1.8 0 0 1 21 3.6v14.6h-2V3.8H7.5zM4.5 5.6h8.8L17 9.3v11.4a1.5 1.5 0 0 1-1.5 1.5h-11A1.5 1.5 0 0 1 3 20.7V7.1a1.5 1.5 0 0 1 1.5-1.5zM6 12h8v1.7H6zM6 16h8v1.7H6z")
    }
    val ModeText by icon { cut(PAGE + "M7 8h10v3.2h-1.6V9.9H13v7.6h1.4v1.6H9.6v-1.6H11V9.9H8.6v1.3H7z") }
    val ModeWord by icon { cut(PAGE + "M5.6 9h2l1.5 6L11 9h2l1.9 6 1.5-6h2l-2.4 9.4h-2L12 12.4l-2 6H8z") }
    val ModeSign by icon { cut("M16.9 2.6l4.5 4.5L9.3 19.2 3 21l1.8-6.3zM12.5 19h9v2h-9z") }
    val ModeErase by icon {
        cut("M13.2 3.1a1.5 1.5 0 0 1 2.1 0l5.6 5.6a1.5 1.5 0 0 1 0 2.1l-4.7 4.7-7.7-7.7zM7.4 8.9l7.7 7.7-2.9 2.9H8.4l-5.3-5.3a1.5 1.5 0 0 1 0-2.1zM15 19h6.5v1.8H15z")
    }

    private fun ImageVector.Builder.page(color: Color) {
        fill(PAGE, color)
        fill(PAGE_FOLD, Palette.White.copy(alpha = 0.5f))
    }

    private fun ImageVector.Builder.noSign() {
        fill("M18 13a5 5 0 1 0 0 10 5 5 0 0 0 0-10z", Palette.Night4)
        line("M18 14.2a3.8 3.8 0 1 0 0 7.6 3.8 3.8 0 0 0 0-7.6zM15.4 20.6l5.2-5.2", Palette.ToolRed, 1.5f)
    }

    private fun ImageVector.Builder.folder() {
        fill(FOLDER_TAB, Palette.ToolBlueDark)
        fill(FOLDER, Palette.ToolBlue)
    }

    private fun ImageVector.Builder.fill(path: String, color: Color) = addPath(addPathNodes(path), fill = SolidColor(color))

    private fun ImageVector.Builder.cut(path: String) =
        addPath(addPathNodes(path), pathFillType = PathFillType.EvenOdd, fill = SolidColor(Palette.Black))

    private fun ImageVector.Builder.line(path: String, color: Color, width: Float, cap: StrokeCap = StrokeCap.Round) = addPath(
        addPathNodes(path), stroke = SolidColor(color), strokeLineWidth = width,
        strokeLineCap = cap, strokeLineJoin = StrokeJoin.Round,
    )

    private fun icon(draw: ImageVector.Builder.() -> Unit) = lazy(LazyThreadSafetyMode.NONE) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f).apply(draw).build()
    }
}
