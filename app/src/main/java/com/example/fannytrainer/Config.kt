package com.example.fannytrainer

import android.graphics.PointF
import android.graphics.RectF

/**
 * All positions are fractions of the screen (landscape): x left->right, y top->bottom.
 * These are FIRST GUESSES. Use "Calibration shot" in the app and adjust until the rings line up.
 */
object Config {
    // Safety / loop
    @Volatile var dryRun = true                 // log decisions only, send no taps
    const val START_DELAY_MS = 5_000L           // time to switch to the game after pressing Start
    const val MAX_RUN_MS = 10 * 60_000L         // hard stop
    const val TICK_MS = 100L

    // HUD layout
    val hero = PointF(0.47f, 0.50f)             // where your hero sits on screen
    val joystick = PointF(0.13f, 0.72f)
    val attack = PointF(0.89f, 0.80f)
    val skill1 = PointF(0.77f, 0.87f)           // Tornado Strike
    val skill2 = PointF(0.80f, 0.68f)           // Steel Cable
    val ult = PointF(0.89f, 0.57f)              // Cut Throat

    // Geometry (fractions of screen height)
    const val JOYSTICK_RADIUS = 0.08f
    const val AIM_RADIUS = 0.10f
    const val ENGAGE_RANGE = 0.30f              // start the combo inside this distance
    const val BODY_BELOW_BAR = 0.10f            // target body is this far below its HP bar

    // Vision
    val scanZone = RectF(0.22f, 0.12f, 0.74f, 0.88f)   // area searched for red enemy HP bars
    const val MIN_RED_PIXELS = 25
    const val PATCH_RADIUS = 0.03f              // patch size used to read skill-button brightness
    const val READY_RATIO = 0.80f               // ready if brightness >= 80% of the start-up baseline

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
