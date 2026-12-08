package com.example.glasstv

import android.content.Context
import android.graphics.*
import android.view.View
import java.util.*
import kotlin.math.*
import kotlin.random.Random

class GlassWallpaperView(ctx: Context) : View(ctx) {

    var mode = 0
        set(value) { field = if (value == 16) 16 else ((value % 16) + 16) % 16; invalidate() }

    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path = Path()
    private val seeds = FloatArray(140) { Random.nextFloat() }
    private val secretBmp: Bitmap? by lazy {
        runCatching {
            val id = resources.getIdentifier("secret_wp", "drawable", context.packageName)
            if (id != 0) BitmapFactory.decodeResource(resources, id) else null
        }.getOrNull()
    }
    private val palettes = arrayOf(
        intArrayOf(0xFF041E22.toInt(), 0xFF0D4F4B.toInt(), 0xFF10B981.toInt()),
        intArrayOf(0xFF0F172A.toInt(), 0xFF1E3A8A.toInt(), 0xFF38BDF8.toInt()),
        intArrayOf(0xFF050510.toInt(), 0xFF1E1B4B.toInt(), 0xFF818CF8.toInt()),
        intArrayOf(0xFF1F091D.toInt(), 0xFF7C2D12.toInt(), 0xFFFB923C.toInt()),
        intArrayOf(0xFF021627.toInt(), 0xFF0369A1.toInt(), 0xFF22D3EE.toInt()),
        intArrayOf(0xFF160726.toInt(), 0xFF6B21A8.toInt(), 0xFFF43F5E.toInt()),
        intArrayOf(0xFF061E14.toInt(), 0xFF14532D.toInt(), 0xFF4ADE80.toInt()),
        intArrayOf(0xFF090D16.toInt(), 0xFF1E293B.toInt(), 0xFFE2E8F0.toInt()),
        intArrayOf(0xFF032030.toInt(), 0xFF006494.toInt(), 0xFF00A6FB.toInt()),
        intArrayOf(0xFF2B120A.toInt(), 0xFF9A3412.toInt(), 0xFFFBBF24.toInt()),
        intArrayOf(0xFF0B132B.toInt(), 0xFF1C2541.toInt(), 0xFF5BC0BE.toInt()),
        intArrayOf(0xFF1A0505.toInt(), 0xFF7F1D1D.toInt(), 0xFFEF4444.toInt()),
        intArrayOf(0xFF07031A.toInt(), 0xFF311042.toInt(), 0xFFC084FC.toInt()),
        intArrayOf(0xFF082026.toInt(), 0xFF155E75.toInt(), 0xFFA5F3FC.toInt()),
        intArrayOf(0xFF230C1E.toInt(), 0xFF831843.toInt(), 0xFFF472B6.toInt()),
        intArrayOf(0xFF02040A.toInt(), 0xFF0F172A.toInt(), 0xFF3B82F6.toInt())
    )
    private val nyPalettes = arrayOf(
        intArrayOf(0xFF031712.toInt(), 0xFF0A2E24.toInt(), 0xFFFFD166.toInt(), 0xFF10B981.toInt()),
        intArrayOf(0xFF070E26.toInt(), 0xFF1E3A8A.toInt(), 0xFFFBBF24.toInt(), 0xFF38BDF8.toInt()),
        intArrayOf(0xFF24060D.toInt(), 0xFF6B0F1A.toInt(), 0xFFFFD166.toInt(), 0xFFF43F5E.toInt()),
        intArrayOf(0xFF051E26.toInt(), 0xFF0E4D64.toInt(), 0xFFE0F2FE.toInt(), 0xFF22D3EE.toInt()),
        intArrayOf(0xFF1C0812.toInt(), 0xFF4A1026.toInt(), 0xFFFDE047.toInt(), 0xFFEF4444.toInt())
    )

    companion object {
        var forceNewYear = false
        fun isNewYear(): Boolean {
            if (forceNewYear) return true
            val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Yekaterinburg"))
            val m = c.get(Calendar.MONTH); val d = c.get(Calendar.DAY_OF_MONTH)
            return (m == Calendar.DECEMBER && d == 31) || (m == Calendar.JANUARY && d in 1..10)
        }
        fun rollSecret(): Boolean = Random.nextInt(100) < 5
        fun names(ru: Boolean): List<String> = if (ru) listOf(
            "Северное сияние", "Жидкие сферы", "Глубокий космос", "Закат", "Океан", "Кибер-неон", "Изумрудный туман", "Звёздный дождь",
            "Лазурный риф", "Рассвет", "Скандинавский фьорд", "Лавовый поток", "Млечный Путь", "Арктический лёд", "Сакура", "Полночный шёлк", "Остров Св. Елены [RARE]"
        ) else listOf(
            "Aurora", "Liquid Spheres", "Deep Space", "Sunset", "Ocean", "Cyber Neon", "Emerald Mist", "Starfall",
            "Azure Reef", "Golden Dawn", "Nordic Fjord", "Lava Flow", "Milky Way", "Arctic Ice", "Sakura", "Midnight Silk", "St. Helena [RARE]"
        )
    }
    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f || h <= 0f) return
        val ny = isNewYear()
        if (!ny && mode == 16 && secretBmp != null) {
            val bmp = secretBmp!!; val sc = maxOf(w / bmp.width, h / bmp.height) * (1.04f + 0.03f * sin(t * 0.5f))
            val dw = bmp.width * sc; val dh = bmp.height * sc
            c.drawBitmap(bmp, null, RectF((w - dw) / 2f + w * 0.012f * cos(t * 0.4f), (h - dh) / 2f + h * 0.01f * sin(t * 0.35f), (w + dw) / 2f, (h + dh) / 2f), p)
            p.shader = LinearGradient(0f, 0f, 0f, h, 0x55000000, 0x77000000, Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, p); p.shader = null
            t += 0.012f; postInvalidateDelayed(16L); return
        }
        val dayShift = Calendar.getInstance(TimeZone.getTimeZone("Asia/Yekaterinburg")).get(Calendar.DAY_OF_YEAR)
        val nyIdx = (dayShift + mode) % 5
        val pal = if (ny) nyPalettes[nyIdx] else palettes[mode.coerceIn(0, 15)]
        p.shader = LinearGradient(0f, 0f, w, h, pal[0], pal[1], Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, p)
        for (i in 0 until 4) {
            val ph = t + i * 1.65f; val cx = w * (0.2f + i * 0.2f + 0.14f * sin(ph)); val cy = h * (0.32f + 0.24f * cos(ph * 0.78f)); val r = w * (0.3f + 0.06f * sin(ph * 1.2f))
            val col = if (ny && i % 2 == 1) pal[3] else pal[2]
            p.shader = RadialGradient(cx, cy, r, Color.argb(115, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
        }
        p.shader = null
        if (ny) {
            drawNewYearArt(c, w, h, nyIdx)
            GlassNewYearShow.drawSantaSleigh(c, w, h, t, p)
            for (s in 0 until 45) {
                val r1 = seeds[s * 3]; val r2 = seeds[s * 3 + 1]; val spd = 0.5f + seeds[s * 3 + 2]
                val sx = ((r1 * w + sin(t * spd + s) * 35f) % w + w) % w; val sy = (r2 * h + t * 75f * spd) % h
                p.color = Color.argb((145 + r2 * 100).toInt(), 245, 250, 255); c.drawCircle(sx, sy, 1.8f + r1 * 3.2f, p)
            }
        } else if (mode in listOf(2, 7, 12, 14)) {
            for (s in 0 until 38) {
                val r1 = seeds[s * 3]; val r2 = seeds[s * 3 + 1]; val spd = 0.5f + seeds[s * 3 + 2] * 1.1f
                if (mode == 14) {
                    val sx = ((r1 * w + sin(t * spd + s) * 48f + t * 28f * spd) % w + w) % w; val sy = (r2 * h + t * 95f * spd) % h
                    p.color = Color.argb((140 + r2 * 100).toInt(), 255, 192, 224); c.save(); c.translate(sx, sy); c.rotate((t * 45f * spd + s * 25f) % 360f); c.drawOval(-5f, -2.5f, 5f, 2.5f, p); c.restore()
                } else if (mode == 7) {
                    val sx = (r1 * w + t * 140f * spd) % w; val sy = (r2 * h + t * 190f * spd) % h
                    p.strokeWidth = 1.6f + r1 * 1.4f; p.color = Color.argb((130 + r2 * 115).toInt(), 225, 240, 255); c.drawLine(sx, sy, sx - 18f * spd, sy - 24f * spd, p)
                } else {
                    val tw = 0.45f + 0.55f * sin(t * 2.2f * spd + s * 1.7f)
                    p.color = Color.argb((80 + 165 * tw).toInt(), 255, 255, 255); c.drawCircle(r1 * w, r2 * h, 1.2f + r1 * 2.1f, p)
                }
            }
        }
        t += 0.013f; postInvalidateDelayed(16L)
    }

    private fun drawNewYearArt(c: Canvas, w: Float, h: Float, idx: Int) {
        when (idx) {
            0 -> {
                p.color = 0xCC02100B.toInt()
                for (i in 0..9) {
                    val tx = w * (i + 0.5f) / 10f; val th = h * (0.22f + (i % 3) * 0.07f); val tw = w * 0.085f
                    path.reset(); path.moveTo(tx, h - th); path.lineTo(tx - tw, h); path.lineTo(tx + tw, h); path.close(); c.drawPath(path, p)
                }
                p.color = 0xEEFFD166.toInt(); val pulse = 1f + 0.18f * sin(t * 2.5f)
                c.drawCircle(w * 0.5f, h * 0.22f, 9f * pulse, p)
                p.strokeWidth = 2.5f; c.drawLine(w * 0.5f - 26f * pulse, h * 0.22f, w * 0.5f + 26f * pulse, h * 0.22f, p)
                c.drawLine(w * 0.5f, h * 0.22f - 26f * pulse, w * 0.5f, h * 0.22f + 26f * pulse, p)
            }
            1 -> {
                for (f in 0..2) {
                    val phase = (t * 0.55f + f * 0.33f) % 1f; val fx = w * (0.22f + f * 0.28f); val fy = h * (0.25f + (f % 2) * 0.12f)
                    val col = if (f == 0) 0xFFFFD166.toInt() else if (f == 1) 0xFF38BDF8.toInt() else 0xFFF43F5E.toInt()
                    p.color = Color.argb(((1f - phase) * 230).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                    for (r in 0 until 16) { val a = r * PI.toFloat() / 8f; val dist = phase * w * 0.14f; c.drawCircle(fx + cos(a) * dist, fy + sin(a) * dist, 3.5f, p) }
                }
            }
            2 -> {
                p.color = 0xAAFFE4E6.toInt()
                for (i in 0..18) {
                    val a = i * 0.45f + t * 0.2f; val rad = w * (0.06f + (i % 6) * 0.045f)
                    c.drawCircle(w * 0.5f + cos(a) * rad, h * 0.48f + sin(a) * rad * 0.65f, 3f + (i % 4) * 2f, p)
                }
            }
            3 -> {
                p.color = 0xBB031218.toInt(); path.reset(); path.moveTo(0f, h)
                for (i in 0..6) { path.lineTo(w * i / 6f, h * (if (i % 2 == 1) 0.58f else 0.78f)) }
                path.lineTo(w, h); path.close(); c.drawPath(path, p)
            }
            else -> {
                val tx = w * 0.78f; p.color = 0xCC120408.toInt()
                c.drawRect(tx - w * 0.035f, h * 0.36f, tx + w * 0.035f, h, p)
                path.reset(); path.moveTo(tx, h * 0.18f); path.lineTo(tx - w * 0.042f, h * 0.36f); path.lineTo(tx + w * 0.042f, h * 0.36f); path.close(); c.drawPath(path, p)
                p.color = 0xEEEF4444.toInt(); c.drawCircle(tx, h * 0.155f, 7f, p)
                p.color = 0xEEFFD166.toInt(); c.drawCircle(tx, h * 0.48f, w * 0.023f, p)
            }
        }
    }
}
