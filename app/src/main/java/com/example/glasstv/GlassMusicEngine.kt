package com.example.glasstv

import android.content.Context
import android.graphics.*
import android.media.*
import android.media.audiofx.Visualizer
import android.os.*
import android.view.KeyEvent
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.*

object GlassMusicEngine {
    var tracks = listOf<File>()
    var idx = -1
    var isPlaying = false
    var isChime = false
    var coverBmp: Bitmap? = null
    val bands = FloatArray(14)
    private var mp: MediaPlayer? = null
    private var vis: Visualizer? = null
    private var phase = 0f

    fun scanTracks() {
        val dirs = mutableListOf(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        )
        File("/storage").listFiles()?.filter { it.isDirectory && it.name !in setOf("emulated", "self") }?.forEach { dirs.add(it) }
        val exts = setOf("mp3", "flac", "wav", "ogg", "m4a")
        tracks = dirs.flatMap { d -> runCatching { d?.walkTopDown()?.maxDepth(3)?.filter { it.isFile && it.extension.lowercase() in exts }?.toList() }.getOrNull() ?: emptyList() }
            .distinctBy { it.absolutePath }.sortedBy { it.name.lowercase() }
    }

    fun playAt(index: Int) {
        if (tracks.isEmpty()) scanTracks()
        if (tracks.isEmpty()) return
        idx = ((index % tracks.size) + tracks.size) % tracks.size
        release()
        val file = tracks[idx]
        coverBmp = extractCover(file)
        mp = MediaPlayer().apply {
            setDataSource(file.absolutePath); prepare(); start()
            setOnCompletionListener { playAt(idx + 1) }
        }
        isPlaying = true
        runCatching {
            vis = Visualizer(mp!!.audioSessionId).apply {
                captureSize = Visualizer.getCaptureSizeRange()[0]
                setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(v: Visualizer?, w: ByteArray?, r: Int) {}
                    override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, r: Int) {
                        if (fft == null) return
                        for (b in 0 until 14) {
                            val k = (b + 1) * 2
                            if (k + 1 < fft.size) {
                                val mag = hypot(fft[k].toFloat(), fft[k + 1].toFloat()) / 64f
                                bands[b] = bands[b] * 0.45f + mag.coerceIn(0f, 1f) * 0.55f
                            }
                        }
                    }
                }, Visualizer.getMaxCaptureRate() / 2, false, true); enabled = true
            }
        }
    }

    private fun startNewYearChime() {
        release(); isChime = true; isPlaying = true
        thread {
            val sr = 22050
            val notes = doubleArrayOf(392.0, 659.25, 659.25, 587.33, 659.25, 523.25, 392.0, 392.0, 392.0, 659.25, 659.25, 698.46, 880.0, 783.99, 0.0)
            val durs = intArrayOf(320, 320, 320, 320, 320, 320, 640, 320, 320, 320, 320, 320, 320, 700, 500)
            val at = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(sr).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(sr * 2).setTransferMode(AudioTrack.MODE_STREAM).build()
            at.play()
            var nIdx = 0
            while (isChime) {
                val freq = notes[nIdx % notes.size]; val samples = (sr * durs[nIdx % durs.size]) / 1000
                val buf = ShortArray(samples)
                for (i in 0 until samples) {
                    val env = exp(-4.2 * i / samples)
                    val s = if (freq > 0) (sin(2 * PI * freq * i / sr) * 0.7 + sin(4 * PI * freq * i / sr) * 0.25) * env else 0.0
                    buf[i] = (s * 14000).toInt().toShort()
                }
                if (freq > 0) for (b in 0 until 14) bands[b] = ((freq / 900.0).toFloat() * (0.4f + 0.6f * sin(b * 0.6f + nIdx).let(::abs))).coerceIn(0.1f, 0.95f)
                at.write(buf, 0, samples); nIdx++
            }
            runCatching { at.stop(); at.release() }
        }
    }

    private fun extractCover(f: File): Bitmap? = runCatching {
        val mmr = MediaMetadataRetriever().apply { setDataSource(f.absolutePath) }
        val data = mmr.embeddedPicture; mmr.release()
        if (data != null) BitmapFactory.decodeByteArray(data, 0, data.size)
        else f.parentFile?.listFiles()?.firstOrNull { it.name.lowercase() in setOf("cover.jpg", "cover.png", "folder.jpg") }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }.getOrNull()

    fun toggle(ctx: Context) {
        if (isChime) { release(); return }
        val p = mp
        if (p != null) { if (p.isPlaying) { p.pause(); isPlaying = false } else { p.start(); isPlaying = true } }
        else {
            if (tracks.isEmpty()) scanTracks()
            if (tracks.isNotEmpty()) playAt(0)
            else if (GlassWallpaperView.isNewYear()) startNewYearChime()
            else sendMediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun next(ctx: Context) { if (mp != null) playAt(idx + 1) else sendMediaKey(ctx, KeyEvent.KEYCODE_MEDIA_NEXT) }
    fun prev(ctx: Context) { if (mp != null) playAt(idx - 1) else sendMediaKey(ctx, KeyEvent.KEYCODE_MEDIA_PREVIOUS) }

    fun currentTitle(ctx: Context, ru: Boolean): String? {
        if (isChime) return if (ru) "Новогодняя шкатулка • В лесу родилась ёлочка" else "Holiday Music Box • Chimes"
        if (idx in tracks.indices) return tracks[idx].nameWithoutExtension
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return if (am?.isMusicActive == true) (if (ru) "Внешний аудиопоток" else "External Audio") else null
    }

    fun tickFallback(active: Boolean) {
        if ((vis != null && isPlaying) || isChime) { if (isChime) for (i in 0 until 14) bands[i] *= 0.94f; return }
        phase += 0.22f
        for (i in 0 until 14) {
            val target = if (active) (0.25f + 0.55f * abs(sin(phase + i * 0.55f))).toFloat() else 0.04f
            bands[i] = bands[i] * 0.72f + target * 0.28f
        }
    }

    private fun sendMediaKey(ctx: Context, code: Int) {
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val t = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }

    fun release() { isChime = false; runCatching { vis?.release() }; vis = null; runCatching { mp?.release() }; mp = null; isPlaying = false }
}
