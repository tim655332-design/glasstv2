package com.example.glasstv

import android.app.Activity
import android.content.*
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import kotlin.system.exitProcess

object GlassDevMenu {

    fun installCrashGuard(act: Activity, root: FrameLayout, prefs: SharedPreferences, isRu: Boolean) {
        Thread.setDefaultUncaughtExceptionHandler { _, e ->
            val log = "${e.javaClass.simpleName}: ${e.message}\n${e.stackTrace.take(5).joinToString("\n") { "at ${it.fileName}:${it.lineNumber}" }}"
            prefs.edit().putString("last_crash", log).putBoolean("pending_crash_ui", true).commit()
            act.packageManager.getLaunchIntentForPackage(act.packageName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }?.let { act.startActivity(it) }
            Process.killProcess(Process.myPid()); exitProcess(1)
        }
        if (prefs.getBoolean("pending_crash_ui", false)) {
            prefs.edit().putBoolean("pending_crash_ui", false).apply()
            val log = prefs.getString("last_crash", "Unknown error") ?: "Unknown error"
            root.post { showCrashScreen(act, root, log, isRu) }
        }
    }

    private fun showCrashScreen(a: Activity, root: FrameLayout, log: String, ru: Boolean) {
        val d = a.resources.displayMetrics.density; val gold = 0xFFE5B84B.toInt()
        val dim = FrameLayout(a).apply { setBackgroundColor(0xF2070605.toInt()); isClickable = true }
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; background = marbleBg(d, gold)
            setPadding((26*d).toInt(), (22*d).toInt(), (26*d).toInt(), (22*d).toInt())
        }
        card.addView(txt(a, if (ru) "GLASS OS • ОШИБКА СИСТЕМЫ" else "GLASS OS • SYSTEM ERROR", 18f, true, gold))
        card.addView(txt(a, if (ru) "Извините за неполадки. Произошёл критический сбой." else "Sorry for the inconvenience. A critical error occurred.", 15f, false, Color.WHITE).apply { setPadding(0, (8*d).toInt(), 0, (10*d).toInt()) })
        card.addView(txt(a, log, 12f, false, 0xCCF3D58D.toInt()).apply { setPadding(0, 0, 0, (14*d).toInt()) })
        val row = LinearLayout(a)
        row.addView(btn(a, d, if (ru) "Скопировать лог" else "Copy Log", gold, Color.WHITE) {
            (a.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("crash", log))
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = (10*d).toInt() } })
        row.addView(btn(a, d, if (ru) "Перезапустить" else "Restart", gold, Color.WHITE) { root.removeView(dim) }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        card.addView(row); dim.addView(card, FrameLayout.LayoutParams((540*d).toInt(), -2, Gravity.CENTER))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
    }

    fun open(a: Activity, root: FrameLayout, p: SharedPreferences, wp: GlassWallpaperView, ru: Boolean, onAmbient: () -> Unit) {
        val d = a.resources.displayMetrics.density; val dm = a.resources.displayMetrics
        val gold = 0xFFE5B84B.toInt(); val soft = 0xFFF3D58D.toInt()
        val dim = FrameLayout(a).apply { setBackgroundColor(0xC8050403.toInt()); alpha = 0f; setOnClickListener { close(root, this) } }
        val card = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL; background = marbleBg(d, gold)
            setPadding((22*d).toInt(), (18*d).toInt(), (22*d).toInt(), (18*d).toInt()); isClickable = true
        }
        val hdr = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(txt(a, if (ru) "DEV КОНСОЛЬ • МРАМОР & ЗОЛОТО" else "DEV CONSOLE • MARBLE & GOLD", 16f, true, gold).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        hdr.addView(btn(a, d, "X", gold, soft) { close(root, dim) }); card.addView(hdr)

        val crash = p.getString("last_crash", null)
        val info = "${Build.MODEL} • Android ${Build.VERSION.RELEASE} • ${dm.widthPixels}x${dm.heightPixels}\n${GlassNetHelper.getRamText(a, ru)}" +
            if (crash != null) "\n[CRASH]: ${crash.lines().firstOrNull()}" else ""
        card.addView(txt(a, info, 12f, false, soft).apply { setPadding(0, (8*d).toInt(), 0, (10*d).toInt()) })

        val actions = listOf(
            (if (ru) "Новогодний режим (31.12–10.01)" else "Toggle New Year Mode") to { GlassWallpaperView.forceNewYear = !GlassWallpaperView.forceNewYear; a.recreate() },
            (if (ru) "Бой курантов и салют (00:00)" else "Midnight Chimes & Fireworks") to { close(root, dim); GlassNewYearShow.launch(a, root, ru) },
            (if (ru) "Секретные обои: Остров Св. Елены" else "Force Secret Wallpaper [17]") to { wp.mode = 16; close(root, dim) },
            (if (ru) "Тест каллиграфии приветствия" else "Test Calligraphy Greeting") to { close(root, dim); GlassHelloView.attach(a, root, p, "Asia/Yekaterinburg") {} },
            (if (ru) "Сбросить первый запуск («Привет»)" else "Reset First-Boot Welcome") to { p.edit().putBoolean("welcomed_v4", false).apply(); a.recreate() },
            (if (ru) "Запустить Ambient Mode сейчас" else "Trigger Ambient Mode Now") to { close(root, dim); onAmbient() },
            (if (ru) "Тест краш-экрана (проверка)" else "Test Crash Screen") to { throw RuntimeException("Test Crash Check") }
        )
        actions.forEach { (lbl, fn) ->
            card.addView(btn(a, d, lbl, gold, soft) { GlassUiKit.playClick(a, true); fn() }.apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (6*d).toInt() } })
        }
        dim.addView(card, FrameLayout.LayoutParams((520*d).toInt(), -2, Gravity.CENTER))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(240L).setInterpolator(GlassIcons.smoothCurve).start()
    }

    private fun marbleBg(d: Float, gold: Int) = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xEE1C1915.toInt(), 0xF50B0A08.toInt())).apply { cornerRadius = 26f * d; setStroke((1.6f * d).toInt(), gold) }
    private fun txt(a: Activity, s: String, sz: Float, b: Boolean, col: Int) = TextView(a).apply { text = s; textSize = sz; if (b) setTypeface(null, Typeface.BOLD); setTextColor(col) }
    private fun btn(a: Activity, d: Float, s: String, gold: Int, col: Int, fn: () -> Unit) = txt(a, s, 14f, true, col).apply {
        gravity = Gravity.CENTER; setPadding((14*d).toInt(), (8*d).toInt(), (14*d).toInt(), (8*d).toInt())
        GlassTvStyle.applyTvFocus(this, 0x331E1A14, 0x55362C1E, gold, 14f, 1.04f); setOnClickListener { fn() }
    }
    private fun close(root: FrameLayout, v: View) { v.animate().alpha(0f).setDuration(180L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(v) }.start() }
}
