package com.example.glasstv

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity() {

    private var isDarkTheme = true
    private lateinit var rootLayout: LinearLayout
    private lateinit var clockView: TextClock
    private lateinit var dateView: TextClock
    private lateinit var weatherView: TextView
    private lateinit var themeBtn: Button
    private val tileButtons = mutableListOf<Button>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {}
        })

        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(60, 40, 60, 40)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 10 }
        }

        weatherView = TextView(this).apply {
            text = "⛅ Уфа: загрузка..."
            textSize = 22f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        themeBtn = Button(this).apply {
            text = "☀️ Светлая тема"
            textSize = 16f
            isAllCaps = false
            setPadding(30, 15, 30, 15)
            isFocusable = true
            setOnClickListener {
                isDarkTheme = !isDarkTheme
                applyGlassTheme()
            }
        }
        setupFocusAnimation(themeBtn)
        tileButtons.add(themeBtn)

        topBar.addView(weatherView)
        topBar.addView(themeBtn)
        rootLayout.addView(topBar)

        clockView = TextClock(this).apply {
            format24Hour = "HH:mm"
            format12Hour = "HH:mm"
            textSize = 76f
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        rootLayout.addView(clockView)

        dateView = TextClock(this).apply {
            format24Hour = "EEEE, d MMMM"
            format12Hour = "EEEE, d MMMM"
            textSize = 20f
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 45 }
        }
        rootLayout.addView(dateView)

        val row1 = createRow()
        row1.addView(createGlassTile("🎬 Кинопоиск") {
            launchAnyPackage(listOf("ru.kinopoisk.tv", "ru.kinopoisk"), "Кинопоиск не найден")
        })
        row1.addView(createGlassTile("▶️ YouTube") {
            launchAnyPackage(
                listOf(
                    "com.google.android.youtube.tv",
                    "com.liskovsoft.smarttubetv.beta",
                    "com.liskovsoft.smarttubetv",
                    "com.google.android.youtube"
                ),
                "YouTube не установлен"
            )
        })
        row1.addView(createGlassTile("🔌 HDMI / ТВ") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW).apply { type = "vnd.android.cursor.dir/channel" })
            } catch (e: Exception) {
                launchAnyPackage(
                    listOf("com.android.tv", "com.yandex.tv.input", "com.mediatek.wwtv.tvcenter"),
                    "Нажмите кнопку Source на пульте"
                )
            }
        })
        rootLayout.addView(row1)

        val row2 = createRow()
        row2.addView(createGlassTile("🌐 Браузер") {
            launchAnyPackage(
                listOf(
                    "com.yandex.browser",
                    "com.android.chrome",
                    "org.mozilla.tv.firefox",
                    "com.phlox.tvwebbrowser"
                ),
                "Браузер не установлен"
            )
        })
        row2.addView(createGlassTile("📱 Программы") {
            showAllAppsDialog()
        })
        row2.addView(createGlassTile("⚙️ Настройки") {
            try {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            } catch (e: Exception) {
                Toast.makeText(this, "Не удалось открыть настройки", Toast.LENGTH_SHORT).show()
            }
        })
        rootLayout.addView(row2)

        setContentView(rootLayout)
        applyGlassTheme()
        loadWeatherUfa()

        row1.getChildAt(0).requestFocus()
    }

    private fun createRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 24 }
        }
    }

    private fun createGlassTile(title: String, onClick: () -> Unit): Button {
        val btn = Button(this).apply {
            text = title
            textSize = 22f
            isAllCaps = false
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(420, 190).apply {
                marginStart = 16
                marginEnd = 16
            }
            setOnClickListener { onClick() }
        }
        setupFocusAnimation(btn)
        tileButtons.add(btn)
        return btn
    }

    private fun setupFocusAnimation(view: View) {
        view.setOnFocusChangeListener { v, hasFocus ->
            val scale = if (hasFocus) 1.07f else 1.0f
            v.animate().scaleX(scale).scaleY(scale).setDuration(140).start()
        }
    }

    private fun applyGlassTheme() {
        val bgColors = if (isDarkTheme) {
            intArrayOf(Color.parseColor("#1E293B"), Color.parseColor("#0F172A"), Color.parseColor("#050811"))
        } else {
            intArrayOf(Color.parseColor("#E0F2FE"), Color.parseColor("#BAE6FD"), Color.parseColor("#F1F5F9"))
        }

        rootLayout.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, bgColors)

        val mainTextColor = if (isDarkTheme) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
        val subTextColor = if (isDarkTheme) Color.parseColor("#94A3B8") else Color.parseColor("#334155")

        clockView.setTextColor(mainTextColor)
        dateView.setTextColor(subTextColor)
        weatherView.setTextColor(mainTextColor)
        themeBtn.text = if (isDarkTheme) "☀️ Светлая тема" else "🌙 Темная тема"

        for (btn in tileButtons) {
            btn.setTextColor(mainTextColor)
            btn.background = createGlassDrawable(isDarkTheme)
        }
    }

    private fun createGlassDrawable(dark: Boolean): StateListDrawable {
        val normal = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (dark) intArrayOf(Color.parseColor("#2AFFFFFF"), Color.parseColor("#0DFFFFFF"))
            else intArrayOf(Color.parseColor("#B3FFFFFF"), Color.parseColor("#66FFFFFF"))
        ).apply {
            cornerRadius = 48f
            setStroke(
                3,
                if (dark) Color.parseColor("#4DFFFFFF") else Color.parseColor("#FFFFFFFF")
            )
        }

        val focused = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (dark) intArrayOf(Color.parseColor("#6638BDF8"), Color.parseColor("#33818CF8"))
            else intArrayOf(Color.parseColor("#E6FFFFFF"), Color.parseColor("#B3E0F2FE"))
        ).apply {
            cornerRadius = 48f
            setStroke(
                6,
                if (dark) Color.parseColor("#7DD3FC") else Color.parseColor("#0284C7")
            )
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_focused), focused)
            addState(intArrayOf(), normal)
        }
    }

    private fun loadWeatherUfa() {
        thread {
            try {
                val url = "https://open-meteo.com"
                val jsonStr = URL(url).readText()
                val temp = JSONObject(jsonStr)
                    .getJSONObject("current_weather")
                    .getDouble("temperature")
                val sign = if (temp > 0) "+" else ""
                runOnUiThread {
                    weatherView.text = "🌡️ Уфа: $sign${temp.toInt()}°C"
                }
            } catch (e: Exception) {
                runOnUiThread {
                    weatherView.text = "🌡️ Уфа: нет сети"
                }
            }
        }
    }

    private fun launchAnyPackage(packages: List<String>, errorMessage: String) {
        for (pkg in packages) {
            val intent = packageManager.getLaunchIntentForPackage(pkg)
            if (intent != null) {
                startActivity(intent)
                return
            }
        }
        Toast.makeText(this, errorMessage, Toast.LENGTH_SHORT).show()
    }

    private fun showAllAppsDialog() {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = packageManager.queryIntentActivities(mainIntent, 0)            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }

        val appNames = apps.map { it.loadLabel(packageManager).toString() }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Все приложения")
            .setItems(appNames) { _, which ->
                val pkg = apps[which].activityInfo.packageName
                packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
            }
            .show()
    }
}

