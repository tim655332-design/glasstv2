package com.example.glasstv

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class GlassWallpaperView(context: Context) : View(context) {

    enum class Style { SPHERES, AURORA, SPACE, SUNSET }

    var currentStyle: Style = Style.AURORA
        set(value) {
            field = value
            invalidate()
        }

    var baseBgColors: IntArray = intArrayOf(Color.parseColor("#0B1021"), Color.parseColor("#182848"))
    var accentColors: IntArray = intArrayOf(
        Color.parseColor("#6600F5D4"),
        Color.parseColor("#667B2CBF"),
        Color.parseColor("#663A86FF")
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var phase = 0f
    private val stars = Array(90) {
        floatArrayOf(Random.nextFloat(), Random.nextFloat(), 1.5f + Random.nextFloat() * 3f, Random.nextFloat() * 6.28f)
    }

    private val ticker = object : Runnable {
        override fun run() {
            phase += 0.015f
            invalidate()
            postDelayed(this, 32L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        post(ticker)
    }

    override fun onDetachedFromWindow() {
        removeCallbacks(ticker)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        when (currentStyle) {
            Style.SPHERES -> drawSpheres(canvas, w, h)
            Style.AURORA -> drawAurora(canvas, w, h)
            Style.SPACE -> drawSpace(canvas, w, h)
            Style.SUNSET -> drawSunset(canvas, w, h)
        }
    }

    private fun drawSpheres(canvas: Canvas, w: Float, h: Float) {
        paint.shader = LinearGradient(0f, 0f, w, h, baseBgColors[0], baseBgColors[1], Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        for (i in accentColors.indices) {
            val cx = w * (0.25f + 0.25f * i) + sin(phase + i * 2.1f) * (w * 0.14f)
            val cy = h * (0.35f + 0.15f * (i % 2)) + cos(phase * 0.8f + i * 1.7f) * (h * 0.16f)
            val radius = h * (0.38f + 0.05f * i)
            paint.shader = RadialGradient(cx, cy, radius, accentColors[i], Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, radius, paint)
        }
        paint.shader = null
    }

    private fun drawAurora(canvas: Canvas, w: Float, h: Float) {
        paint.shader = LinearGradient(0f, 0f, 0f, h, Color.parseColor("#050B14"), Color.parseColor("#0E1F38"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        val waveColors = intArrayOf(Color.parseColor("#5500FFA3"), Color.parseColor("#4400B8FF"), Color.parseColor("#449D4EDD"))
        for (i in waveColors.indices) {
            val cx = w * (0.2f + i * 0.3f) + sin(phase * 0.7f + i) * (w * 0.18f)
            val cy = h * 0.35f + cos(phase * 0.5f + i * 1.5f) * (h * 0.12f)
            val rx = w * 0.45f
            paint.shader = RadialGradient(cx, cy, rx, waveColors[i], Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.save()
            canvas.scale(1.4f, 0.65f, cx, cy)
            canvas.drawCircle(cx, cy, rx, paint)
            canvas.restore()
        }
        paint.shader = null
    }

    private fun drawSpace(canvas: Canvas, w: Float, h: Float) {
        paint.shader = LinearGradient(0f, 0f, w, h, Color.parseColor("#04030A"), Color.parseColor("#130926"), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint)

        val nx = w * 0.65f + sin(phase * 0.3f) * 60f
        val ny = h * 0.4f + cos(phase * 0.3f) * 40f
        paint.shader = RadialGradient(nx, ny, h * 0.5f, Color.parseColor("#445A189A"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(nx, ny, h * 0.5f, paint)
        paint.shader = null

        paint.color = Color.WHITE
        for (s in stars) {
            val alpha = (110 + 145 * sin(phase * 2.2f + s[3])).toInt().coerceIn(30, 255)
            paint.alpha = alpha
            canvas.drawCircle(s[0] * w, s[1] * h, s[2], paint)
        }
        paint.alpha = 255
    }

    private fun drawSunset(canvas: Canvas, w: Float, h: Float) {
        paint.shader = LinearGradient(
            0f, 0f, 0f, h,
            intArrayOf(Color.parseColor("#1A1423"), Color.parseColor("#6B2D5C"), Color.parseColor("#F46036")),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, w, h, paint)

        val sunY = h * 0.72f + sin(phase * 0.4f) * 18f
        paint.shader = RadialGradient(w * 0.5f, sunY, h * 0.35f, Color.parseColor("#88FFD166"), Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(w * 0.5f, sunY, h * 0.35f, paint)
        paint.shader = null
    }
}
