package com.example.fannytrainer

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.TextView
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class BotAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: BotAccessibilityService? = null
    }

    private val main = Handler(Looper.getMainLooper())
    private var stopView: View? = null
    @Volatile private var lastEventPkg: String? = null

    override fun onServiceConnected() { instance = this }

    override fun onUnbind(intent: Intent?): Boolean {
        hideStopButton()
        instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        hideStopButton()
        instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val p = e.packageName?.toString()
            if (p != null && p != packageName) lastEventPkg = p
        }
    }

    override fun onInterrupt() {}

    @Suppress("DEPRECATION")
    fun activePackage(): String? {
        val root = rootInActiveWindow
        val p = root?.packageName?.toString()
        root?.recycle()
        return p ?: lastEventPkg
    }

    fun showStopButton() {
        main.post {
            if (stopView != null) return@post
            val v = TextView(this).apply {
                text = "STOP"
                setTextColor(Color.WHITE)
                textSize = 14f
                gravity = Gravity.CENTER
                setBackgroundColor(0xCC8B0000.toInt())
                setPadding(28, 14, 28, 14)
                setOnClickListener { BotController.stop() }
            }
            val lp = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0
                y = (Screen.landscapeSize(this@BotAccessibilityService).second * 0.42f).toInt()
            }
            try {
                (getSystemService(WINDOW_SERVICE) as WindowManager).addView(v, lp)
                stopView = v
            } catch (e: Exception) {
                Log.w("FannyTrainer", "STOP overlay failed: $e")
            }
        }
    }

    fun hideStopButton() {
        main.post {
            stopView?.let {
                try {
                    (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(it)
                } catch (e: Exception) {
                    Log.w("FannyTrainer", "removeView failed: $e")
                }
            }
            stopView = null
        }
    }

    suspend fun tap(p: PointF, holdMs: Long = 45L) {
        val (w, h) = Screen.landscapeSize(this)
        val x = p.x * w
        val y = p.y * h
        send(x, y, x, y, holdMs)
    }

    suspend fun drag(p: PointF, dx: Float, dy: Float, radiusFrac: Float, ms: Long) {
        val (w, h) = Screen.landscapeSize(this)
        val x = p.x * w
        val y = p.y * h
        val r = radiusFrac * h
        send(x, y, x + dx * r, y + dy * r, ms)
    }

    private suspend fun send(x0: Float, y0: Float, x1: Float, y1: Float, ms: Long): Boolean {
        val (w, h) = Screen.landscapeSize(this)
        val path = Path().apply {
            moveTo(x0.coerceIn(0f, w - 1f), y0.coerceIn(0f, h - 1f))
            if (x1 != x0 || y1 != y0) lineTo(x1.coerceIn(0f, w - 1f), y1.coerceIn(0f, h - 1f))
        }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0L, ms.coerceAtLeast(1L)))
            .build()
        return suspendCancellableCoroutine { cont ->
            val ok = dispatchGesture(gesture, object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) { if (cont.isActive) cont.resume(true) }
                override fun onCancelled(g: GestureDescription?) { if (cont.isActive) cont.resume(false) }
            }, null)
            if (!ok && cont.isActive) cont.resume(false)
        }
    }
}
