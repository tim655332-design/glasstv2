package com.example.glasstv

import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.cos
import kotlin.math.sin

class GlassWallpaperView(ctx: Context) : View(ctx) {

    var mode = 0
        set(value) { field = ((value % 8) + 8) % 8; invalidate() }

    private var t = 0f
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val palettes = arrayOf(
        intArrayOf(Color.parseColor("#041E22"), Color.parseColor("#0D4F4B"), Color.parseColor("#10B981")),
        intArrayOf(Color.parseColor("#0F172A"), Color.parseColor("#1E3A8A"), Color.parseColor("#38BDF8")),
        intArrayOf(Color.parseColor("#050510"), Color.parseColor("#1E1B4B"), Color.parseColor("#818CF8")),
        intArrayOf(Color.parseColor("#1F091D"), Color.parseColor("#7C2D12"), Color.parseColor("#FB923C")),
        intArrayOf(Color.parseColor("#021627"), Color.parseColor("#0369A1"), Color.parseColor("#22D3EE")),
        intArrayOf(Color.parseColor("#160726"), Color.parseColor("#6B21A8"), Color.parseColor("#F43F5E")),
        intArrayOf(Color.parseColor("#061E14"), Color.parseColor("#14532D"), Color.parseColor("#4ADE80")),
        intArrayOf(Color.parseColor("#090D16"), Color.parseColor("#1E293B"), Color.parseColor("#E2E8F0"))
    )

    companion object {
        fun names(isRu: Boolean): List<String> = if (isRu)
            listOf("Северное сияние", "Жидкие сферы", "Глубокий космос", "Закат", "Океан", "Кибер-неон", "Изумрудный туман", "Звёздный дождь")
        else
            listOf("Aurora", "Liquid Spheres", "Deep Space", "Sunset", "Ocean", "Cyber Neon", "Emerald Mist", "Starfall")
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val pal = palettes[mode]
        p.shader = LinearGradient(0f, 0f, w, h, pal[0], pal[1], Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w, h, p)

        for (i in 0 until 3) {
            val ph = t + i * 2.1f
            val cx = w * (0.25f + i * 0.25f + 0.14f * sin(ph))
            val cy = h * (0.35f + 0.22f * cos(ph * 0.8f))
            val r = w * (0.32f + 0.06f * sin(ph * 1.3f))
            p.shader = RadialGradient(cx, cy, r, Color.argb(115, Color.red(pal[2]), Color.green(pal[2]), Color.blue(pal[2])), Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, r, p)
        }
        p.shader = null

        if (mode == 2 || mode == 7) {
            p.color = Color.argb(170, 255, 255, 255)
            for (s in 0 until 32) {
                val sx = ((s * 197 + (if (mode == 7) t * 45f else 0f)) % w)
                val sy = ((s * 113 + (if (mode == 7) t * 140f else 0f)) % h)
                c.drawCircle(sx, sy, if (s % 4 == 0) 2.6f else 1.5f, p)
            }
        }
        t += 0.014f
        postInvalidateDelayed(33L)
    }
}
