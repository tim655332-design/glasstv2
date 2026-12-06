package com.example.glasstv

import android.app.Activity
import android.app.AlertDialog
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
            textSize = 72f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#E6FFFFFF"))
            gravity = Gravity.CENTER
        }
        overlay.addView(clock, FrameLayout.LayoutParams(-1, -1))
        return Pair(overlay, clock)
    }

    fun playWhoosh(activity: Activity) {
        runCatching {
            MediaPlayer.create(activity, R.raw.whoosh)?.apply {
                setOnCompletionListener { release() }
                start()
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
                prefs.edit().putBoolean("is_ru", true).putBoolean("welcomed_v3", true).apply()
                activity.recreate()
            }
            .setNegativeButton("English") { _, _ ->
                prefs.edit().putBoolean("is_ru", false).putBoolean("welcomed_v3", true).apply()
                activity.recreate()
            }
            .show()
    }
}
