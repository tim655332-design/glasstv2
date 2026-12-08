package com.example.glasstv

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.view.*
import android.widget.*
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var root: FrameLayout
    private lateinit var uiLayer: LinearLayout
    private lateinit var ambientLayer: FrameLayout
    private lateinit var wp: GlassWallpaperView
    private lateinit var clockTv: TextView
    private lateinit var ambientClockTv: TextView
    private lateinit var ambientSubTv: TextView
    private lateinit var weatherTv: TextView
    private lateinit var wPill: LinearLayout
    private lateinit var dock: LinearLayout
    private val h = Handler(Looper.getMainLooper())
    private var tzId = "Asia/Yekaterinburg"
    private var isAmbient = false
    private val idleRun = Runnable { setAmbient(true) }
    private val carouselRun = object : Runnable { override fun run() { if (isAmbient && wp.mode != 16) { wp.mode = (wp.mode + 1) % 16; updateAmbSub(); h.postDelayed(this, 90000L) } } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("glass_os_v4", MODE_PRIVATE)
        val d = resources.displayMetrics.density; val ru = prefs.getBoolean("is_ru", true)

        root = FrameLayout(this)
        GlassDevMenu.installCrashGuard(this, root, prefs, ru)
        if (Build.VERSION.SDK_INT >= 23) requestPermissions(arrayOf("android.permission.READ_EXTERNAL_STORAGE", "android.permission.READ_MEDIA_AUDIO", "android.permission.RECORD_AUDIO"), 1)
        val rare = GlassWallpaperView.rollSecret()
        wp = GlassWallpaperView(this).apply { mode = if (rare) 16 else prefs.getInt("wp_mode", 0) }
        root.addView(wp, FrameLayout.LayoutParams(-1, -1))

        uiLayer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((36*d).toInt(), (24*d).toInt(), (36*d).toInt(), (26*d).toInt()) }
        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        top.addView(ImageView(this).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP; layoutParams = lp((42*d).toInt(), (42*d).toInt()); background = GlassUiKit.glassBg(12f, d, false); clipToOutline = true })
        top.addView(TextView(this).apply { text = "Glass OS"; textSize = 22f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding((12*d).toInt(), 0, 0, 0); layoutParams = lp(0, -2, 1f) })
        val dial = GlassUiKit.createClockDial(this, 46f, tzId).apply { GlassTvStyle.applyTvFocus(this, 23); setOnClickListener { GlassUiKit.playClick(this@MainActivity, true); GlassFortuneBox.show(this@MainActivity, root, prefs.getBoolean("is_ru", true)) } }
        top.addView(dial)
        clockTv = TextView(this).apply { textSize = 30f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.END; setPadding((12*d).toInt(), 0, (16*d).toInt(), 0) }
        top.addView(clockTv)

        val gear = FrameLayout(this).apply { layoutParams = lp((46*d).toInt(), (46*d).toInt()); GlassTvStyle.applyTvFocus(this, 16); setOnClickListener { openMenu() }; setOnLongClickListener { GlassDevMenu.open(this@MainActivity, root, prefs, wp, prefs.getBoolean("is_ru", true)) { setAmbient(true) }; true } }
        gear.addView(GlassIcons.create(this, GlassIcons.Type.GEAR, 24f), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        top.addView(gear); uiLayer.addView(top, lp(-1, -2))

        var pBar: LinearLayout? = null
        val hideMusic = { pBar?.animate()?.alpha(0f)?.setDuration(300L)?.withEndAction { pBar?.visibility = View.GONE }?.start() }
        pBar = GlassPioneerBar.create(this, root, ru) { hideMusic() }.apply { visibility = View.GONE; alpha = 0f }
        val noteBtn = TextView(this).apply {
            text = "♪"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.CENTER
            layoutParams = lp((46*d).toInt(), (38*d).toInt()).apply { topMargin = (8*d).toInt() }
            GlassTvStyle.applyTvFocus(this, 14)
            setOnClickListener { GlassUiKit.playClick(this@MainActivity, true); if (pBar?.visibility == View.VISIBLE) hideMusic() else { pBar?.visibility = View.VISIBLE; pBar?.animate()?.alpha(1f)?.setDuration(300L)?.start() } }
        }
        val rightCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.END }
        rightCol.addView(noteBtn); rightCol.addView(GlassPioneerBar.createPulseBadge(this, ru), lp(-2, -2).apply { topMargin = (8*d).toInt() })
        val musicRow = LinearLayout(this).apply { gravity = Gravity.TOP }
        musicRow.addView(View(this), lp(0, 1, 1f)); musicRow.addView(pBar, lp(-2, -2).apply { topMargin = (8*d).toInt(); rightMargin = (12*d).toInt() }); musicRow.addView(rightCol)
        uiLayer.addView(musicRow, lp(-1, 0, 1f))
        if (GlassWallpaperView.isNewYear()) uiLayer.addView(GlassNewYearShow.createDockGarland(this, d))
        val bot = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
        wPill = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding((16*d).toInt(), (11*d).toInt(), (18*d).toInt(), (11*d).toInt()) }
        wPill.addView(GlassIcons.create(this, GlassIcons.Type.WEATHER, 20f))
        weatherTv = TextView(this).apply { text = if (ru) "Уфа • Загрузка..." else "Ufa • Loading..."; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding((8*d).toInt(), 0, 0, 0) }
        wPill.addView(weatherTv); bot.addView(wPill); bot.addView(View(this), lp(0, 1, 1f))

        dock = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL; setPadding((14*d).toInt(), (12*d).toInt(), (14*d).toInt(), (12*d).toInt()) }
        buildDock(d, ru); bot.addView(dock); bot.addView(View(this), lp(0, 1, 1f))
        uiLayer.addView(bot, lp(-1, -2)); root.addView(uiLayer, FrameLayout.LayoutParams(-1, -1))

        ambientLayer = FrameLayout(this).apply { alpha = 0f; visibility = View.GONE }
        val ambBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ambientClockTv = TextView(this).apply { textSize = 74f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) }
        ambientSubTv = TextView(this).apply { textSize = 16f; setTextColor(0xCCFFFFFF.toInt()); setPadding((4*d).toInt(), 0, 0, 0) }
        ambBox.addView(ambientClockTv); ambBox.addView(ambientSubTv)
        ambientLayer.addView(ambBox, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = (44*d).toInt(); bottomMargin = (36*d).toInt() })
        root.addView(ambientLayer, FrameLayout.LayoutParams(-1, -1)); setContentView(root); applyTheme(d)

        GlassHelloView.attach(this, root, prefs, tzId) { isRu ->
            GlassNetHelper.syncLocationAndWeather(prefs, isRu) { wTxt, tz -> runOnUiThread { weatherTv.text = wTxt; tzId = tz; updateAmbSub(); applyTheme(d) } }
            if (rare) GlassUiKit.showToast(this, root, if (isRu) "Редкий фон: Остров Св. Елены" else "Rare Wallpaper: St. Helena", GlassIcons.Type.WALLPAPER)
            GlassNewYearShow.showDailyWish(this, root, prefs, isRu)
            gear.requestFocus(); resetIdle()
        }
        startClock(d)
    }

    private fun buildDock(d: Float, ru: Boolean) {
        dock.removeAllViews()
        for (i in 0..5) {
            val pkg = prefs.getString("slot_$i", null)
            val slot = FrameLayout(this).apply { layoutParams = lp((58*d).toInt(), (58*d).toInt()).apply { marginEnd = (10*d).toInt() }; GlassTvStyle.applyTvFocus(this, 18) }
            val info = pkg?.let { runCatching { packageManager.getApplicationInfo(it, 0) }.getOrNull() }
            if (info != null) {
                slot.addView(ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)); scaleType = ImageView.ScaleType.FIT_CENTER; setPadding((9*d).toInt(), (9*d).toInt(), (9*d).toInt(), (9*d).toInt()) })
                slot.setOnClickListener { GlassUiKit.playClick(this, prefs.getBoolean("sound_on", true)); packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) } }
            } else {
                slot.addView(GlassIcons.create(this, GlassIcons.Type.PLUS, 18f, true), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                slot.setOnClickListener { GlassDialogs.openApps(this, root, ru) { p -> prefs.edit().putString("slot_$i", p).apply(); buildDock(d, ru) } }
            }
            slot.setOnLongClickListener { GlassDialogs.openApps(this, root, ru) { p -> prefs.edit().putString("slot_$i", p).apply(); buildDock(d, ru) }; true }
            dock.addView(slot)
        }
        val all = FrameLayout(this).apply { layoutParams = lp((58*d).toInt(), (58*d).toInt()); GlassTvStyle.applyTvFocus(this, 18); setOnClickListener { GlassDialogs.openApps(this@MainActivity, root, ru) { p -> packageManager.getLaunchIntentForPackage(p)?.let { startActivity(it) } } } }
        all.addView(GlassIcons.create(this, GlassIcons.Type.APPS, 22f), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER)); dock.addView(all)
    }

    private fun lp(w: Int, h: Int, wt: Float = 0f) = LinearLayout.LayoutParams(w, h, wt)
    private fun openMenu() = GlassDialogs.openSettings(this, root, prefs, wp, prefs.getBoolean("is_ru", true)) { applyTheme(resources.displayMetrics.density) }
    private fun updateAmbSub() {
        val cd = GlassNewYearShow.getCountdownText(prefs.getBoolean("is_ru", true))
        ambientSubTv.text = if (cd != null) "${weatherTv.text}  •  $cd" else "${weatherTv.text}  •  ${GlassWallpaperView.names(prefs.getBoolean("is_ru", true))[wp.mode]}"
    }

    private fun applyTheme(d: Float) {
        val hr = Calendar.getInstance(TimeZone.getTimeZone(tzId)).get(Calendar.HOUR_OF_DAY)
        val night = prefs.getBoolean("auto_night", true) && (hr >= 23 || hr < 6)
        val ny = GlassWallpaperView.isNewYear()
        val cols = if (ny) intArrayOf(0x66065F46, 0xCC022C22.toInt()) else when (if (night) 0 else prefs.getInt("theme_mode", 0)) { 1 -> intArrayOf(0x669D4EDD, 0x335A189A); 2 -> intArrayOf(0x55CBD5E1, 0x28475569); else -> intArrayOf(0x441E293B, 0xCC090D1A.toInt()) }
        val stroke = if (ny) 0xAAFFD166.toInt() else 0x66FFFFFF
        wPill.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, cols).apply { cornerRadius = 20f * d; setStroke((1.4f * d).toInt(), stroke) }
        dock.background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, cols).apply { cornerRadius = 28f * d; setStroke((1.6f * d).toInt(), stroke) }
        uiLayer.alpha = if (night && !ny) 0.82f else 1f
    }

    private fun startClock(d: Float) {
        val r = object : Runnable { override fun run() {
            val tz = TimeZone.getTimeZone(tzId); val t = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = tz }.format(Date())
            val cd = GlassNewYearShow.getCountdownText(prefs.getBoolean("is_ru", true))
            clockTv.text = if (cd != null) "$t\n$cd" else "$t\n${SimpleDateFormat("d MMM", Locale.getDefault()).apply { timeZone = tz }.format(Date())}"
            ambientClockTv.text = t; GlassNewYearShow.checkMidnight(this@MainActivity, root, prefs.getBoolean("is_ru", true))
            applyTheme(d); h.postDelayed(this, 1000L)
        } }; r.run()
    }

    private fun setAmbient(on: Boolean) {
        if (isAmbient == on) return; isAmbient = on; h.removeCallbacks(carouselRun)
        if (on) { updateAmbSub(); h.postDelayed(carouselRun, 90000L) } else if (wp.mode != 16) wp.mode = prefs.getInt("wp_mode", 0)
        uiLayer.animate().alpha(if (on) 0f else 1f).setDuration(600L).setInterpolator(GlassIcons.smoothCurve).start()
        ambientLayer.visibility = View.VISIBLE; ambientLayer.animate().alpha(if (on) 1f else 0f).setDuration(600L).setInterpolator(GlassIcons.smoothCurve).withEndAction { if (!on) ambientLayer.visibility = View.GONE }.start()
    }

    private fun resetIdle() { setAmbient(false); h.removeCallbacks(idleRun); h.postDelayed(idleRun, 180000L) }
    override fun onDestroy() { super.onDestroy(); GlassMusicEngine.release() }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (isAmbient) { resetIdle(); return true }
            resetIdle()
            if (e.keyCode == KeyEvent.KEYCODE_BACK && root.childCount <= 3) { setAmbient(true); return true }
        }
        return super.dispatchKeyEvent(e)
    }
}
