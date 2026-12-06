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
                val lp = LinearLayout.LayoutParams(dp(116), dp(88))
                lp.setMargins(dp(6), 0, dp(6), 0)
                layoutParams = lp
            }

            val iconView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
            }
            val appIcon = getAppIconForSlot(slot)
            if (appIcon != null) {
                iconView.setImageDrawable(appIcon)
            } else {
                iconView.setImageResource(
                    when (slot.actionType) {
                        "installer" -> android.R.drawable.stat_sys_download
                        "all_apps" -> android.R.drawable.ic_dialog_dialer
                        "add_slot" -> android.R.drawable.ic_input_add
                        "browser" -> android.R.drawable.ic_menu_compass
                        else -> android.R.drawable.sym_def_app_icon
                    }
                )
            }

            val titleTv = TextView(this).apply {
                text = if (lang == "ru") slot.titleRu else slot.titleEn
                textSize = 12f
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, 0)
            }

            tile.addView(iconView)
            tile.addView(titleTv)
            attachSpringFocus(tile, 1.16f)

            tile.setOnClickListener { handleSlotClick(slot, index) }
            tile.setOnLongClickListener {
                if (index < 5) {
                    showAppPickerForSlot(index)
                    true
                } else {
                    false
                }
            }

            dockContainer.addView(tile)
        }
        applyThemeSmoothly()
    }

    private fun attachSpringFocus(view: View, targetScale: Float) {
        view.setOnFocusChangeListener { _, hasFocus ->
            animateFocusState(view, hasFocus, targetScale)
        }
        view.setOnHoverListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_HOVER_ENTER -> {
                    view.requestFocus()
                    animateFocusState(view, true, targetScale)
                }
                MotionEvent.ACTION_HOVER_EXIT -> {
                    animateFocusState(view, false, targetScale)
                }
            }
            false
        }
    }

    private fun animateFocusState(view: View, active: Boolean, targetScale: Float) {
        view.animate()
            .scaleX(if (active) targetScale else 1.0f)
            .scaleY(if (active) targetScale else 1.0f)
            .translationY(if (active) -dp(6).toFloat() else 0f)
            .setDuration(240)
            .setInterpolator(if (active) OvershootInterpolator(1.4f) else DecelerateInterpolator())
            .start()
    }

    private fun applyThemeSmoothly() {
        val textColor = if (themeMode == 2) Color.parseColor("#1E1B2E") else Color.parseColor("#FDF2F8")
        val bgGradient = when (themeMode) {
            0 -> intArrayOf(Color.parseColor("#2A1226"), Color.parseColor("#140916"), Color.parseColor("#08040B"))
            1 -> intArrayOf(Color.parseColor("#1E293B"), Color.parseColor("#0F172A"), Color.parseColor("#050811"))
            else -> intArrayOf(Color.parseColor("#FCE7F3"), Color.parseColor("#E0F2FE"), Color.parseColor("#F8FAFC"))
        }

        rootLayout.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, bgGradient)
        bubbleBgView.visibility = if (bubblesEnabled) View.VISIBLE else View.GONE
        bubbleBgView.setPalette(themeMode)

        updateDynamicTexts()

        dockContainer.background = createLiquidGlassDrawable(themeMode, isDock = true)

        applyTextColorRecursive(desktopLayer, textColor)
        weatherText.background = createLiquidGlassDrawable(themeMode, isDock = false)

        val topRight = (desktopLayer.getChildAt(0) as RelativeLayout).getChildAt(1) as LinearLayout
        for (i in 0 until topRight.childCount) {
            topRight.getChildAt(i).background = createLiquidGlassStateList(themeMode)
        }
        for (i in 0 until dockContainer.childCount) {
            dockContainer.getChildAt(i).background = createLiquidGlassStateList(themeMode)
        }
    }

    private fun createLiquidGlassDrawable(mode: Int, isDock: Boolean): LayerDrawable {
        val baseColors = when (mode) {
            0 -> intArrayOf(Color.parseColor("#42F472B6"), Color.parseColor("#18A855F7"))
            1 -> intArrayOf(Color.parseColor("#3338BDF8"), Color.parseColor("#146366F1"))
            else -> intArrayOf(Color.parseColor("#B3FFFFFF"), Color.parseColor("#66FCE7F3"))
        }
        val strokeColor = when (mode) {
            0 -> Color.parseColor("#66F9A8D4")
            1 -> Color.parseColor("#557DD3FC")
            else -> Color.parseColor("#CCFFFFFF")
        }
        val radius = if (isDock) dp(28).toFloat() else dp(18).toFloat()

        val base = GradientDrawable(GradientDrawable.Orientation.TL_BR, baseColors).apply {
            cornerRadius = radius
            setStroke(dp(1), strokeColor)
        }
        val topGloss = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#38FFFFFF"), Color.TRANSPARENT)
        ).apply {
            cornerRadius = radius
        }
        return LayerDrawable(arrayOf(base, topGloss))
    }

    private fun createLiquidGlassStateList(mode: Int): StateListDrawable {
        val normal = createLiquidGlassDrawable(mode, false)
        val focusedStroke = when (mode) {
            0 -> Color.parseColor("#F472B6")
            1 -> Color.parseColor("#38BDF8")
            else -> Color.parseColor("#DB2777")
        }
        val focusedFill = when (mode) {
            0 -> intArrayOf(Color.parseColor("#66F472B6"), Color.parseColor("#33C084FC"))
            1 -> intArrayOf(Color.parseColor("#5538BDF8"), Color.parseColor("#2A818CF8"))
            else -> intArrayOf(Color.parseColor("#E6FFFFFF"), Color.parseColor("#B3FBCFE8"))
        }
        val focused = GradientDrawable(GradientDrawable.Orientation.TL_BR, focusedFill).apply {
            cornerRadius = dp(18).toFloat()
            setStroke(dp(2), focusedStroke)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(android.R.attr.state_hovered), focused)
            addState(intArrayOf(android.R.attr.state_pressed), focused)
            addState(intArrayOf(), normal)
        }
    }

    private fun playBootAnimationAndSetup() {
        val splashLayer = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#110714"))
            isClickable = true
        }
        val centerLogoBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            alpha = 0f
            scaleX = 0.82f
            scaleY = 0.82f
        }
        val logoImg = ImageView(this).apply {
            setImageResource(R.drawable.logo)
            layoutParams = LinearLayout.LayoutParams(dp(140), dp(140))
        }
        val titleTv = TextView(this).apply {
            text = "Glass OS"
            textSize = 32f
            setTextColor(Color.parseColor("#FDF2F8"))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        }
        centerLogoBox.addView(logoImg)
        centerLogoBox.addView(titleTv)
        splashLayer.addView(centerLogoBox, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        rootLayout.addView(splashLayer, FrameLayout.LayoutParams(-1, -1))

        try {
            val mp = MediaPlayer.create(this, R.raw.whoosh)
            mp?.setOnCompletionListener { it.release() }
            mp?.start()
        } catch (e: Exception) {
            Log.w("GlassOS", "Sound playback skipped: ${e.message}")
        }

        centerLogoBox.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(900)
            .setInterpolator(OvershootInterpolator(1.1f))
            .withEndAction {
                handler.postDelayed({
                    splashLayer.animate().alpha(0f).setDuration(450).withEndAction {
                        rootLayout.removeView(splashLayer)
                        if (prefs.getBoolean("first_run", true)) {
                            showWelcomeSetupWizard()
                        } else {
                            dockContainer.getChildAt(0)?.requestFocus()
                        }
                    }.start()
                }, 600)
            }.start()
    }

    private fun showWelcomeSetupWizard() {
        showGlassModal(if (lang == "ru") "Привет! / Hello!" else "Hello! / Привет!") { box ->
            val sub = TextView(this).apply {
                text = "Выберите язык системы / Choose system language"
                textSize = 16f
                setTextColor(Color.parseColor("#FBCFE8"))
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(20))
            }
            box.addView(sub)

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            val ruBtn = createModalButton("🇷🇺 Русский") {
                lang = "ru"
                prefs.edit().putString("lang", "ru").putBoolean("first_run", false).apply()
                closeModal()
                rebuildDock()
            }

