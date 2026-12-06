package com.example.glasstv

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.view.Gravity
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

object GlassMediaRow {

    data class MediaCard(
        val titleRu: String,
        val titleEn: String,
        val subtitleRu: String,
        val subtitleEn: String,
        val emoji: String,
        val accentHex: String,
        val packages: List<String>,
        val fallbackUrl: String
    )

    private val defaultCards = listOf(
        MediaCard(
            "Кино и сериалы", "Movies & Series",
            "Фильмы в 4K • Кинопоиск", "4K Cinema • Kinopoisk",
            "🎬", "#FF6B35",
            listOf("ru.kinopoisk", "ru.kinopoisk.tv", "com.vk.vkvideo"),
            "https://kinopoisk.ru"
        ),
        MediaCard(
            "SmartTube / Видео", "SmartTube / Video",
            "Ролики и стримы без рекламы", "Ad-free videos & streams",
            "▶️", "#FF0055",
            listOf("com.teamsmart.videomanager.tv", "com.liskovsoft.smarttubetv.beta", "com.google.android.youtube.tv", "com.google.android.youtube"),
            "https://youtube.com"
        ),
        MediaCard(
            "Прямой эфир ТВ", "Live TV Channels",
            "Новости, спорт и федеральные", "News, sports & live TV",
            "📺", "#00BBF9",
            listOf("ru.rt.video.app.tv", "ru.mts.mtstv", "ru.cn.tv", "com.lima.dvb", "tv.okko.androidtv"),
            "https://rutube.ru"
        ),
        MediaCard(
            "Музыка для дома", "Home Music",
            "Плейлисты и фоновый звук", "Playlists & ambient sound",
            "🎵", "#9B5DE5",
            listOf("ru.yandex.music", "com.google.android.apps.youtube.music", "com.spotify.tv.android"),
            "https://yandex.ru"
        ),
        MediaCard(
            "Интернет ТВ", "Web Browser",
            "Поиск и сайты на большом экране", "Browse web on big screen",
            "🌐", "#00F5D4",
            listOf("com.phlox.tvwebbrowser", "com.tcl.browser", "com.android.chrome", "org.mozilla.tv.firefox"),
            "https://ya.ru"
        )
    )

    fun build(context: Context, isRussian: Boolean): HorizontalScrollView {
        val d = context.resources.displayMetrics.density
        val scroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding((24 * d).toInt(), (10 * d).toInt(), (24 * d).toInt(), (14 * d).toInt())
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        for (item in defaultCards) {
            val card = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.BOTTOM
                setPadding((18 * d).toInt(), (14 * d).toInt(), (18 * d).toInt(), (14 * d).toInt())
                layoutParams = LinearLayout.LayoutParams((255 * d).toInt(), (138 * d).toInt()).apply {
                    marginEnd = (16 * d).toInt()
                }
            }

            val iconView = TextView(context).apply {
                text = item.emoji
                textSize = 28f
            }

            val titleView = TextView(context).apply {
                text = if (isRussian) item.titleRu else item.titleEn
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding(0, (6 * d).toInt(), 0, (2 * d).toInt())
            }

            val subView = TextView(context).apply {
                text = if (isRussian) item.subtitleRu else item.subtitleEn
                textSize = 13f
                setTextColor(Color.parseColor("#D8FFFFFF"))
            }

            card.addView(iconView)
            card.addView(titleView)
            card.addView(subView)

            GlassTvStyle.applyTvFocus(
                view = card,
                normalFill = Color.parseColor("#2E101828"),
                focusedFill = Color.parseColor("#551E293B"),
                glowColor = Color.parseColor(item.accentHex),
                radiusDp = 22f,
                scaleUp = 1.07f
            )

            card.setOnClickListener {
                launchSmartCard(context, item, isRussian)
            }

            row.addView(card)
        }

        scroll.addView(row)
        return scroll
    }

    private fun launchSmartCard(context: Context, item: MediaCard, isRussian: Boolean) {
        val pm = context.packageManager
        for (pkg in item.packages) {
            val launchIntent = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return
            }
        }
        try {
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(item.fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webIntent)
        } catch (e: Exception) {
            val msg = if (isRussian) "Установите приложение для этого раздела" else "Install an app for this category"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}
