package com.example.fannytrainer

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

object BotController {
    private const val TAG = "FannyTrainer"

    @Volatile var latest: Bitmap? = null
    @Volatile var debugShot: Bitmap? = null
    @Volatile var running = false
    @Volatile var lastAction = ""
    @Volatile var learned = ""

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var tuner: ComboTuner? = null
    private var brain: FannyBrain? = null
    private var baseline: Map<Btn, Float> = emptyMap()
    private var ownPkg = ""
    @Volatile private var gamePkg: String? = null

    fun init(ctx: Context) {
        if (tuner != null) return
        ownPkg = ctx.packageName
        val t = ComboTuner(ctx)
        tuner = t
        brain = FannyBrain(t)
        learned = t.summary()
    }

    private fun inGame(): Boolean {
        val g = gamePkg ?: return false
        return BotAccessibilityService.instance?.activePackage() == g
    }

    fun start() {
        val br = brain ?: return
        if (running) return
        running = true
        job = scope.launch {
            try {
                delay(Config.START_DELAY_MS)
                val first = latest
                if (first == null) {
                    lastAction = "No frames: start screen capture first"
                    return@launch
                }
                val svc = BotAccessibilityService.instance
                if (svc == null) {
                    lastAction = "Accessibility service is off"
                    return@launch
                }
                val pkg = svc.activePackage()
                if (pkg == null || pkg == ownPkg || pkg == "com.android.systemui") {
                    lastAction = "Not started: open the game during the 5 s countdown"
                    return@launch
                }
                gamePkg = pkg
                svc.showStopButton()
                baseline = Vision.baseline(first)
                val t0 = SystemClock.elapsedRealtime()
                while (isActive && SystemClock.elapsedRealtime() - t0 < Config.MAX_RUN_MS) {
                    if (!inGame()) {
                        lastAction = "Paused: game not in front"
                        delay(300)
                        continue
                    }
                    val f = latest
                    if (f == null) { delay(50); continue }
                    val ready = { b: Btn ->
                        Vision.brightness(f, Config.point(b)) >= (baseline[b] ?: 0f) * Config.READY_RATIO
                    }
                    val plan = br.decide(f, ready, Vision.energy(f))
                    var interrupted = false
                    for (a in plan.actions) {
                        if (!isActive) break
                        if (!inGame()) { interrupted = true; break }
                        execute(a)
                    }
                    if (!interrupted && plan.arm >= 0 && plan.targetPx > 0 && !Config.dryRun) {
                        delay(300)
                        val after = latest?.let { Vision.findEnemy(it)?.redPx } ?: 0
                        val reward = ((plan.targetPx - after).toFloat() / plan.targetPx).coerceIn(0f, 1f)
                        tuner?.update(plan.arm, reward)
                        learned = tuner?.summary() ?: ""
                    }
                    delay(Config.TICK_MS)
                }
            } finally {
                running = false
                BotAccessibilityService.instance?.hideStopButton()
            }
        }
    }

    fun stop() {
        job?.cancel()
        running = false
        BotAccessibilityService.instance?.hideStopButton()
    }

    fun requestDebugShot(delayMs: Long = 5_000L) {
        scope.launch {
            delay(delayMs)
            latest?.let { debugShot = Vision.annotate(it) }
        }
    }

    private suspend fun execute(a: Action) {
        lastAction = (if (Config.dryRun) "[dry] " else "") + a.toString()
        Log.d(TAG, lastAction)
        if (Config.dryRun) {
            delay(if (a is Action.Wait) a.ms else 80L)
            return
        }
        val svc = BotAccessibilityService.instance
        if (svc == null) {
            lastAction = "Accessibility service is off"
            stop()
            return
        }
        when (a) {
            is Action.Cast -> svc.drag(Config.point(a.btn), a.dx, a.dy, Config.AIM_RADIUS, 150L)
            is Action.Tap -> repeat(a.times) {
                svc.tap(Config.point(a.btn))
                delay(a.gapMs)
            }
            is Action.Move -> svc.drag(Config.joystick, a.dx, a.dy, Config.JOYSTICK_RADIUS, a.ms)
            is Action.Wait -> delay(a.ms)
        }
    }
}
