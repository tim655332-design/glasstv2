package com.example.glasstv

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GlassWallpaperView(ctx: Context) : View(ctx) {

    var mode = 0
        set(value) { field = if (value == 16) 16 else ((value % 16) + 16) % 16; invalidate() }

    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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

    companion object {
        fun rollSecret(): Boolean = Random.nextInt(100) < 5
        fun names(ru: Boolean): List<String> = if (ru) listOf(
            "Северное сияние", "Жидкие сферы", "Глубокий космос", "Закат",
            "Океан", "Кибер-неон", "Изумрудный туман", "Звёздный дождь",
            "Лазурный риф", "Рассвет", "Скандинавский фьорд", "Лавовый поток",
            "Млечный Путь", "Арктический лёд", "Сакура", "Полночный шёлк", "Остров Св. Елены [RARE]"
        ) else listOf(
            "Aurora", "Liquid Spheres", "Deep Space", "Sunset",
            "Ocean", "Cyber Neon", "Emerald Mist", "Starfall",
            "Azure Reef", "Golden Dawn", "Nordic Fjord", "Lava Flow",
            "Milky Way", "Arctic Ice", "Sakura", "Midnight Silk", "St. Helena [RARE]"
        )
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        if (mode == 16 && secretBmp != null) {
            val bmp = secretBmp!!
            val zoom = 1.04f + 0.03f * sin(t * 0.5f)
            val sc = maxOf(w / bmp.width, h / bmp.height) * zoom
            val dw = bmp.width * sc; val dh = bmp.height * sc
            val dx = (w - dw) / 2f + w * 0.012f * cos(t * 0.4f)
            val dy = (h - dh) / 2f + h * 0.01f * sin(t * 0.35f)
            c.drawBitmap(bmp, null, RectF(dx, dy, dx + dw, dy + dh), p)
            p.shader = LinearGradient(0f, 0f, 0f, h, 0x55000000, 0x77000000, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, w, h, p); p.shader = null
            t += 0.012f; postInvalidateDelayed(16L); return
        }
        val pal = palettes[mode.coerceIn(0, 15)]
        p.shader = LinearGradient(0f, 0f, w, h, pal[0], pal[1], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)
        for (i in 0 until 4) {
            val ph = t + i * 1.65f
            val cx = w * (0.2f + i * 0.2f + 0.14f * sin(ph))
            val cy = h * (0.32f + 0.24f * cos(ph * 0.78f))
            val r = w * (0.3f + 0.06f * sin(ph * 1.2f))
            p.shader = RadialGradient(cx, cy, r, Color.argb(115, Color.red(pal[2]), Color.green(pal[2]), Color.blue(pal[2])), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
        }
        p.shader = null
        if (mode in listOf(2, 7, 12, 14)) {
            p.color = Color.argb(175, 255, 255, 255)
            val fall = (mode == 7 || mode == 14)
            for (s in 0 until 36) {
                val sx = ((s * 197 + (if (fall) t * 42f else 0f)) % w)
                val sy = ((s * 113 + (if (fall) t * 125f else 0f)) % h)
                c.drawCircle(sx, sy, if (s % 4 == 0) 2.8f else 1.5f, p)
            }
        }
        t += 0.013f; postInvalidateDelayed(16L)
    }
}
