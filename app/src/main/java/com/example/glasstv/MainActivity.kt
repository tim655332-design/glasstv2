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
            val enBtn = createModalButton("🇬🇧 English") {
                lang = "en"
                prefs.edit().putString("lang", "en").putBoolean("first_run", false).apply()
                closeModal()
                rebuildDock()
            }
            row.addView(ruBtn)
            row.addView(enBtn)
            box.addView(row)
            ruBtn.requestFocus()
        }
    }

    private fun handleSlotClick(slot: AppSlot, index: Int) {
        when (slot.actionType) {
            "youtube" -> launchFirstAvailable(listOf("com.google.android.youtube.tv", "com.liskovsoft.smarttubetv.beta", "com.liskovsoft.smarttubetv", "com.google.android.youtube"), "YouTube / SmartTube")
            "browser" -> launchFirstAvailable(listOf("com.phlox.tvwebbrowser", "com.yandex.browser", "com.android.chrome", "org.mozilla.tv.firefox"), if (lang == "ru") "Браузер" else "Browser")
            "installer" -> showApkInstallerDialog()
            "all_apps" -> showAllAppsModal()
            "add_slot" -> showAppPickerForSlot(0)
            else -> launchPackage(slot.pkg, if (lang == "ru") slot.titleRu else slot.titleEn)
        }
    }

    private fun launchPackage(pkg: String, textLabel: String) {
        if (pkg.isBlank()) {
            toast(if (lang == "ru") "Приложение не назначено" else "App not set")
            return
        }
        val intent = packageManager.getLaunchIntentForPackage(pkg)
            ?: packageManager.getLeanbackLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } else {
            toast(if (lang == "ru") "$textLabel не установлено" else "$textLabel not installed")
        }
    }

    private fun launchFirstAvailable(pkgs: List<String>, textLabel: String) {
        for (p in pkgs) {
            val intent = packageManager.getLaunchIntentForPackage(p)
                ?: packageManager.getLeanbackLaunchIntentForPackage(p)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(intent)
                return
            }
        }
        toast(if (lang == "ru") "$textLabel не найдено" else "$textLabel not found")
    }

    private fun openHdmiSelector() {
        val candidates = listOf(
            Intent("com.android.tv.action.VIEW_INPUTS"),
            Intent("android.settings.INPUT_METHOD_SETTINGS")
        )
        for (i in candidates) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(i)
                return
            } catch (_: Exception) {}
        }
        launchFirstAvailable(listOf("com.yandex.tv.input", "com.mediatek.wwtv.tvcenter"), "HDMI / TV")
    }

    private fun showGlassWifiDialog() {
        showGlassModal(if (lang == "ru") "📶 Сеть и Wi-Fi" else "📶 Network & Wi-Fi") { box ->
            val wifiMgr = applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val info = wifiMgr?.connectionInfo
            val currentSsid = info?.ssid?.replace("\"", "") ?: "Не подключено"

            val status = TextView(this).apply {
                text = if (lang == "ru") "Текущая сеть: $currentSsid" else "Current network: $currentSsid"
                textSize = 16f
                setTextColor(Color.parseColor("#FBCFE8"))
                setPadding(0, 0, 0, dp(16))
            }
            box.addView(status)

            val openSysBtn = createModalButton(if (lang == "ru") "Выбрать роутер (Системный Wi-Fi)" else "Select Router (System Wi-Fi)") {
                closeModal()
                startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            box.addView(openSysBtn)
            openSysBtn.requestFocus()
        }
    }

    private fun showApkInstallerDialog() {
        showGlassModal(if (lang == "ru") "📦 Установщик APK (Флешка и Память)" else "📦 APK Installer (USB & Storage)") { box ->
            val apkFiles = mutableListOf<File>()
            val dirs = listOf(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                Environment.getExternalStorageDirectory(),
                File("/storage")
            )
            dirs.forEach { dir ->
                try {
                    dir?.walkTopDown()?.maxDepth(3)?.filter { it.isFile && it.name.endsWith(".apk", true) }?.forEach {
                        if (apkFiles.none { existing -> existing.absolutePath == it.absolutePath }) {
                            apkFiles.add(it)
                        }
                    }
                } catch (_: Exception) {}
            }

            if (apkFiles.isEmpty()) {
                val empty = TextView(this).apply {
                    text = if (lang == "ru")
                        "Файлы .apk не найдены.\nПоложите установочный файл на USB-флешку или в папку Downloads."
                    else "No .apk files found in USB or Downloads."
                    textSize = 15f
                    setTextColor(Color.parseColor("#FBCFE8"))
                    gravity = Gravity.CENTER
                    setPadding(0, dp(10), 0, dp(16))
                }
                box.addView(empty)
            } else {
                val scroll = ScrollView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(-1, dp(220))
                }
                val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                apkFiles.forEach { file ->
                    val btn = createModalButton("📲 ${file.name}") {
                        installApkFile(file)
                    }
                    list.addView(btn)
                }
                scroll.addView(list)
                box.addView(scroll)
            }
        }
    }

    private fun installApkFile(file: File) {
        try {
            val builder = StrictMode.VmPolicy.Builder()
            StrictMode.setVmPolicy(builder.build())
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.fromFile(file), "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            toast("Ошибка установки: ${e.message}")
        }
    }

    private fun getInstalledTvApps(): List<Pair<String, String>> {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        return packageManager.queryIntentActivities(mainIntent, 0)
            .map { it.loadLabel(packageManager).toString() to it.activityInfo.packageName }
            .filter { it.second != packageName }
            .distinctBy { it.second }
            .sortedBy { it.first.lowercase() }
    }

    private fun showAllAppsModal() {
        showGlassModal(if (lang == "ru") "📱 Все приложения" else "📱 All Applications") { box ->
            val apps = getInstalledTvApps()
            val scroll = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(260))
            }
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            apps.forEach { (appTitle, pkg) ->
                val btn = createModalButton(appTitle) {
                    closeModal()
                    launchPackage(pkg, appTitle)
                }
                list.addView(btn)
            }
            scroll.addView(list)
            box.addView(scroll)
            list.getChildAt(0)?.requestFocus()
        }
    }

    private fun showAppPickerForSlot(slotIndex: Int) {
        showGlassModal(if (lang == "ru") "Выберите программу для плитки #${slotIndex + 1}" else "Pick app for slot #${slotIndex + 1}") { box ->
            val apps = getInstalledTvApps()
            val scroll = ScrollView(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, dp(260))
            }
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            apps.forEach { (appTitle, pkg) ->
                val btn = createModalButton(appTitle) {
                    saveCustomSlot(slotIndex, AppSlot(appTitle, appTitle, pkg, "app"))
                    closeModal()
                    rebuildDock()
                }
                list.addView(btn)
            }
            scroll.addView(list)
            box.addView(scroll)
            list.getChildAt(0)?.requestFocus()
        }
        }
    private fun showGlassSettingsDialog() {
        showGlassModal(if (lang == "ru") "⚙️ Настройки Glass OS 2.0" else "⚙️ Glass OS 2.0 Settings") { box ->
            val ramBtn = createModalButton(getRamLabel()) {
                System.gc()
                toast(if (lang == "ru") "Память оптимизирована!" else "RAM optimized!")
                closeModal()
            }
            val bubbleBtn = createModalButton(
                if (lang == "ru") "Живые пузыри: ${if (bubblesEnabled) "ВКЛ" else "ВЫКЛ"}"
                else "Live Bubbles: ${if (bubblesEnabled) "ON" else "OFF"}"
            ) {
                bubblesEnabled = !bubblesEnabled
                prefs.edit().putBoolean("bubbles_enabled", bubblesEnabled).apply()
                applyThemeSmoothly()
                closeModal()
            }
            val replayWelcomeBtn = createModalButton(
                if (lang == "ru") "✨ Показать экран приветствия заново" else "✨ Replay Welcome Screen"
            ) {
                closeModal()
                showWelcomeSetupWizard()
            }
            val sysSettingsBtn = createModalButton(
                if (lang == "ru") "🔧 Системные настройки Android" else "🔧 Android System Settings"
            ) {
                closeModal()
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }

            listOf(ramBtn, bubbleBtn, replayWelcomeBtn, sysSettingsBtn).forEach { box.addView(it) }
            ramBtn.requestFocus()
        }
    }

    private fun getRamLabel(): String {
        val actManager = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actManager.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024 * 1024)
        return if (lang == "ru") "🚀 Очистить ОЗУ (Свободно: $availMb МБ)" else "🚀 Clean RAM (Free: $availMb MB)"
    }

    private fun showCrashRecoveryDialog(errorMsg: String) {
        showGlassModal("🛡️ Защита от сбоев Glass OS") { box ->
            val info = TextView(this).apply {
                text = "Произошёл внутренний сбой:\n$errorMsg"
                textSize = 14f
                setTextColor(Color.parseColor("#FDA4AF"))
                setPadding(0, 0, 0, dp(16))
            }
            val restartBtn = createModalButton("🔄 Перезапустить Glass OS") {
                recreate()
            }
            val androidBtn = createModalButton("⚙️ Настройки Android") {
                startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            box.addView(info)
            box.addView(restartBtn)
            box.addView(androidBtn)
            restartBtn.requestFocus()
        }
    }

    private fun showGlassModal(title: String, contentBuilder: (LinearLayout) -> Unit) {
        modalOverlay.removeAllViews()
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(24), dp(28), dp(24))
            background = createLiquidGlassDrawable(0, isDock = true)
            val lp = FrameLayout.LayoutParams(dp(520), -2, Gravity.CENTER)
            layoutParams = lp
        }
        val titleTv = TextView(this).apply {
            text = title
            textSize = 21f
            setTextColor(Color.parseColor("#FDF2F8"))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, 0, 0, dp(14))
        }
        card.addView(titleTv)
        contentBuilder(card)

        val closeBtn = createModalButton(if (lang == "ru") "Закрыть" else "Close") { closeModal() }
        card.addView(closeBtn)

        modalOverlay.addView(card)
        modalOverlay.visibility = View.VISIBLE
        card.alpha = 0f
        card.scaleX = 0.9f
        card.scaleY = 0.9f
        card.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).start()
    }

    private fun closeModal() {
        modalOverlay.visibility = View.GONE
        modalOverlay.removeAllViews()
        dockContainer.getChildAt(0)?.requestFocus()
    }

    private fun createModalButton(textLabel: String, onClick: () -> Unit): TextView {
        return TextView(this).apply {
            text = textLabel
            textSize = 15f
            setTextColor(Color.parseColor("#FDF2F8"))
            gravity = Gravity.CENTER
            isFocusable = true
            isClickable = true
            setPadding(dp(18), dp(10), dp(18), dp(10))
            background = createLiquidGlassStateList(0)
            val lp = LinearLayout.LayoutParams(-1, -2)
            lp.setMargins(dp(4), dp(5), dp(4), dp(5))
            layoutParams = lp
            attachSpringFocus(this, 1.04f)
            setOnClickListener { onClick() }
        }
    }

    private fun loadOnlineWallpaper() {
        toast(if (lang == "ru") "Загружаем новые обои..." else "Loading wallpaper...")
        thread {
            try {
                val url = URL("https://picsum.photos")
                val conn = url.openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 5000
                val bmp = BitmapFactory.decodeStream(conn.inputStream)
                if (bmp != null) {
                    handler.post {
                        wallpaperView.setImageBitmap(bmp)
                        wallpaperView.animate().alpha(0.45f).setDuration(600).start()
                    }
                }
            } catch (_: Exception) {
                handler.post { toast(if (lang == "ru") "Нет сети для обоев" else "No network") }
            }
        }
    }
    private fun showAmbientMode() {
        if (isAmbientActive || modalOverlay.visibility == View.VISIBLE) return
        isAmbientActive = true
        ambientOverlay.alpha = 0f
        ambientOverlay.visibility = View.VISIBLE
        ambientOverlay.animate().alpha(1f).setDuration(800).start()
        cycleAmbientPhoto()
    }

    private fun hideAmbientMode() {
        isAmbientActive = false
        ambientOverlay.animate().alpha(0f).setDuration(300).withEndAction {
            ambientOverlay.visibility = View.GONE
        }.start()
    }

    private fun cycleAmbientPhoto() {
        if (!isAmbientActive) return
        thread {
            try {
                val conn = URL("https://picsum.photos").openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = true
                val bmp = BitmapFactory.decodeStream(conn.inputStream)
                if (bmp != null && isAmbientActive) {
                    handler.post { ambientImage.setImageBitmap(bmp) }
                }
            } catch (_: Exception) {}
        }
        handler.postDelayed({ if (isAmbientActive) cycleAmbientPhoto() }, 25_000)
    }

    private fun startBackgroundLoops() {
        val weatherRunnable = object : Runnable {
            override fun run() {
                fetchUfaWeather()
                handler.postDelayed(this, 30 * 60 * 1000L)
            }
        }
        handler.post(weatherRunnable)

        val idleCheck = object : Runnable {
            override fun run() {
                if (!isAmbientActive && System.currentTimeMillis() - lastActivityTime > 180_000L) {
                    showAmbientMode()
                }
                handler.postDelayed(this, 10_000L)
            }
        }
        handler.postDelayed(idleCheck, 15_000L)
    }

    private fun fetchUfaWeather() {
        thread {
            try {
                val url = URL("https://open-meteo.com")
                val json = JSONObject(url.readText())
                val temp = json.getJSONObject("current_weather").getDouble("temperature")
                val sign = if (temp > 0) "+" else ""
                handler.post {
                    weatherText.text = if (lang == "ru") "🌡 Уфа: $sign${temp.toInt()}°C" else "🌡 Ufa: $sign${temp.toInt()}°C"
                }
            } catch (_: Exception) {
                handler.post {
                    weatherText.text = if (lang == "ru") "🌡 Уфа: нет сети" else "🌡 Ufa: offline"
                }
            }
        }
    }

    private fun updateDynamicTexts() {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        greetingText.text = if (lang == "ru") {
            when (hour) {
                in 5..11 -> "Доброе утро"
                in 12..17 -> "Добрый день"
                in 18..22 -> "Добрый вечер"
                else -> "Доброй ночи"
            }
        } else {
            when (hour) {
                in 5..11 -> "Good Morning"
                in 12..17 -> "Good Afternoon"
                in 18..22 -> "Good Evening"
                else -> "Good Night"
            }
        }
    }

    private fun loadUserSlots(): List<AppSlot> {
        val raw = prefs.getString("custom_slots", null) ?: return defaultSlots
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                AppSlot(o.getString("ru"), o.getString("en"), o.getString("pkg"), o.getString("type"))
            }
        } catch (_: Exception) {
            defaultSlots
        }
    }

    private fun saveCustomSlot(index: Int, newSlot: AppSlot) {
        val list = loadUserSlots().toMutableList()
        if (index in list.indices) list[index] = newSlot
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("ru", s.titleRu)
                put("en", s.titleEn)
                put("pkg", s.pkg)
                put("type", s.actionType)
            })
        }
        prefs.edit().putString("custom_slots", arr.toString()).apply()
    }
    private fun getAppIconForSlot(slot: AppSlot) = try {
        if (slot.pkg.isNotBlank()) packageManager.getApplicationIcon(slot.pkg) else null
    } catch (_: Exception) {
        null
    }

    private fun applyTextColorRecursive(v: View, color: Int) {
        if (v is TextView) v.setTextColor(color)
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) applyTextColorRecursive(v.getChildAt(i), color)
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onBackPressed() {
        if (modalOverlay.visibility == View.VISIBLE) closeModal()
    }

    inner class BubbleBackgroundView(context: Context) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private var phase = 0f
        private var colors = intArrayOf(
            Color.parseColor("#33F472B6"),
            Color.parseColor("#26C084FC"),
            Color.parseColor("#22FB7185")
        )

        private val animator = ValueAnimator.ofFloat(0f, (Math.PI * 2).toFloat()).apply {
            duration = 14000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
        }

        init {
            animator.start()
        }

        fun setPalette(mode: Int) {
            colors = when (mode) {
                0 -> intArrayOf(Color.parseColor("#38F472B6"), Color.parseColor("#2AC084FC"), Color.parseColor("#24FDA4AF"))
                1 -> intArrayOf(Color.parseColor("#3338BDF8"), Color.parseColor("#26818CF8"), Color.parseColor("#222DD4BF"))
                else -> intArrayOf(Color.parseColor("#44F472B6"), Color.parseColor("#3338BDF8"), Color.parseColor("#33C084FC"))
            }
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w == 0f || h == 0f) return

            drawOrb(canvas, w * 0.22f + sin(phase) * 45f, h * 0.30f + sin(phase * 0.8f) * 30f, h * 0.28f, colors[0])
            drawOrb(canvas, w * 0.78f - sin(phase) * 50f, h * 0.35f + sin(phase * 1.1f) * 35f, h * 0.32f, colors[1])
            drawOrb(canvas, w * 0.50f + sin(phase * 0.7f) * 60f, h * 0.75f - sin(phase) * 25f, h * 0.26f, colors[2])
        }

        private fun drawOrb(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
            paint.shader = RadialGradient(cx, cy, radius, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            canvas.drawCircle(cx, cy, radius, paint)
        }
    }
}


