package app.librum.reader.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Librum's own line symbols on a 24-unit grid. Icons tint with the theme; paths are plain black.
 */
object LibrumIcons {
    private const val W = 1.65f

    private fun circle(x: Float, y: Float, r: Float) =
        "M${x - r},$y a$r,$r 0 1,0 ${r * 2},0 a$r,$r 0 1,0 ${-r * 2},0"

    private fun box(x: Float, y: Float, w: Float, h: Float, r: Float) =
        "M${x + r},$y h${w - r * 2} q$r,0 $r,$r v${h - r * 2} q0,$r ${-r},$r h${-(w - r * 2)} q${-r},0 ${-r},${-r} v${-(h - r * 2)} q0,${-r} $r,${-r} z"

    private fun dot(x: Float, y: Float) = "M$x,${y - 1.4} a1.4,1.4 0 1,0 0.01,0 z"

    private fun pen(name: String, filled: Boolean = false, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { data ->
                addPath(
                    pathData = addPathNodes(data),
                    fill = if (filled) SolidColor(Color.Black) else null,
                    stroke = if (filled) null else SolidColor(Color.Black),
                    strokeLineWidth = W,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    /** Three books standing together. */
    val Library = pen("Library", false, box(3f, 5f, 4f, 15f, 1.2f), box(9f, 4f, 4f, 16f, 1.2f), "M15,6L18.4,5L22,19L18.5,20Z")

    val Notebook = pen("Notebook", false, box(5f, 3f, 15f, 18f, 2f), "M9,3L9,21", "M12.5,9L17,9", "M12.5,13L16,13")

    val Activity = pen("Activity", false, "M3,20L21,20", "M5.5,16L5.5,12", "M10.5,16L10.5,6", "M15.5,16L15.5,9.5", "M20.5,16L20.5,3.5")

    val Search = pen("Search", false, circle(10.5f, 10.5f, 6.5f), "M15.4,15.4L21,21")

    val Sliders = pen("Sliders", false, "M3,7L8.5,7", circle(11.5f, 7f, 2.4f), "M14.5,7L21,7", "M3,17L12.5,17", circle(15.5f, 17f, 2.4f), "M18.5,17L21,17")

    val More = pen("More", true, circle(5f, 12f, 1.6f), circle(12f, 12f, 1.6f), circle(19f, 12f, 1.6f))

    private const val RIBBON = "M6,3.5L18,3.5L18,21L12,17L6,21Z"
    val Bookmark = pen("Bookmark", false, RIBBON)
    val BookmarkFilled = pen("BookmarkFilled", true, RIBBON)

    val ArrowLeft = pen("ArrowLeft", false, "M19,12L5,12", "M11,6L5,12L11,18")
    val ChevronLeft = pen("ChevronLeft", false, "M15,5L8,12L15,19")
    val ChevronRight = pen("ChevronRight", false, "M9,5L16,12L9,19")
    val ChevronDown = pen("ChevronDown", false, "M5,9L12,16L19,9")

    val Close = pen("Close", false, "M5.5,5.5L18.5,18.5", "M18.5,5.5L5.5,18.5")
    val Check = pen("Check", false, "M4.5,12.5L9.5,17.5L19.5,6.5")
    val Plus = pen("Plus", false, "M12,4.5L12,19.5", "M4.5,12L19.5,12")

    val Trash = pen(
        "Trash", false,
        "M4.5,7L19.5,7",
        "M9.5,7L9.5,4.6Q9.5,3.8 10.3,3.8L13.7,3.8Q14.5,3.8 14.5,4.6L14.5,7",
        "M6.5,7L7.2,19.1Q7.3,20.5 8.7,20.5L15.3,20.5Q16.7,20.5 16.8,19.1L17.5,7",
        "M10,11L10,16.5", "M14,11L14,16.5",
    )

    val Pen = pen("Pen", false, "M4,20L5.8,14.4L16,4.2L19.8,8L9.6,18.2Z", "M13.8,6.4L17.6,10.2")
    val Copy = pen("Copy", false, box(9f, 7f, 11f, 14f, 1.6f), "M15,7L15,3.5L4,3.5L4,17.5L9,17.5")
    val Note = pen("Note", false, "M4.5,4.5L19.5,4.5L19.5,15.5L11.5,15.5L7.5,19.5L7.5,15.5L4.5,15.5Z", "M8,9L16,9", "M8,12L13,12")

    val Grid = pen("Grid", false, box(4f, 4f, 7f, 7f, 1.4f), box(13f, 4f, 7f, 7f, 1.4f), box(4f, 13f, 7f, 7f, 1.4f), box(13f, 13f, 7f, 7f, 1.4f))
    val List = pen("List", false, "M9,6L20,6", "M9,12L20,12", "M9,18L20,18", dot(4.6f, 6f), dot(4.6f, 12f), dot(4.6f, 18f))

    val Import = pen("Import", false, "M12,3.5L12,14.5", "M7.5,10L12,14.5L16.5,10", "M4,14.5L4,18.5Q4,20.5 6,20.5L18,20.5Q20,20.5 20,18.5L20,14.5")

    val Flame = pen("Flame", false, "M12,3Q13.5,7 16.5,9.5Q19,11.8 19,15A7,7 0 0,1 5,15Q5,12 7,10Q7.5,12 9,13Q9,8 12,3Z")
    val Clock = pen("Clock", false, circle(12f, 12f, 8.5f), "M12,7L12,12L15.5,14")

    /** "Aa": the reading settings. */
    val Type = pen("Type", false, "M3.5,18.5L8,6L12.5,18.5", "M5.2,14.5L10.8,14.5", circle(16.6f, 15f, 3.4f), "M20,11.5L20,18.5")

    val OpenBook = pen(
        "OpenBook", false,
        "M12,6.5Q9,4.3 4.5,4.8L4.5,18.8Q9,18.3 12,20.5Q15,18.3 19.5,18.8L19.5,4.8Q15,4.3 12,6.5Z",
        "M12,6.5L12,20.5",
    )

    val Contents = pen("Contents", false, "M9,6L21,6", "M9,12L21,12", "M9,18L21,18", dot(4.3f, 6f), dot(4.3f, 12f), dot(4.3f, 18f))

    val Zoom = pen("Zoom", false, circle(10.5f, 10.5f, 6.5f), "M15.4,15.4L21,21", "M7.8,10.5L13.2,10.5", "M10.5,7.8L10.5,13.2")

    val Play = pen("Play", true, "M8,5L18.5,12L8,19Z")

    val Share = pen("Share", false, circle(6f, 12f, 2.4f), circle(18f, 5.5f, 2.4f), circle(18f, 18.5f, 2.4f), "M8.2,10.9L15.8,6.6", "M8.2,13.1L15.8,17.4")
    val Download = pen("Download", false, "M12,3.5L12,14.5", "M7.5,10L12,14.5L16.5,10", "M4,16.5L4,18.5Q4,20.5 6,20.5L18,20.5Q20,20.5 20,18.5L20,16.5")
    val Upload = pen("Upload", false, "M12,14.5L12,3.5", "M7.5,8L12,3.5L16.5,8", "M4,16.5L4,18.5Q4,20.5 6,20.5L18,20.5Q20,20.5 20,18.5L20,16.5")
    val CheckSquare = pen("CheckSquare", false, box(4f, 4f, 16f, 16f, 3f), "M8,12.2L10.8,15L16,9")
    val Quote = pen("Quote", false, "M5,6.5L11,6.5L11,12.5Q11,16.5 7,18", "M13,6.5L19,6.5L19,12.5Q19,16.5 15,18")

    val Palette = pen(
        "Palette", false,
        "M12,3.5A8.5,8.5 0 1,0 12,20.5L13.2,20.5A1.9,1.9 0 0,0 14.5,17.4A1.9,1.9 0 0,1 15.9,14.3L18.3,14.3A2.2,2.2 0 0,0 20.5,12.1A8.5,8.5 0 0,0 12,3.5Z",
        circle(7.6f, 11f, 0.2f), circle(11f, 7.4f, 0.2f), circle(15.6f, 8.6f, 0.2f),
    )
    val Star = pen("Star", false, "M12,3L14.8,8.7L21,9.6L16.5,14L17.6,20.2L12,17.3L6.4,20.2L7.5,14L3,9.6L9.2,8.7Z")
    val Pin = pen("Pin", false, "M9,4L15,4L14,10L18,14L6,14L10,10Z", "M12,14L12,21")
    val Folder = pen("Folder", false, "M3.5,6.5Q3.5,5 5,5L9.5,5L11.5,7.5L19,7.5Q20.5,7.5 20.5,9L20.5,18Q20.5,19.5 19,19.5L5,19.5Q3.5,19.5 3.5,18Z")

    val ArrowRight = pen("ArrowRight", false, "M5,12L19,12", "M13,6L19,12L13,18")
    val Target = pen("Target", false, circle(12f, 12f, 8.5f), circle(12f, 12f, 4.5f), dot(12f, 12f))
    val Trophy = pen(
        "Trophy", false,
        "M8,4L16,4L16,10Q16,14.5 12,15Q8,14.5 8,10Z",
        "M8,6L5,6Q5,10.5 8.5,11",
        "M16,6L19,6Q19,10.5 15.5,11",
        "M12,15L12,19",
        "M8.5,20L15.5,20",
    )
    val Calendar = pen("Calendar", false, box(4f, 5.5f, 16f, 14.5f, 2.2f), "M4,10L20,10", "M8,3.5L8,7", "M16,3.5L16,7")
    val Sparkle = pen("Sparkle", false, "M12,3L13.8,9.2L20,11L13.8,12.8L12,19L10.2,12.8L4,11L10.2,9.2Z")
}
