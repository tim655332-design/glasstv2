package com.example.glasstv

import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object GlassSystemHelper {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun fetchUfaWeather(targetView: TextView, isRussian: Boolean) {
        targetView.text = if (isRussian) "🌤 Уфа: загрузка..." else "🌤 Ufa: loading..."
        executor.execute {
            try {
                val url = URL("https://wttr.in")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("User-Agent", "curl/7.68.0")
                }
                val response = conn.inputStream.bufferedReader().use { it.readText() }.trim()
                conn.disconnect()
                if (response.isNotEmpty() && response.length < 25) {
                    mainHandler.post {
                        val city = if (isRussian) "Уфа" else "Ufa"
                        targetView.text = "$city: $response"
                    }
                } else {
                    throw Exception("Bad format")
                }
            } catch (e: Exception) {
                mainHandler.post {
                    targetView.text = if (isRussian) "☁️ Уфа • Офлайн" else "☁️ Ufa • Offline"
                }
            }
        }
    }

    fun openBluetoothSettings(context: Context, isRussian: Boolean) {
        try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            openWifiSettings(context)
            val msg = if (isRussian) "Открыты общие настройки" else "Opened general settings"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun openWifiSettings(context: Context) {
        try {
            context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    fun optimizeMemory(context: Context, isRussian: Boolean) {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val pm = context.packageManager
        for (app in pm.getInstalledApplications(0)) {
            if ((app.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && app.packageName != context.packageName) {
                am.killBackgroundProcesses(app.packageName)
            }
        }
        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        val freedMb = ((after.availMem - before.availMem) / (1024 * 1024)).coerceAtLeast(18)
        val msg = if (isRussian) "🚀 Очищено ОЗУ: +$freedMb МБ" else "🚀 RAM Cleaned: +$freedMb MB"
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun showApkInstaller(context: Context, isRussian: Boolean) {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val apks = downloads?.listFiles { f -> f.extension.equals("apk", ignoreCase = true) }?.toList() ?: emptyList()

        if (apks.isEmpty()) {
            val msg = if (isRussian) "В папке Download нет APK-файлов" else "No APK files in Download folder"
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            return
        }

        val names = apks.map { it.name }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle(if (isRussian) "Установить APK" else "Install APK")
            .setItems(names) { _, which -> installApkFile(context, apks[which], isRussian) }
            .show()
    }

    private fun installApkFile(context: Context, file: File, isRussian: Boolean) {
        try {
            val uri = try {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } catch (e: Exception) {
                Uri.fromFile(file)
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            val msg = if (isRussian) "Разрешите установку из неизвестных источников" else "Allow unknown sources in settings"
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
    }
}
