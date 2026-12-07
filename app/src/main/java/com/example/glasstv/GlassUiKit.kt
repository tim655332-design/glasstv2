package com.example.glasstv

import android.app.Activity
import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar
import java.util.TimeZone

object GlassUiKit {

    fun glassBg(radiusDp: Float, d: Float, dark: Boolean = true): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = radiusDp * d
            setColor(if (dark) Color.parseColor("#CC141B2D") else Color.parseColor("#33FFFFFF"))
            setStroke((1.2f * d).toInt(), Color.parseColor("#55FFFFFF"))
        }

    fun playClick(ctx: Context, enabled: Boolean) {
        if (!enabled) return
        runCatching {
            (ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)
                ?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.35f)
        }
    }

    fun createClockDial(ctx: Context, sizeDp: Float = 44f, tzId: String = "Asia/Yekaterinburg"): View {
        val px = (sizeDp * ctx.resources.displayMetrics.density).toInt()
        return object : View(ctx) {
            private val pRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeWidth = 1.8f * ctx.resources.displayMetrics.density
                color = Color.parseColor("#88FFFFFF")
            }
            private val pHand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND
                strokeWidth = 2.2f * ctx.resources.displayMetrics.density; color = Color.WHITE
            }
            override fun onDraw(c: Canvas) {
                val cx = width / 2f; val cy = height / 2f; val r = width * 0.42f
                c.drawCircle(cx, cy, r, pRing)
                val cal = Calendar.getInstance(TimeZone.getTimeZone(tzId))
                val min = cal.get(Calendar.MINUTE)
                val hr = (cal.get(Calendar.HOUR) % 12) + min / 60f
                val hAng = Math.toRadians(hr * 30.0 - 90.0)
                val mAng = Math.toRadians(min * 6.0 - 90.0)
                c.drawLine(cx, cy, (cx + Math.cos(hAng) * r * 0.52f).toFloat(), (cy + Math.sin(hAng) * r * 0.52f).toFloat(), pHand)
                c.drawLine(cx, cy, (cx + Math.cos(mAng) * r * 0.78f).toFloat(), (cy + Math.sin(mAng) * r * 0.78f).toFloat(), pHand)
                postInvalidateDelayed(15000L)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(px, px) }
    }

    fun showToast(activity: Activity, root: FrameLayout, text: String, iconType: GlassIcons.Type = GlassIcons.Type.GEAR) {
        activity.runOnUiThread {
            val d = activity.resources.displayMetrics.density
            val pill = LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding((18 * d).toInt(), (10 * d).toInt(), (20 * d).toInt(), (10 * d).toInt())
                alpha = 0f; translationY = -40 * d; background = glassBg(24f, d)
            }
            pill.addView(GlassIcons.create(activity, iconType, 20f))
            pill.addView(TextView(activity).apply {
                this.text = text; textSize = 15f; setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE); setPadding((10 * d).toInt(), 0, 0, 0)
            })
            val lp = FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply { topMargin = (24 * d).toInt() }
            root.addView(pill, lp)
            pill.animate().alpha(1f).translationY(0f).setDuration(380L).setInterpolator(GlassIcons.smoothCurve).withEndAction {
                pill.postDelayed({
                    pill.animate().alpha(0f).translationY(-30 * d).setDuration(350L).setInterpolator(GlassIcons.smoothCurve)
                        .withEndAction { root.removeView(pill) }.start()
                }, 2200L)
            }.start()
        }
    }
}
