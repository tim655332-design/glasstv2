package com.example.glasstv

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var wallpaperView: GlassWallpaperView
    private lateinit var ambientOverlay: FrameLayout
    private lateinit var weatherText: TextView
    private lateinit var clockText: TextView
    private lateinit var ambientClockText: TextView
    private lateinit var dockRow: LinearLayout

    private val prefs by lazy { getSharedPreferences("glass_os_v3", Context.MODE_PRIVATE) }
    private var isRussian = true
    private var themeIndex = 0
    private var wallIndex = 0
    private val handler = Handler(Looper.getMainLooper())

    private val ambientRunnable = Runnable {
        ambientOverlay.visibility = View.VISIBLE; ambientOverlay.alpha = 0f
        ambientOverlay.animate().alpha(1f).setDuration(900L).start()
    }

    private val clockRunnable = object : Runnable {
        override fun run() {
            val loc = if (isRussian) Locale("ru") else Locale.ENGLISH
            clockText.text = SimpleDateFormat("HH:mm • EEE, d MMM", loc).format(Date())
            ambientClockText.text = SimpleDateFormat("HH:mm", loc).format(Date())
            handler.postDelayed(this, 10000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isRussian = prefs.getBoolean("is_ru", true)
        themeIndex = prefs.getInt("theme_idx", 0)
        wallIndex = prefs.getInt("wall_idx", 0)

        val root = FrameLayout(this)
        wallpaperView = GlassWallpaperView(this)
        root.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))
        root.addView(buildMainUi(), FrameLayout.LayoutParams(-1, -1))

        val pair = GlassExtras.createAmbientOverlay(this)
        ambientOverlay = pair.first; ambientClockText = pair.second
        root.addView(ambientOverlay, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)

        GlassExtras.applyTheme(wallpaperView, themeIndex, false)
        wallpaperView.currentStyle = GlassWallpaperView.Style.values()[wallIndex]
        GlassSystemHelper.fetchUfaWeather(weatherText, isRussian)
        handler.post(clockRunnable); resetIdleTimer()
        if (!prefs.getBoolean("welcomed_v3", false)) GlassExtras.showWelcome(this, prefs) else GlassExtras.playWhoosh(this)
    }

    private fun buildMainUi(): LinearLayout {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((28 * d).toInt(), (20 * d).toInt(), (28 * d).toInt(), (22 * d).toInt()) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(ImageView(this).apply { setImageResource(R.drawable.logo); layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()).apply { marginEnd = (12 * d).toInt() } })
        top.addView(TextView(this).apply { text = "Glass OS 3.0"; textSize = 20f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) })
        top.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        weatherText = makePill("🌤 Уфа: --°") { GlassSystemHelper.fetchUfaWeather(weatherText, isRussian) }
        listOf(
            weatherText,
            makePill("🎨 Обои") { wallIndex = (wallIndex + 1) % 4; prefs.edit().putInt("wall_idx", wallIndex).apply(); wallpaperView.currentStyle = GlassWallpaperView.Style.values()[wallIndex] },
            makePill("🌓 Тема") { themeIndex = (themeIndex + 1) % 3; prefs.edit().putInt("theme_idx", themeIndex).apply(); GlassExtras.applyTheme(wallpaperView, themeIndex, true) },
            makePill("🎧 BT") { GlassSystemHelper.openBluetoothSettings(this, isRussian) },
            makePill("📶 Wi-Fi") { GlassSystemHelper.openWifiSettings(this) },
            makePill("🚀 ОЗУ") { GlassSystemHelper.optimizeMemory(this, isRussian) },
            makePill("📦 APK") { GlassSystemHelper.showApkInstaller(this, isRussian) },
            makePill(if (isRussian) "RU" else "EN") { isRussian = !isRussian; prefs.edit().putBoolean("is_ru", isRussian).apply(); recreate() }
        ).forEach { top.addView(it) }

        clockText = TextView(this).apply { textSize = 24f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, 0, 0) }
        top.addView(clockText); box.addView(top)
        box.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 0, 1f) })
        box.addView(TextView(this).apply { text = if (isRussian) "Быстрый доступ и медиа" else "Quick Media & Channels"; textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#E6FFFFFF")); setPadding((8 * d).toInt(), 0, 0, (4 * d).toInt()) })
        box.addView(GlassMediaRow.build(this, isRussian))

        dockRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, (10 * d).toInt(), 0, 0) }
        refreshDock(); box.addView(dockRow)
        return box
    }

    private fun makePill(label: String, onClick: () -> Unit): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            text = label; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
            setPadding((13 * d).toInt(), (8 * d).toInt(), (13 * d).toInt(), (8 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = (8 * d).toInt() }
            GlassTvStyle.applyTvFocus(this, radiusDp = 20f, scaleUp = 1.08f); setOnClickListener { onClick() }
        }
    }

    private fun refreshDock() {
        dockRow.removeAllViews(); val d = resources.displayMetrics.density
        for (slot in 0 until 6) {
            val savedPkg = prefs.getString("dock_pkg_$slot", null)
            val appInfo = savedPkg?.let { runCatching { packageManager.getApplicationInfo(it, 0) }.getOrNull() }
            val cell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams((130 * d).toInt(), (90 * d).toInt()).apply { marginEnd = (14 * d).toInt() } }
            cell.addView(ImageView(this).apply { layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt()); if (appInfo != null) setImageDrawable(packageManager.getApplicationIcon(appInfo)) else setImageResource(R.drawable.logo) })
            cell.addView(TextView(this).apply { text = appInfo?.let { packageManager.getApplicationLabel(it).toString() } ?: (if (isRussian) "+ Слот ${slot + 1}" else "+ Slot ${slot + 1}"); textSize = 14f; maxLines = 1; setTextColor(Color.WHITE); gravity = Gravity.CENTER })
            GlassTvStyle.applyTvFocus(cell, radiusDp = 24f, scaleUp = 1.1f)
            cell.setOnClickListener { val l = savedPkg?.let { packageManager.getLeanbackLaunchIntentForPackage(it) ?: packageManager.getLaunchIntentForPackage(it) }; if (l != null) startActivity(l) else GlassExtras.openAppPicker(this, prefs, slot, isRussian) { refreshDock() } }
            cell.setOnLongClickListener { GlassExtras.openAppPicker(this, prefs, slot, isRussian) { refreshDock() }; true }
            dockRow.addView(cell)
        }
        dockRow.addView(makePill(if (isRussian) "📱 Все" else "📱 Apps") { GlassExtras.openAppPicker(this, prefs, -1, isRussian) {} })
    }

    private fun resetIdleTimer() { if (ambientOverlay.visibility == View.VISIBLE) ambientOverlay.visibility = View.GONE; handler.removeCallbacks(ambientRunnable); handler.postDelayed(ambientRunnable, 180000L) }
    override fun dispatchKeyEvent(e: KeyEvent): Boolean { resetIdleTimer(); return super.dispatchKeyEvent(e) }
    override fun dispatchTouchEvent(e: MotionEvent): Boolean { resetIdleTimer(); return super.dispatchTouchEvent(e) }
    override fun onDestroy() { handler.removeCallbacksAndMessages(null); super.onDestroy() }
}
