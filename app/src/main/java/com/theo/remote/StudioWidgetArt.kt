package com.theo.remote

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Le widget « Studio » (façon Apple Music) : un fond uni aux couleurs de la pochette, en dégradé profond,
 * avec la pochette nette posée dessus et son ombre douce. Un widget ne sait pas faire d'ombre ni de dégradé
 * fin, alors on dessine ce fond (pochette comprise) en une image, à la taille exacte du widget.
 */
internal object StudioWidgetArt {
    /** Les mesures communes au dessin et à la mise en page du widget (en dp). */
    const val PAD = 16f
    const val GAP = 14f
    const val RADIUS = 26f
    fun tall(hDp: Float) = hDp >= 150f
    /** Taille de la pochette selon la hauteur du widget. */
    fun cover(hDp: Float) = if (tall(hDp)) (hDp - 2 * PAD - 64f).coerceIn(64f, 100f) else hDp - 2 * PAD

    /** Les deux couleurs du fond, tirées de la pochette (sombres pour que le blanc ressorte). */
    fun colors(art: Bitmap?): Pair<Int, Int> {
        art ?: return 0xFF2A2A30.toInt() to 0xFF111114.toInt()
        return runCatching {
            val tiny = Bitmap.createScaledBitmap(art, 8, 8, true)
            var r = 0f; var g = 0f; var b = 0f; var wsum = 0f
            val hsv = FloatArray(3)
            for (x in 0 until 8) for (y in 0 until 8) {
                val c = tiny.getPixel(x, y)
                android.graphics.Color.colorToHSV(c, hsv)
                // les couleurs vives comptent plus que les gris
                val w = 0.25f + hsv[1] * hsv[2]
                r += android.graphics.Color.red(c) * w; g += android.graphics.Color.green(c) * w; b += android.graphics.Color.blue(c) * w; wsum += w
            }
            android.graphics.Color.colorToHSV(android.graphics.Color.rgb((r / wsum).toInt(), (g / wsum).toInt(), (b / wsum).toInt()), hsv)
            val sat = hsv[1].coerceAtMost(0.6f)
            val top = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], sat, 0.36f))
            val bottom = android.graphics.Color.HSVToColor(floatArrayOf(hsv[0], (sat * 1.1f).coerceAtMost(0.65f), 0.15f))
            top to bottom
        }.getOrDefault(0xFF2A2A30.toInt() to 0xFF111114.toInt())
    }

    /**
     * Le fond du widget à sa taille réelle : dégradé, lueur derrière la pochette, grain fin (évite les bandes),
     * reflet clair en haut, puis la pochette arrondie avec son ombre.
     */
    fun render(art: Bitmap?, wDp: Float, hDp: Float, density: Float): Bitmap {
        // assez net, sans dépasser la taille qu'Android accepte pour un widget
        val scale = minOf(density, kotlin.math.sqrt(650_000f / 4f / (wDp * hDp)).coerceAtLeast(1f))
        val w = (wDp * scale).toInt().coerceAtLeast(1)
        val h = (hDp * scale).toInt().coerceAtLeast(1)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val (top, bottom) = colors(art)
        p.shader = LinearGradient(0f, 0f, w * 0.35f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)

        val pad = PAD * scale
        val cs = cover(hDp) * scale
        val ccx = pad + cs / 2f; val ccy = pad + cs / 2f
        // une lueur de la couleur de la pochette derrière elle
        val glow = brighten(top)
        p.shader = RadialGradient(ccx, ccy, w * 0.55f, intArrayOf(withAlpha(glow, 0x55), withAlpha(glow, 0x00)), null, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        // reflet très léger en haut
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.5f, 0x14FFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null
        grain(out)

        // la pochette, arrondie, avec une ombre douce dessous
        val rect = RectF(pad, pad, pad + cs, pad + cs)
        val cr = 12f * scale
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF000000.toInt()
            setShadowLayer(16f * scale, 0f, 6f * scale, 0x73000000)
        }
        c.drawRoundRect(rect, cr, cr, shadow)
        if (art != null) {
            val side = minOf(art.width, art.height).toFloat()
            val m = Matrix().apply {
                val k = cs / side
                setScale(k, k)
                postTranslate(pad - (art.width - side) / 2f * k, pad - (art.height - side) / 2f * k)
            }
            val ps = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
            }
            c.drawRoundRect(rect, cr, cr, ps)
        } else {
            p.color = 0xFF2C2C32.toInt()
            c.drawRoundRect(rect, cr, cr, p)
        }
        // fin liseré clair sur la pochette, comme une photo posée
        p.style = Paint.Style.STROKE
        p.strokeWidth = maxOf(1f, scale * 0.6f)
        p.color = 0x24FFFFFF
        c.drawRoundRect(rect, cr, cr, p)
        return out
    }

    fun brighten(c: Int): Int {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(c, hsv)
        hsv[2] = 0.9f
        hsv[1] = (hsv[1] * 1.1f).coerceAtMost(0.75f)
        return android.graphics.Color.HSVToColor(hsv)
    }

    private fun withAlpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)

    /** Un grain très fin, à peine visible : il évite les bandes dans les dégradés et donne un rendu « print ». */
    private fun grain(b: Bitmap) {
        val w = b.width; val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val rnd = java.util.Random(7)
        for (i in px.indices) {
            val n = rnd.nextInt(9) - 4
            val c = px[i]
            val r = ((c shr 16) and 0xFF) + n
            val g = ((c shr 8) and 0xFF) + n
            val bl = (c and 0xFF) + n
            px[i] = (c and 0xFF000000.toInt()) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or bl.coerceIn(0, 255)
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }
}
