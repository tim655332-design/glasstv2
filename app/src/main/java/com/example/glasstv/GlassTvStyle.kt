package com.example.glasstv

import android.animation.ValueAnimator
import android.graphics.*
import android.graphics.drawable.*
import android.view.KeyEvent
import android.view.View
import android.view.animation.LinearInterpolator

object GlassTvStyle {

    fun createGlassDrawable(
        fillColor: Int = Color.parseColor("#2AFFFFFF"),
        strokeColor: Int = Color.parseColor("#55FFFFFF"),
        strokeWidthDp: Int = 2,
        radiusDp: Float = 24f,
        density: Float = 2f
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = radiusDp * density
        setColor(fillColor)
        setStroke((strokeWidthDp * density).toInt(), strokeColor)
    }

    fun applyTvFocus(view: View, radiusDp: Int) =
        applyTvFocus(view, radiusDp = radiusDp.toFloat())

    fun applyTvFocus(
        view: View,
        normalFill: Int = Color.parseColor("#28FFFFFF"),
        focusedFill: Int = Color.parseColor("#4DFFFFFF"),
        glowColor: Int = Color.parseColor("#00F5D4"),
        radiusDp: Float = 22f,
        scaleUp: Float = 1.08f
    ) {
        val d = view.resources.displayMetrics.density
        val rPx = radiusDp * d
        view.isFocusable = true
        view.isFocusableInTouchMode = true

        val normalBg = createGlassDrawable(normalFill, Color.parseColor("#44FFFFFF"), 2, radiusDp, d)
        val focusFill = createGlassDrawable(focusedFill, Color.TRANSPARENT, 0, radiusDp, d)
        var angle = 0f
        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.4f * d }
        val rect = RectF(); val m = Matrix()
        val cols = intArrayOf(0x30FFFFFF, 0xF5FFFFFF.toInt(), glowColor, 0x30FFFFFF)

        val glintLayer = object : Drawable() {
            override fun draw(c: Canvas) {
                val b = bounds; if (b.isEmpty) return
                val half = glintPaint.strokeWidth / 2f
                rect.set(b.left + half, b.top + half, b.right - half, b.bottom - half)
                val sh = SweepGradient(rect.centerX(), rect.centerY(), cols, floatArrayOf(0f, 0.25f, 0.55f, 1f))
                m.setRotate(angle, rect.centerX(), rect.centerY()); sh.setLocalMatrix(m)
                glintPaint.shader = sh; c.drawRoundRect(rect, rPx, rPx, glintPaint)
            }
            override fun setAlpha(a: Int) { glintPaint.alpha = a }
            override fun setColorFilter(cf: ColorFilter?) { glintPaint.colorFilter = cf }
            @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
        }

        val anim = ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 2800L; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
            addUpdateListener { angle = it.animatedValue as Float; glintLayer.invalidateSelf() }
        }
        val focusBg = LayerDrawable(arrayOf(focusFill, glintLayer))
        view.background = normalBg

        view.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {}
            override fun onViewDetachedFromWindow(v: View) { anim.cancel() }
        })

        view.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                v.background = focusBg; if (!anim.isStarted) anim.start()
                v.animate().scaleX(scaleUp).scaleY(scaleUp).translationZ(16f * d).setDuration(220L).setInterpolator(GlassIcons.smoothCurve).start()
            } else {
                anim.cancel(); v.background = normalBg
                v.animate().scaleX(1f).scaleY(1f).translationZ(0f).setDuration(200L).setInterpolator(GlassIcons.smoothCurve).start()
            }
        }
        view.setOnKeyListener { v, code, e ->
            if (code in listOf(KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER) && e.action == KeyEvent.ACTION_DOWN) {
                v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80L).withEndAction {
                    v.animate().scaleX(if (v.isFocused) scaleUp else 1f).scaleY(if (v.isFocused) scaleUp else 1f).setDuration(140L).start()
                }.start()
            }
            false
        }
    }
}
