package com.example.fannytrainer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PointF
import kotlin.math.abs

data class Target(val x: Float, val y: Float, val redPx: Int)

object Vision {
    private fun lum(c: Int): Float =
        0.299f * ((c shr 16) and 0xFF) + 0.587f * ((c shr 8) and 0xFF) + 0.114f * (c and 0xFF)

    /** Mean brightness around a HUD point. A skill on cooldown is greyed out, so this drops. */
    fun brightness(b: Bitmap, p: PointF): Float {
        val r = (Config.PATCH_RADIUS * b.height).toInt().coerceAtLeast(2)
        val cx = (p.x * b.width).toInt()
        val cy = (p.y * b.height).toInt()
        var sum = 0f
        var n = 0
        for (y in (cy - r).coerceAtLeast(0) until (cy + r).coerceAtMost(b.height)) {
            for (x in (cx - r).coerceAtLeast(0) until (cx + r).coerceAtMost(b.width)) {
                sum += lum(b.getPixel(x, y)); n++
            }
        }
        return if (n == 0) 0f else sum / n
    }

    /** Taken at start-up, assuming every skill is ready then. */
    fun baseline(b: Bitmap): Map<Btn, Float> =
        listOf(Btn.SKILL1, Btn.SKILL2, Btn.ULT).associateWith { brightness(b, Config.point(it)) }

    /** Centroid of red HP-bar pixels in the play area (enemy/dummy bars are red). */
    fun findEnemy(b: Bitmap): Target? {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val z = Config.scanZone
        var sx = 0L
        var sy = 0L
        var n = 0
        for (y in (z.top * h).toInt() until (z.bottom * h).toInt()) {
            for (x in (z.left * w).toInt() until (z.right * w).toInt()) {
                val c = px[y * w + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val bl = c and 0xFF
                if (r > 190 && g < 70 && bl < 70) { sx += x; sy += y; n++ }
            }
        }
        if (n < Config.MIN_RED_PIXELS) return null
        return Target(sx.toFloat() / n / w, sy.toFloat() / n / h + Config.BODY_BELOW_BAR, n)
    }

    private fun close(c: Int, ref: Int): Boolean =
        abs(((c shr 16) and 0xFF) - ((ref shr 16) and 0xFF)) +
            abs(((c shr 8) and 0xFF) - ((ref shr 8) and 0xFF)) +
            abs((c and 0xFF) - (ref and 0xFF)) < Config.ENERGY_TOLERANCE

    /** Fraction (0..1) of the energy bar that is filled. Returns 1 while useEnergy is off. */
    fun energy(b: Bitmap): Float {
        if (!Config.useEnergy) return 1f
        val rc = Config.energyRegion
        val x0 = (rc.left * b.width).toInt()
        val x1 = (rc.right * b.width).toInt()
        val y0 = (rc.top * b.height).toInt()
        val y1 = (rc.bottom * b.height).toInt()
        val total = x1 - x0
        if (total <= 0) return 0f
        var cols = 0
        for (x in x0 until x1) {
            for (y in y0 until y1) {
                if (close(b.getPixel(x, y), Config.energyColor)) { cols++; break }
            }
        }
        return cols.toFloat() / total
    }

    /** Draws everything the bot looks at, so you can calibrate Config by eye. */
    fun annotate(src: Bitmap): Bitmap {
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val c = Canvas(out)
        val p = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 2f; isAntiAlias = true }
        fun ring(pt: PointF, color: Int, rFrac: Float) {
            p.color = color
            c.drawCircle(pt.x * out.width, pt.y * out.height, rFrac * out.height, p)
        }
        ring(Config.joystick, Color.CYAN, Config.JOYSTICK_RADIUS)
        for (b in Btn.values()) ring(Config.point(b), Color.GREEN, 0.05f)
        ring(Config.hero, Color.BLUE, 0.04f)
        p.color = Color.GRAY
        val z = Config.scanZone
        c.drawRect(z.left * out.width, z.top * out.height, z.right * out.width, z.bottom * out.height, p)
        if (Config.useEnergy) {
            p.color = Color.YELLOW
            val e = Config.energyRegion
            c.drawRect(e.left * out.width, e.top * out.height, e.right * out.width, e.bottom * out.height, p)
        }
        findEnemy(out)?.let { ring(PointF(it.x, it.y), Color.RED, 0.05f) }
        return out
    }
}
