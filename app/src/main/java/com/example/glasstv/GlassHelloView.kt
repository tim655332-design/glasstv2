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

object GlassHelloView {

    fun attach(activity: Activity, root: FrameLayout, prefs: SharedPreferences, tzId: String, onReady: (Boolean) -> Unit) {
        val isFirst = !prefs.getBoolean("welcomed_v4", false)
        val isRu = prefs.getBoolean("is_ru", true)
        val d = activity.resources.displayMetrics.density
        runCatching { MediaPlayer.create(activity, R.raw.whoosh)?.apply { setOnCompletionListener { release() }; start() } }

        val screen = FrameLayout(activity).apply {
            background = if (isFirst) GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(
                Color.parseColor("#3B142C"), Color.parseColor("#8C3B6B"), Color.parseColor("#D98FB3")
            )) else GradientDrawable().apply { setColor(Color.parseColor("#CC090D1A")) }
        }
        val box = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }

        if (isFirst) {
            var prog = 0f
            val word = "Привет"
            val strokeView = object : View(activity) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2.6f * d; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND; color = Color.WHITE }
                val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 86f * d; typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC) }
                val fullPath = Path().apply {
                    val w = tp.measureText(word)
                    tp.getTextPath(word, 0, word.length, (520 * d - w) / 2f, 105 * d, this)
                }
                val pm = PathMeasure(fullPath, false)
                val dst = Path()
                override fun onDraw(c: Canvas) {
                    dst.reset()
                    pm.setPath(fullPath, false)
                    do {
                        val len = pm.length
                        val seg = len * prog
                        if (seg > 0f) pm.getSegment(0f, seg, dst, true)
                    } while (pm.nextContour())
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
                        screen.animate().alpha(0f).setDuration(450L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(screen); onReady(ru) }.start()
                    }
                }; row.addView(btn)
            }
            box.addView(row)
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 2000L; interpolator = GlassIcons.smoothCurve
                addUpdateListener { prog = it.animatedValue as Float; strokeView.postInvalidateOnAnimation() }
                start()
            }
            sub.animate().alpha(1f).setStartDelay(1100L).setDuration(600L).start()
            row.animate().alpha(1f).setStartDelay(1400L).setDuration(600L).start()
        } else {
            val hr = Calendar.getInstance(TimeZone.getTimeZone(tzId)).get(Calendar.HOUR_OF_DAY)
            val greet = when (hr) {
                in 6..11 -> if (isRu) "Доброе утро" else "Good morning"
                in 12..17 -> if (isRu) "Добрый день" else "Good afternoon"
                in 18..22 -> if (isRu) "Добрый вечер" else "Good evening"
                else -> if (isRu) "Доброй ночи" else "Good night"
            }
            val logo = ImageView(activity).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP; layoutParams = LinearLayout.LayoutParams((76 * d).toInt(), (76 * d).toInt()); background = GlassUiKit.glassBg(20f, d, false); clipToOutline = true }
            box.addView(logo)
            box.addView(TextView(activity).apply { text = greet; textSize = 36f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding(0, (16 * d).toInt(), 0, 0) })
            box.alpha = 0f; box.scaleX = 0.94f; box.scaleY = 0.94f
            box.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(550L).setInterpolator(GlassIcons.smoothCurve).withEndAction {
                screen.postDelayed({ screen.animate().alpha(0f).setDuration(500L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(screen); onReady(isRu) }.start() }, 1400L)
            }.start()
        }
        screen.addView(box, FrameLayout.LayoutParams(-1, -1))
        root.addView(screen, FrameLayout.LayoutParams(-1, -1))
    }
}
