package com.example.glasstv

import android.app.Activity
import android.content.*
import android.graphics.*
import android.view.*
import android.widget.*
import kotlin.concurrent.thread

object GlassDialogs {
    fun openSettings(a: Activity, root: FrameLayout, p: SharedPreferences, wp: GlassWallpaperView, ru: Boolean, onApply: () -> Unit) {
        val d = a.resources.displayMetrics.density
        val dim = FrameLayout(a).apply { setBackgroundColor(0xAA040814.toInt()); alpha = 0f; setOnClickListener { close(root, this) } }
        val card = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(28f, d); setPadding((22*d).toInt(), (16*d).toInt(), (22*d).toInt(), (18*d).toInt()); isClickable = true }
        val hdr = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(txt(a, if (ru) "Настройки Glass OS" else "Glass OS Settings", 19f, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        hdr.addView(txt(a, runCatching { GlassNetHelper.getRamText(a, ru) }.getOrElse { "" }, 13f, false, 0xB3FFFFFF.toInt()).apply { setPadding(0, 0, (10*d).toInt(), 0) })
        hdr.addView(chip(a, d, "X") { close(root, dim) }); card.addView(hdr)

        val names = GlassWallpaperView.names(ru)
        val bar = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; background = GlassUiKit.glassBg(18f, d, false); setPadding((10*d).toInt(), (6*d).toInt(), (10*d).toInt(), (6*d).toInt()); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10*d).toInt(); bottomMargin = (8*d).toInt() } }
               fun wpTitle() = if (wp.mode == 16) names[16] else "${names[wp.mode]} (${wp.mode+1}/16)"
        val lbl = txt(a, wpTitle(), 15f, true).apply { gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        fun step(k: Int) { wp.mode += k; p.edit().putInt("wp_mode", wp.mode).apply(); lbl.text = wpTitle(); GlassUiKit.playClick(a, p.getBoolean("sound_on", true)) }
        bar.addView(chip(a, d, "<") { step(-1) }); bar.addView(lbl); bar.addView(chip(a, d, ">") { step(1) }); card.addView(bar)

        val tn = if (ru) listOf("Ночь", "Перламутр", "День") else listOf("Night", "Pearl", "Day")
        val items = listOf(
            Triple(GlassIcons.Type.THEME, "${if (ru) "Тема:" else "Theme:"} ${tn[p.getInt("theme_mode", 0)%3]}") { t: TextView -> val n = (p.getInt("theme_mode", 0)+1)%3; p.edit().putInt("theme_mode", n).apply(); t.text = "${if (ru) "Тема:" else "Theme:"} ${tn[n]}"; onApply() },
            Triple(GlassIcons.Type.NIGHT_AUTO, "${if (ru) "Авто-ночь:" else "Auto-Night:"} ${if (p.getBoolean("auto_night", true)) "ВКЛ" else "ВЫКЛ"}") { t: TextView -> val v = !p.getBoolean("auto_night", true); p.edit().putBoolean("auto_night", v).apply(); t.text = "${if (ru) "Авто-ночь:" else "Auto-Night:"} ${if (v) "ВКЛ" else "ВЫКЛ"}"; onApply() },
            Triple(GlassIcons.Type.WIFI, if (ru) "Сеть и Wi-Fi" else "Network & Wi-Fi") { _: TextView -> close(root, dim); openNet(a, root, ru) },
            Triple(GlassIcons.Type.BLUETOOTH, "Bluetooth") { _: TextView -> GlassNetHelper.openSystemBt(a) },
            Triple(GlassIcons.Type.RAM, if (ru) "Очистить ОЗУ" else "Clean RAM") { _: TextView -> System.gc(); GlassUiKit.showToast(a, root, runCatching { GlassNetHelper.getRamText(a, ru) }.getOrElse { "OK" }, GlassIcons.Type.RAM) },
            Triple(GlassIcons.Type.APK, if (ru) "Установщик APK" else "APK Installer") { _: TextView -> GlassNetHelper.openApkFolder(a) },
            Triple(GlassIcons.Type.SOUND, "${if (ru) "Звук пульта:" else "Sound:"} ${if (p.getBoolean("sound_on", true)) "ВКЛ" else "ВЫКЛ"}") { t: TextView -> val v = !p.getBoolean("sound_on", true); p.edit().putBoolean("sound_on", v).apply(); t.text = "${if (ru) "Звук пульта:" else "Sound:"} ${if (v) "ВКЛ" else "ВЫКЛ"}" },
            Triple(GlassIcons.Type.LANG, if (ru) "Язык: RU -> EN" else "Lang: EN -> RU") { _: TextView -> p.edit().putBoolean("is_ru", !ru).apply(); a.recreate() }
        )
        for (r in 0..3) {
            val row = LinearLayout(a).apply { layoutParams = LinearLayout.LayoutParams(-1, -2).apply { if (r > 0) topMargin = (8*d).toInt() } }
            for (c in 0..1) {
                val (ic, lb, fn) = items[r*2+c]
                val cell = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding((12*d).toInt(), (10*d).toInt(), (12*d).toInt(), (10*d).toInt()); layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { if (c == 0) marginEnd = (8*d).toInt() }; GlassTvStyle.applyTvFocus(this, 16) }
                val tv = txt(a, lb, 14f, true).apply { setPadding((10*d).toInt(), 0, 0, 0) }
                cell.addView(GlassIcons.create(a, ic, 20f)); cell.addView(tv); cell.setOnClickListener { GlassUiKit.playClick(a, p.getBoolean("sound_on", true)); fn(tv) }; row.addView(cell)
            }
            card.addView(row)
        }
        show(root, dim, card, (600*d).toInt())
    }

    private fun openNet(a: Activity, root: FrameLayout, ru: Boolean) {
        val d = a.resources.displayMetrics.density
        val dim = FrameLayout(a).apply { setBackgroundColor(0xAA040814.toInt()); alpha = 0f; setOnClickListener { close(root, this) } }
        val card = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d); setPadding((22*d).toInt(), (18*d).toInt(), (22*d).toInt(), (18*d).toInt()); isClickable = true }
        val st = runCatching { GlassNetHelper.getNetStatus(a, ru) }.getOrElse { "—" }
        card.addView(txt(a, if (ru) "Сеть и подключение" else "Network", 19f, true))
        val tv = txt(a, st, 15f, false, 0xCCFFFFFF.toInt()).apply { setPadding(0, (10*d).toInt(), 0, (14*d).toInt()) }; card.addView(tv)
        card.addView(txt(a, if (ru) "Проверить интернет и пинг" else "Test Internet", 15f, true).apply { gravity = Gravity.CENTER; setPadding((14*d).toInt(), (10*d).toInt(), (14*d).toInt(), (10*d).toInt()); GlassTvStyle.applyTvFocus(this, 16); setOnClickListener { tv.text = "..."; thread { val t0 = System.currentTimeMillis(); val ok = runCatching { java.net.URL("https://open-meteo.com").openConnection().apply { connectTimeout = 3000 }.connect(); true }.getOrDefault(false); val ms = System.currentTimeMillis()-t0; a.runOnUiThread { tv.text = if (ok) "$st\nOnline • $ms ms" else "$st\nOffline" } } } }, LinearLayout.LayoutParams(-1, -2))
        card.addView(txt(a, if (ru) "Параметры Wi-Fi приставки" else "System Wi-Fi", 14f, false, 0xB3FFFFFF.toInt()).apply { gravity = Gravity.CENTER; setPadding((12*d).toInt(), (9*d).toInt(), (12*d).toInt(), (9*d).toInt()); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (8*d).toInt() }; GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { GlassNetHelper.openSystemWifi(a) } })
        show(root, dim, card, (430*d).toInt())
    }

    fun openApps(a: Activity, root: FrameLayout, ru: Boolean, onPick: (String) -> Unit) {
        val d = a.resources.displayMetrics.density; val pm = a.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).filter { it.activityInfo.packageName != a.packageName }.sortedBy { it.loadLabel(pm).toString().lowercase() }
        val dim = FrameLayout(a).apply { setBackgroundColor(0xAA040814.toInt()); alpha = 0f; setOnClickListener { close(root, this) } }
        val card = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d); setPadding((20*d).toInt(), (16*d).toInt(), (20*d).toInt(), (16*d).toInt()); isClickable = true }
        val hdr = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(txt(a, if (ru) "Выберите приложение" else "Select App", 18f, true).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        hdr.addView(chip(a, d, "X") { close(root, dim) }); card.addView(hdr)
        val sc = ScrollView(a).apply { layoutParams = LinearLayout.LayoutParams(-1, (310*d).toInt()).apply { topMargin = (8*d).toInt() } }
        val list = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        apps.forEach { info ->
            val row = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL; setPadding((10*d).toInt(), (7*d).toInt(), (10*d).toInt(), (7*d).toInt()); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (5*d).toInt() }; GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { close(root, dim); onPick(info.activityInfo.packageName) } }
            row.addView(ImageView(a).apply { setImageDrawable(info.loadIcon(pm)); layoutParams = LinearLayout.LayoutParams((30*d).toInt(), (30*d).toInt()) })
            row.addView(txt(a, info.loadLabel(pm).toString(), 15f, false).apply { setPadding((10*d).toInt(), 0, 0, 0) }); list.addView(row)
        }
        sc.addView(list); card.addView(sc); show(root, dim, card, (450*d).toInt())
    }

    private fun txt(a: Activity, s: String, sz: Float, b: Boolean, col: Int = Color.WHITE) = TextView(a).apply { text = s; textSize = sz; if (b) setTypeface(null, Typeface.BOLD); setTextColor(col) }
    private fun chip(a: Activity, d: Float, s: String, fn: () -> Unit) = txt(a, s, 14f, true).apply { gravity = Gravity.CENTER; setPadding((14*d).toInt(), (6*d).toInt(), (14*d).toInt(), (6*d).toInt()); GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { fn() } }
    private fun show(root: FrameLayout, dim: FrameLayout, card: View, w: Int) { dim.addView(card, FrameLayout.LayoutParams(w, -2, Gravity.CENTER)); root.addView(dim, FrameLayout.LayoutParams(-1, -1)); dim.animate().alpha(1f).setDuration(280L).setInterpolator(GlassIcons.smoothCurve).start() }
    private fun close(root: FrameLayout, v: View) { v.animate().alpha(0f).setDuration(200L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(v) }.start() }
}
