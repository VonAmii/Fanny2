package com.example.fannytrainer

import android.graphics.Bitmap
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class Btn { SKILL1, SKILL2, ULT, ATTACK }

sealed interface Action {
    data class Cast(val btn: Btn, val dx: Float, val dy: Float) : Action
    data class Tap(val btn: Btn, val times: Int, val gapMs: Long) : Action
    data class Move(val dx: Float, val dy: Float, val ms: Long) : Action
    data class Wait(val ms: Long) : Action
}

/** What to do this tick. arm >= 0 means a skill combo ran and the tuner should learn from it. */
data class Plan(val actions: List<Action>, val arm: Int = -1, val targetPx: Int = 0)

/** Rule-based combo, with the timing scale chosen by the on-device tuner. */
class FannyBrain(private val tuner: ComboTuner) {
    private data class Step(val btn: Btn, val waitMs: Long, val repeat: Int = 1)

    // Edit this list to change the combo. Skills on cooldown are skipped automatically.
    // Base timings are scaled by the tuner's chosen arm.
    private val combo = listOf(
        Step(Btn.SKILL2, waitMs = 350),             // Steel Cable
        Step(Btn.SKILL1, waitMs = 250),             // Tornado Strike
        Step(Btn.ULT, waitMs = 400),                // Cut Throat
        Step(Btn.ATTACK, waitMs = 150, repeat = 3)  // basic attacks
    )
    private var sweep = 0f

    fun decide(frame: Bitmap, ready: (Btn) -> Boolean, energy: Float): Plan {
        val t = Vision.findEnemy(frame)
        if (t == null) {
            sweep += 0.8f
            return Plan(listOf(Action.Move(cos(sweep), sin(sweep), 250)))   // look around
        }
        val aspect = frame.width.toFloat() / frame.height
        val dx = (t.x - Config.hero.x) * aspect
        val dy = t.y - Config.hero.y
        val dist = hypot(dx, dy)
        val ux = if (dist > 1e-4f) dx / dist else 1f
        val uy = if (dist > 1e-4f) dy / dist else 0f

        if (dist > Config.ENGAGE_RANGE) return Plan(listOf(Action.Move(ux, uy, 300)))

        val arm = tuner.pick()
        val k = tuner.scales[arm]
        val out = mutableListOf<Action>()
        for (s in combo) {
            if (s.btn == Btn.ATTACK) {
                out += Action.Tap(s.btn, s.repeat, 140)
            } else {
                if (!ready(s.btn)) continue
                if (Config.useEnergy && s.btn != Btn.ULT && energy < Config.MIN_ENERGY) continue
                out += Action.Cast(s.btn, ux, uy)
            }
            out += Action.Wait((s.waitMs * k).toLong())
        }
        val casted = out.any { it is Action.Cast }
        return Plan(out, if (casted) arm else -1, t.redPx)
    }
}
