package com.example.glasstv

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object GlassPioneerBar {

    fun create(a: Activity, root: FrameLayout, ru: Boolean, onHide: () -> Unit): LinearLayout {
        val d = a.resources.displayMetrics.density
        val bar = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding((14*d).toInt(), (8*d).toInt(), (14*d).toInt(), (8*d).toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x661E293B, 0xDD090D1A.toInt())).apply {
                cornerRadius = 22f * d; setStroke((1.4f * d).toInt(), 0x66FFFFFF)
            }
        }
        val art = ImageView(a).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = GlassUiKit.glassBg(12f, d, false); clipToOutline = true
            layoutParams = LinearLayout.LayoutParams((40*d).toInt(), (40*d).toInt())
        }
        bar.addView(art)

        var scrollX = 0f; var timer = 0f; var lastTitle = ""
        val ticker = object : View(a) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 14f * d; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                val title = GlassMusicEngine.currentTitle(a, ru) ?: (if (ru) "Выберите трек (≡)" else "Select track (≡)")
                if (title != lastTitle) { lastTitle = title; scrollX = 0f; timer = 0f }
                timer += 0.016f
                if (timer > 2.5f) {
                    scrollX -= 1.6f * d
                    if (scrollX < -p.measureText(title) - 20f * d) { scrollX = w; timer = 2.51f }
                    else if (timer > 2.6f && scrollX in -2f..2f) { scrollX = 0f; timer = 0f }
                }
                p.alpha = if (scrollX < 0f) ((1f + scrollX / (w * 0.8f)).coerceIn(0f, 1f) * 255).toInt() else 255
                c.drawText(title, scrollX, h / 2f + 5f * d, p)
                val bmp = GlassMusicEngine.coverBmp
                if (bmp != null) art.setImageBitmap(bmp) else art.setImageResource(R.drawable.logo)
                postInvalidateDelayed(16L)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams((175*d).toInt(), (34*d).toInt()).apply { leftMargin = (10*d).toInt(); rightMargin = (8*d).toInt() } }
        bar.addView(ticker)

        fun ctrl(txt: String, fn: () -> Unit) = TextView(a).apply {
            text = txt; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams((36*d).toInt(), (36*d).toInt()).apply { marginStart = (4*d).toInt() }
            GlassTvStyle.applyTvFocus(this, 12); setOnClickListener { GlassUiKit.playClick(a, true); fn() }
        }
        bar.addView(ctrl("|<") { GlassMusicEngine.prev(a) })
        bar.addView(ctrl("||") { GlassMusicEngine.toggle(a); if (GlassMusicEngine.isPlaying) bar.postDelayed(onHide, 1800L) })
        bar.addView(ctrl(">|") { GlassMusicEngine.next(a) })
        bar.addView(ctrl("≡") { openPlaylist(a, root, ru, onHide) })
        return bar
    }

    fun createPulseBadge(a: Activity, ru: Boolean): LinearLayout {
        val d = a.resources.displayMetrics.density
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; alpha = 0f; visibility = View.GONE
            setPadding((12*d).toInt(), (10*d).toInt(), (12*d).toInt(), (10*d).toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x661E293B, 0xDD090D1A.toInt())).apply {
                cornerRadius = 18f * d; setStroke((1.3f * d).toInt(), 0x6600F5D4)
            }
        }
        val peaks = FloatArray(10)
        val eq = object : View(a) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                GlassMusicEngine.tickFallback(GlassMusicEngine.isPlaying)
                val bw = (w / 10f) - 2f * d
                for (i in 0 until 10) {
                    val v = GlassMusicEngine.bands[i].coerceIn(0.06f, 1f)
                    if (v >= peaks[i]) peaks[i] = v else peaks[i] = (peaks[i] - 0.014f).coerceAtLeast(v)
                    val x = i * (w / 10f); val segs = (v * 8).toInt().coerceAtLeast(1)
                    for (s in 0 until segs) {
                        p.color = if (s >= 6) 0xFFFFD166.toInt() else 0xFF00F5D4.toInt()
                        val sy = h - (s + 1) * (h / 8f) + 1.5f * d
                        c.drawRect(x, sy, x + bw, sy + (h / 8f) - 2f * d, p)
                    }
                    p.color = Color.WHITE; c.drawRect(x, h - peaks[i] * h, x + bw, h - peaks[i] * h + 2f * d, p)
                }
                if (box.visibility == View.VISIBLE) postInvalidateDelayed(16L)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams((116*d).toInt(), (44*d).toInt()) }
        val lbl = TextView(a).apply { textSize = 11f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); maxLines = 1; gravity = Gravity.CENTER; setPadding(0, (5*d).toInt(), 0, 0); layoutParams = LinearLayout.LayoutParams((116*d).toInt(), -2) }
        box.addView(eq); box.addView(lbl)
        val loop = object : Runnable {
            override fun run() {
                val title = GlassMusicEngine.currentTitle(a, ru)
                if (GlassMusicEngine.isPlaying && title != null) {
                    lbl.text = title; box.visibility = View.VISIBLE; eq.invalidate()
                    box.animate().alpha(1f).setDuration(450L).start()
                    box.postDelayed({ box.animate().alpha(0f).setDuration(550L).withEndAction { box.visibility = View.GONE }.start() }, 3000L)
                    box.postDelayed(this, 7000L)
                } else { box.visibility = View.GONE; box.postDelayed(this, 1500L) }
            }
        }
        box.postDelayed(loop, 1500L)
        return box
    }

    private fun openPlaylist(a: Activity, root: FrameLayout, ru: Boolean, onPlay: () -> Unit) {
        GlassMusicEngine.scanTracks()
        val d = a.resources.displayMetrics.density
        val dim = FrameLayout(a).apply { setBackgroundColor(0xB8040814.toInt()); setOnClickListener { root.removeView(this) } }
        val card = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(24f, d); setPadding((20*d).toInt(), (18*d).toInt(), (20*d).toInt(), (18*d).toInt()); isClickable = true }
        card.addView(TextView(a).apply { text = if (ru) "Плейлист (${GlassMusicEngine.tracks.size})" else "Playlist (${GlassMusicEngine.tracks.size})"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        val sc = ScrollView(a).apply { layoutParams = LinearLayout.LayoutParams(-1, (290*d).toInt()).apply { topMargin = (10*d).toInt() } }
        val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        GlassMusicEngine.tracks.forEachIndexed { idx, file ->
            list.addView(TextView(a).apply {
                text = file.nameWithoutExtension; textSize = 14f; setTextColor(Color.WHITE); setPadding((12*d).toInt(), (10*d).toInt(), (12*d).toInt(), (10*d).toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (6*d).toInt() }
                GlassTvStyle.applyTvFocus(this, 12); setOnClickListener { GlassMusicEngine.playAt(idx); root.removeView(dim); onPlay() }
            })
        }
        sc.addView(list); card.addView(sc); dim.addView(card, FrameLayout.LayoutParams((480*d).toInt(), -2, Gravity.CENTER)); root.addView(dim, FrameLayout.LayoutParams(-1, -1))
    }
}
