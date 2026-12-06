package com.example.glasstv

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaPlayer
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var wallpaperView: GlassWallpaperView
    private lateinit var mainUiContainer: LinearLayout
    private lateinit var ambientOverlay: FrameLayout
    private lateinit var weatherText: TextView
    private lateinit var clockText: TextView
    private lateinit var ambientClockText: TextView
    private lateinit var dockRow: LinearLayout

    private val prefs by lazy { getSharedPreferences("glass_os_v3", Context.MODE_PRIVATE) }
    private var isRussian = true
    private var themeIndex = 0 // 0 = Night, 1 = Pearl, 2 = Soft Mist
    private var wallIndex = 0  // 0 = Aurora, 1 = Spheres, 2 = Space, 3 = Sunset

    private val handler = Handler(Looper.getMainLooper())
    private val idleTimeoutMs = 3 * 60 * 1000L

    private val ambientRunnable = Runnable {
        ambientOverlay.visibility = View.VISIBLE
        ambientOverlay.alpha = 0f
        ambientOverlay.animate().alpha(1f).setDuration(900L).start()
    }

    private val clockRunnable = object : Runnable {
        override fun run() {
            val locale = if (isRussian) Locale("ru") else Locale.ENGLISH
            val timeStr = SimpleDateFormat("HH:mm", locale).format(Date())
            val dateStr = SimpleDateFormat("EEE, d MMM", locale).format(Date())
            clockText.text = "$timeStr  •  $dateStr"
            ambientClockText.text = timeStr
            handler.postDelayed(this, 10000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isRussian = prefs.getBoolean("is_ru", true)
        themeIndex = prefs.getInt("theme_idx", 0)
        wallIndex = prefs.getInt("wall_idx", 0)

        rootLayout = FrameLayout(this)
        wallpaperView = GlassWallpaperView(this)
        rootLayout.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))

        buildMainUi()
        buildAmbientOverlay()
        setContentView(rootLayout)

        applyTheme(animate = false)
        applyWallpaperStyle()
        GlassSystemHelper.fetchUfaWeather(weatherText, isRussian)
        handler.post(clockRunnable)
        resetIdleTimer()

        if (!prefs.getBoolean("welcomed_v3", false)) {
            showSplashAndLanguage()
        } else {
            playWhoosh()
        }
    }

    private fun buildMainUi() {
        val d = resources.displayMetrics.density
        mainUiContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((28 * d).toInt(), (20 * d).toInt(), (28 * d).toInt(), (22 * d).toInt())
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val logoView = ImageView(this).apply {
            setImageResource(R.drawable.logo)
            layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()).apply { marginEnd = (12 * d).toInt() }
        }
        val brandTitle = TextView(this).apply {
            text = "Glass OS 3.0"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        topBar.addView(logoView)
        topBar.addView(brandTitle)

        val spacer = View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
        topBar.addView(spacer)

        weatherText = makePill("🌤 Уфа: --°") { GlassSystemHelper.fetchUfaWeather(weatherText, isRussian) }
        val wallBtn = makePill("🎨 Обои") { cycleWallpaper() }
        val themeBtn = makePill("🌓 Тема") { cycleTheme() }
        val btBtn = makePill("🎧 BT") { GlassSystemHelper.openBluetoothSettings(this, isRussian) }
        val wifiBtn = makePill("📶 Wi-Fi") { GlassSystemHelper.openWifiSettings(this) }
        val ramBtn = makePill("🚀 ОЗУ") { GlassSystemHelper.optimizeMemory(this, isRussian) }
        val apkBtn = makePill("📦 APK") { GlassSystemHelper.showApkInstaller(this, isRussian) }
        val langBtn = makePill(if (isRussian) "RU" else "EN") { toggleLanguage() }

        listOf(weatherText, wallBtn, themeBtn, btBtn, wifiBtn, ramBtn, apkBtn, langBtn).forEach { topBar.addView(it) }

        clockText = TextView(this).apply {
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding((14 * d).toInt(), 0, 0, 0)
        }
        topBar.addView(clockText)
        mainUiContainer.addView(topBar)

        mainUiContainer.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 0, 1f) })

        val mediaTitle = TextView(this).apply {
            text = if (isRussian) "Быстрый доступ и медиа" else "Quick Media & Channels"
            textSize = 18f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#E6FFFFFF"))
            setPadding((8 * d).toInt(), 0, 0, (4 * d).toInt())
        }
        mainUiContainer.addView(mediaTitle)
        mainUiContainer.addView(GlassMediaRow.build(this, isRussian))

        dockRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, (10 * d).toInt(), 0, 0)
        }
        refreshDock()
        mainUiContainer.addView(dockRow)

        rootLayout.addView(mainUiContainer, FrameLayout.LayoutParams(-1, -1))
    }

    private fun makePill(label: String, onClick: () -> Unit): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            text = label
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.WHITE)
            setPadding((14 * d).toInt(), (8 * d).toInt(), (14 * d).toInt(), (8 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = (8 * d).toInt() }
            GlassTvStyle.applyTvFocus(this, radiusDp = 20f, scaleUp = 1.08f)
            setOnClickListener { onClick() }
        }
    }

    private fun refreshDock() {
        dockRow.removeAllViews()
        val d = resources.displayMetrics.density
        val pm = packageManager

        for (slot in 0 until 6) {
            val savedPkg = prefs.getString("dock_pkg_$slot", null)
            val appInfo = savedPkg?.let { runCatching { pm.getApplicationInfo(it, 0) }.getOrNull() }

            val slotBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams((132 * d).toInt(), (92 * d).toInt()).apply { marginEnd = (14 * d).toInt() }
            }
            val icon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt())
                if (appInfo != null) setImageDrawable(pm.getApplicationIcon(appInfo)) else setImageResource(R.drawable.logo)
            }
            val name = TextView(this).apply {
                text = appInfo?.let { pm.getApplicationLabel(it).toString() } ?: (if (isRussian) "+ Слот ${slot + 1}" else "+ Slot ${slot + 1}")
                textSize = 14f
                maxLines = 1
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding((6 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), 0)
            }
            slotBox.addView(icon)
            slotBox.addView(name)
            GlassTvStyle.applyTvFocus(slotBox, radiusDp = 24f, scaleUp = 1.1f)

            slotBox.setOnClickListener {
                if (savedPkg != null) {
                    val launch = pm.getLeanbackLaunchIntentForPackage(savedPkg) ?: pm.getLaunchIntentForPackage(savedPkg)
                    if (launch != null) startActivity(launch) else pickAppForSlot(slot)
                } else {
                    pickAppForSlot(slot)
                }
            }
            slotBox.setOnLongClickListener {
                pickAppForSlot(slot)
                true
            }
            dockRow.addView(slotBox)
        }

        val allAppsBtn = makePill(if (isRussian) "📱 Все" else "📱 Apps") { showAllAppsDialog() }
        dockRow.addView(allAppsBtn)
    }

    private fun pickAppForSlot(slot: Int) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0).sortedBy { it.loadLabel(pm).toString() }
        val names = apps.map { it.loadLabel(pm).toString() }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle(if (isRussian) "Выберите программу для слота ${slot + 1}" else "Choose app for slot ${slot + 1}")
            .setItems(names) { _, which ->
                prefs.edit().putString("dock_pkg_$slot", apps[which].activityInfo.packageName).apply()
                refreshDock()
            }
            .show()
    }

    private fun showAllAppsDialog() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0).sortedBy { it.loadLabel(pm).toString() }
