package rw.diamondhouse.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.group
import androidx.compose.ui.unit.dp
import rw.diamondhouse.ui.theme.Dh

/**
 * The hand-drawn art from the design, copied path for path from the prototype (core.js).
 * Draw these with Image(...), not Icon(...): they carry their own colours and fills.
 */
object Doodles {
    private val Pencil = Color(0xFF868991)

    private fun ImageVector.Builder.stroke(
        d: String,
        width: Float = 1.45f,
        color: Color = Pencil,
        fill: Color? = null,
    ) = addPath(
        pathData = addPathNodes(d),
        fill = fill?.let(::SolidColor),
        stroke = SolidColor(color),
        strokeLineWidth = width,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round,
    )

    /** Four-point sparkle that sits beside the cash note and the receipt. */
    private const val GLINT = "M10 2Q10 10 2 11Q10 12 10 20Q11 12 18 11Q11 10 10 2Z"

    /** Smiling bank note, bottom-left of Home. */
    val Cash: ImageVector by lazy {
        ImageVector.Builder("Cash", 64.dp, 64.dp, 64f, 64f).apply {
            stroke(GLINT)
            group(rotate = -22f, pivotX = 33f, pivotY = 37f) {
                stroke(
                    "M7 23L56 24L57 51L8 51Z M21 23L56 18L58 24 M11 29L13 29 M51 29L53 29 M12 46H14 M51 46H53 " +
                        "M22 37Q22 27 32 27Q42 27 42 37Q42 47 32 47Q22 47 22 37 M28 35V36 M36 35V36 M28 39Q32 44 36 39"
                )
            }
        }.build()
    }

    /** Smiling receipt, above Save payment on Record payment. */
    val Receipt: ImageVector by lazy {
        ImageVector.Builder("Receipt", 64.dp, 64.dp, 64f, 64f).apply {
            group(translationX = 43f, translationY = -1f) { stroke(GLINT) }
            group(rotate = -14f, pivotX = 29f, pivotY = 36f) {
                stroke(
                    "M10 7H46V58L40 54L35 58L29 54L23 58L17 54L10 58Z M22 18V19 M33 18V19 M23 23Q28 29 33 23 " +
                        "M17 34H39 M17 40H37"
                )
            }
        }.build()
    }

    /** The cloud mascot beside the Money and Tenants titles. */
    val Cloud: ImageVector by lazy {
        val ink = Color(0xFF81828A)
        ImageVector.Builder("Cloud", 104.dp, 72.dp, 104f, 72f).apply {
            stroke("M31 53 Q28 63 20 65 M69 53 Q73 63 81 65 M40 56 L38 67 M59 56 L61 67", 1.55f, ink)
            stroke(
                "M24 41 C13 35 15 20 27 20 C26 6 41 3 49 11 C56 -1 72 4 72 17 C87 15 91 31 82 38 " +
                    "C91 49 80 60 69 55 C66 67 49 68 45 57 C33 64 20 55 24 41Z",
                1.55f, ink, fill = Dh.Canvas,
            )
            stroke("M38 32 Q40.5 28 43 32 M60 31 Q62.5 27 65 31 M43 42 Q51 51 60 41", 1.95f, ink)
            stroke("M7 21 L15 20 M11 16 L11 25 M89 9 L99 8 M94 3 L94 14", 1.55f, ink)
            stroke(
                "M15 68 C14 62 27 62 27 68 Q27 71 24 69 Q22 72 20 69 Q17 71 15 68Z " +
                    "M75 68 C75 62 87 62 87 68 Q86 71 83 69 Q81 72 79 69 Q76 71 75 68Z",
                1.55f, ink, fill = Color.White,
            )
            stroke("M20 69 L20 67 M24 69 L24 67 M79 69 L79 67 M83 69 L83 67", 1.55f, ink)
        }.build()
    }
}
