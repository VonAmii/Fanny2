package com.example.fannytrainer

import android.graphics.PointF
import android.graphics.RectF

object Config {
    // Safety / loop
    @Volatile var dryRun = true
    const val START_DELAY_MS = 5_000L
    const val MAX_RUN_MS = 10 * 60_000L
    const val TICK_MS = 100L

    // HUD layout (fractions of the landscape screen)
    val hero = PointF(0.50f, 0.53f)
    val joystick = PointF(0.20f, 0.78f)
    val attack = PointF(0.85f, 0.85f)
    val skill1 = PointF(0.705f, 0.85f)   // Tornado Strike
    val skill2 = PointF(0.77f, 0.67f)    // Steel Cable
    val ult = PointF(0.84f, 0.52f)       // Cut Throat

    // Geometry (fractions of screen height)
    const val JOYSTICK_RADIUS = 0.12f
    const val AIM_RADIUS = 0.10f
    const val ENGAGE_RANGE = 0.30f
    const val BODY_BELOW_BAR = 0.12f

    // Vision
    val scanZone = RectF(0.22f, 0.12f, 0.66f, 0.80f)
    const val MIN_RED_PIXELS = 25
    const val PATCH_RADIUS = 0.03f
    const val READY_RATIO = 0.80f

    // Energy bar (off until calibrated)
    var useEnergy = false
    val energyRegion = RectF(0.42f, 0.53f, 0.52f, 0.55f)
    var energyColor = 0xFFFFC800.toInt()
    const val ENERGY_TOLERANCE = 90
    const val MIN_ENERGY = 0.30f

    fun point(b: Btn): PointF = when (b) {
        Btn.SKILL1 -> skill1
        Btn.SKILL2 -> skill2
        Btn.ULT -> ult
        Btn.ATTACK -> attack
    }
}
