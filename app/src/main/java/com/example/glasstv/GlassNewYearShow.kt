package com.example.glasstv

import android.app.Activity
import android.graphics.*
import android.media.*
import android.view.*
import android.widget.*
import java.util.*
import kotlin.concurrent.thread
import kotlin.math.*
import kotlin.random.Random

object GlassNewYearShow {
    private var active = false
    private var mp: MediaPlayer? = null

    fun getCountdownText(ru: Boolean): String? {
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Yekaterinburg"))
        if (c.get(Calendar.MONTH) == Calendar.DECEMBER && c.get(Calendar.DAY_OF_MONTH) == 31) {
            val secLeft = (23 - c.get(Calendar.HOUR_OF_DAY)) * 3600 + (59 - c.get(Calendar.MINUTE)) * 60 + (60 - c.get(Calendar.SECOND))
            val yr = c.get(Calendar.YEAR) + 1
            return String.format(Locale.US, if (ru) "До %d года: %02d:%02d:%02d" else "Until %d: %02d:%02d:%02d", yr, secLeft / 3600, (secLeft % 3600) / 60, secLeft % 60)
        }
        return null
    }

    fun checkMidnight(a: Activity, root: FrameLayout, ru: Boolean) {
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Yekaterinburg"))
        if (c.get(Calendar.MONTH) == Calendar.JANUARY && c.get(Calendar.DAY_OF_MONTH) == 1 &&
            c.get(Calendar.HOUR_OF_DAY) == 0 && c.get(Calendar.MINUTE) == 0 && c.get(Calendar.SECOND) <= 2) {
            launch(a, root, ru, c.get(Calendar.YEAR))
        }
    }

    fun launch(a: Activity, root: FrameLayout, ru: Boolean, year: Int = 2027) {
        if (active) return; active = true
        val d = a.resources.displayMetrics.density
        val overlay = FrameLayout(a).apply { setBackgroundColor(0xD9030712.toInt()); alpha = 0f; isClickable = true }

        val shells = Array(7) { floatArrayOf(Random.nextFloat(), 0.2f + Random.nextFloat() * 0.45f, Random.nextFloat(), (it % 4).toFloat()) }
        val cols = intArrayOf(0xFFFFD166.toInt(), 0xFFEF476F.toInt(), 0xFF06D6A0.toInt(), 0xFF38BDF8.toInt())
        val fireworks = object : View(a) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                for (sh in shells) {
                    sh[2] += 0.015f
                    if (sh[2] >= 1f) { sh[0] = 0.12f + Random.nextFloat() * 0.76f; sh[1] = 0.16f + Random.nextFloat() * 0.46f; sh[2] = 0f; sh[3] = Random.nextInt(4).toFloat() }
                    val prog = sh[2]; val col = cols[sh[3].toInt()]
                    p.color = Color.argb(((1f - prog) * 245).toInt(), Color.red(col), Color.green(col), Color.blue(col))
                    for (r in 0 until 24) {
                        val ang = r * PI.toFloat() / 12f; val dist = prog * w * 0.18f
                        c.drawCircle(sh[0] * w + cos(ang) * dist, sh[1] * h + sin(ang) * dist + prog * prog * 45f * d, (4.2f - prog * 2.5f) * d, p)
                    }
                }
                if (active) postInvalidateDelayed(16L)
            }
        }
        overlay.addView(fireworks, FrameLayout.LayoutParams(-1, -1))

        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER }
        val title = TextView(a).apply {
            text = if (ru) "С Новым $year годом!" else "Happy New Year $year!"
            textSize = 46f; typeface = Typeface.create("cursive", Typeface.BOLD_ITALIC); setTextColor(0xFFFFD166.toInt()); gravity = Gravity.CENTER
            setShadowLayer(18f * d, 0f, 0f, 0xAAFFD166.toInt())
        }
        val strikeTv = TextView(a).apply { text = if (ru) "Бой Кремлёвских курантов" else "Kremlin Midnight Chimes"; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, (10*d).toInt(), 0, (20*d).toInt()) }
        val closeBtn = TextView(a).apply {
            text = if (ru) "Продолжить в $year" else "Enter $year"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding((28*d).toInt(), (11*d).toInt(), (28*d).toInt(), (11*d).toInt())
            layoutParams = LinearLayout.LayoutParams(-2, -2)
            GlassTvStyle.applyTvFocus(this, 18)
            setOnClickListener {
                active = false; runCatching { mp?.stop(); mp?.release() }; mp = null
                overlay.animate().alpha(0f).setDuration(400L).withEndAction { root.removeView(overlay) }.start()
            }
        }
        box.addView(title); box.addView(strikeTv); box.addView(closeBtn)
        overlay.addView(box, FrameLayout.LayoutParams(-1, -1))
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        overlay.animate().alpha(1f).setDuration(500L).start()
        closeBtn.requestFocus()

        val rawId = a.resources.getIdentifier("chimes", "raw", a.packageName)
        if (rawId != 0) {
            mp = MediaPlayer.create(a, rawId)?.apply { setOnCompletionListener { release(); mp = null }; start() }
        } else {
            thread {
                val sr = 22050
                val at = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(sr * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
                at.play()
                for (hit in 1..12) {
                    if (!active) break
                    a.runOnUiThread { strikeTv.text = if (ru) "Удар курантов: $hit / 12" else "Midnight Strike: $hit / 12" }
                    val n = sr; val buf = ShortArray(n)
                    for (i in 0 until n) { val w = sin(2 * PI * 130.81 * i / sr) * 0.7 + sin(4 * PI * 130.81 * i / sr) * 0.25; buf[i] = (w * exp(-3.5 * i / n) * 20000).toInt().toShort() }
                    at.write(buf, 0, n)
                }
                runCatching { at.stop(); at.release() }
            }
        }
    }
}
