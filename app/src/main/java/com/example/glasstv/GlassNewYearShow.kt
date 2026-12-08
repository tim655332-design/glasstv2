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

    fun getCountdownText(ru: Boolean): String? {
        val tz = TimeZone.getTimeZone("Asia/Yekaterinburg")
        val c = Calendar.getInstance(tz)
        if (c.get(Calendar.MONTH) == Calendar.DECEMBER && c.get(Calendar.DAY_OF_MONTH) == 31) {
            val secLeft = (23 - c.get(Calendar.HOUR_OF_DAY)) * 3600 + (59 - c.get(Calendar.MINUTE)) * 60 + (60 - c.get(Calendar.SECOND))
            val h = secLeft / 3600; val m = (secLeft % 3600) / 60; val s = secLeft % 60
            val yr = c.get(Calendar.YEAR) + 1
            return String.format(Locale.US, if (ru) "До %d года: %02d:%02d:%02d" else "Until %d: %02d:%02d:%02d", yr, h, m, s)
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
                        val px = sh[0] * w + cos(ang) * dist; val py = sh[1] * h + sin(ang) * dist + prog * prog * 45f * d
                        c.drawCircle(px, py, (4.2f - prog * 2.5f) * d, p)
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
        val strikeTv = TextView(a).apply { text = if (ru) "Бой курантов..." else "Midnight Chimes..."; textSize = 18f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(0, (10*d).toInt(), 0, (18*d).toInt()) }
        val closeBtn = TextView(a).apply {
            text = if (ru) "Продолжить в $year" else "Enter $year"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
            setPadding((24*d).toInt(), (10*d).toInt(), (24*d).toInt(), (10*d).toInt())
            GlassTvStyle.applyTvFocus(this, 18)
            setOnClickListener { active = false; overlay.animate().alpha(0f).setDuration(400L).withEndAction { root.removeView(overlay) }.start() }
        }
        box.addView(title); box.addView(strikeTv); box.addView(closeBtn)
        overlay.addView(box, FrameLayout.LayoutParams(-1, -1))
        root.addView(overlay, FrameLayout.LayoutParams(-1, -1))
        overlay.animate().alpha(1f).setDuration(500L).start()
        closeBtn.requestFocus()

        thread {
            val sr = 22050
            val at = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(sr * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
            at.play()
            val chimeNotes = doubleArrayOf(329.63, 261.63, 293.66, 196.00, 196.00, 293.66, 329.63, 261.63)
            for (f in chimeNotes) {
                if (!active) break
                playBell(at, sr, f, 420, 0.55)
            }
            for (hit in 1..12) {
                if (!active) break
                a.runOnUiThread { strikeTv.text = if (ru) "Удар курантов: $hit / 12" else "Midnight Strike: $hit / 12" }
                playBell(at, sr, 130.81, 1050, 0.95)
            }
            runCatching { at.stop(); at.release() }
        }
    }

    private fun playBell(at: AudioTrack, sr: Int, freq: Double, ms: Int, gain: Double) {
        val n = (sr * ms) / 1000; val buf = ShortArray(n)
        for (i in 0 until n) {
            val env = exp(-3.5 * i / n)
            val w = sin(2 * PI * freq * i / sr) * 0.65 + sin(4 * PI * freq * i / sr) * 0.25 + sin(6 * PI * freq * i / sr) * 0.12
            buf[i] = (w * env * gain * 22000).toInt().coerceIn(-32767, 32767).toShort()
        }
        at.write(buf, 0, n)
    }
}
