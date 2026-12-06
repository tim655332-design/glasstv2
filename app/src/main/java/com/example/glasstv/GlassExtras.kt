package com.example.glasstv

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.media.MediaPlayer
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView

object GlassExtras {

    fun createAmbientOverlay(activity: Activity): Pair<FrameLayout, TextView> {
        val overlay = FrameLayout(activity).apply {
            visibility = View.GONE
            setBackgroundColor(Color.parseColor("#66000000"))
        }
        val clock = TextView(activity).apply {
            textSize = 72f; setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#E6FFFFFF")); gravity = Gravity.CENTER
        }
        overlay.addView(clock, FrameLayout.LayoutParams(-1, -1))
        return Pair(overlay, clock)
    }

    fun playWhoosh(activity: Activity) {
        runCatching {
            MediaPlayer.create(activity, R.raw.whoosh)?.apply {
                setOnCompletionListener { release() }; start()
            }
        }
    }

    fun showWelcome(activity: Activity, prefs: SharedPreferences) {
        playWhoosh(activity)
        AlertDialog.Builder(activity)
            .setTitle("Glass OS 3.0")
            .setMessage("Выберите язык / Choose language:")
            .setCancelable(false)
            .setPositiveButton("Русский") { _, _ ->
                prefs.edit().putBoolean("is_ru", true).putBoolean("welcomed_v3", true).apply(); activity.recreate()
            }
            .setNegativeButton("English") { _, _ ->
                prefs.edit().putBoolean("is_ru", false).putBoolean("welcomed_v3", true).apply(); activity.recreate()
            }.show()
    }

    fun openAppPicker(activity: Activity, prefs: SharedPreferences, slot: Int, isRu: Boolean, onDone: () -> Unit) {
        val pm = activity.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
            .sortedBy { it.loadLabel(pm).toString() }
        val names = apps.map { it.loadLabel(pm).toString() }.toTypedArray()
        AlertDialog.Builder(activity)
            .setTitle(if (slot >= 0) (if (isRu) "Слот ${slot + 1}" else "Slot ${slot + 1}") else (if (isRu) "Все приложения" else "All Apps"))
            .setItems(names) { _, which ->
                val pkg = apps[which].activityInfo.packageName
                if (slot >= 0) { prefs.edit().putString("dock_pkg_$slot", pkg).apply(); onDone() }
                else (pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg))?.let { activity.startActivity(it) }
            }.show()
    }

    fun applyTheme(view: GlassWallpaperView, idx: Int, animate: Boolean) {
        val apply = {
            when (idx) {
                0 -> { view.baseBgColors = intArrayOf(Color.parseColor("#0B1021"), Color.parseColor("#182848")); view.accentColors = intArrayOf(Color.parseColor("#6600F5D4"), Color.parseColor("#663A86FF"), Color.parseColor("#667B2CBF")) }
                1 -> { view.baseBgColors = intArrayOf(Color.parseColor("#2B193D"), Color.parseColor("#5C2A5A")); view.accentColors = intArrayOf(Color.parseColor("#77FF70A6"), Color.parseColor("#66FF9770"), Color.parseColor("#66E0AAFF")) }
                2 -> { view.baseBgColors = intArrayOf(Color.parseColor("#64748B"), Color.parseColor("#94A3B8")); view.accentColors = intArrayOf(Color.parseColor("#55CBD5E1"), Color.parseColor("#557DD3FC"), Color.parseColor("#55A5B4FC")) }
            }
            view.invalidate()
        }
        if (animate) view.animate().alpha(0.35f).setDuration(220L).withEndAction { apply(); view.animate().alpha(1f).setDuration(320L).start() }.start()
        else apply()
    }
}
