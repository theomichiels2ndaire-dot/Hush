package com.theo.remote

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Les images du widget « Liquide » : un widget ne sait ni flouter ni faire du verre,
 * alors on les dessine nous-mêmes une fois (fond flou par son, gouttes de verre une seule fois).
 */
internal object LiquidWidgetArt {
    private var dropClear: Bitmap? = null
    private var dropMilk: Bitmap? = null
    private var rimBmp: Bitmap? = null

    /** La pochette très floutée, en douceur (pas des gros pavés), un peu plus colorée, assombrie pour lire le texte. */
    fun background(art: Bitmap?): Bitmap {
        val w = 600; val h = 300
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (art == null) {
            c.drawColor(0xFF0E0E12.toInt())
        } else {
            // recadré au centre, réduit, flouté trois fois, puis agrandi en lissant : un flou très doux
            val side = minOf(art.width, art.height)
            val crop = Bitmap.createBitmap(art, (art.width - side) / 2, (art.height - side) / 2, side, side)
            val small = Bitmap.createScaledBitmap(crop, 40, 20, true)
            val blurred = boxBlur(boxBlur(boxBlur(small, 3), 3), 3)
            // un peu plus de couleur, comme à travers du verre
            val cm = android.graphics.ColorMatrix().apply { setSaturation(1.35f) }
            p.colorFilter = android.graphics.ColorMatrixColorFilter(cm)
            c.drawBitmap(blurred, null, RectF(-40f, -40f, w + 40f, h + 40f), p)
            p.colorFilter = null
            // voile sombre plus marqué en bas (là où sont les boutons et le texte)
            p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0x52000000, 0x8C000000.toInt()), null, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
            p.shader = null
        }
        return out
    }

    /** Le liseré du verre tout autour du widget (clair en haut, discret en bas). */
    fun rim(): Bitmap = rimBmp ?: run {
        val w = 600; val h = 300
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // reflet doux en haut
        p.shader = LinearGradient(0f, 0f, 0f, h * 0.45f, intArrayOf(0x22FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), 60f, 60f, p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3f
        p.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0x66FFFFFF, 0x14FFFFFF, 0x30FFFFFF), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        c.drawRoundRect(RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f), 58f, 58f, p)
        out.also { rimBmp = it }
    }

    /** Une goutte de verre bombée : reflet en croissant en haut, liseré lumineux, ombre douce dessous. */
    fun drop(milky: Boolean): Bitmap = (if (milky) dropMilk else dropClear) ?: run {
        val s = 192
        val out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = s / 2f - 6f
        val cx = s / 2f; val cy = s / 2f
        // ombre douce sous la goutte
        p.shader = RadialGradient(cx, cy + 6f, r + 6f, intArrayOf(0x40000000, 0x00000000), floatArrayOf(0.8f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy + 6f, r + 6f, p)
        // le corps : verre transparent légèrement blanc, ou « lait » pour le bouton lecture
        p.shader = if (milky)
            RadialGradient(cx - r * 0.3f, cy - r * 0.4f, r * 1.6f, intArrayOf(0xFFFFFFFF.toInt(), 0xF2F1F1F5.toInt(), 0xE6D9D9E2.toInt()), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
        else
            RadialGradient(cx - r * 0.3f, cy - r * 0.4f, r * 1.5f, intArrayOf(0x4DFFFFFF, 0x1FFFFFFF, 0x2EFFFFFF), floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        // reflet en croissant en haut à gauche
        p.shader = LinearGradient(0f, cy - r, 0f, cy - r * 0.2f, intArrayOf(if (milky) 0xCCFFFFFF.toInt() else 0x80FFFFFF.toInt(), 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawOval(RectF(cx - r * 0.62f, cy - r * 0.9f, cx + r * 0.42f, cy - r * 0.18f), p)
        // lumière qui remonte du bas (le verre est bombé)
        p.shader = RadialGradient(cx, cy + r * 0.9f, r * 0.8f, intArrayOf(if (milky) 0x00FFFFFF else 0x33FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, p)
        // liseré : brillant en haut, plus doux en bas
        p.style = Paint.Style.STROKE
        p.strokeWidth = 3.5f
        p.shader = LinearGradient(0f, cy - r, 0f, cy + r, intArrayOf(0xE6FFFFFF.toInt(), 0x26FFFFFF, 0x80FFFFFF.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r - 1.5f, p)
        out.also { if (milky) dropMilk = it else dropClear = it }
    }

    /** Flou en boîte (horizontal puis vertical), bords recopiés. */
    private fun boxBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        fun pass(input: IntArray, output: IntArray, horizontal: Boolean) {
            val n = if (horizontal) w else h
            val lines = if (horizontal) h else w
            for (line in 0 until lines) {
                for (i in 0 until n) {
                    var a = 0; var r = 0; var g = 0; var b = 0; var cnt = 0
                    for (k in -radius..radius) {
                        val j = (i + k).coerceIn(0, n - 1)
                        val c = if (horizontal) input[line * w + j] else input[j * w + line]
                        a += c ushr 24; r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; cnt++
                    }
                    val v = ((a / cnt) shl 24) or ((r / cnt) shl 16) or ((g / cnt) shl 8) or (b / cnt)
                    if (horizontal) output[line * w + i] = v else output[i * w + line] = v
                }
            }
        }
        pass(px, tmp, true)
        pass(tmp, px, false)
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}
