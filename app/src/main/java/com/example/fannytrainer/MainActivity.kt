package com.example.fannytrainer

import android.Manifest
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var shot: ImageView

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val projectionLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
            res.data?.takeIf { res.resultCode == RESULT_OK }?.let { data ->
                val i = Intent(this, CaptureService::class.java)
                    .setAction(CaptureService.ACTION_START)
                    .putExtra(CaptureService.EXTRA_CODE, res.resultCode)
                    .putExtra(CaptureService.EXTRA_DATA, data)
                ContextCompat.startForegroundService(this, i)
            }
        }

    private val ticker = object : Runnable {
        override fun run() {
            refresh()
            status.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        BotController.init(applicationContext)
        status = findViewById(R.id.status)
        shot = findViewById(R.id.shot)

        if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)

        findViewById<Button>(R.id.btnAccessibility).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.btnCapture).setOnClickListener {
            val mpm = getSystemService(MediaProjectionManager::class.java)
            projectionLauncher.launch(mpm.createScreenCaptureIntent())
        }
        findViewById<Button>(R.id.btnShot).setOnClickListener {
            BotController.requestDebugShot()
            Toast.makeText(this, "Switch to the game. Shot in 5 s, then come back.", Toast.LENGTH_LONG).show()
        }
        findViewById<Button>(R.id.btnStart).setOnClickListener {
            BotController.start()
            Toast.makeText(this, "Switch to the training ground. Starting in 5 s.", Toast.LENGTH_LONG).show()
        }
        findViewById<Button>(R.id.btnStop).setOnClickListener { BotController.stop() }
        findViewById<SwitchCompat>(R.id.swDry).apply {
            isChecked = Config.dryRun
            setOnCheckedChangeListener { _, checked -> Config.dryRun = checked }
        }
    }

    override fun onResume() {
        super.onResume()
        BotController.debugShot?.let { shot.setImageBitmap(it) }
        status.post(ticker)
    }

    override fun onPause() {
        status.removeCallbacks(ticker)
        super.onPause()
    }

    private fun refresh() {
        status.text = "Accessibility: " + (if (BotAccessibilityService.instance != null) "on" else "off") +
            "\nCapture: " + (if (CaptureService.running) "on" else "off") +
            "\nBot: " + (if (BotController.running) "running" else "stopped") +
            "\nLast action: " + BotController.lastAction +
            "\nLearned: " + BotController.learned
    }
}
