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
            setPadding((24 * d).toInt(), (20 * d).toInt(), (24 * d).toInt(), (20 * d).toInt())
        }
        val title = TextView(act).apply {
            text = if (isRu) "Настройки Glass OS 4.0  •  ${GlassNetHelper.getRamText(act, isRu)}" else "Glass OS 4.0 Settings  •  ${GlassNetHelper.getRamText(act, isRu)}"
            textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
        }
        card.addView(title)

        val wpNames = GlassWallpaperView.names(isRu)
        val wpRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, (14 * d).toInt(), 0, (10 * d).toInt()) }
        val wpLabel = TextView(act).apply { text = "${if (isRu) "Обои:" else "Wallpaper:"} ${wpNames[wp.mode]}"; textSize = 16f; setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, (12 * d).toInt(), 0) }
        fun stepWp(delta: Int) {
            wp.mode = wp.mode + delta; prefs.edit().putInt("wp_mode", wp.mode).apply()
            wpLabel.text = "${if (isRu) "Обои:" else "Wallpaper:"} ${wpNames[wp.mode]}"
            GlassUiKit.playClick(act, prefs.getBoolean("sound_on", true))
        }
        wpRow.addView(makeChip(act, d, "<") { stepWp(-1) })
        wpRow.addView(wpLabel)
        wpRow.addView(makeChip(act, d, ">") { stepWp(1) })
        card.addView(wpRow)

        val grid = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        val items = listOf(
            Triple(GlassIcons.Type.THEME, if (isRu) "Тема (Ночь / Перламутр / День)" else "Theme (Night / Pearl / Day)") {
                val next = (prefs.getInt("theme_mode", 0) + 1) % 3; prefs.edit().putInt("theme_mode", next).apply(); onApplyState()
                GlassUiKit.showToast(act, root, if (isRu) "Тема обновлена" else "Theme updated", GlassIcons.Type.THEME)
            },
            Triple(GlassIcons.Type.NIGHT_AUTO, if (isRu) "Авто-ночь (23:00–06:00): ${if (prefs.getBoolean("auto_night", true)) "ВКЛ" else "ВЫКЛ"}" else "Auto-Night (23:00–06:00): ${if (prefs.getBoolean("auto_night", true)) "ON" else "OFF"}") {
                val v = !prefs.getBoolean("auto_night", true); prefs.edit().putBoolean("auto_night", v).apply(); onApplyState(); closeOverlay(root, dim)
            },
            Triple(GlassIcons.Type.WIFI, if (isRu) "Сеть: ${GlassNetHelper.getNetStatus(act, isRu)}" else "Network: ${GlassNetHelper.getNetStatus(act, isRu)}") {
                GlassNetHelper.openSystemWifi(act)
            },
            Triple(GlassIcons.Type.BLUETOOTH, "Bluetooth") { GlassNetHelper.openSystemBt(act) },
            Triple(GlassIcons.Type.RAM, if (isRu) "Очистить ОЗУ" else "Clean RAM") {
                System.gc(); GlassUiKit.showToast(act, root, GlassNetHelper.getRamText(act, isRu), GlassIcons.Type.RAM)
            },
            Triple(GlassIcons.Type.APK, if (isRu) "Установщик APK (Download)" else "APK Installer (Download)") { GlassNetHelper.openApkFolder(act) },
            Triple(GlassIcons.Type.SOUND, if (isRu) "Звук пульта: ${if (prefs.getBoolean("sound_on", true)) "ВКЛ" else "ВЫКЛ"}" else "UI Sound: ${if (prefs.getBoolean("sound_on", true)) "ON" else "OFF"}") {
                val v = !prefs.getBoolean("sound_on", true); prefs.edit().putBoolean("sound_on", v).apply(); closeOverlay(root, dim)
            },
            Triple(GlassIcons.Type.LANG, if (isRu) "Язык: Русский (сменить на EN)" else "Language: English (switch to RU)") {
                prefs.edit().putBoolean("is_ru", !isRu).apply(); act.recreate()
            }
        )
        items.forEach { (ico, label, action) ->
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding((14 * d).toInt(), (9 * d).toInt(), (14 * d).toInt(), (9 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (6 * d).toInt() }
                GlassTvStyle.applyTvFocus(this, 14)
                setOnClickListener { GlassUiKit.playClick(act, prefs.getBoolean("sound_on", true)); action() }
            }
            row.addView(GlassIcons.create(act, ico, 20f))
            row.addView(TextView(act).apply { text = label; textSize = 15f; setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, 0, 0) })
            grid.addView(row)
        }
        val scroll = ScrollView(act).apply { addView(grid) }
        card.addView(scroll, LinearLayout.LayoutParams(-1, (310 * d).toInt()))
        dim.setOnClickListener { closeOverlay(root, dim) }
        dim.addView(card, FrameLayout.LayoutParams((540 * d).toInt(), -2, Gravity.CENTER))
        root.addView(dim, FrameLayout.LayoutParams(-1, -1))
        dim.animate().alpha(1f).setDuration(300L).setInterpolator(GlassIcons.smoothCurve).start()
        card.getChildAt(1).requestFocus()
    }

    fun openApps(act: Activity, root: FrameLayout, isRu: Boolean, onPick: (String) -> Unit) {
        val d = act.resources.displayMetrics.density
        val pm = act.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .filter { it.activityInfo.packageName != act.packageName }
            .sortedBy { it.loadLabel(pm).toString().lowercase() }
        val dim = FrameLayout(act).apply { setBackgroundColor(Color.parseColor("#99040814")); alpha = 0f; setOnClickListener { closeOverlay(root, this) } }
        val card = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; background = GlassUiKit.glassBg(26f, d); setPadding((22 * d).toInt(), (18 * d).toInt(), (22 * d).toInt(), (18 * d).toInt()) }
        card.addView(TextView(act).apply { text = if (isRu) "Выберите приложение" else "Select Application"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        val list = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        apps.forEach { info ->
            val pkg = info.activityInfo.packageName
            val row = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding((12 * d).toInt(), (8 * d).toInt(), (12 * d).toInt(), (8 * d).toInt())
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = (6 * d).toInt() }
                GlassTvStyle.applyTvFocus(this, 14)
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
        setPadding((16 * d).toInt(), (6 * d).toInt(), (16 * d).toInt(), (6 * d).toInt())
        GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { onClick() }
    }

    private fun closeOverlay(root: FrameLayout, v: View) {
        v.animate().alpha(0f).setDuration(250L).setInterpolator(GlassIcons.smoothCurve).withEndAction { root.removeView(v) }.start()
    }
}
