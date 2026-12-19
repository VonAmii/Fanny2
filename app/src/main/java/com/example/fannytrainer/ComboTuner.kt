package com.example.fannytrainer

import android.content.Context
import kotlin.random.Random

/**
 * Epsilon-greedy tuner over combo timing scales. Runs on the phone and keeps what it learned
 * between sessions (SharedPreferences). Clear the app's storage to reset it.
 */
class ComboTuner(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("tuner", Context.MODE_PRIVATE)
    val scales = floatArrayOf(0.6f, 0.8f, 1.0f, 1.25f, 1.5f)
    private val n = IntArray(scales.size) { prefs.getInt("n$it", 0) }
    private val mean = FloatArray(scales.size) { prefs.getFloat("m$it", 0f) }

    fun pick(): Int {
        val untried = n.indices.filter { n[it] == 0 }
        if (untried.isNotEmpty()) return untried.random()
        if (Random.nextFloat() < EPSILON) return n.indices.random()
        return mean.indices.maxByOrNull { mean[it] } ?: 2
    }

    fun update(arm: Int, reward: Float) {
        n[arm]++
        mean[arm] += (reward - mean[arm]) / n[arm]
        prefs.edit().putInt("n$arm", n[arm]).putFloat("m$arm", mean[arm]).apply()
    }

    fun summary(): String =
        scales.indices.joinToString("  ") { "x${scales[it]}=${"%.2f".format(mean[it])}(${n[it]})" }

    companion object { const val EPSILON = 0.2f }
}
