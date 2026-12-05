package com.demi.jarvis

import android.app.*
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.provider.MediaStore
import android.util.DisplayMetrics
import android.view.WindowManager
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.max
import kotlin.math.min

/** Graba la pantalla (sin audio) y guarda el video en la galería, carpeta Movies/Jarvis. */
class RecorderService : Service() {
    companion object {
        const val STOP = "STOP_RECORDING"
        @Volatile var recording = false
    }

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var recorder: MediaRecorder? = null
    private var pfd: ParcelFileDescriptor? = null
    private var stopping = false

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        if (i?.action == STOP) { stopRecording(); return START_NOT_STICKY }
        if (i == null || recording) return START_NOT_STICKY
        stopping = false
        startForegroundNow()
        try {
            val data = readData(i) ?: throw IllegalStateException("sin datos")
            val mpm = getSystemService(MediaProjectionManager::class.java)
            val proj = mpm.getMediaProjection(i.getIntExtra("code", 0), data)
            projection = proj
            proj.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { handler.post { stopRecording() } }
            }, handler)

            val dm = realMetrics()
            val scale = min(1f, 1920f / max(dm.widthPixels, dm.heightPixels))
            val w = (dm.widthPixels * scale).toInt() and 1.inv()
            val h = (dm.heightPixels * scale).toInt() and 1.inv()

            val rec = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(this) else MediaRecorder()
            rec.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            rec.setVideoSize(w, h)
            rec.setVideoFrameRate(30)
            rec.setVideoEncodingBitRate(8_000_000)
            val name = "Jarvis_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date()) + ".mp4"
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, name)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/Jarvis")
                }
                val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("sin archivo")
                pfd = contentResolver.openFileDescriptor(uri, "w")
                rec.setOutputFile(pfd!!.fileDescriptor)
            } else {
                rec.setOutputFile(File(getExternalFilesDir(Environment.DIRECTORY_MOVIES), name).absolutePath)
            }
            rec.prepare()
            display = proj.createVirtualDisplay(
                "Jarvis", w, h, dm.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, rec.surface, null, null
            )
            rec.start()
            recorder = rec
            recording = true
        } catch (e: Exception) {
            Toast.makeText(this, "No se pudo grabar la pantalla", Toast.LENGTH_LONG).show()
            stopRecording()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNow() {
        val ch = "jarvis_rec"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Grabación de pantalla", NotificationManager.IMPORTANCE_LOW))
        val stopPi = PendingIntent.getService(
            this, 2, Intent(this, RecorderService::class.java).setAction(STOP), PendingIntent.FLAG_IMMUTABLE
        )
        val notif = Notification.Builder(this, ch).setContentTitle("Grabando la pantalla")
            .setContentText("Tocá Detener para terminar").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Detener", stopPi).build())
            .build()
        if (Build.VERSION.SDK_INT >= 29) startForeground(2, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        else startForeground(2, notif)
    }

    @Suppress("DEPRECATION")
    private fun readData(i: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= 33) i.getParcelableExtra("data", Intent::class.java) else i.getParcelableExtra("data")

    @Suppress("DEPRECATION")
    private fun realMetrics(): DisplayMetrics {
        val dm = DisplayMetrics()
        (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(dm)
        return dm
    }

    private fun stopRecording() {
        if (stopping) return
        stopping = true
        val was = recording
        recording = false
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        runCatching { display?.release() }
        runCatching { projection?.stop() }
        runCatching { pfd?.close() }
        recorder = null; display = null; projection = null; pfd = null
        if (was) Toast.makeText(this, "Grabación guardada (carpeta Jarvis de la galería)", Toast.LENGTH_LONG).show()
        stopSelf()
    }

    override fun onDestroy() {
        recording = false
        super.onDestroy()
    }
}
