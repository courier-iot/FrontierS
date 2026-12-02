package com.courieriot.frontier.platform

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Optional hand-drawn art. Drop PNGs into app/src/main/assets/sprites/ and they replace the
 * code-drawn pixel art (see the README in that folder for names and frame layouts).
 */
object SpriteSheets {
    private val images = HashMap<String, ImageBitmap>()
    var loaded = false
        private set

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val names = runCatching { ctx.assets.list("sprites") }.getOrNull() ?: return
        for (n in names) {
            if (!n.endsWith(".png", ignoreCase = true)) continue
            runCatching {
                ctx.assets.open("sprites/$n").use { s ->
                    val opts = BitmapFactory.Options().apply { inScaled = false }
                    BitmapFactory.decodeStream(s, null, opts)?.let { images[n.substringBeforeLast('.')] = it.asImageBitmap() }
                }
            }
        }
    }

    fun get(name: String): ImageBitmap? = images[name]
    val count: Int get() = images.size
}
