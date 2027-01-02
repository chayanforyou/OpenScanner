package io.github.chayanforyou.scanner.core.ui

import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

object AppIcons {
    val Back by icon("M20 12H6M12.5 4.8L5.5 12l7 7.2")
    val Close by icon("M4.5 4.5l15 15M19.5 4.5l-15 15")
    val Check by icon("M4 12.5l5.5 5.5L20.5 7")
    val BoldBack by icon("M18.6 12.2H7.4M13.4 5.7L6.9 12.2l6.5 6.5", lineWidth = 2.2f)
    val BoldCheck by icon("M5.3 11.8l4.4 4.6L18.8 7.6", lineWidth = 2.7f)
    val BoldClose by icon("M6.7 6.7l10.6 10.6M17.3 6.7L6.7 17.3", lineWidth = 2.2f)
    val Search by icon("M11.3 19.3a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM17.2 17.2l3 3")
    val Plus by icon("M12 5v14M5 12h14")
    val Folder by icon("M3.5 18.5v-13h6l2 2.5h9v10.5z")
    val FolderPlus by icon("M3.5 18.5v-13h6l2 2.5h9v10.5zM12 10.8v5M9.5 13.3h5")
    val FolderSave by icon("M3.5 18.5v-13h6l2 2.5h9v10.5zM12 10.5v5.2M9.6 13.4l2.4 2.4 2.4-2.4")
    val Grid by icon("M5.3 5.3h5.2v5.2H5.3zM13.5 5.3h5.2v5.2h-5.2zM5.3 13.5h5.2v5.2H5.3zM13.5 13.5h5.2v5.2h-5.2z")
    val List by icon("M4 6.5h16M4 12h16M4 17.5h16")
    val Sort by icon("M4 5.5h16M4 12h5.5M4 18h5.5M14.8 18.3v-8.3l-2.5 3M17.3 10v8.3l2.5-3")
    val Trash by icon("M3.5 7h17M8.5 7V4h7v3M5.5 7v12.5a1 1 0 0 0 1 1h11a1 1 0 0 0 1-1V7M10.2 11v5.5M13.8 11v5.5")
    val Edit by icon("M5 19v-3.8L15.8 4.8l3.7 3.7L8.7 19zM14 19h6")
    val Tag by icon("M4 4.5h7.5l8.5 8.5-7 7L4.5 11.5zM8.5 9v.01")
    val Share by icon("M8.5 8.5H4.5V20h15V8.5h-4M12 15V3.5M7.8 7.5L12 3.3l4.2 4.2")
    val Save by icon("M12 3.5v12.5M7 11l5 5 5-5M3.5 16.5V20h17v-3.5")
    val Crop by icon("M2.5 6.3h15.2v15M6.8 2v15.5h15")
    val Filter by icon("M12 20a8 8 0 1 0 0-16 8 8 0 0 0 0 16zM12 4v16M12 8h6.5M12 12h8M12 16h6.5")
    val RotateRight by icon("M8 11.5h12.5v9H8zM3.7 14.5v-2.2a6.8 6.8 0 0 1 6.8-7H16M13.2 2l3.3 3.3-3.3 3.3")
    val RotateLeft by icon("M3.5 11.5H16v9H3.5zM20.3 14.5v-2.2a6.8 6.8 0 0 0-6.8-7H8M10.8 2L7.5 5.3l3.3 3.3")
    val AutoCrop by icon("M8 3.5h2M14 3.5h2M7.5 20.5h2M14.5 20.5h2M4.2 7.5l-.2 2M3.6 14l-.2 2.5M19.8 7.5l.2 2M20.4 14l.2 2.5M8.5 15v-3a3.5 3.5 0 0 1 7 0v3", filled = CORNER_DOTS)
    val Expand by icon("M4 9V4h5M4 4l5.5 5.5M15 4h5v5M20 4l-5.5 5.5M20 15v5h-5M20 20l-5.5-5.5M9 20H4v-5M4 20l5.5-5.5")
    val Images by icon("M3.5 4h17a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1h-17a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM2.5 16.5l5.5-5 4 4 4-4 5.5 5.5", filled = "M7.5 6.8a1.6 1.6 0 1 0 0 3.2 1.6 1.6 0 0 0 0-3.2z")
    val ChevronRight by icon("M8.5 4l8 8-8 8")
    val Shield by icon("M12 2.5l8 3v6c0 5-3.4 8.5-8 10-4.6-1.5-8-5-8-10v-6zM8.5 11.5l2.5 2.5 4.5-4.5")
    val SelectAll by icon("M8 7h11.5a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H8a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zM10.5 13l2.7 2.7 4-4.2M17 3.8H4.8a1 1 0 0 0-1 1V17")
    val AddPage by icon("M13 20.5H3.8a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1H7.5l1.5-3.2h6L16.5 7h3.7a1 1 0 0 1 1 1v5M12 15.5a3.2 3.2 0 1 0 0-6.4 3.2 3.2 0 0 0 0 6.4zM18.3 15v7M14.8 18.5h7")
    val EditPage by icon("M11.5 4H4a1 1 0 0 0-1 1v14.5a1 1 0 0 0 1 1h15a1 1 0 0 0 1-1V13M8.5 15.5v-3.2L18 3l3 3-9.3 9.5z")
    val ShareNodes by icon("M7 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM17.7 7.3a2.3 2.3 0 1 0 0-4.6 2.3 2.3 0 0 0 0 4.6zM17.7 21.3a2.3 2.3 0 1 0 0-4.6 2.3 2.3 0 0 0 0 4.6zM9.7 10.5l5.9-4M9.7 13.5l5.9 4")
    val ToWord by icon("M4.8 6.5V3H16.5l2.7 2.7M4.8 17.5V21h8.7M3.5 9.7l1.3 4.6 1.9-3.7.8 3.7 2.2-4.6M11.7 14.3a1.4 1.5 0 1 0 0-3 1.4 1.5 0 0 0 0 3zM14.7 14.3v-3M14.7 12.3c.3-.7.8-1 1.5-1M20.5 9.3v5M20.5 12.8a1.4 1.5 0 1 1 0-.1", filled = "M18.2 15.8l1.1 2.6 2.6 1.1-2.6 1.1-1.1 2.6-1.1-2.6-2.6-1.1 2.6-1.1z", lineWidth = 1.5f)
    val ToPdf by icon("M4.8 6.5V3H16.5l2.7 2.7v.8M4.8 17.5V21h14.4v-3.5M5.2 14.8v-5.6h1.7a1.7 1.7 0 0 1 0 3.4H5.2M10.3 9.2v5.6h1.2a2.3 2.3 0 0 0 2.3-2.3v-1a2.3 2.3 0 0 0-2.3-2.3zM16.3 14.8v-5.6h3.2M16.3 12h2.6", lineWidth = 1.5f)
    val LongImage by icon("M5.5 2.5h13a1 1 0 0 1 1 1v17a1 1 0 0 1-1 1h-13a1 1 0 0 1-1-1v-17a1 1 0 0 1 1-1zM4.5 17.5l4-4.5 3.5 3.5 3-3 4.5 4.5", filled = "M8.8 6a1.6 1.6 0 1 0 0 3.2 1.6 1.6 0 0 0 0-3.2z")
    val ManagePages by icon("M10.5 21.3H4.5V2.7H15.5L20 7.2V10.5M8.5 8.5h5M13.5 13h2.8v2.8h-2.8zM18.7 13h2.8v2.8h-2.8zM13.5 18.2h2.8V21h-2.8zM18.7 18.2h2.8V21h-2.8z", lineWidth = 1.6f)
    val Person by icon("M12 11.5a4 4 0 1 0 0-8 4 4 0 0 0 0 8zM4 20.5c0-3.9 3.4-6 8-6s8 2.1 8 6z")
    val Globe by icon("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM3 12h18M12 3c5 5.5 5 12.5 0 18M12 3c-5 5.5-5 12.5 0 18", lineWidth = 1.6f)
    val Code by icon("M8 6.5L2.5 12 8 17.5M16 6.5L21.5 12 16 17.5M13.5 4.5l-3 15")
    val Info by icon("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18zM12 11v5.5M12 7.5v.1")
    val Sign by icon("M3 20.5C5 12 11 4 20 3.3c1 3.2-1.2 6-4.5 6.7h2c-2 4-6 6.2-11 6.2M13.5 17h7M9 20.5h11.5")
    val Compare by icon("M12 3v18M12 6H7.5A2.5 2.5 0 0 0 5 8.5v7A2.5 2.5 0 0 0 7.5 18H12", faded = "M15 6h1.5A2.5 2.5 0 0 1 19 8.5v7a2.5 2.5 0 0 1-2.5 2.5H15")
    val TextScan by icon("M3.5 8V3.5H8M16 3.5h4.5V8M20.5 16v4.5H16M8 20.5H3.5V16M8 10V8h8v2M12 8v8M10 16h4")
    val Previous by icon(filled = "M15 9v6a.8.8 0 0 1-1.2.7L8.9 12.7a.8.8 0 0 1 0-1.4L13.8 8.3A.8.8 0 0 1 15 9z")
    val Tone by icon("M4.5 12h3.5M16 12h3.5", filled = "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z")
    val More by icon(filled = "M12 4a1.7 1.7 0 1 0 0 3.4A1.7 1.7 0 0 0 12 4zM12 10.3a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4zM12 16.6a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4z")
    val PageList by icon("M5.2 5v6.8a1 1 0 0 0 1 1h11.6a1 1 0 0 0 1-1V5M5.2 19v-2.8a1 1 0 0 1 1-1h11.6a1 1 0 0 1 1 1V19", lineWidth = 1.5f)
    val Pages by icon("M3.7 4h12.3v17H3.7zM16 5.5h4.3v14H16")
    val OpenList by icon(filled = "M4 3.5h16a1.6 1.6 0 0 1 1.4 2.4l-7.9 13.7a1.7 1.7 0 0 1-3 0L2.6 5.9A1.6 1.6 0 0 1 4 3.5z")
    val Next by icon(filled = "M9 9v6a.8.8 0 0 0 1.2.7l4.9-3a.8.8 0 0 0 0-1.4L10.2 8.3A.8.8 0 0 0 9 9z")
    val Contrast by icon("M12 21a9 9 0 1 0 0-18 9 9 0 0 0 0 18z", filled = "M12 3a9 9 0 0 0 0 18z")
    val Brightness by icon("M12 1.8v1.2M12 21v1.2M1.8 12H3M21 12h1.2M4.8 4.8l.8.8M18.4 18.4l.8.8M4.8 19.2l.8-.8M18.4 5.6l.8-.8", filled = "M12 6.5a5.5 5.5 0 1 0 0 11 5.5 5.5 0 0 0 0-11z")
    val Details by icon(filled = "M11 6l2.2 4.9 5.3.6-4 3.6 1.1 5.2L11 17.7l-4.6 2.6 1.1-5.2-4-3.6 5.3-.6zM19 2l.9 2.1 2.1.9-2.1.9L19 8l-.9-2.1L16 5l2.1-.9zM5 3l.6 1.4L7 5l-1.4.6L5 7l-.6-1.4L3 5l1.4-.6z")
    val FlashOn by icon(filled = "M13.8 2L5.8 13.5h5.4L9.8 22l8.6-12h-5.8z")
    val FlashOff by icon("M5 5l14.8 14.8", filled = "M13.8 2L9.7 7.8 15.7 13.8 18.4 10H12.6zM8.2 10.1L5.8 13.5H11.2L9.8 22 14.1 16z", lineWidth = 1.4f)
    val FlashAuto by icon("M15.5 21l2.8-7.5 2.8 7.5M16.4 18.8h3.8", filled = "M11.8 2L3.8 13.5h5.4L7.8 22l8.6-12h-5.8z", lineWidth = 1.4f)
    val Torch by icon("M8 3h8M8 6.5h8M8 3v4.5l2 3V20.5h4V10.5l2-3V3M12 13v2.5")
    val HighResolution by icon(filled = "M4.5 3.5h15a2 2 0 0 1 2 2v13a2 2 0 0 1-2 2h-15a2 2 0 0 1-2-2v-13a2 2 0 0 1 2-2z" +
        "M5.2 8.4v7.2h2V13h2.2v2.6h2V8.4h-2V11.2H7.2V8.4zM12.8 8.4v7.2h3a3 3 0 0 0 3-3v-1.2a3 3 0 0 0-3-3zM14.8 10.2h.9a1.1 1.1 0 0 1 1.1 1.1v1.4a1.1 1.1 0 0 1-1.1 1.1h-.9z")
    val AutoFilter by icon(filled = "M4 4h11.5v2.2a3 3 0 0 0 3 3h1.5V20a1.5 1.5 0 0 1-1.5 1.5H4A1.5 1.5 0 0 1 2.5 20V5.5A1.5 1.5 0 0 1 4 4z" +
        "M11.2 8.8l-1.2 3-3 1.2 3 1.2 1.2 3 1.2-3 3-1.2-3-1.2z" +
        "M20 1.2l.7 2.1 2.1.7-2.1.7-.7 2.1-.7-2.1-2.1-.7 2.1-.7z")
    val Sections by icon("M4 5h16M4 9.5h16M4.5 13.5h6v5.5h-6zM13.5 13.5h6v5.5h-6z")
    val Retake by icon("M4 7h3.5L9 4h6l1.5 3H20a1 1 0 0 1 1 1v11a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1V8a1 1 0 0 1 1-1zM8.3 13.5a3.8 3.8 0 0 1 6.8-2.2M15.7 13a3.8 3.8 0 0 1-6.8 2.2M15.3 9.2v2.3H13M8.7 17.3V15H11")
    val Eraser by icon("M9.5 19.5L4.5 14.5a1 1 0 0 1 0-1.4l8.6-8.6a1 1 0 0 1 1.4 0l5 5a1 1 0 0 1 0 1.4L11 19.5zM8.5 9.2l6.4 6.4M9 20h11", lineWidth = 1.6f)
    val AddText by icon("M4 4h16v16H4zM8.5 16L12 7.5l3.5 8.5M9.8 13.3h4.4")
    val Copy by icon("M8 7.5h12.5v13H8zM16.5 4H4v13M11 11.5h6.5M11 15.5h6.5")
    val Letters by icon("M2.5 18.5L7.8 5.5l5.3 13M4.6 13.8H11M20.8 11v7.5M20.8 14.8a2.8 3.4 0 1 1 0-.1")
    val Brush by icon("M20.5 3.5L10 13.2l2.3 2.3zM9.5 13.7c-3-.5-4 1.3-4 3.3 0 1.5-1 2.5-2 3 3.5.8 8 .3 8.3-4M14 20.5h6")
    val Mosaic by icon("M4 4h16v16H4z", filled = "M4 4h5.3v5.3H4zM14.7 4H20v5.3h-5.3zM9.3 9.3h5.4v5.4H9.3zM4 14.7h5.3V20H4zM14.7 14.7H20V20h-5.3z", lineWidth = 1.5f)
    val Watermark by icon("M11 20.5H5v-17h14V10M12.5 13.5c1.5 1.2 3 1.2 4.3.4s2.7-.8 4.2.4M12.5 17c1.5 1.2 3 1.2 4.3.4s2.7-.8 4.2.4M12.5 20.5c1.5 1.2 3 1.2 4.3.4s2.7-.8 4.2.4", lineWidth = 1.6f)
    val Collage by icon("M4 4h16v16H4zM10.5 4v16M10.5 11H20")
    val PageTitle by icon("M12 20.5H5v-17h14V13M8.5 8h7M8.5 12h3", filled = "M14 17.5a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4zM17.7 17.5a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4zM21.4 17.5a1.2 1.2 0 1 0 0 2.4 1.2 1.2 0 0 0 0-2.4z")
    val Merge by icon("M3.5 3.5h12v12h-12zM9 19.5v1h11.5V9h-1M9.5 6.5v6M6.5 9.5h6")
    val Undo by icon("M7.5 4.5L3 9l4.5 4.5M3 9h12a5.5 5.5 0 0 1 0 11H7")
    val Redo by icon("M16.5 4.5L21 9l-4.5 4.5M21 9H9a5.5 5.5 0 0 0 0 11h8")
    val MoreSideways by icon(filled = "M5 9.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4zM12 9.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4zM19 9.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4z")
    val Resize by icon("M10 4H4v6M4 4l6.5 6.5M14 20h6v-6M20 20l-6.5-6.5", lineWidth = 2.4f)
    val Calendar by icon("M4 5.5h16v15H4zM8 3v4.5M16 3v4.5M4 10.5h16M7.5 14h2M11 14h2M14.5 14h2M7.5 17.3h2M11 17.3h2")
    val Sliders by icon("M3 8h8.5M17 8h4M3 16h4M12.5 16H21M14.2 5.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5zM9.8 13.5a2.5 2.5 0 1 0 0 5 2.5 2.5 0 0 0 0-5z")
    val Compress by icon("M4 4h16M4 20h16M12 6.5v4M9.8 8.8L12 11l2.2-2.2M12 17.5v-4M9.8 15.2L12 13l2.2 2.2")
    val AllFeatures by icon(filled = listOf(2.4f, 9.9f, 17.4f).let { spots ->
        spots.joinToString("") { y -> spots.joinToString("") { x -> "M$x ${y}h4.2v4.2h-4.2z" } }
    })
    val ImportImages by icon("M20.5 8V4.8a1 1 0 0 0-1-1h-16a1 1 0 0 0-1 1v14.4a1 1 0 0 0 1 1h7.2M2.5 13.2c4.3-.4 7.2 2.5 7.6 7M16.8 11l-3.6 3.5 3.6 3.5M13.5 14.5h4.3a4.2 4.2 0 0 1 4.2 4.2v1.5", filled = "M7.8 6.6a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4z")
    val ImportFile by icon("M9 21.5H5.5a1 1 0 0 1-1-1V3.5a1 1 0 0 1 1-1H16L20 6V9.5M9 8h6M14.8 12l-3.6 3.5 3.6 3.5M11.5 15.5h4.3a4.2 4.2 0 0 1 4.2 4.2v1.5")
    val Gear by icon("M7.3 4h9.4l4.8 8-4.8 8H7.3L2.5 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6z")
    val Page by icon("M6 3.5h8l4.5 4.5v12.5H6zM14 3.5V8h4.5")

    val PageLines by icon("M6 3.5h8l4.5 4.5v12.5H6zM9 11h4.5M9 15h6.5")
    val CardLines by icon("M3 5.5h18v13H3zM6 10h5M6 14h9", filled = "M16.5 8.2a1.7 1.7 0 1 0 0 3.4 1.7 1.7 0 0 0 0-3.4z")
    val OpenBook by icon("M12 5.5v14M3 4.5h6.5a2.5 2.5 0 0 1 2.5 2 2.5 2.5 0 0 1 2.5-2H21v14.5H3zM5.8 9.5h3.2M5.8 13h3.2M15 9.5h3.2M15 13h3.2")

    private const val CORNER_DOTS =
        "M4.5 2a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3zM19.5 2a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z" +
            "M3.2 19a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3zM20.8 19a1.5 1.5 0 1 0 0 3 1.5 1.5 0 0 0 0-3z"

    private fun icon(lines: String = "", filled: String = "", faded: String = "", lineWidth: Float = 1.8f) = lazy(LazyThreadSafetyMode.NONE) {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(addPathNodes(filled), fill = SolidColor(Palette.Black))
            .addLines(lines, lineWidth)
            .addLines(faded, lineWidth, alpha = 0.4f)
            .build()
    }

    private fun ImageVector.Builder.addLines(path: String, width: Float, alpha: Float = 1f) = addPath(
        addPathNodes(path),
        stroke = SolidColor(Palette.Black),
        strokeAlpha = alpha,
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )
}
