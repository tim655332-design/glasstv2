package com.example.glasstv

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import kotlin.math.*
import kotlin.random.Random

object GlassFortuneBox {

    private val nyPool = listOf(
        "В 2027 году все твои сборки в GitHub Actions будут зелёными с первого раза!",
        "Тебя ждёт год на скорости 120 FPS — без единого лага, бага и зависания.",
        "В новом году любая смелая идея превратится в работающий шедевр.",
        "2027 принесёт уютные вечера, чистый басовый звук и громкие победы.",
        "Звёзды говорят: пора планировать Glass OS 6.0 — удача на твоей стороне!",
        "Пусть в 2027 году каждый день радует так же, как 5% редкий дроп Наполеона!",
        "В новом году тебя ждут крупные апгрейды техники и крутые проекты.",
        "Пусть в доме всегда будет тепло, а на экране — только кристальное стекло.",
        "2027 год откроет перед тобой двери, о которых ты раньше только мечтал.",
        "Каждая новая строчка кода в этом году будет приносить кайф и результат.",
        "В новом году тебя ждёт неожиданное путешествие и море ярких эмоций.",
        "Пусть рядом всегда будут верные друзья и люди, которые ценят твой талант.",
        "В 2027 году любая сложная задача решится быстрее, чем заварится чай.",
        "Этот год подарит тебе мощный рывок вперёд и уверенность в каждом шаге.",
        "Пусть праздничный салют в душе не гаснет все 365 дней нового года!",
        "В 2027 году удача будет ловить тебя на каждом повороте, как зелёный свет.",
        "Новый год принесёт крутую находку, которая изменит твой взгляд на привычное.",
        "Пусть в 2027-м вдохновение приходит само, а усталость обходит стороной.",
        "Тебя ждёт год больших свершений, когда всё задуманное складывается в пазл.",
        "В новом году твой вкус и чувство стиля оценят по достоинству.",
        "2027 год станет временем, когда мечты переходят в статус «Выполнено».",
        "Пусть каждый вечер приносит спокойствие, музыку и ощущение гордости за день.",
        "В 2027 году даже случайности будут работать исключительно в твою пользу.",
        "Тебя ждёт год ярких идей, смелых экспериментов и стопроцентного успеха.",
        "Пусть в новом году хватает энергии на всё, что по-настоящему зажигает глаза!",
        "В 2027 году ты откроешь в себе талант, о котором даже не подозревал.",
        "Новый год принесёт приятные новости уже в самые первые дни января.",
        "Пусть каждый день 2027 года ощущается как премьера любимого фильма.",
        "В новом году тебя ждёт гармония, достаток и чистый кайф от жизни.",
        "2027 — твой год: бери самую высокую планку, она тебе точно по плечу!"
    )
    fun show(a: Activity, root: FrameLayout, ru: Boolean) {
        val d = a.resources.displayMetrics.density
        val ny = GlassWallpaperView.isNewYear()
        val h = Handler(Looper.getMainLooper())
        var typeRun: Runnable? = null

        val dim = FrameLayout(a).apply { setBackgroundColor(0xC4030610.toInt()); alpha = 0f; setOnClickListener { typeRun?.let(h::removeCallbacks); close(root, this) } }
        val bubble = FrameLayout(a).apply {
            isClickable = true; clipToOutline = true
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, if (ny) intArrayOf(0xEE053B2E.toInt(), 0xF5021C16.toInt()) else intArrayOf(0xEE182438.toInt(), 0xF5080C18.toInt())).apply {
                cornerRadius = 34f * d; setStroke((1.8f * d).toInt(), if (ny) 0xFFFFD166.toInt() else 0x8838BDF8.toInt())
            }
        }

        val orbs = object : View(a) {
            var t = 0f; val p = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(c: Canvas) {
                val w = width.toFloat(); val ht = height.toFloat(); if (w <= 0f) return
                for (i in 0..2) {
                    val cx = w * (0.25f + i * 0.25f + 0.12f * sin(t + i * 1.7f))
                    val cy = ht * (0.45f + 0.25f * cos(t * 0.8f + i))
                    val col = if (ny) (if (i == 1) 0xFFFFD166.toInt() else 0xFF10B981.toInt()) else (if (i == 1) 0xFFA855F7.toInt() else 0xFF38BDF8.toInt())
                    p.shader = RadialGradient(cx, cy, w * 0.35f, Color.argb(65, Color.red(col), Color.green(col), Color.blue(col)), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                    c.drawCircle(cx, cy, w * 0.35f, p)
                }
                p.shader = null; t += 0.025f; postInvalidateDelayed(16L)
            }
        }
        bubble.addView(orbs, FrameLayout.LayoutParams(-1, -1))

        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding((30*d).toInt(), (24*d).toInt(), (30*d).toInt(), (22*d).toInt()) }
        val hdr = TextView(a).apply {
            text = if (ny) (if (ru) "ПРЕДСКАЗАНИЕ НА 2027 ГОД" else "2027 NEW YEAR ORACLE") else (if (ru) "СОВЕТ ДНЯ • GLASS OS" else "DAILY ORACLE • GLASS OS")
            textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(if (ny) 0xFFFFD166.toInt() else 0xFF38BDF8.toInt())
        }
        val body = TextView(a).apply {
            textSize = 19f; setTypeface(null, Typeface.BOLD_ITALIC); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            minHeight = (92*d).toInt(); setPadding(0, (14*d).toInt(), 0, (16*d).toInt())
        }

        fun startTypewriter() {
            typeRun?.let(h::removeCallbacks)
            val full = "«${nyPool[Random.nextInt(nyPool.size)]}»"
            var idx = 0
            typeRun = object : Runnable {
                override fun run() {
                    if (idx <= full.length) {
                        body.text = full.substring(0, idx) + if (idx < full.length) " ▌" else ""
                        idx++
                        h.postDelayed(this, 36L)
                    }
                }
            }
            h.post(typeRun!!)
        }

        val row = LinearLayout(a).apply { gravity = Gravity.CENTER }
        fun pill(t: String, fn: () -> Unit) = TextView(a).apply {
            text = t; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding((18*d).toInt(), (9*d).toInt(), (18*d).toInt(), (9*d).toInt())
            GlassTvStyle.applyTvFocus(this, 18); setOnClickListener { GlassUiKit.playClick(a, true); fn() }
        }
        val nextBtn = pill(if (ru) "Ещё предсказание" else "Next fortune") { startTypewriter() }.apply { layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = (12*d).toInt() } }
        val okBtn = pill(if (ru) "Закрыть" else "Close") { typeRun?.let(h::removeCallbacks); close(root, dim) }
        row.addView(nextBtn); row.addView(okBtn)
        box.addView(hdr); box.addView(body); box.addView(row)
        bubble.addView(box, FrameLayout.LayoutParams(-1, -2))
        dim.addView(bubble, FrameLayout.LayoutParams((540*d).toInt(), -2, Gravity.CENTER))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(260L).setInterpolator(GlassIcons.smoothCurve).start()
        startTypewriter()
        okBtn.requestFocus()
    }

    private fun close(root: FrameLayout, v: View) { v.animate().alpha(0f).setDuration(200L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(v) }.start() }
}
