package com.courieriot.frontier.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

/** A tiny pixel-art grid. '.' is transparent; other chars map to palette colours at draw time. */
class Sprite(rows: List<String>) {
    val w: Int = rows.maxOf { it.length }
    val h: Int = rows.size
    val xs: IntArray
    val ys: IntArray
    val cs: CharArray

    init {
        val x = ArrayList<Int>()
        val y = ArrayList<Int>()
        val c = ArrayList<Char>()
        rows.forEachIndexed { ry, row ->
            row.forEachIndexed { rx, ch ->
                if (ch != '.' && ch != ' ') { x.add(rx); y.add(ry); c.add(ch) }
            }
        }
        xs = x.toIntArray(); ys = y.toIntArray(); cs = c.toCharArray()
    }
}

/** Draws [s] with its bottom-centre at (cx, bottom) in screen pixels. */
inline fun DrawScope.drawSprite(
    s: Sprite,
    cx: Float,
    bottom: Float,
    p: Float,
    flip: Boolean,
    pal: (Char) -> Color?,
) {
    // snap to whole pixels so sprites don't shimmer while moving
    val left = kotlin.math.round(cx - s.w * p / 2f)
    val top = kotlin.math.round(bottom - s.h * p)
    val sz = Size(p + 0.7f, p + 0.7f)
    for (i in s.xs.indices) {
        val c = pal(s.cs[i]) ?: continue
        val col = if (flip) s.w - 1 - s.xs[i] else s.xs[i]
        drawRect(c, Offset(left + col * p, top + s.ys[i] * p), sz)
    }
}

fun Color.shade(f: Float): Color = Color(
    (red * f).coerceIn(0f, 1f),
    (green * f).coerceIn(0f, 1f),
    (blue * f).coerceIn(0f, 1f),
    alpha,
)

object Sprites {
    // H hair/helmet, S skin, E eye, B body, b body shade, L legs, K boots, W white trim
    val heroA = Sprite(
        listOf(
            "...HHHHH....",
            "..HHHHHHH...",
            "..HHHHHHHH..",
            "..HSSSSSH...",
            "..SSSESSE...",
            "..SSSSSSS...",
            "...SSSSS....",
            "...BBWBB....",
            "..BBBWBBB...",
            ".SBBbWbBBS..",
            ".SBBBBBBBS..",
            "...BBbBB....",
            "...LL.LL....",
            "...LL.LL....",
            "...LL.LL....",
            "..KKK.KKK...",
        ),
    )
    val heroB = Sprite(
        listOf(
            "...HHHHH....",
            "..HHHHHHH...",
            "..HHHHHHHH..",
            "..HSSSSSH...",
            "..SSSESSE...",
            "..SSSSSSS...",
            "...SSSSS....",
            "...BBWBB....",
            "..BBBWBBB...",
            ".SBBbWbBBS..",
            ".SBBBBBBBS..",
            "...BBbBB....",
            "...LLLL.....",
            "..LL..LL....",
            ".LL....LL...",
            ".KK....KK...",
        ),
    )

    // M main, d dark, E eye, a accent
    val bug = Sprite(
        listOf(
            "...a.....a....",
            "....a...a.....",
            "...MMMMMMMM...",
            "..MMMMMMMMMMM.",
            ".MMMMMMMMMEEM.",
            ".MMMMMMMMMEdM.",
            "..dddddddddd..",
            "..d.d.d..d.d..",
            ".d..d..d..d.d.",
        ),
    )
    val bug2 = Sprite(
        listOf(
            "....a.....a...",
            "....a....a....",
            "...MMMMMMMM...",
            "..MMMMMMMMMMM.",
            ".MMMMMMMMMEEM.",
            ".MMMMMMMMMEdM.",
            "..dddddddddd..",
            "..d.d.d..d.d..",
            "..d.d..d.d..d.",
        ),
    )
    val slug = Sprite(
        listOf(
            "..........a.a.",
            "..........a.a.",
            ".....MMMMMEMEM",
            "...MMMMMMMMMMM",
            "..MMMaMMMaMMMM",
            ".MMMMMMMMMMMMd",
            "dddddddddddddd",
        ),
    )
    val slug2 = Sprite(
        listOf(
            "...........a.a",
            "..........a.a.",
            "......MMMMEMEM",
            "...MMMMMMMMMMM",
            "..MMMMaMMMaMMM",
            "MMMMMMMMMMMMMd",
            "dddddddddddddd",
        ),
    )
    val batUp = Sprite(
        listOf(
            "d..............d",
            "dd............dd",
            "dMM...MMMM...MMd",
            ".dMMMMMMMMMMMMd.",
            "..dMMMMEMMEMMd..",
            "......MMMM......",
            ".......dd.......",
        ),
    )
    val batDown = Sprite(
        listOf(
            "................",
            "................",
            "......MMMM......",
            "..dMMMMMMMMMMd..",
            ".dMMMMMEMMEMMMd.",
            "dMM...MMMM...MMd",
            "d......dd......d",
        ),
    )
    val lizard = Sprite(
        listOf(
            "..........MMMM..",
            ".........MMEMMMa",
            "........MMMMMddd",
            "..MMMMMMMMMM....",
            "MMMMMMMMMMMMM...",
            "d..MMMMMMMMMM...",
            "...d.d....d.d...",
            "...d.d....d.d...",
        ),
    )
    val lizard2 = Sprite(
        listOf(
            "..........MMMM..",
            ".........MMEMMMa",
            "........MMMMMddd",
            "..MMMMMMMMMM....",
            "MMMMMMMMMMMMM...",
            ".d.MMMMMMMMMM...",
            "....d.d..d.d....",
            "...d...dd...d...",
        ),
    )
    val queen = Sprite(
        listOf(
            "......a.a.a.a.......",
            "......aaaaaaa.......",
            ".....MMMMMMMMM......",
            "....MMEEMMMEEMM.....",
            "....MMMMMMMMMMM.....",
            ".....dMMdddMMd......",
            "..aa..MMMMMMM..aa...",
            ".aaaaMMMMMMMMMaaaa..",
            "aaa.MMMMaMMaMMMMaaa.",
            "....MMMMMMMMMMMMM...",
            "...MMMMaMMMMaMMMMM..",
            "...MMMMMMMMMMMMMMM..",
            "....dMMMMaMMMMMMd...",
            ".....dddddddddddd...",
            "....d.d.d....d.d.d..",
            "...d..d..d..d..d..d.",
        ),
    )

    // G gem, R rock, r rock shade
    val rock = Sprite(
        listOf(
            ".....RRRR.....",
            "...RRRGRRRR...",
            "..RRGGRRRrRR..",
            ".RRRGRRRGGRrR.",
            ".RrRRRRGGRRRR.",
            "RRRRGRRRRRrRRR",
            "RrrRGGRRRRRGRR",
            "rrrrrrrrrrrrrr",
        ),
    )
    // P petal, g stem, l leaf
    val plant = Sprite(
        listOf(
            "...PPP....",
            "..PPWPP...",
            "...PPP.PP.",
            "....g.PWP.",
            "..l.g..g..",
            ".ll.g.g.l.",
            "..l.gg.ll.",
            "....g.....",
            "...lgl....",
            "..llgll...",
        ),
    )
}
