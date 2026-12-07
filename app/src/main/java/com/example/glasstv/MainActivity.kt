package com.example.glasstv

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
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
    private lateinit var weatherTv: TextView
    private lateinit var wPill: LinearLayout
    private lateinit var dock: LinearLayout
    private val h = Handler(Looper.getMainLooper())
    private var tzId = "Asia/Yekaterinburg"
    private var isAmbient = false
    private val idleRun = Runnable { setAmbient(true) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("glass_os_v4", MODE_PRIVATE)
        val d = resources.displayMetrics.density
        val isRu = prefs.getBoolean("is_ru", true)

        root = FrameLayout(this)
        wp = GlassWallpaperView(this).apply { mode = prefs.getInt("wp_mode", 0) }
        root.addView(wp, FrameLayout.LayoutParams(-1, -1))

        uiLayer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((28 * d).toInt(), (18 * d).toInt(), (28 * d).toInt(), (18 * d).toInt()) }
        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val logo = ImageView(this).apply { setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.CENTER_CROP; layoutParams = LinearLayout.LayoutParams((36 * d).toInt(), (36 * d).toInt()); background = GlassUiKit.glassBg(11f, d, false); clipToOutline = true }
        topBar.addView(logo)
        topBar.addView(TextView(this).apply { text = "Glass OS"; textSize = 19f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding((10 * d).toInt(), 0, 0, 0); layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })

        topBar.addView(GlassUiKit.createClockDial(this, 38f, tzId))
        clockTv = TextView(this).apply { textSize = 22f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); gravity = Gravity.END; setPadding((10 * d).toInt(), 0, (12 * d).toInt(), 0) }
        topBar.addView(clockTv)

        val gearBtn = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt())
            GlassTvStyle.applyTvFocus(this, 16)
            setOnClickListener { openMenu() }
        }
        gearBtn.addView(GlassIcons.create(this, GlassIcons.Type.GEAR, 24f), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        topBar.addView(gearBtn)
        uiLayer.addView(topBar, LinearLayout.LayoutParams(-1, -2))

        uiLayer.addView(View(this), LinearLayout.LayoutParams(-1, 0, 1f))
        val bottomRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM }
        wPill = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding((14 * d).toInt(), (8 * d).toInt(), (16 * d).toInt(), (8 * d).toInt()) }
        wPill.addView(GlassIcons.create(this, GlassIcons.Type.WEATHER, 18f))
        weatherTv = TextView(this).apply { text = if (isRu) "Загрузка..." else "Loading..."; textSize = 14f; setTextColor(Color.WHITE); setPadding((8 * d).toInt(), 0, 0, 0) }
        wPill.addView(weatherTv)
        bottomRow.addView(wPill)

        bottomRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        dock = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding((10 * d).toInt(), (8 * d).toInt(), (10 * d).toInt(), (8 * d).toInt()) }
        buildDock(dock, d, isRu)
        bottomRow.addView(dock)
        bottomRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        uiLayer.addView(bottomRow, LinearLayout.LayoutParams(-1, -2))
        root.addView(uiLayer, FrameLayout.LayoutParams(-1, -1))

        ambientLayer = FrameLayout(this).apply { alpha = 0f; visibility = View.GONE }
        ambientClockTv = TextView(this).apply { textSize = 68f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) }
        ambientLayer.addView(ambientClockTv, FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { leftMargin = (42 * d).toInt(); bottomMargin = (34 * d).toInt() })
        root.addView(ambientLayer, FrameLayout.LayoutParams(-1, -1))

        setContentView(root)
        applyThemeState(d)
        GlassHelloView.attach(this, root, prefs, tzId) { ru ->
            GlassNetHelper.syncLocationAndWeather(prefs, ru) { wTxt, tz -> runOnUiThread { weatherTv.text = wTxt; tzId = tz; applyThemeState(d) } }
            gearBtn.requestFocus()
            resetIdle()
        }
        startClockLoop(d)
    }

    private fun buildDock(dock: LinearLayout, d: Float, isRu: Boolean) {
        dock.removeAllViews()
        for (i in 0 until 6) {
            val pkg = prefs.getString("slot_$i", null)
            val slot = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams((50 * d).toInt(), (50 * d).toInt()).apply { marginEnd = (6 * d).toInt() }; GlassTvStyle.applyTvFocus(this, 14) }
            val info = pkg?.let { runCatching { packageManager.getApplicationInfo(it, 0) }.getOrNull() }
            if (info != null) {
                slot.addView(ImageView(this).apply { setImageDrawable(info.loadIcon(packageManager)); scaleType = ImageView.ScaleType.FIT_CENTER; setPadding((7 * d).toInt(), (7 * d).toInt(), (7 * d).toInt(), (7 * d).toInt()) })
                slot.setOnClickListener { GlassUiKit.playClick(this, prefs.getBoolean("sound_on", true)); packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) } }
            } else {
                slot.addView(GlassIcons.create(this, GlassIcons.Type.PLUS, 20f), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                slot.setOnClickListener { GlassDialogs.openApps(this, root, isRu) { p -> prefs.edit().putString("slot_$i", p).apply(); buildDock(dock, d, isRu) } }
            }
            slot.setOnLongClickListener { GlassDialogs.openApps(this, root, isRu) { p -> prefs.edit().putString("slot_$i", p).apply(); buildDock(dock, d, isRu) }; true }
            dock.addView(slot)
        }
        val allBtn = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams((50 * d).toInt(), (50 * d).toInt()); GlassTvStyle.applyTvFocus(this, 14); setOnClickListener { GlassDialogs.openApps(this@MainActivity, root, isRu) { p -> packageManager.getLaunchIntentForPackage(p)?.let { startActivity(it) } } } }
        allBtn.addView(GlassIcons.create(this, GlassIcons.Type.APPS, 20f), FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        dock.addView(allBtn)
    }

    private fun openMenu() = GlassDialogs.openSettings(this, root, prefs, wp, prefs.getBoolean("is_ru", true)) { applyThemeState(resources.displayMetrics.density) }

    private fun applyThemeState(d: Float) {
        val hr = Calendar.getInstance(TimeZone.getTimeZone(tzId)).get(Calendar.HOUR_OF_DAY)
        val autoNight = prefs.getBoolean("auto_night", true) && (hr >= 23 || hr < 6)
        val mode = if (autoNight) 0 else prefs.getInt("theme_mode", 0)
        val pillColor = when (mode) {
            1 -> Color.parseColor("#665C2B4A")
            2 -> Color.parseColor("#55334155")
            else -> Color.parseColor("#CC0F172A")
        }
        wPill.background = GlassUiKit.glassBg(18f, d).apply { setColor(pillColor) }
        dock.background = GlassUiKit.glassBg(24f, d).apply { setColor(pillColor) }
        uiLayer.alpha = if (autoNight) 0.80f else 1f
    }

    private fun startClockLoop(d: Float) {
        val r = object : Runnable {
            override fun run() {
                val tz = TimeZone.getTimeZone(tzId)
                val tStr = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = tz }.format(Date())
                val dStr = SimpleDateFormat("d MMM", Locale.getDefault()).apply { timeZone = tz }.format(Date())
                clockTv.text = "$tStr\n$dStr"; ambientClockTv.text = tStr; applyThemeState(d)
                h.postDelayed(this, 10000L)
            }
        }; r.run()
    }

    private fun setAmbient(on: Boolean) {
        if (isAmbient == on) return; isAmbient = on
        uiLayer.animate().alpha(if (on) 0f else 1f).setDuration(600L).setInterpolator(GlassIcons.smoothCurve).start()
        ambientLayer.visibility = View.VISIBLE
        ambientLayer.animate().alpha(if (on) 1f else 0f).setDuration(600L).setInterpolator(GlassIcons.smoothCurve).withEndAction { if (!on) ambientLayer.visibility = View.GONE }.start()
    }

    private fun resetIdle() { setAmbient(false); h.removeCallbacks(idleRun); h.postDelayed(idleRun, 180000L) }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (e.action == KeyEvent.ACTION_DOWN) {
            if (isAmbient) { resetIdle(); return true }
            resetIdle()
            if (e.keyCode == KeyEvent.KEYCODE_BACK && root.childCount <= 3) { setAmbient(true); return true }
        }
        return super.dispatchKeyEvent(e)
    }
}
