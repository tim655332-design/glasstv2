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
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private lateinit var rootLayout: FrameLayout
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
        ambientOverlay.visibility = View.VISIBLE
        ambientOverlay.alpha = 0f
        ambientOverlay.animate().alpha(1f).setDuration(900L).start()
    }

    private val clockRunnable = object : Runnable {
        override fun run() {
            val loc = if (isRussian) Locale("ru") else Locale.ENGLISH
            val timeStr = SimpleDateFormat("HH:mm", loc).format(Date())
            val dateStr = SimpleDateFormat("EEE, d MMM", loc).format(Date())
            clockText.text = "$timeStr • $dateStr"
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

        applyTheme(false)
        wallpaperView.currentStyle = GlassWallpaperView.Style.values()[wallIndex]
        GlassSystemHelper.fetchUfaWeather(weatherText, isRussian)
        handler.post(clockRunnable)
        resetIdleTimer()

        if (!prefs.getBoolean("welcomed_v3", false)) showWelcome() else playWhoosh()
    }

    private fun buildMainUi() {
        val d = resources.displayMetrics.density
        val mainBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((28 * d).toInt(), (20 * d).toInt(), (28 * d).toInt(), (22 * d).toInt())
        }

        val topBar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.logo)
            layoutParams = LinearLayout.LayoutParams((44 * d).toInt(), (44 * d).toInt()).apply { marginEnd = (12 * d).toInt() }
        }
        val title = TextView(this).apply { text = "Glass OS 3.0"; textSize = 20f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE) }
        topBar.addView(logo)
        topBar.addView(title)
        topBar.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })

        weatherText = makePill("🌤 Уфа: --°") { GlassSystemHelper.fetchUfaWeather(weatherText, isRussian) }
        val pills = listOf(
            weatherText,
            makePill("🎨 Обои") { wallIndex = (wallIndex + 1) % 4; prefs.edit().putInt("wall_idx", wallIndex).apply(); wallpaperView.currentStyle = GlassWallpaperView.Style.values()[wallIndex] },
            makePill("🌓 Тема") { themeIndex = (themeIndex + 1) % 3; prefs.edit().putInt("theme_idx", themeIndex).apply(); applyTheme(true) },
            makePill("🎧 BT") { GlassSystemHelper.openBluetoothSettings(this, isRussian) },
            makePill("📶 Wi-Fi") { GlassSystemHelper.openWifiSettings(this) },
            makePill("🚀 ОЗУ") { GlassSystemHelper.optimizeMemory(this, isRussian) },
            makePill("📦 APK") { GlassSystemHelper.showApkInstaller(this, isRussian) },
            makePill(if (isRussian) "RU" else "EN") { isRussian = !isRussian; prefs.edit().putBoolean("is_ru", isRussian).apply(); recreate() }
        )
        pills.forEach { topBar.addView(it) }

        clockText = TextView(this).apply { textSize = 24f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE); setPadding((12 * d).toInt(), 0, 0, 0) }
        topBar.addView(clockText)
        mainBox.addView(topBar)
        mainBox.addView(View(this).apply { layoutParams = LinearLayout.LayoutParams(1, 0, 1f) })

        val mediaLabel = TextView(this).apply {
            text = if (isRussian) "Быстрый доступ и медиа" else "Quick Media & Channels"
            textSize = 18f; setTypeface(null, Typeface.BOLD); setTextColor(Color.parseColor("#E6FFFFFF"))
            setPadding((8 * d).toInt(), 0, 0, (4 * d).toInt())
        }
        mainBox.addView(mediaLabel)
        mainBox.addView(GlassMediaRow.build(this, isRussian))

        dockRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER; setPadding(0, (10 * d).toInt(), 0, 0) }
        refreshDock()
        mainBox.addView(dockRow)
        rootLayout.addView(mainBox, FrameLayout.LayoutParams(-1, -1))
    }

    private fun makePill(label: String, onClick: () -> Unit): TextView {
        val d = resources.displayMetrics.density
        return TextView(this).apply {
            text = label; textSize = 15f; setTypeface(null, Typeface.BOLD); setTextColor(Color.WHITE)
            setPadding((13 * d).toInt(), (8 * d).toInt(), (13 * d).toInt(), (8 * d).toInt())
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply { marginEnd = (8 * d).toInt() }
            GlassTvStyle.applyTvFocus(this, radiusDp = 20f, scaleUp = 1.08f)
            setOnClickListener { onClick() }
        }
    }

    private fun refreshDock() {
        dockRow.removeAllViews()
        val d = resources.displayMetrics.density
        for (slot in 0 until 6) {
            val savedPkg = prefs.getString("dock_pkg_$slot", null)
            val appInfo = savedPkg?.let { runCatching { packageManager.getApplicationInfo(it, 0) }.getOrNull() }
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams((130 * d).toInt(), (90 * d).toInt()).apply { marginEnd = (14 * d).toInt() }
            }
            val icon = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt())
                if (appInfo != null) setImageDrawable(packageManager.getApplicationIcon(appInfo)) else setImageResource(R.drawable.logo)
            }
            val name = TextView(this).apply {
                text = appInfo?.let { packageManager.getApplicationLabel(it).toString() } ?: (if (isRussian) "+ Слот ${slot + 1}" else "+ Slot ${slot + 1}")
                textSize = 14f; maxLines = 1; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            }
            box.addView(icon); box.addView(name)
            GlassTvStyle.applyTvFocus(box, radiusDp = 24f, scaleUp = 1.1f)
            box.setOnClickListener {
                val launch = savedPkg?.let { packageManager.getLeanbackLaunchIntentForPackage(it) ?: packageManager.getLaunchIntentForPackage(it) }
                if (launch != null) startActivity(launch) else openAppPicker(slot)
            }
            box.setOnLongClickListener { openAppPicker(slot); true }
            dockRow.addView(box)
        }
        dockRow.addView(makePill(if (isRussian) "📱 Все" else "📱 Apps") { openAppPicker(-1) })
    }

    private fun openAppPicker(slot: Int) {
        val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .sortedBy { it.loadLabel(packageManager).toString() }
        val names = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle(if (slot >= 0) (if (isRussian) "Слот ${slot + 1}" else "Slot ${slot + 1}") else (if (isRussian) "Все приложения" else "All Apps"))
            .setItems(names) { _, which ->
                val pkg = apps[which].activityInfo.packageName
                if (slot >= 0) { prefs.edit().putString("dock_pkg_$slot", pkg).apply(); refreshDock() }
                else (packageManager.getLeanbackLaunchIntentForPackage(pkg) ?: packageManager.getLaunchIntentForPackage(pkg))?.let { startActivity(it) }
            }.show()
    }

    private fun applyTheme(animate: Boolean) {
        val applyColors = {
            when (themeIndex) {
                0 -> { wallpaperView.baseBgColors = intArrayOf(Color.parseColor("#0B1021"), Color.parseColor("#182848")); wallpaperView.accentColors = intArrayOf(Color.parseColor("#6600F5D4"), Color.parseColor("#663A86FF"), Color.parseColor("#667B2CBF")) }
                1 -> { wallpaperView.baseBgColors = intArrayOf(Color.parseColor("#2B193D"), Color.parseColor("#5C2A5A")); wallpaperView.accentColors = intArrayOf(Color.parseColor("#77FF70A6"), Color.parseColor("#66FF9770"), Color.parseColor("#66E0AAFF")) }
                2 -> { wallpaperView.baseBgColors = intArrayOf(Color.parseColor("#64748B"), Color.parseColor("#94A3B8")); wallpaperView.accentColors = intArrayOf(Color.parseColor("#55CBD5E1"), Color.parseColor("#557DD3FC"), Color.parseColor("#55A5B4FC")) }
            }
