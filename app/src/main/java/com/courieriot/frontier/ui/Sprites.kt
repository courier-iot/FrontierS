package com.courieriot.frontier.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import com.courieriot.frontier.game.Cls
import com.courieriot.frontier.game.ItemDef
import com.courieriot.frontier.game.ItemType
import com.courieriot.frontier.game.Slot

/**
 * A pixel-art grid. '.' is transparent; other chars map to palette colours at draw time.
 * When [outline] is set, a 1px 'O' outline is generated around the shape (16-bit style).
 */
class Sprite(rows: List<String>, outline: Boolean = true) {
    val w: Int
    val h: Int
    val xs: IntArray
    val ys: IntArray
    val cs: CharArray

    init {
        val pad = if (outline) 1 else 0
        val srcW = rows.maxOf { it.length }
        w = srcW + pad * 2
        h = rows.size + pad * 2
        val grid = Array(h) { CharArray(w) { '.' } }
        rows.forEachIndexed { ry, row ->
            row.forEachIndexed { rx, ch -> if (ch != ' ') grid[ry + pad][rx + pad] = ch }
        }
        if (outline) {
            val filled = Array(h) { y -> BooleanArray(w) { x -> grid[y][x] != '.' } }
            for (y in 0 until h) for (x in 0 until w) {
                if (filled[y][x]) continue
                val n = (y > 0 && filled[y - 1][x]) || (y < h - 1 && filled[y + 1][x]) ||
                    (x > 0 && filled[y][x - 1]) || (x < w - 1 && filled[y][x + 1])
                if (n) grid[y][x] = 'O'
            }
        }
        val x = ArrayList<Int>()
        val y = ArrayList<Int>()
        val c = ArrayList<Char>()
        for (ry in 0 until h) for (rx in 0 until w) {
            val ch = grid[ry][rx]
            if (ch != '.') { x.add(rx); y.add(ry); c.add(ch) }
        }
        xs = x.toIntArray(); ys = y.toIntArray(); cs = c.toCharArray()
    }
}

/** Draws [s] with its bottom-centre at (cx, bottom) in screen pixels. [sy] squashes vertically. */
inline fun DrawScope.drawSprite(
    s: Sprite,
    cx: Float,
    bottom: Float,
    p: Float,
    flip: Boolean,
    sy: Float = 1f,
    pal: (Char) -> Color?,
) {
    val ph = p * sy
    // snap to whole pixels so sprites don't shimmer while moving
    val left = kotlin.math.round(cx - s.w * p / 2f)
    val top = kotlin.math.round(bottom - s.h * ph)
    val sz = Size(p + 0.7f, ph + 0.7f)
    for (i in s.xs.indices) {
        val c = pal(s.cs[i]) ?: continue
        val col = if (flip) s.w - 1 - s.xs[i] else s.xs[i]
        drawRect(c, Offset(left + col * p, top + s.ys[i] * ph), sz)
    }
}

fun Color.shade(f: Float): Color = Color(
    (red * f).coerceIn(0f, 1f),
    (green * f).coerceIn(0f, 1f),
    (blue * f).coerceIn(0f, 1f),
    alpha,
)

fun Color.lighten(f: Float): Color = Color(
    red + (1f - red) * f,
    green + (1f - green) * f,
    blue + (1f - blue) * f,
    alpha,
)

object Sprites {
    // ---------------- hero (22x30 + outline) ----------------
    // H helmet/hair  h highlight  G shade | S skin  s skin shade | e eye white  E pupil
    // B body  L body light  b body shade  W class trim | T belt | P pants p shade | K boots k shine
    private val heroTop = listOf(
        ".......HHHHHH.........",
        ".....HHhhhhHHH........",
        "....HHhhhHHHHHH.......",
        "...HHhHHHHHHHHHH......",
        "...HHHHHHHHHHHGGH.....",
        "...HHHHSSSSSSHGGH.....",
        "...HHHSSSSSSSSHG......",
        "...HHSSSSSSeEsSS......",
        "....HSSSSSSeEsSS......",
        "....SSSSSSSSSSsS......",
        ".....sSSSSSSSss.......",
        "......ssSSSSss........",
        ".......ssssss.........",
        ".....BBBBWWBBBB.......",
        "....BBLLBWWBBBbB......",
        "...BBLLBBWWBBBbbB.....",
        "..SBBLBBBWWBBBbbBS....",
        "..SsBBBBBWWBBBbBsS....",
        "..SsBBBBBWWBBBbBsS....",
        "...sbBBBBWWBBBbbs.....",
        "....bbbbbWWbbbbb......",
        ".....TTTTTTTTTTT......",
    )
    val heroIdle = Sprite(
        heroTop + listOf(
            ".....PPPPPPPPPPP......",
            ".....PPPPp.PPPPp......",
            ".....PPPp...PPPp......",
            ".....PPPp...PPPp......",
            ".....PPPp...PPPp......",
            ".....pppp...pppp......",
            "....KKKKk..KKKKk......",
            "....KKKKKk.KKKKKk.....",
        ),
    )
    val heroWalk1 = Sprite(
        heroTop + listOf(
            ".....PPPPPPPPPPP......",
            "....PPPPp..PPPPp......",
            "...PPPp.....PPPp......",
            "..PPPp.......PPPp.....",
            "..PPp.........PPp.....",
            "..ppp.........ppp.....",
            ".KKKKk.......KKKKk....",
            ".KKKk.........KKKk....",
        ),
    )
    val heroWalk2 = Sprite(
        heroTop + listOf(
            ".....PPPPPPPPPPP......",
            "......PPPPPPPPp.......",
            ".......PPPPPPp........",
            ".......PPPpPPp........",
            "......PPPp.PPp........",
            "......pppp.ppp........",
            ".....KKKKk.KKKk.......",
            ".....KKKKKkKKKKk......",
        ),
    )
    /** Passing pose between the two strides (legs together, knees bent). */
    val heroPass = Sprite(
        heroTop + listOf(
            ".....PPPPPPPPPPP......",
            ".....PPPPPPPPPPp......",
            "......PPPPpPPPp.......",
            "......PPPp.PPPp.......",
            ".......PPp.PPp........",
            ".......ppp.ppp........",
            "......KKKKkKKKk.......",
            "......KKKKKkKKKk......",
        ),
    )
    /** Back view for climbing ropes. */
    val heroClimb = Sprite(
        listOf(
            ".......HHHHHH.........",
            ".....HHhhhhHHH........",
            "....HHhhhHHHHHH.......",
            "...HHhHHHHHHHHHH......",
            "...HHHHHHHHHHHGGH.....",
            "...HHHHHHHHHHHGGH.....",
            "...HHHHHHHHHHHHG......",
            "....HHHHHHHHHHGG......",
            "....sHHHHHHHHGGs......",
            ".....sSSSSSSSSs.......",
            "..S...ssSSSSss....S...",
            "..Ss...ssssss....sS...",
            "..sS.BBBBWWBBBB..Ss...",
            "...SBBBBBWWBBBBbBS....",
            "...BBBBBBWWBBBBbbB....",
            "..BBBBBBBWWBBBBbbB....",
            "..BBBBBBBWWBBBbbBB....",
            "...bBBBBBWWBBBbbB.....",
            "...bbbbbbWWbbbbbb.....",
            "....bbbbbWWbbbbb......",
            ".....TTTTTTTTTTT......",
            ".....PPPPPPPPPPP......",
            ".....PPPPp.PPPPp......",
            ".....PPPp...PPPp......",
            ".....PPPp...PPPp......",
            ".....pppp...pppp......",
            "....KKKKk..KKKKk......",
            "....KKKKKk.KKKKKk.....",
        ),
    )

    // ---------------- monsters ----------------
    // M main  m highlight  d shade  a accent  e eye glow  E pupil
    val bug = Sprite(
        listOf(
            ".........a.......a..........",
            "..........a.....a...........",
            "...........a...a............",
            "......mmmmmMMMMMMM..........",
            "....mmmMMMMMMMMMMMMM........",
            "...mMMMMMMMMMMMMMMMMMM......",
            "..mMMMMMMdMMMMMMMMMMMMM.....",
            "..MMMMMMdMMMMMMMMMMMeeMM....",
            ".MMMMMMdMMMMMMMMMMMMeEMMM...",
            ".MMMMMMMMMMMMMMMMMMMMMMMMM..",
            ".dMMMMMMMMMMMMMMMMMMMMMMMd..",
            "..ddMMMMMMMMMMMMMMMMMMMdd...",
            "...dddddddddddddddddddd.....",
            "...d..d...d....d...d..d.....",
            "..d..d...d....d...d..d......",
            ".d..d...d....d...d..d.......",
        ),
    )
    val bug2 = Sprite(
        listOf(
            "........a.........a.........",
            ".........a.......a..........",
            "...........a...a............",
            "......mmmmmMMMMMMM..........",
            "....mmmMMMMMMMMMMMMM........",
            "...mMMMMMMMMMMMMMMMMMM......",
            "..mMMMMMMdMMMMMMMMMMMMM.....",
            "..MMMMMMdMMMMMMMMMMMeeMM....",
            ".MMMMMMdMMMMMMMMMMMMeEMMM...",
            ".MMMMMMMMMMMMMMMMMMMMMMMMM..",
            ".dMMMMMMMMMMMMMMMMMMMMMMMd..",
            "..ddMMMMMMMMMMMMMMMMMMMdd...",
            "...dddddddddddddddddddd.....",
            "....d..d...d....d...d..d....",
            "....d...d...d....d...d..d...",
            "...d.....d...d....d...d..d..",
        ),
    )
    val slug = Sprite(
        listOf(
            "......................a..a..",
            "......................a..a..",
            ".....................eE.eE..",
            "............mmmmmmmmMMMMMM..",
            "........mmmmMMMMMMMMMMMMMMM.",
            "......mmMMMMaMMMMMaMMMMMMMM.",
            "....mmMMMMMMMMMMMMMMMMMMMMM.",
            "...mMMMMMaMMMMMMaMMMMMMMMMd.",
            "..MMMMMMMMMMMMMMMMMMMMMMMMd.",
            ".MMMMMMMMMMMMMMMMMMMMMMMMdd.",
            "dMMMMMMMMMMMMMMMMMMMMMMMdd..",
            "dddddddddddddddddddddddddd..",
            ".dddddddddddddddddddddddd...",
        ),
    )
    val slug2 = Sprite(
        listOf(
            ".......................a..a.",
            "......................a..a..",
            ".....................eE.eE..",
            "...........mmmmmmmmmMMMMMM..",
            ".......mmmmMMMMMMMMMMMMMMMM.",
            ".....mmMMMMMaMMMMMaMMMMMMMM.",
            "...mmMMMMMMMMMMMMMMMMMMMMMM.",
            "..mMMMMMMaMMMMMMaMMMMMMMMMd.",
            ".MMMMMMMMMMMMMMMMMMMMMMMMMd.",
            "MMMMMMMMMMMMMMMMMMMMMMMMMdd.",
            "MMMMMMMMMMMMMMMMMMMMMMMMdd..",
            "dddddddddddddddddddddddddd..",
            "dddddddddddddddddddddddddd..",
        ),
    )
    val batUp = Sprite(
        listOf(
            "d............................d",
            "dd..........................dd",
            "dMd........................dMd",
            "dMMd......mm.....mm.......dMMd",
            ".dMMd....mMMm...mMMm.....dMMd.",
            ".dMMMd..mMMMMMMMMMMMm...dMMMd.",
            "..dMMMMMMMMMMMMMMMMMMMMMMMMd..",
            "...dMMMMMMMMeEMMMeEMMMMMMMd...",
            "....ddMMMMMMMMMMMMMMMMMMdd....",
            "......ddMMMMMaMMaMMMMMdd......",
            "........ddMMMMMMMMMMdd........",
            "..........dd.dddd.dd..........",
        ),
    )
    val batDown = Sprite(
        listOf(
            "..........mm.....mm...........",
            ".........mMMm...mMMm..........",
            "........mMMMMMMMMMMMm.........",
            "......MMMMMMMMMMMMMMMMMM......",
            "....dMMMMMMMeEMMMeEMMMMMd.....",
            "..dMMMMMMMMMMMMMMMMMMMMMMMd...",
            ".dMMMddMMMMMaMMaMMMMMddMMMMd..",
            "dMMd...ddMMMMMMMMMMdd...dMMMd.",
            "dMd......dd.dddd.dd......dMMd.",
            "dd.........................dMd",
            "d...........................dd",
            "............................d.",
        ),
    )
    private val lizardTop = listOf(
        "......................mmmmm.....",
        ".....................mMMMMMm....",
        "....................mMMMMeEMMa..",
        "...................mMMMMMMMMMMMa",
        "..........mmmmmmmmMMMMMMMMddddd.",
        ".......mmmMMMMMMMMMMMMMMMM......",
        "....mmmMMMMaMMMMaMMMMaMMMM......",
        "mmmMMMMMMMMMMMMMMMMMMMMMMd......",
        "dMMMMMMMMMMMMMMMMMMMMMMMdd......",
        ".ddd..dMMMMMMMMMMMMMMMMd........",
    )
    val lizard = Sprite(
        lizardTop + listOf(
            "......ddMMdddddddddMMdd.........",
            ".......dMd.........dMd..........",
            "......dMd.........dMd...........",
            ".....ddd.........ddd............",
        ),
    )
    val lizard2 = Sprite(
        lizardTop + listOf(
            "......ddMMdddddddddMMdd.........",
            "........dMd.........dMd.........",
            ".........dMd.........dMd........",
            "........ddd.........ddd.........",
        ),
    )
    val queen = Sprite(
        listOf(
            "..............a..a..a..a................",
            "..............aaaaaaaaaa................",
            ".............aeaaeaaeaaa................",
            "............mmmmmmmmmmmmmm..............",
            "...........mMMMMMMMMMMMMMMm.............",
            "..........mMMeEEMMMMMMeEEMMm............",
            "..........MMMEEEMMMMMMEEEMMM............",
            "..........MMMMMMMMMMMMMMMMMM............",
            "...........dMMMMddddddMMMMd.............",
            "............dMMMd.dd.dMMMd..............",
            "....aaa......dMMMMMMMMMMd......aaa......",
            "...aaaaa...mmMMMMMMMMMMMMmm...aaaaa.....",
            "..aaaaaaammMMMMMMMMMMMMMMMMmmaaaaaaa....",
            ".aaaa..mMMMMMaMMMMMMMMaMMMMMMm..aaaa....",
            "aaa...mMMMMMMMMMMMMMMMMMMMMMMMm...aaa...",
            "aa...mMMMMaMMMMMMMMMMMMMMaMMMMMm...aa...",
            ".....MMMMMMMMMMMaaaaMMMMMMMMMMMM........",
            ".....MMMMMMMMMMaMMMMaMMMMMMMMMMMd.......",
            ".....MMMMaMMMMMMMMMMMMMMMMaMMMMMd.......",
            ".....dMMMMMMMMMMMMMMMMMMMMMMMMMdd.......",
            "......dMMMMMMMMMaMMMMaMMMMMMMMdd........",
            ".......ddMMMMMMMMMMMMMMMMMMMMdd.........",
            ".........dddMMMMMMMMMMMMMMddd...........",
            "...........dddddddddddddddd.............",
            "..........d.d..d..d..d..d.d.............",
            ".........d..d..d..d..d..d..d............",
            "........d..d..d...d...d..d..d...........",
            ".......d..d..d....d....d..d..d..........",
        ),
    )

    // ---------------- gathering nodes ----------------
    // R rock  r shade  l light  G gem  g gem shine
    val rock = Sprite(
        listOf(
            "..........llllll..........",
            ".......lllRRRRRRRl........",
            ".....llRRRRGgRRRRRRl......",
            "....lRRRRRGGGRRRRRRRR.....",
            "...lRRRRRRRGRRRRGgRRRr....",
            "..lRRRGgRRRRRRRRGGGRRRr...",
            "..RRRGGGRRRRRRRRRGRRRRRr..",
            ".lRRRRGRRRRRRRRRRRRRRRRRr.",
            ".RRRRRRRRRRGgRRRRRRRRRRRr.",
            "RRRRRRRRRRGGGRRRRRRGgRRRRr",
            "RRRRRGgRRRRGRRRRRRGGGRRRrr",
            "RRRRGGGRRRRRRRRRRRRGRRRrrr",
            "rRRRRGRRRRRRRRRRRRRRRRrrrr",
            "rrRRRRRRRRRRRRRRRRRRRrrrrr",
            "rrrrrrrrrrrrrrrrrrrrrrrrrr",
        ),
    )
    // P petal  p petal shade  W centre  g stem  l leaf  L leaf light
    val plant = Sprite(
        listOf(
            "......pPPPp.........",
            ".....pPPWPPp........",
            "....pPPWWWPPp.......",
            ".....pPPWPPp...pPp..",
            "......pPPPp...pPWPp.",
            ".......pgp.....pPp..",
            "........g.......g...",
            "..LL....g......g....",
            ".LllL...g.....g.....",
            "..Llll..g....g..LL..",
            "....lll.g...g..LllL.",
            ".....llgg..g..llll..",
            "........g.gg.lll....",
            "........ggg.ll......",
            ".........g..........",
            "........Lgl.........",
            "......LLlgllL.......",
            ".....LllllgllL......",
            "....lll..g..lll.....",
        ),
    )

    // ---------------- item icons (12x12) ----------------
    // C main  c shade  w shine  k handle/dark
    private fun icon(vararg rows: String) = Sprite(rows.toList())
    val iBlade = icon(
        "..........ww", ".........wCc", "........wCc.", ".......wCc..", "......wCc...", ".....wCc....",
        "..k.wCc.....", "..kkCc......", "...kk.......", "..kkkk......", ".kk..k......", "kk..........",
    )
    val iBlaster = icon(
        "............", "............", "..wwwwwwwww.", ".wCCCCCCCCCw", ".CCCCCCCccc.", ".Cccckkk....",
        ".Cck.k......", ".Cck........", ".kkk........", ".kk.........", "............", "............",
    )
    val iFocus = icon(
        "........ww..", ".......wCCw.", ".......CCCc.", "........cc..", ".......k....", "......k.....",
        ".....k......", "....k.......", "...k........", "..k.........", ".k..........", "k...........",
    )
    val iHelmet = icon(
        "............", "....wwww....", "..wwCCCCw...", ".wCCCCCCCc..", ".CCCCCCCCc..", ".CCkkkkkkc..",
        ".CCk....kc..", ".Cck....kc..", ".cc......c..", "............",
    )
    val iArmor = icon(
        "............", "..CC....CC..", ".wCCCwwCCCc.", ".CCCCCCCCCc.", "..CCCkkCCc..", "..CCCCCCCc..",
        "..CCCkkCCc..", "..CCCCCCCc..", "..cccccccc..", "............",
    )
    val iTrinket = icon(
        "...k....k...", "....k..k....", ".....kk.....", "....wCCw....", "...wCCCCc...", "...CCwCCc...",
        "...CCCCCc...", "....cCCc....", ".....cc.....", "............",
    )
    val iPick = icon(
        "..wwwww.....", ".wCCCCCCw...", "CCc..k.cCC..", "Cc...k...cC.", ".....k......", ".....k......",
        ".....k......", ".....k......", ".....k......", ".....k......",
    )
    val iSickle = icon(
        "....wwww....", "..wCCCCCw...", ".wCc....cC..", ".Cc......C..", ".C.......c..", "..........k.",
        ".........k..", "........k...", ".......k....", "......k.....",
    )
    val iOre = icon(
        "............", ".....ww.....", "...wwCCw....", "..wCCCCCw...", "..CCwCCCCc..", ".wCCCCCCCc..",
        ".CCCCCwCCc..", ".cCCCCCCcc..", "..cccccc....", "............",
    )
    val iPlant = icon(
        "....wCw.....", "...wCCCw....", "....CCC.....", ".....k......", "..kk.k.kk...", "...kkkkk....",
        ".....k......", ".....k......", "....kkk.....", "............",
    )
    val iPart = icon(
        "............", "......ww....", ".....wCCc...", "....wCCCc...", "...wCCCCc...", "..wCCCCc....",
        "..CCCCc.....", ".cCCcc......", ".ccc........", "............",
    )
    val iGel = icon(
        "....kkkk....", ".....ww.....", ".....wC.....", "....wCCc....", "...wCCCCc...", "...CCwCCc...",
        "...CCCCCc...", "....cccc....", "............",
    )
    val iSigil = icon(
        ".....ww.....", "....wCCw....", "...wCkkCw...", "..wCk..kCc..", "...cCkkCc...", "....cCCc....",
        ".....cc.....", "............",
    )
    val iTome = icon(
        "............", "..kkkkkkkk..", ".kCCCCCCCCk.", ".kCwwCCCCck.", ".kCCCwwCCck.", ".kCCCCCCCck.",
        ".kCCwwwCCck.", ".kCCCCCCCck.", ".kcccccccck.", "..kkkkkkkk..", "............",
    )
    val iFood = icon(
        "....w..w....", ".....w..w...", "....w..w....", "............", ".wCCCCCCCCw.", ".kCCwCCCCCk.",
        "..kCCCCCCk..", "...kkkkkk...", "............",
    )
    val iFlask = icon(
        ".....kk.....", ".....kk.....", ".....ww.....", "....wCCw....", "...wCCCCc...", "..wCwCCCCc..",
        "..CCCCCCCc..", "..cCCCCCcc..", "...cccccc...", "............",
    )
    val iRelic = icon(
        ".....ww.....", "....wCCw....", "...wCwCCc...", "..wCCCCCCc..", "..CCCkkCCc..", "..cCCkkCcc..",
        "...cCCCCc...", "....cCCc....", ".....cc.....", "............",
    )
    val iGem = icon(
        "............", "...wwwwww...", "..wCwCCwCc..", ".wCCCCCCCCc.", "..cCCCCCCc..", "...cCCCCc...",
        "....cCCc....", ".....cc.....", "............",
    )
    val iBag = icon(
        "....kkkk....", "...k....k...", "..kwwwwwwk..", ".kCCwCCCCCk.", ".kCCCCCCCck.", ".kCCkkkkCck.",
        ".kCCCwwCCck.", ".kcCCCCCcck.", "..kkkkkkkk..", "............",
    )
    val iUnknown = icon(
        "...kkkkk....", "..kk...kk...", "..kk...kk...", "......kk....", ".....kk.....", ".....kk.....",
        "............", ".....kk.....", "............",
    )

    fun iconFor(d: ItemDef): Sprite = ItemArt.get(d.id) ?: sharedIcon(d)

    private fun sharedIcon(d: ItemDef): Sprite = when (d.slot) {
        Slot.WEAPON -> when (d.cls) {
            Cls.GUNSLINGER -> iBlaster
            Cls.VOIDMAGE -> iFocus
            else -> iBlade
        }
        Slot.HELMET -> iHelmet
        Slot.ARMOR -> iArmor
        Slot.TRINKET -> iTrinket
        Slot.RELIC -> iRelic
        Slot.PICK -> iPick
        Slot.SICKLE -> iSickle
        null -> when (d.type) {
            ItemType.CONSUMABLE -> when {
                d.use?.startsWith("tome:") == true -> iTome
                d.use == "bag" -> iBag
                d.use != null -> iSigil
                d.effect.isNotEmpty() && d.heal > 0 -> iFood
                d.effect.isNotEmpty() -> iFlask
                else -> iGel
            }
            ItemType.KEY -> iSigil
            else -> when {
                d.id == "amber" || d.id == "opal" || d.id == "void_pearl" || d.id == "star_fragment" -> iGem
                d.id.startsWith("trophy_") -> iRelic
                d.id.endsWith("_ore") || d.id == "prism_shard" -> iOre
                d.id == "moss_puff" || d.id == "spore_stalk" || d.id == "starbloom" -> iPlant
                else -> iPart
            }
        }
    }
}

/**
 * Code-drawn sprites are rendered once into small bitmaps (per palette) and then drawn as a single
 * scaled image, instead of hundreds of tiny rectangles every frame.
 */
object SpriteCache {
    private val cache = HashMap<String, androidx.compose.ui.graphics.ImageBitmap>()

    fun get(key: String, s: Sprite, pal: (Char) -> Color?): androidx.compose.ui.graphics.ImageBitmap {
        cache[key]?.let { return it }
        if (cache.size > 600) cache.clear()
        val img = androidx.compose.ui.graphics.ImageBitmap(s.w, s.h)
        val c = androidx.compose.ui.graphics.Canvas(img)
        val paint = androidx.compose.ui.graphics.Paint()
        for (i in s.xs.indices) {
            val col = pal(s.cs[i]) ?: continue
            paint.color = col
            val x = s.xs[i].toFloat()
            val y = s.ys[i].toFloat()
            c.drawRect(x, y, x + 1f, y + 1f, paint)
        }
        cache[key] = img
        return img
    }
}

/** Draws a cached sprite bitmap bottom-centred at (cx, bottom), [p] screen pixels per art pixel. */
fun DrawScope.drawPixels(
    img: androidx.compose.ui.graphics.ImageBitmap,
    cx: Float,
    bottom: Float,
    p: Float,
    flip: Boolean,
    sy: Float = 1f,
    alpha: Float = 1f,
    frames: Int = 1,
    index: Int = 0,
) {
    val fw = img.width / frames
    val fh = img.height
    val dw = (fw * p).toInt().coerceAtLeast(1)
    val dh = (fh * p * sy).toInt().coerceAtLeast(1)
    val left = kotlin.math.round(cx - dw / 2f).toInt()
    val top = kotlin.math.round(bottom - dh).toInt()
    val draw: DrawScope.() -> Unit = {
        drawImage(
            img,
            srcOffset = androidx.compose.ui.unit.IntOffset(fw * index.coerceIn(0, frames - 1), 0),
            srcSize = androidx.compose.ui.unit.IntSize(fw, fh),
            dstOffset = androidx.compose.ui.unit.IntOffset(left, top),
            dstSize = androidx.compose.ui.unit.IntSize(dw, dh),
            alpha = alpha,
            filterQuality = androidx.compose.ui.graphics.FilterQuality.None,
        )
    }
    if (flip) {
        val pivot = Offset(left + dw / 2f, bottom)
        withTransform({ scale(-1f, 1f, pivot) }) { draw() }
    } else draw()
}
