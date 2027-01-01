package app.tripplanner.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp

/** The planner's line icons, on a grid of 24, lines 1.5 wide: the controls' with square ends (js/app.js, SQ), the things' with round ones (js/icons-extra.js and vendor/nova/icons/icons.js). */
enum class Sign(private val path: String, val round: Boolean = false) {
    PLUS("M12 5v14M5 12h14"),
    MINUS("M5 12h14"),
    SWAP("M4 8h15l-4-4M20 16H5l4 4"),
    CHEVRON("M9 6l6 6-6 6"),
    CHECK("M5 12.5l4.5 4.5L19 7.5"),
    PENCIL("M14.5 5.5l4 4L8.5 19.5h-4v-4z"),
    COPY("M8.5 8.5h11v11h-11zM15.5 8.5V4.5h-11v11h4"),
    TRASH("M4.5 6.5h15M9.5 6.5v-2h5v2M6.5 6.5l1 14h9l1-14M10.5 10v7M13.5 10v7"),
    INFO("M3.5 12a8.5 8.5 0 1 0 17 0a8.5 8.5 0 1 0 -17 0ZM12 11v5M12 8v.5"),
    CARD("M3 5.5h18v13H3zM3 9.5h18M6.5 14.5H10"),
    CASH("M2.5 6.5h19v11h-19zM9.4 12a2.6 2.6 0 1 0 5.2 0a2.6 2.6 0 1 0 -5.2 0Z"),
    DOWNLOAD("M12 4v11M7.5 10.5L12 15l4.5-4.5M5 19.5h14"),
    UPLOAD("M12 15V4M7.5 8.5L12 4l4.5 4.5M5 19.5h14"),
    SHARE("M12 15V4M8 7.5L12 3.5l4 4M6 11H5v9.5h14V11h-1"),
    WAVE("M3 16l5-6 4 3.5L17 7l4 4.5"),
    PERSON("M8.5 8a3.5 3.5 0 1 0 7 0a3.5 3.5 0 1 0 -7 0ZM5 20.5c0-4 3-7 7-7s7 3 7 7"),
    GROUP("M6 8.5a3 3 0 1 0 6 0a3 3 0 1 0 -6 0ZM3.5 19.5c0-3.3 2.4-6 5.5-6s5.5 2.7 5.5 6M15 5.8a3 3 0 0 1 0 5.6M17 13.8c2 .7 3.5 2.9 3.5 5.7"),
    PLAN("M3 7h18v13H3zM9 7V4h6v3"),
    SUMMARY("M5 20V11M12 20V4M19 20v-6"),
    SETTINGS("M4 7h10M18 7h2M4 17h2M10 17h10M14 4.5h4v5h-4zM6 14.5h4v5H6z"),
    ALERT("M12 4.5l8.5 15h-17zM12 10v4.5M12 17v.2"),
    EXPENSES("M5.5 3.5h13v17l-2.2-1.6-2.2 1.6-2.1-1.6-2.1 1.6-2.2-1.6-2.2 1.6zM9 8.5h6M9 12h6M9 15.5h3"),
    PLANE("M12 3C12.85 3 13.4 3.9 13.4 5V9.4L20.5 13.5V15.6L13.4 13.5V17.9L15.7 19.6V21L12 20L8.3 21V19.6L10.6 17.9V13.5L3.5 15.6V13.5L10.6 9.4V5C10.6 3.9 11.15 3 12 3Z", true),
    BED("M5 12H19A1.5 1.5 0 0 1 20.5 13.5V15A1.5 1.5 0 0 1 19 16.5H5A1.5 1.5 0 0 1 3.5 15V13.5A1.5 1.5 0 0 1 5 12ZM7.4 8.4H9.6A1.4 1.4 0 0 1 11 9.8V10.6A1.4 1.4 0 0 1 9.6 12H7.4A1.4 1.4 0 0 1 6 10.6V9.8A1.4 1.4 0 0 1 7.4 8.4ZM3.5 5.5V19M20.5 16.5V19", true),
    DINING("M17.2 3.5C15.3 4.6 14.2 7.2 14.2 10.5V13H17.2ZM7.8 3.5V20.5M5.3 3.5V8A2.5 2.5 0 0 0 10.3 8V3.5M17.2 13V20.5", true),
    TRANSIT("M8 3.5H16A3 3 0 0 1 19 6.5V14.5A3 3 0 0 1 16 17.5H8A3 3 0 0 1 5 14.5V6.5A3 3 0 0 1 8 3.5ZM8 17.5V20M16 17.5V20M5 11.2H19M8.6 14.4H8.7M15.3 14.4H15.4", true),
    TICKET("M3.5 8A1.5 1.5 0 0 1 5 6.5H19A1.5 1.5 0 0 1 20.5 8V10A2 2 0 0 0 20.5 14V16A1.5 1.5 0 0 1 19 17.5H5A1.5 1.5 0 0 1 3.5 16V14A2 2 0 0 0 3.5 10ZM14.5 9.2V10M14.5 11.6V12.4M14.5 14V14.8", true),
    SHIELD("M12 3L19 6V11.5C19 16 16 19.2 12 21C8 19.2 5 16 5 11.5V6ZM8.8 12L11 14.2L15.4 9.8", true),
    CALENDAR("M6.5 5.5H17.5A2.5 2.5 0 0 1 20 8V17.5A2.5 2.5 0 0 1 17.5 20H6.5A2.5 2.5 0 0 1 4 17.5V8A2.5 2.5 0 0 1 6.5 5.5ZM8.5 3.5V7M15.5 3.5V7M4 10H20", true),
    BACKPACK("M6 10.5A6 6 0 0 1 18 10.5V18.5A2 2 0 0 1 16 20.5H8A2 2 0 0 1 6 18.5ZM9.6 4.9A2.6 2.6 0 0 1 14.4 4.9M9 14H15V17", true),
    SUITCASE("M6 7H18A2.5 2.5 0 0 1 20.5 9.5V17A2.5 2.5 0 0 1 18 19.5H6A2.5 2.5 0 0 1 3.5 17V9.5A2.5 2.5 0 0 1 6 7ZM9 7V5.2A1.2 1.2 0 0 1 10.2 4H13.8A1.2 1.2 0 0 1 15 5.2V7M8 7V19.5M16 7V19.5", true);

    val line by lazy { PathParser().parsePathString(path).toPath() }
}

@Composable
fun Icon(sign: Sign, size: Dp, color: Color, modifier: Modifier = Modifier, weight: Float = 1.5f) = Canvas(modifier.size(size)) {
    scale(this.size.width / 24, androidx.compose.ui.geometry.Offset.Zero) { drawPath(sign.line, color, style = Stroke(weight, cap = if (sign.round) StrokeCap.Round else StrokeCap.Square, join = if (sign.round) StrokeJoin.Round else StrokeJoin.Miter)) }
}
