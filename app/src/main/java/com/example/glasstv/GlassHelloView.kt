package com.example.glasstv

import android.animation.ValueAnimator
import android.app.Activity
import android.content.SharedPreferences
import android.graphics.*
import android.media.MediaPlayer
import android.view.*
import android.widget.*
import java.util.*
import kotlin.math.*

object GlassHelloView {

    private fun makeStrokeWord(act: Activity, word: String, sizeSp: Float, d: Float): Pair<View, ValueAnimator> {
        var prog = 0f
        val wPx = 760f * d
        val v = object : View(act) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 2.6f * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = Color.WHITE
            }
            val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = sizeSp * d; typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC) }
            val fullPath = Path().apply { tp.getTextPath(word, 0, word.length, (wPx - tp.measureText(word)) / 2f, 102 * d, this) }
            val pm = PathMeasure(fullPath, false); val dst = Path()
            override fun onDraw(c: Canvas) {
                dst.reset(); pm.setPath(fullPath, false)
                do { val seg = pm.length * prog; if (seg > 0f) pm.getSegment(0f, seg, dst, true) } while (pm.nextContour())
                c.drawPath(dst, p)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(wPx.toInt(), (135 * d).toInt()) }
        val anim = ValueAnimator.ofFloat(0f, 1f).apply {
            startDelay = 120L; duration = 1850L; interpolator = GlassIcons.smoothCurve
            addUpdateListener { prog = it.animatedValue as Float; v.postInvalidateOnAnimation() }
        }
        return v to anim
    }

    fun attach(activity: Activity, root: FrameLayout, prefs: SharedPreferences, tzId: String, onReady: (Boolean) -> Unit) {
        val isFirst = !prefs.getBoolean("welcomed_v4", false)
        val isRu = prefs.getBoolean("is_ru", true)
        val ny = GlassWallpaperView.isNewYear()
        val d = activity.resources.displayMetrics.density
        runCatching { MediaPlayer.create(activity, R.raw.whoosh)?.apply { setOnCompletionListener { release() }; start() } }

        val hr = Calendar.getInstance(TimeZone.getTimeZone(tzId)).get(Calendar.HOUR_OF_DAY)
        val pal = when {
            ny -> intArrayOf(0xFF031712.toInt(), 0xFF0A2E24.toInt(), 0xFFFFD166.toInt(), 0xFF10B981.toInt())
            isFirst || hr in 12..17 -> intArrayOf(0xFF3B142C.toInt(), 0xFF8C3B6B.toInt(), 0xFFF9A8D4.toInt(), 0xFFFCE7F3.toInt())
            hr in 6..11 -> intArrayOf(0xFF2E1D05.toInt(), 0xFF78490E.toInt(), 0xFFFDE047.toInt(), 0xFFFEF9C3.toInt())
            else -> intArrayOf(0xFF050B1C.toInt(), 0xFF0D2847.toInt(), 0xFF10B981.toInt(), 0xFF38BDF8.toInt())
        }

        val screen = FrameLayout(activity).apply { setLayerType(View.LAYER_TYPE_HARDWARE, null) }
        val bubbleBg = object : View(activity) {
            var t = 0f; val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                p.shader = LinearGradient(0f, 0f, w, h, pal[0], pal[1], Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, p)
                for (i in 0 until 5) {
                    val ph = t + i * 1.35f; val cx = w * (0.2f + i * 0.15f + 0.12f * sin(ph)); val cy = h * (0.5f + 0.32f * cos(ph * 0.8f + i))
                    val r = w * (0.14f + (i % 3) * 0.05f); val col = if (i % 2 == 0) pal[2] else pal[3]
                    p.shader = RadialGradient(cx, cy, r, Color.argb(135, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    c.drawCircle(cx, cy, r, p)
                }
                p.shader = null; t += 0.026f; postInvalidateOnAnimation()
            }
        }
        screen.addView(bubbleBg, FrameLayout.LayoutParams(-1, -1))
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }

        if (isFirst) {
            val (strokeView, anim) = makeStrokeWord(activity, "Привет", 86f, d)
            box.addView(strokeView); anim.start()
            val sub = TextView(activity).apply { text = "hello  •  Glass OS"; textSize = 20f; setTextColor(0xDDFFFFFF.toInt()); gravity = Gravity.CENTER; alpha = 0f }
            box.addView(sub)
            val row = LinearLayout(activity).apply { gravity = Gravity.CENTER; alpha = 0f; setPadding(0, (24 * d).toInt(), 0, 0) }
            listOf("Русский" to true, "English" to false).forEach { (label, ru) ->
                val btn = TextView(activity).apply {
                    text = label; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
                    setPadding((28 * d).toInt(), (12 * d).toInt(), (28 * d).toInt(), (12 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = (16 * d).toInt() }
                    GlassTvStyle.applyTvFocus(this, 24)
                    setOnClickListener {
                        prefs.edit().putBoolean("is_ru", ru).putBoolean("welcomed_v4", true).apply()
                        screen.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(600L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(screen); onReady(ru) }.start()
                    }
                }; row.addView(btn)
            }
            box.addView(row); sub.animate().alpha(1f).setStartDelay(1200L).setDuration(600L).start(); row.animate().alpha(1f).setStartDelay(1500L).setDuration(600L).start()
        } else {
            val greet = if (ny) { if (isRu) "С Новым годом!" else "Happy New Year!" } else when (hr) {
                in 6..11 -> if (isRu) "Доброе утро" else "Good morning"
                in 12..17 -> if (isRu) "Добрый день" else "Good afternoon"
                in 18..22 -> if (isRu) "Добрый вечер" else "Good evening"
                else -> if (isRu) "Доброй ночи" else "Good night"
            }
            val logo = ImageView(activity).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP; layoutParams = LinearLayout.LayoutParams((74 * d).toInt(), (74 * d).toInt()); background = GlassUiKit.glassBg(22f, d, false); clipToOutline = true; alpha = 0f; scaleX = 0.86f; scaleY = 0.86f }
            val (strokeView, anim) = makeStrokeWord(activity, greet, 72f, d)
            box.addView(logo); box.addView(strokeView)
            logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(100L).setDuration(550L).setInterpolator(GlassIcons.smoothCurve).start()
            anim.start()
            screen.postDelayed({ screen.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(650L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(screen); onReady(isRu) }.start() }, 2400L)
        }
        screen.addView(box, FrameLayout.LayoutParams(-1, -1))
        root.addView(screen, FrameLayout.LayoutParams(-1, -1))
    }
}
