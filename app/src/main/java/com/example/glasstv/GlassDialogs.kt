package com.example.glasstv

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*

object GlassDialogs {

    fun openSettings(
        act: Activity, root: FrameLayout, prefs: SharedPreferences, wp: GlassWallpaperView,
        isRu: Boolean, onApplyState: () -> Unit
    ) {
        val d = act.resources.displayMetrics.density
        val dim = FrameLayout(act).apply { setBackgroundColor(Color.parseColor("#99040814")); alpha = 0f }
        val card = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d)
            setPadding((24 * d).toInt(), (18 * d).toInt(), (24 * d).toInt(), (18 * d).toInt())
        }
        val ramTxt = runCatching { GlassNetHelper.getRamText(act, isRu) }.getOrElse { "" }
        card.addView(TextView(act).apply {
            text = if (isRu) "Настройки Glass OS  •  $ramTxt" else "Glass OS Settings  •  $ramTxt"
            textSize = 17f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
        })

        val wpNames = GlassWallpaperView.names(isRu)
        val wpRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (12 * d).toInt(), 0, (8 * d).toInt()) }
        val wpLabel = TextView(act).apply { text = "${if (isRu) "Обои:" else "Wallpaper:"} ${wpNames[wp.mode]}"; textSize = 15f; setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, (12 * d).toInt(), 0) }
        fun stepWp(delta: Int) {
            wp.mode = wp.mode + delta; prefs.edit().putInt("wp_mode", wp.mode).apply()
            wpLabel.text = "${if (isRu) "Обои:" else "Wallpaper:"} ${wpNames[wp.mode]}"
            GlassUiKit.playClick(act, prefs.getBoolean("sound_on", true))
        }
        wpRow.addView(makeChip(act, d, "<") { stepWp(-1) })
        wpRow.addView(wpLabel)
        wpRow.addView(makeChip(act, d, ">") { stepWp(1) })
        card.addView(wpRow)

        val tNames = if (isRu) listOf("Ночь", "Перламутр", "Мягкий день") else listOf("Night", "Pearl", "Soft Day")
        val grid = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }

        fun addRow(ico: GlassIcons.Type, label: String, onClick: (TextView) -> Unit) {
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding((14 * d).toInt(), (9 * d).toInt(), (14 * d).toInt(), (9 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (6 * d).toInt() }
                GlassTvStyle.applyTvFocus(this, 14)
            }
            val tv = TextView(act).apply { text = label; textSize = 15f; setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, 0, 0) }
            row.addView(GlassIcons.create(act, ico, 20f)); row.addView(tv)
            row.setOnClickListener { GlassUiKit.playClick(act, prefs.getBoolean("sound_on", true)); onClick(tv) }
            grid.addView(row)
        }

        val curT = prefs.getInt("theme_mode", 0) % 3
        addRow(GlassIcons.Type.THEME, "${if (isRu) "Тема:" else "Theme:"} ${tNames[curT]}") { tv ->
            val next = (prefs.getInt("theme_mode", 0) + 1) % 3
            prefs.edit().putInt("theme_mode", next).apply()
            tv.text = "${if (isRu) "Тема:" else "Theme:"} ${tNames[next]}"
            runCatching { onApplyState() }
        }
        addRow(GlassIcons.Type.NIGHT_AUTO, "${if (isRu) "Авто-ночь (23:00–06:00):" else "Auto-Night:"} ${if (prefs.getBoolean("auto_night", true)) "ВКЛ" else "ВЫКЛ"}") { tv ->
            val v = !prefs.getBoolean("auto_night", true); prefs.edit().putBoolean("auto_night", v).apply()
            tv.text = "${if (isRu) "Авто-ночь (23:00–06:00):" else "Auto-Night:"} ${if (v) "ВКЛ" else "ВЫКЛ"}"
            runCatching { onApplyState() }
        }
        val netTxt = runCatching { GlassNetHelper.getNetStatus(act, isRu) }.getOrElse { if (isRu) "Настройки сети" else "Network" }
        addRow(GlassIcons.Type.WIFI, "${if (isRu) "Сеть:" else "Network:"} $netTxt") { GlassNetHelper.openSystemWifi(act) }
        addRow(GlassIcons.Type.BLUETOOTH, "Bluetooth") { GlassNetHelper.openSystemBt(act) }
        addRow(GlassIcons.Type.RAM, if (isRu) "Очистить ОЗУ" else "Clean RAM") { System.gc(); GlassUiKit.showToast(act, root, runCatching { GlassNetHelper.getRamText(act, isRu) }.getOrElse { "OK" }, GlassIcons.Type.RAM) }
        addRow(GlassIcons.Type.APK, if (isRu) "Установщик APK (Download)" else "APK Installer") { GlassNetHelper.openApkFolder(act) }
        addRow(GlassIcons.Type.SOUND, "${if (isRu) "Звук пульта:" else "UI Sound:"} ${if (prefs.getBoolean("sound_on", true)) "ВКЛ" else "ВЫКЛ"}") { tv ->
            val v = !prefs.getBoolean("sound_on", true); prefs.edit().putBoolean("sound_on", v).apply()
            tv.text = "${if (isRu) "Звук пульта:" else "UI Sound:"} ${if (v) "ВКЛ" else "ВЫКЛ"}"
        }
        addRow(GlassIcons.Type.LANG, if (isRu) "Язык: Русский -> EN" else "Language: English -> RU") { prefs.edit().putBoolean("is_ru", !isRu).apply(); act.recreate() }

        card.addView(ScrollView(act).apply { addView(grid) }, LinearLayout.LayoutParams(-1, (290 * d).toInt()))
        dim.setOnClickListener { closeOverlay(root, dim) }
        dim.addView(card, FrameLayout.LayoutParams((520 * d).toInt(), -2, Gravity.CENTER))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(300L).setInterpolator(GlassIcons.smoothCurve).start()
    }

    fun openApps(act: Activity, root: FrameLayout, isRu: Boolean, onPick: (String) -> Unit) {
        val d = act.resources.displayMetrics.density; val pm = act.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != act.packageName }.sortedBy { it.loadLabel(pm).toString().lowercase() }
        val dim = FrameLayout(act).apply { setBackgroundColor(Color.parseColor("#99040814")); alpha = 0f; setOnClickListener { closeOverlay(root, this) } }
        val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d); setPadding((22 * d).toInt(), (18 * d).toInt(), (22 * d).toInt(), (18 * d).toInt()) }
        card.addView(TextView(act).apply { text = if (isRu) "Выберите приложение" else "Select Application"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        apps.forEach { info ->
            val pkg = info.activityInfo.packageName
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (6 * d).toInt() }; GlassTvStyle.applyTvFocus(this, 14)
                setOnClickListener { closeOverlay(root, dim); onPick(pkg) }
            }
            row.addView(ImageView(act).apply { setImageDrawable(info.loadIcon(pm)); layoutParams = LinearLayout.LayoutParams((30 * d).toInt(), (30 * d).toInt()) })
            row.addView(TextView(act).apply { text = info.loadLabel(pm); textSize = 15f; setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, 0, 0) })
            list.addView(row)
        }
        card.addView(ScrollView(act).apply { addView(list) }, LinearLayout.LayoutParams(-1, (320 * d).toInt()))
        dim.addView(card, FrameLayout.LayoutParams((480 * d).toInt(), -2, Gravity.CENTER))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(300L).setInterpolator(GlassIcons.smoothCurve).start()
    }

    private fun makeChip(act: Activity, d: Float, txt: String, onClick: () -> Unit): View = TextView(act).apply {
        text = txt; textSize = 16f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
        setPadding((16 * d).toInt(), (6 * d).toInt(), (16 * d).toInt(), (6 * d).toInt()); GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { onClick() }
    }

    private fun closeOverlay(root: FrameLayout, v: View) = v.animate().alpha(0f).setDuration(250L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(v) }.start()
}
