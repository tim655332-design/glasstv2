package com.example.glasstv

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.*

object GlassPioneerBar {

    fun create(a: Activity, root: FrameLayout, ru: Boolean): LinearLayout {
        val d = a.resources.displayMetrics.density
        val bar = LinearLayout(a).apply {
            gravity = Gravity.CENTER_VERTICAL; setPadding((14*d).toInt(), (8*d).toInt(), (14*d).toInt(), (8*d).toInt())
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x551E293B, 0xCC090D1A.toInt())).apply {
                cornerRadius = 22f * d; setStroke((1.3f * d).toInt(), 0x55FFFFFF)
            }
        }

        val art = ImageView(a).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP; background = GlassUiKit.glassBg(12f, d, false); clipToOutline = true
            layoutParams = LinearLayout.LayoutParams((42*d).toInt(), (42*d).toInt())
        }
        bar.addView(art)

        var scrollX = 0f; var timer = 0f; var lastTitle = ""
        val ticker = object : View(a) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 14f * d; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                val title = GlassMusicEngine.currentTitle(a, ru) ?: (if (ru) "Музыка • Нажмите Play или ≡" else "Music • Press Play or ≡")
                if (title != lastTitle) { lastTitle = title; scrollX = 0f; timer = 0f }
                timer += 0.016f
                if (timer > 2.5f) {
                    scrollX -= 1.6f * d
                    if (scrollX < -p.measureText(title) - 20f * d) { scrollX = w; timer = 2.51f }
                    else if (timer > 2.6f && scrollX in -2f..2f) { scrollX = 0f; timer = 0f }
                }
                p.alpha = if (scrollX < 0f) ((1f + scrollX / (w * 0.8f)).coerceIn(0f, 1f) * 255).toInt() else 255
                c.drawText(title, scrollX, h / 2f + 5f * d, p)
                postInvalidateDelayed(16L)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams((185*d).toInt(), (36*d).toInt()).apply { leftMargin = (10*d).toInt() } }
        bar.addView(ticker)

        val peaks = FloatArray(14)
        val spec = object : View(a) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val h = height.toFloat(); if (w <= 0f) return
                val active = GlassMusicEngine.isPlaying || GlassMusicEngine.currentTitle(a, ru) != null
                GlassMusicEngine.tickFallback(active)
                val bw = (w / 14f) - 2f * d
                for (i in 0 until 14) {
                    val v = GlassMusicEngine.bands[i].coerceIn(0.05f, 1f)
                    if (v >= peaks[i]) peaks[i] = v else peaks[i] = (peaks[i] - 0.012f).coerceAtLeast(v)
                    val x = i * (w / 14f); val segs = (v * 9).toInt().coerceAtLeast(1)
                    for (s in 0 until segs) {
                        p.color = if (s >= 7) 0xFFFFD166.toInt() else 0xFF00F5D4.toInt()
                        val sy = h - (s + 1) * (h / 9f) + 1.5f * d
                        c.drawRect(x, sy, x + bw, sy + (h / 9f) - 2.5f * d, p)
                    }
                    p.color = Color.WHITE; val py = h - peaks[i] * h
                    c.drawRect(x, py, x + bw, py + 2f * d, p)
                }
                val bmp = GlassMusicEngine.coverBmp
                if (bmp != null) art.setImageBitmap(bmp) else art.setImageResource(R.drawable.logo)
                postInvalidateDelayed(16L)
            }
        }.apply { layoutParams = LinearLayout.LayoutParams((155*d).toInt(), (38*d).toInt()).apply { leftMargin = (8*d).toInt(); rightMargin = (10*d).toInt() } }
        bar.addView(spec)

        fun ctrl(txt: String, fn: () -> Unit) = TextView(a).apply {
            text = txt; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams((36*d).toInt(), (36*d).toInt()).apply { marginStart = (4*d).toInt() }
            GlassTvStyle.applyTvFocus(this, 12); setOnClickListener { GlassUiKit.playClick(a, true); fn() }
        }
        bar.addView(ctrl("|<") { GlassMusicEngine.prev(a) })
        bar.addView(ctrl("||") { GlassMusicEngine.toggle(a) })
        bar.addView(ctrl(">|") { GlassMusicEngine.next(a) })
        bar.addView(ctrl("≡") { openPlaylist(a, root, ru) })
        return bar
    }

    private fun openPlaylist(a: Activity, root: FrameLayout, ru: Boolean) {
        GlassMusicEngine.scanTracks()
        val d = a.resources.displayMetrics.density
        val dim = FrameLayout(a).apply { setBackgroundColor(0xB8040814.toInt()); setOnClickListener { root.removeView(this) } }
        val card = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(24f, d); setPadding((20*d).toInt(), (18*d).toInt(), (20*d).toInt(), (18*d).toInt()); isClickable = true }
        card.addView(TextView(a).apply { text = if (ru) "Плейлист USB / Память (${GlassMusicEngine.tracks.size})" else "USB / Storage Playlist (${GlassMusicEngine.tracks.size})"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        val sc = ScrollView(a).apply { layoutParams = LinearLayout.LayoutParams(-1, (290*d).toInt()).apply { topMargin = (10*d).toInt() } }
        val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        if (GlassMusicEngine.tracks.isEmpty()) list.addView(TextView(a).apply { text = if (ru) "Треки не найдены (положите MP3 в Music или Download)" else "No tracks found (put MP3 in Music or Download)"; textSize = 14f; setTextColor(0xB3FFFFFF.toInt()) })
        GlassMusicEngine.tracks.forEachIndexed { idx, file ->
            list.addView(TextView(a).apply {
                text = file.nameWithoutExtension; textSize = 14f; setTextColor(Color.WHITE); setPadding((12*d).toInt(), (10*d).toInt(), (12*d).toInt(), (10*d).toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = (6*d).toInt() }
                GlassTvStyle.applyTvFocus(this, 12); setOnClickListener { GlassMusicEngine.playAt(idx); root.removeView(dim) }
            })
        }
        sc.addView(list); card.addView(sc); dim.addView(card, FrameLayout.LayoutParams((480*d).toInt(), -2, Gravity.CENTER)); root.addView(dim, FrameLayout.LayoutParams(-1, -1))
    }
}
