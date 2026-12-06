package com.example.glasstv

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View

object GlassTvStyle {

    fun createGlassDrawable(
        fillColor: Int = Color.parseColor("#2AFFFFFF"),
        strokeColor: Int = Color.parseColor("#55FFFFFF"),
        strokeWidthDp: Int = 2,
        radiusDp: Float = 24f,
        density: Float = 2f
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusDp * density
            setColor(fillColor)
            setStroke((strokeWidthDp * density).toInt(), strokeColor)
        }
    }

    fun applyTvFocus(
        view: View,
        normalFill: Int = Color.parseColor("#28FFFFFF"),
        focusedFill: Int = Color.parseColor("#4DFFFFFF"),
        glowColor: Int = Color.parseColor("#00F5D4"),
        radiusDp: Float = 22f,
        scaleUp: Float = 1.08f
    ) {
        val d = view.resources.displayMetrics.density
        view.isFocusable = true
        view.isFocusableInTouchMode = true
        view.background = createGlassDrawable(normalFill, Color.parseColor("#44FFFFFF"), 2, radiusDp, d)

        view.setOnFocusChangeListener { v, hasFocus ->
            if (hasFocus) {
                v.background = createGlassDrawable(focusedFill, glowColor, 4, radiusDp, d)
                v.animate()
                    .scaleX(scaleUp)
                    .scaleY(scaleUp)
                    .translationZ(16f * d)
                    .setDuration(160L)
                    .start()
            } else {
                v.background = createGlassDrawable(normalFill, Color.parseColor("#44FFFFFF"), 2, radiusDp, d)
                v.animate()
                    .scaleX(1.0f)
                    .scaleY(1.0f)
                    .translationZ(0f)
                    .setDuration(160L)
                    .start()
            }
        }
    }
}
