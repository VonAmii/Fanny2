package com.example.fannytrainer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.SystemClock
import androidx.core.content.IntentCompat

/** Foreground service that mirrors the screen into small bitmaps for the bot. */
class CaptureService : Service() {

    companion object {
        const val ACTION_START = "start"
        const val ACTION_STOP = "stop"
        const val EXTRA_CODE = "code"
        const val EXTRA_DATA = "data"
        private const val CHANNEL = "capture"
        @Volatile var running = false
    }

    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var display: VirtualDisplay? = null
    private val thread = HandlerThread("capture").apply { start() }
    private var lastFrameAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val i = intent ?: return START_NOT_STICKY
        when (i.action) {
            ACTION_START -> {
                goForeground()
                val data = IntentCompat.getParcelableExtra(i, EXTRA_DATA, Intent::class.java)
                if (data != null) startCapture(i.getIntExtra(EXTRA_CODE, 0), data) else stopSelf()
            }
            ACTION_STOP -> { teardown(); stopSelf() }
        }
        return START_NOT_STICKY
    }

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Capture", NotificationManager.IMPORTANCE_LOW)
        )
        val stop = PendingIntent.getService(
            this, 0,
            Intent(this, CaptureService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        @Suppress("DEPRECATION")
        val n = Notification.Builder(this, CHANNEL)
            .setContentTitle("Fanny Trainer is capturing the screen")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .addAction(android.R.drawable.ic_delete, "Stop", stop)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(1, n)
        }
    }

    private fun startCapture(code: Int, data: Intent) {
        teardown()
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val proj = mpm.getMediaProjection(code, data)
        projection = proj
        val handler = Handler(thread.looper)
        // Android 14+ requires a callback before createVirtualDisplay.
        proj.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { teardown(); stopSelf() }
        }, handler)

        val (sw, sh) = Screen.landscapeSize(this)
        val scale = 640f / sw
        val w = (sw * scale).toInt()
        val h = (sh * scale).toInt()
        val ir = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2)
        reader = ir
        display = proj.createVirtualDisplay(
            "fanny-capture", w, h, resources.displayMetrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, ir.surface, null, handler
        )
        ir.setOnImageAvailableListener({ r ->
            val img = r.acquireLatestImage() ?: return@setOnImageAvailableListener
            try {
                val now = SystemClock.elapsedRealtime()
                if (now - lastFrameAt < 80) return@setOnImageAvailableListener
                lastFrameAt = now
                val plane = img.planes[0]
                val rowPad = plane.rowStride - plane.pixelStride * w
                val full = Bitmap.createBitmap(w + rowPad / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
                full.copyPixelsFromBuffer(plane.buffer)
                BotController.latest = if (full.width == w) full else Bitmap.createBitmap(full, 0, 0, w, h)
            } finally {
                img.close()
            }
        }, handler)
        running = true
    }

    private fun teardown() {
        BotController.stop()
        display?.release(); display = null
        reader?.close(); reader = null
        val p = projection
        projection = null          // clear first: p.stop() fires onStop, which calls teardown() again
        p?.stop()
        BotController.latest = null
        running = false
    }

    override fun onDestroy() {
        teardown()
        thread.quitSafely()
        super.onDestroy()
    }
}
