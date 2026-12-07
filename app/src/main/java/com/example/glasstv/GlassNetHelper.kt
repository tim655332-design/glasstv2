package com.example.glasstv

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.TimeZone
import kotlin.concurrent.thread

object GlassNetHelper {

    fun syncLocationAndWeather(prefs: SharedPreferences, isRu: Boolean, onDone: (weatherText: String, tzId: String) -> Unit) {
        thread {
            var city = prefs.getString("cache_city", if (isRu) "Уфа" else "Ufa") ?: "Ufa"
            var tz = prefs.getString("cache_tz", TimeZone.getDefault().id) ?: "Asia/Yekaterinburg"
            var lat = prefs.getFloat("cache_lat", 54.73f).toDouble()
            var lon = prefs.getFloat("cache_lon", 55.95f).toDouble()

            runCatching {
                val lang = if (isRu) "ru" else "en"
                val conn = (URL("https://ipwho.is").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000; readTimeout = 4000
                }
                val js = JSONObject(conn.inputStream.bufferedReader().readText())
                if (js.optBoolean("success", false)) {
                    city = js.optString("city", city).ifEmpty { city }
                    lat = js.optDouble("latitude", lat)
                    lon = js.optDouble("longitude", lon)
                    tz = js.optJSONObject("timezone")?.optString("id", tz)?.ifEmpty { tz } ?: tz
                    prefs.edit().putString("cache_city", city).putString("cache_tz", tz)
                        .putFloat("cache_lat", lat.toFloat()).putFloat("cache_lon", lon.toFloat()).apply()
                }
            }

            val wRes = runCatching {
                               val wUrl = "https://open-meteo.com"
                val wConn = (URL(wUrl).openConnection() as HttpURLConnection).apply { connectTimeout = 4000; readTimeout = 4000 }
                val temp = JSONObject(wConn.inputStream.bufferedReader().readText())
                    .getJSONObject("current_weather").getDouble("temperature").toInt()
                val sign = if (temp > 0) "+" else ""
                "$city • $sign$temp°"
            }.getOrElse { "$city • ${if (isRu) "Офлайн" else "Offline"}" }

            onDone(wRes, tz)
        }
    }

    fun getRamText(ctx: Context, isRu: Boolean): String {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val freeMb = mi.availMem / (1024 * 1024)
        val totalMb = (mi.totalMem / (1024 * 1024)).coerceAtLeast(1)
        val pct = ((freeMb * 100) / totalMb).toInt()
        return if (isRu) "ОЗУ: $freeMb МБ свободно ($pct%)" else "RAM: $freeMb MB free ($pct%)"
    }

    fun getNetStatus(ctx: Context, isRu: Boolean): String {
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val type = when {
            caps == null -> if (isRu) "Нет подключения" else "Disconnected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            else -> if (isRu) "Сеть активна" else "Online"
        }
        val ip = runCatching {
            cm.getLinkProperties(cm.activeNetwork)?.linkAddresses?.firstOrNull { it.address.hostAddress?.contains('.') == true }?.address?.hostAddress
        }.getOrNull() ?: "—"
        return "$type • IP: $ip"
    }

    fun openSystemWifi(ctx: Context) = runCatching { ctx.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openSystemBt(ctx: Context) = runCatching { ctx.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    fun openApkFolder(ctx: Context) = runCatching {
        val uri = Uri.parse(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).path)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "resource/folder").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
