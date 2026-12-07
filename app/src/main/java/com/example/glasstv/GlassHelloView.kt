package com.example.glasstv

import android.animation.ValueAnimator
import android.app.Activity
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.MediaPlayer
import android.view.*
import android.widget.*
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

object GlassHelloView {

    fun attach(activity: Activity, root: FrameLayout, prefs: SharedPreferences, tzId: String, onReady: (Boolean) -> Unit) {
        val isFirst = !prefs.getBoolean("welcomed_v4", false)
        val isRu = prefs.getBoolean("is_ru", true)
        val d = activity.resources.displayMetrics.density
        runCatching { MediaPlayer.create(activity, R.raw.whoosh)?.apply { setOnCompletionListener { release() }; start() } }

        val hr = Calendar.getInstance(TimeZone.getTimeZone(tzId)).get(Calendar.HOUR_OF_DAY)
        val pal = when {
            isFirst || hr in 12..17 -> intArrayOf(Color.parseColor("#3B142C"), Color.parseColor("#8C3B6B"), Color.parseColor("#F9A8D4"), Color.parseColor("#FCE7F3"))
            hr in 6..11 -> intArrayOf(Color.parseColor("#2E1D05"), Color.parseColor("#78490E"), Color.parseColor("#FDE047"), Color.parseColor("#FEF9C3"))
            else -> intArrayOf(Color.parseColor("#050B1C"), Color.parseColor("#0D2847"), Color.parseColor("#10B981"), Color.parseColor("#38BDF8"))
        }

        val screen = FrameLayout(activity).apply { setLayerType(View.LAYER_TYPE_HARDWARE, null) }
        val bubbleBg = object : View(activity) {
            var t = 0f; val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                p.shader = LinearGradient(0f, 0f, w, h, pal[0], pal[1], Shader.TileMode.CLAMP); c.drawRect(0f, 0f, w, h, p)
                for (i in 0 until 5) {
                    val ph = t + i * 1.35f
                    val cx = w * (0.2f + i * 0.15f + 0.12f * sin(ph))
                    val cy = h * (0.5f + 0.32f * cos(ph * 0.8f + i))
                    val r = w * (0.14f + (i % 3) * 0.05f)
                    val col = if (i % 2 == 0) pal[2] else pal[3]
                    p.shader = RadialGradient(cx, cy, r, Color.argb(135, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    c.drawCircle(cx, cy, r, p)
                }
                p.shader = null; t += 0.026f; postInvalidateOnAnimation()
            }
        }
        screen.addView(bubbleBg, FrameLayout.LayoutParams(-1, -1))
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }

        if (isFirst) {
            var prog = 0f; val word = "Привет"
            val strokeView = object : View(activity) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = Color.WHITE }
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 86f * d; typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC) }
                val fullPath = Path().apply { tp.getTextPath(word, 0, word.length, (520 * d - tp.measureText(word)) / 2f, 105 * d, this) }
                val pm = PathMeasure(fullPath, false); val dst = Path()
                override fun onDraw(c: Canvas) {
                    dst.reset(); pm.setPath(fullPath, false)
                    do { val seg = pm.length * prog; if (seg > 0f) pm.getSegment(0f, seg, dst, true) } while (pm.nextContour())
                    c.drawPath(dst, p)
                }
            }.apply { layoutParams = LinearLayout.LayoutParams((520 * d).toInt(), (140 * d).toInt()) }
            box.addView(strokeView)
            val sub = TextView(activity).apply { text = "hello  •  Glass OS"; textSize = 20f; setTextColor(Color.parseColor("#DDFFFFFF")); gravity = Gravity.CENTER; alpha = 0f }
            box.addView(sub)
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; alpha = 0f; setPadding(0, (24 * d).toInt(), 0, 0) }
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
            box.addView(row)
            ValueAnimator.ofFloat(0f, 1f).apply { startDelay = 150L; duration = 2000L; interpolator = GlassIcons.smoothCurve; addUpdateListener { prog = it.animatedValue as Float; strokeView.postInvalidateOnAnimation() }; start() }
            sub.animate().alpha(1f).setStartDelay(1200L).setDuration(600L).start(); row.animate().alpha(1f).setStartDelay(1500L).setDuration(600L).start()
        } else {
            val greet = when (hr) {
                in 6..11 -> if (isRu) "Доброе утро" else "Good morning"
                in 12..17 -> if (isRu) "Добрый день" else "Good afternoon"
                in 18..22 -> if (isRu) "Добрый вечер" else "Good evening"
                else -> if (isRu) "Доброй ночи" else "Good night"
            }
            val logo = ImageView(activity).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP; layoutParams = LinearLayout.LayoutParams((86 * d).toInt(), (86 * d).toInt()); background = GlassUiKit.glassBg(24f, d, false); clipToOutline = true; alpha = 0f; scaleX = 0.86f; scaleY = 0.86f }
            val title = TextView(activity).apply { text = greet; textSize = 42f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding(0, (20 * d).toInt(), 0, 0); alpha = 0f; translationY = 18 * d }
            box.addView(logo); box.addView(title)
            logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(150L).setDuration(650L).setInterpolator(GlassIcons.smoothCurve).start()
            title.animate().alpha(1f).translationY(0f).setStartDelay(320L).setDuration(650L).setInterpolator(GlassIcons.smoothCurve).start()
            screen.postDelayed({ screen.animate().alpha(0f).scaleX(1.04f).scaleY(1.04f).setDuration(700L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(screen); onReady(isRu) }.start() }, 2000L)
        }
        screen.addView(box, FrameLayout.LayoutParams(-1, -1))
        root.addView(screen, FrameLayout.LayoutParams(-1, -1))
    }
}
