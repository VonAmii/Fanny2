package com.example.fannytrainer

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PointF
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Injects touches. dispatchGesture ends the touch when the stroke ends, which releases/casts skills. */
class BotAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: BotAccessibilityService? = null
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { instance = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    suspend fun tap(p: PointF, holdMs: Long = 45L) {
        val (w, h) = Screen.landscapeSize(this)
        val x = p.x * w
        val y = p.y * h
        send(x, y, x, y, holdMs)
    }

    /** Press at p, drag by unit vector (dx,dy) * radius (fraction of height), hold for ms, release. */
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
