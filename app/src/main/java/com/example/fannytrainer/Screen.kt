package com.example.fannytrainer

import android.content.Context
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.view.Display

object Screen {
    /** Real display size forced to landscape (MLBB is landscape): width = long side. */
    @Suppress("DEPRECATION")
    fun landscapeSize(ctx: Context): Pair<Int, Int> {
        val dm = DisplayMetrics()
        ctx.getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
            .getRealMetrics(dm)
        return maxOf(dm.widthPixels, dm.heightPixels) to minOf(dm.widthPixels, dm.heightPixels)
    }
}
