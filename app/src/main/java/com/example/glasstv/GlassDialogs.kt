package com.example.glasstv

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import kotlin.concurrent.thread

object GlassDialogs {

    fun openSettings(act: Activity, root: FrameLayout, prefs: SharedPreferences, wp: GlassWallpaperView, isRu: Boolean, onApply: () -> Unit) {
        val d = act.resources.displayMetrics.density
        val dim = FrameLayout(act).apply { setBackgroundColor(Color.parseColor("#AA040814")); alpha = 0f; setOnClickListener { closeOverlay(root, this) } }
        val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(28f, d); setPadding((26 * d).toInt(), (20 * d).toInt(), (26 * d).toInt(), (22 * d).toInt()); isClickable = true }

        val hdr = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        hdr.addView(TextView(act).apply { text = if (isRu) "Настройки Glass OS" else "Glass OS Settings"; textSize = 20f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        hdr.addView(TextView(act).apply { text = runCatching { GlassNetHelper.getRamText(act, isRu) }.getOrElse { "" }; textSize = 13f; setTextColor(Color.parseColor("#B3FFFFFF")); setPadding(0, 0, (14 * d).toInt(), 0) })
        hdr.addView(makeChip(act, d, "✕") { closeOverlay(root, dim) })
        card.addView(hdr)

        val wpNames = GlassWallpaperView.names(isRu)
        val wpBar = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; background = GlassUiKit.glassBg(18f, d, false); setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt()); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (14 * d).toInt(); bottomMargin = (12 * d).toInt() } }
        val wpLbl = TextView(act).apply { text = "${wpNames[wp.mode]}  (${wp.mode + 1}/8)"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        fun stepWp(delta: Int) { wp.mode = wp.mode + delta; prefs.edit().putInt("wp_mode", wp.mode).apply(); wpLbl.text = "${wpNames[wp.mode]}  (${wp.mode + 1}/8)"; GlassUiKit.playClick(act, prefs.getBoolean("sound_on", true)) }
        wpBar.addView(makeChip(act, d, "<") { stepWp(-1) }); wpBar.addView(wpLbl); wpBar.addView(makeChip(act, d, ">") { stepWp(1) })
        card.addView(wpBar)

        val tNames = if (isRu) listOf("Ночь", "Перламутр", "День") else listOf("Night", "Pearl", "Day")
        val tiles = listOf(
            Triple(GlassIcons.Type.THEME, "${if (isRu) "Тема:" else "Theme:"} ${tNames[prefs.getInt("theme_mode", 0) % 3]}") { tv: TextView ->
                val n = (prefs.getInt("theme_mode", 0) + 1) % 3; prefs.edit().putInt("theme_mode", n).apply(); tv.text = "${if (isRu) "Тема:" else "Theme:"} ${tNames[n]}"; runCatching { onApply() }
            },
            Triple(GlassIcons.Type.NIGHT_AUTO, "${if (isRu) "Авто-ночь:" else "Auto-Night:"} ${if (prefs.getBoolean("auto_night", true)) "ВКЛ" else "ВЫКЛ"}") { tv: TextView ->
                val v = !prefs.getBoolean("auto_night", true); prefs.edit().putBoolean("auto_night", v).apply(); tv.text = "${if (isRu) "Авто-ночь:" else "Auto-Night:"} ${if (v) "ВКЛ" else "ВЫКЛ"}"; runCatching { onApply() }
            },
            Triple(GlassIcons.Type.WIFI, if (isRu) "Сеть и Wi-Fi" else "Network & Wi-Fi") { _: TextView -> closeOverlay(root, dim); openNetMenu(act, root, isRu) },
            Triple(GlassIcons.Type.BLUETOOTH, "Bluetooth") { _: TextView -> GlassNetHelper.openSystemBt(act) },
            Triple(GlassIcons.Type.RAM, if (isRu) "Очистить ОЗУ" else "Clean RAM") { _: TextView -> System.gc(); GlassUiKit.showToast(act, root, runCatching { GlassNetHelper.getRamText(act, isRu) }.getOrElse { "OK" }, GlassIcons.Type.RAM) },
            Triple(GlassIcons.Type.APK, if (isRu) "Установщик APK" else "APK Installer") { _: TextView -> GlassNetHelper.openApkFolder(act) },
            Triple(GlassIcons.Type.SOUND, "${if (isRu) "Звук пульта:" else "Sound:"} ${if (prefs.getBoolean("sound_on", true)) "ВКЛ" else "ВЫКЛ"}") { tv: TextView ->
                val v = !prefs.getBoolean("sound_on", true); prefs.edit().putBoolean("sound_on", v).apply(); tv.text = "${if (isRu) "Звук пульта:" else "Sound:"} ${if (v) "ВКЛ" else "ВЫКЛ"}"
            },
            Triple(GlassIcons.Type.LANG, if (isRu) "Язык: RU -> EN" else "Lang: EN -> RU") { _: TextView -> prefs.edit().putBoolean("is_ru", !isRu).apply(); act.recreate() }
        )

        for (r in 0 until 4) {
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; layoutParams = LinearLayout.LayoutParams(-1, -2).apply { if (r > 0) topMargin = (8 * d).toInt() } }
            for (c in 0 until 2) {
                val (ico, lbl, fn) = tiles[r * 2 + c]
                val cell = LinearLayout(act).apply {
                    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding((14 * d).toInt(), (12 * d).toInt(), (14 * d).toInt(), (12 * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { if (c == 0) marginEnd = (8 * d).toInt() }; GlassTvStyle.applyTvFocus(this, 16)
                }
                val tv = TextView(act).apply { text = lbl; textSize = 14f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding((10 * d).toInt(), 0, 0, 0) }
                cell.addView(GlassIcons.create(act, ico, 20f)); cell.addView(tv)
                cell.setOnClickListener { GlassUiKit.playClick(act, prefs.getBoolean("sound_on", true)); fn(tv) }; row.addView(cell)
            }
            card.addView(row)
        }
        dim.addView(card, FrameLayout.LayoutParams((620 * d).toInt(), -2, Gravity.CENTER)); root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(300L).setInterpolator(GlassIcons.smoothCurve).start()
    }

    private fun openNetMenu(act: Activity, root: FrameLayout, isRu: Boolean) {
        val d = act.resources.displayMetrics.density
        val dim = FrameLayout(act).apply { setBackgroundColor(Color.parseColor("#AA040814")); alpha = 0f; setOnClickListener { closeOverlay(root, this) } }
        val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d); setPadding((24 * d).toInt(), (20 * d).toInt(), (24 * d).toInt(), (20 * d).toInt()); isClickable = true }
        val statusTxt = runCatching { GlassNetHelper.getNetStatus(act, isRu) }.getOrElse { if (isRu) "Неизвестно" else "Unknown" }
        card.addView(TextView(act).apply { text = if (isRu) "Сеть и подключение" else "Network & Connection"; textSize = 19f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        val infoTv = TextView(act).apply { text = statusTxt; textSize = 15f; setTextColor(Color.parseColor("#CCFFFFFF")); setPadding(0, (12 * d).toInt(), 0, (16 * d).toInt()) }
        card.addView(infoTv)

        val pingBtn = TextView(act).apply {
            text = if (isRu) "Проверить интернет и пинг" else "Test Internet & Ping"; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding((16 * d).toInt(), (11 * d).toInt(), (16 * d).toInt(), (11 * d).toInt()); GlassTvStyle.applyTvFocus(this, 16)
            setOnClickListener {
                infoTv.text = if (isRu) "Проверка соединения..." else "Testing connection..."
                thread {
                    val t0 = System.currentTimeMillis()
                    val ok = runCatching { java.net.URL("https://open-meteo.com").openConnection().apply { connectTimeout = 3000 }.connect(); true }.getOrDefault(false)
                    val ms = System.currentTimeMillis() - t0
                    act.runOnUiThread { infoTv.text = if (ok) "$statusTxt\n${if (isRu) "Интернет активен • Пинг: $ms мс" else "Online • Ping: $ms ms"}" else "$statusTxt\n${if (isRu) "Нет доступа в интернет" else "No internet access"}" }
                }
            }
        }
        card.addView(pingBtn, LinearLayout.LayoutParams(-1, -2))
        val sysBtn = TextView(act).apply {
            text = if (isRu) "Параметры Wi-Fi приставки" else "System Wi-Fi Settings"; textSize = 14f; setTextColor(Color.parseColor("#B3FFFFFF")); gravity = Gravity.CENTER
            setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt()); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (10 * d).toInt() }
            GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { GlassNetHelper.openSystemWifi(act) }
        }
        card.addView(sysBtn)
        dim.addView(card, FrameLayout.LayoutParams((440 * d).toInt(), -2, Gravity.CENTER)); root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(280L).setInterpolator(GlassIcons.smoothCurve).start()
    }

    fun openApps(act: Activity, root: FrameLayout, isRu: Boolean, onPick: (String) -> Unit) {
        val d = act.resources.displayMetrics.density; val pm = act.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).filter { it.activityInfo.packageName != act.packageName }.sortedBy { it.loadLabel(pm).toString().lowercase() }
        val dim = FrameLayout(act).apply { setBackgroundColor(Color.parseColor("#AA040814")); alpha = 0f; setOnClickListener { closeOverlay(root, this) } }
        val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d); setPadding((22 * d).toInt(), (18 * d).toInt(), (22 * d).toInt(), (18 * d).toInt()); isClickable = true }
