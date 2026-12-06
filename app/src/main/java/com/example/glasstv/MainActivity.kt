package com.example.glasstv

import android.animation.ValueAnimator
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.media.MediaPlayer
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.*
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.*
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    private lateinit var rootLayout: FrameLayout
    private lateinit var desktopLayer: LinearLayout
    private lateinit var dockContainer: LinearLayout
    private lateinit var bubbleBgView: BubbleBackgroundView
    private lateinit var wallpaperView: ImageView
    private lateinit var ambientOverlay: FrameLayout
    private lateinit var ambientImage: ImageView
    private lateinit var modalOverlay: FrameLayout
    private lateinit var weatherText: TextView
    private lateinit var greetingText: TextView
    private lateinit var wifiBadge: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var themeMode = 0
    private var lang = "ru"
    private var bubblesEnabled = true
    private var lastActivityTime = System.currentTimeMillis()
    private var isAmbientActive = false

    private val prefs by lazy { getSharedPreferences("glass_os_prefs", Context.MODE_PRIVATE) }

    data class AppSlot(val titleRu: String, val titleEn: String, val pkg: String, val actionType: String)

    private val defaultSlots = listOf(
        AppSlot("Кинопоиск", "Kinopoisk", "ru.kinopoisk.tv", "app"),
        AppSlot("YouTube", "YouTube", "com.google.android.youtube.tv", "youtube"),
        AppSlot("Браузер", "Browser", "", "browser"),
        AppSlot("Установщик", "APK Installer", "", "installer"),
        AppSlot("Программы", "All Apps", "", "all_apps"),
        AppSlot("+ Добавить", "+ Add App", "", "add_slot")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            Log.e("GlassOS_Crash", "Uncaught error", throwable)
            handler.post { showCrashRecoveryDialog(throwable.message ?: "Unknown system error") }
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        lang = prefs.getString("lang", "ru") ?: "ru"
        themeMode = prefs.getInt("theme_mode", 0)
        bubblesEnabled = prefs.getBoolean("bubbles_enabled", true)

        buildBaseUI()
        playBootAnimationAndSetup()
        startBackgroundLoops()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        resetIdleTimer()
        if (isAmbientActive && event.action == KeyEvent.ACTION_DOWN) {
            hideAmbientMode()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        resetIdleTimer()
        if (isAmbientActive) {
            hideAmbientMode()
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun resetIdleTimer() {
        lastActivityTime = System.currentTimeMillis()
    }

    private fun buildBaseUI() {
        rootLayout = FrameLayout(this)

        wallpaperView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = 0f
        }
        rootLayout.addView(wallpaperView, FrameLayout.LayoutParams(-1, -1))

        bubbleBgView = BubbleBackgroundView(this)
        rootLayout.addView(bubbleBgView, FrameLayout.LayoutParams(-1, -1))

        desktopLayer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(36), dp(24), dp(36), dp(24))
        }

        val topBar = RelativeLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }

        val leftInfo = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        weatherText = TextView(this).apply {
            text = if (lang == "ru") "🌡 Уфа: загрузка..." else "🌡 Ufa: loading..."
            textSize = 15f
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        leftInfo.addView(weatherText)
        topBar.addView(leftInfo)

        val rightIcons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val lp = RelativeLayout.LayoutParams(-2, -2)
            lp.addRule(RelativeLayout.ALIGN_PARENT_END)
            layoutParams = lp
        }

        wifiBadge = createMiniIcon("📶", if (lang == "ru") "Сеть" else "Wi-Fi") {
            showGlassWifiDialog()
        }
        val hdmiBtn = createMiniIcon("🔌", "HDMI") { openHdmiSelector() }
        val themeBtn = createMiniIcon("🎨", if (lang == "ru") "Тема" else "Theme") {
            themeMode = (themeMode + 1) % 3
            prefs.edit().putInt("theme_mode", themeMode).apply()
            applyThemeSmoothly()
        }
        val wallBtn = createMiniIcon("🖼", if (lang == "ru") "Обои" else "Wall") {
            loadOnlineWallpaper()
        }
        val settingsBtn = createMiniIcon("⚙️", if (lang == "ru") "Опции" else "Menu") {
            showGlassSettingsDialog()
        }

        listOf(wifiBadge, hdmiBtn, themeBtn, wallBtn, settingsBtn).forEach {
            rightIcons.addView(it)
        }
        topBar.addView(rightIcons)
        desktopLayer.addView(topBar)

        val centerBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
        }

        greetingText = TextView(this).apply {
            textSize = 18f
            alpha = 0.85f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(4))
        }

        val clock = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 72f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }

        val dateClock = TextClock(this).apply {
            format24Hour = "EEEE, d MMMM"
            format12Hour = "EEEE, d MMMM"
            textSize = 18f
            alpha = 0.8f
            gravity = Gravity.CENTER
        }

        centerBox.addView(greetingText)
        centerBox.addView(clock)
        centerBox.addView(dateClock)
        desktopLayer.addView(centerBox)

        val dockWrapper = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        dockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(12), dp(18), dp(12))
            val lp = FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL)
            layoutParams = lp
        }
        dockWrapper.addView(dockContainer)
        desktopLayer.addView(dockWrapper)

        rootLayout.addView(desktopLayer, FrameLayout.LayoutParams(-1, -1))

        modalOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#99080510"))
            isClickable = true
            isFocusable = true
        }
        rootLayout.addView(modalOverlay, FrameLayout.LayoutParams(-1, -1))

        ambientOverlay = FrameLayout(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.BLACK)
        }
        ambientImage = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val ambientClock = TextClock(this).apply {
            format24Hour = "HH:mm"
            textSize = 48f
            setTextColor(Color.WHITE)
            setShadowLayer(12f, 0f, 4f, Color.BLACK)
            val lp = FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START)
            lp.setMargins(dp(40), 0, 0, dp(32))
            layoutParams = lp
        }
        ambientOverlay.addView(ambientImage, FrameLayout.LayoutParams(-1, -1))
        ambientOverlay.addView(ambientClock)
        rootLayout.addView(ambientOverlay, FrameLayout.LayoutParams(-1, -1))

        setContentView(rootLayout)
        rebuildDock()
        applyThemeSmoothly()
    }

    private fun createMiniIcon(emoji: String, label: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = "$emoji $label"
            textSize = 13f
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            setPadding(dp(12), dp(8), dp(12), dp(8))
            val lp = LinearLayout.LayoutParams(-2, -2)
            lp.setMargins(dp(6), 0, 0, 0)
            layoutParams = lp
            attachSpringFocus(this, 1.12f)
            setOnClickListener { onClick() }
        }
    }

    private fun rebuildDock() {
        dockContainer.removeAllViews()
        val slots = loadUserSlots()

        slots.forEachIndexed { index, slot ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                isFocusable = true
                isClickable = true
                setPadding(dp(14), dp(10), dp(14), dp(10))
