package com.example.glasstv

import android.content.Context
import android.graphics.*
import android.view.View
import android.view.animation.PathInterpolator

object GlassIcons {

    val smoothCurve = PathInterpolator(0.22f, 1f, 0.36f, 1f)

    enum class Type {
        GEAR, WALLPAPER, THEME, NIGHT_AUTO, WIFI, BLUETOOTH, RAM, APK, SOUND, SLEEP, LANG, PLUS, WEATHER, APPS
    }

    fun create(ctx: Context, type: Type, sizeDp: Float = 24f, dim: Boolean = false): View {
        val px = (sizeDp * ctx.resources.displayMetrics.density).toInt()
        return object : View(ctx) {
            private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f * ctx.resources.displayMetrics.density
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
                color = if (dim) Color.parseColor("#99CBD5E1") else Color.parseColor("#F2FFFFFF")
            }

            override fun onDraw(c: Canvas) {
                val w = width.toFloat()
                val h = height.toFloat()
                val cx = w / 2f
                val cy = h / 2f
                val r = w * 0.32f
                when (type) {
                                        Type.GEAR -> {
                        c.drawCircle(cx, cy, r * 0.42f, p)
                        c.drawCircle(cx, cy, r * 0.82f, p)
                        for (i in 0 until 6) {
                            val a = Math.toRadians(i * 60.0)
                            c.drawLine(
                                (cx + Math.cos(a) * r * 0.82f).toFloat(), (cy + Math.sin(a) * r * 0.82f).toFloat(),
                                (cx + Math.cos(a) * r * 1.08f).toFloat(), (cy + Math.sin(a) * r * 1.08f).toFloat(), p
                            )
                        }
                    }
                    Type.WALLPAPER -> {
                        c.drawRoundRect(w * 0.16f, h * 0.22f, w * 0.84f, h * 0.78f, r * 0.3f, r * 0.3f, p)
                        c.drawCircle(w * 0.35f, h * 0.38f, r * 0.18f, p)
                        val path = Path().apply { moveTo(w * 0.2f, h * 0.72f); lineTo(w * 0.46f, h * 0.48f); lineTo(w * 0.64f, h * 0.64f); lineTo(w * 0.74f, h * 0.54f); lineTo(w * 0.82f, h * 0.72f) }
                        c.drawPath(path, p)
                    }
                    Type.THEME -> { c.drawCircle(cx, cy, r, p); c.drawArc(cx - r, cy - r, cx + r, cy + r, -90f, 180f, true, p) }
                    Type.NIGHT_AUTO -> { c.drawArc(cx - r, cy - r, cx + r, cy + r, 35f, 250f, false, p); c.drawCircle(cx + r * 0.45f, cy - r * 0.45f, r * 0.12f, p) }
                    Type.WIFI -> {
                        c.drawCircle(cx, h * 0.74f, r * 0.1f, p)
                        c.drawArc(cx - r * 0.5f, h * 0.46f, cx + r * 0.5f, h * 0.96f, -135f, 90f, false, p)
                        c.drawArc(cx - r, h * 0.26f, cx + r, h * 1.16f, -135f, 90f, false, p)
                    }
                    Type.BLUETOOTH -> {
                        val path = Path().apply { moveTo(cx - r * 0.4f, cy - r * 0.45f); lineTo(cx + r * 0.45f, cy + r * 0.45f); lineTo(cx, cy + r * 0.9f); lineTo(cx, cy - r * 0.9f); lineTo(cx + r * 0.45f, cy - r * 0.45f); lineTo(cx - r * 0.4f, cy + r * 0.45f) }
                        c.drawPath(path, p)
                    }
                    Type.RAM -> { c.drawRoundRect(w * 0.2f, h * 0.28f, w * 0.8f, h * 0.72f, r * 0.2f, r * 0.2f, p); c.drawLine(w * 0.36f, h * 0.28f, w * 0.36f, h * 0.72f, p); c.drawLine(w * 0.64f, h * 0.28f, w * 0.64f, h * 0.72f, p) }
                    Type.APK -> { c.drawRoundRect(w * 0.22f, h * 0.24f, w * 0.78f, h * 0.78f, r * 0.25f, r * 0.25f, p); c.drawLine(cx, h * 0.36f, cx, h * 0.64f, p); c.drawLine(cx - r * 0.35f, h * 0.52f, cx, h * 0.66f, p); c.drawLine(cx + r * 0.35f, h * 0.52f, cx, h * 0.66f, p) }
                    Type.SOUND -> { c.drawLine(w * 0.25f, cy - r * 0.3f, w * 0.25f, cy + r * 0.3f, p); c.drawLine(w * 0.25f, cy - r * 0.3f, cx, cy - r * 0.7f, p); c.drawLine(cx, cy - r * 0.7f, cx, cy + r * 0.7f, p); c.drawLine(cx, cy + r * 0.7f, w * 0.25f, cy + r * 0.3f, p); c.drawArc(cx, cy - r * 0.5f, w * 0.82f, cy + r * 0.5f, -55f, 110f, false, p) }
                    Type.SLEEP -> { c.drawCircle(cx, cy, r, p); c.drawLine(cx, cy, cx, cy - r * 0.55f, p); c.drawLine(cx, cy, cx + r * 0.45f, cy, p) }
                    Type.LANG -> { c.drawCircle(cx, cy, r, p); c.drawOval(cx - r * 0.45f, cy - r, cx + r * 0.45f, cy + r, p); c.drawLine(cx - r, cy, cx + r, cy, p) }
                    Type.PLUS -> { c.drawLine(cx - r * 0.75f, cy, cx + r * 0.75f, cy, p); c.drawLine(cx, cy - r * 0.75f, cx, cy + r * 0.75f, p) }
                    Type.WEATHER -> { c.drawCircle(cx + r * 0.25f, cy - r * 0.25f, r * 0.45f, p); c.drawRoundRect(w * 0.18f, cy, w * 0.76f, h * 0.74f, r * 0.4f, r * 0.4f, p) }
                    Type.APPS -> { for (x in 0..1) for (y in 0..1) c.drawRoundRect(w * (0.24f + x * 0.3f), h * (0.24f + y * 0.3f), w * (0.46f + x * 0.3f), h * (0.46f + y * 0.3f), 4f, 4f, p) }
                }
            }
        }.apply { layoutParams = android.widget.LinearLayout.LayoutParams(px, px) }
    }
}
