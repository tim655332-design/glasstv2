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
            val strokeView = object : View(activity) {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 4.5f * d; strokeCap = Paint.Cap.ROUND; color = Color.WHITE; setShadowLayer(14f, 0f, 0f, Color.parseColor("#AAFFFFFF")) }
                val path = Path().apply {
                    moveTo(60 * d, 90 * d); cubicTo(60 * d, 20 * d, 130 * d, 20 * d, 110 * d, 85 * d)
                    cubicTo(95 * d, 125 * d, 150 * d, 45 * d, 180 * d, 75 * d); cubicTo(205 * d, 100 * d, 235 * d, 40 * d, 260 * d, 75 * d)
                    cubicTo(285 * d, 105 * d, 325 * d, 30 * d, 355 * d, 75 * d); cubicTo(375 * d, 105 * d, 415 * d, 65 * d, 450 * d, 65 * d)
                }
                val pm = PathMeasure(path, false); val dst = Path()
                override fun onDraw(c: Canvas) { dst.reset(); pm.getSegment(0f, pm.length * prog, dst, true); c.drawPath(dst, p) }
            }.apply { layoutParams = LinearLayout.LayoutParams((510 * d).toInt(), (140 * d).toInt()) }
            box.addView(strokeView)

            val title = TextView(activity).apply { text = "Привет  •  hello"; textSize = 34f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER; alpha = 0f }
            box.addView(title)
            val row = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; alpha = 0f; setPadding(0, (24 * d).toInt(), 0, 0) }
            listOf("Русский" to true, "English" to false).forEach { (label, ru) ->
                val btn = TextView(activity).apply {
                    text = label; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
                    setPadding((28 * d).toInt(), (12 * d).toInt(), (28 * d).toInt(), (12 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = (16 * d).toInt() }
                    GlassTvStyle.applyTvFocus(this, 24f, 1.08f)
                    setOnClickListener {
                        prefs.edit().putBoolean("is_ru", ru).putBoolean("welcomed_v4", true).apply()
                        screen.animate().alpha(0f).setDuration(450L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(screen); onReady(ru) }.start()
                    }
                }; row.addView(btn)
            }
            box.addView(row)
            ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1600L; interpolator = GlassIcons.smoothCurve
                addUpdateListener { prog = it.animatedValue as Float; strokeView.invalidate() }
                start()
            }
            title.animate().alpha(1f).setStartDelay(900L).setDuration(600L).start()
            row.animate().alpha(1f).setStartDelay(1200L).setDuration(600L).start()
        } else {
            val hr = Calendar.getInstance(TimeZone.getTimeZone(tzId)).get(Calendar.HOUR_OF_DAY)
            val greet = when (hr) {
                in 6..11 -> if (isRu) "Доброе утро" else "Good morning"
                in 12..17 -> if (isRu) "Добрый день" else "Good afternoon"
                in 18..22 -> if (isRu) "Добрый вечер" else "Good evening"
                else -> if (isRu) "Доброй ночи" else "Good night"
            }
            val logo = ImageView(activity).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP; layoutParams = LinearLayout.LayoutParams((76 * d).toInt(), (76 * d).toInt()) }
            GlassTvStyle.applyGlassCard(logo, 20f); logo.clipToOutline = true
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
