package com.example.tiltalarm

import android.Manifest
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.TimePicker
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: AlarmPrefs
    private lateinit var timePicker: TimePicker
    private lateinit var radio: RadioGroup
    private lateinit var checkRepeat: CheckBox
    private lateinit var statusText: TextView
    private lateinit var btnToggle: Button

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = AlarmPrefs(this)

        timePicker = findViewById(R.id.timePicker)
        radio = findViewById(R.id.radioDifficulty)
        checkRepeat = findViewById(R.id.checkRepeat)
        statusText = findViewById(R.id.statusText)
        btnToggle = findViewById(R.id.btnToggle)

        timePicker.setIs24HourView(true)
        timePicker.hour = prefs.hour
        timePicker.minute = prefs.minute
        checkRepeat.isChecked = prefs.repeatDaily
        radio.check(
            when (Difficulty.fromName(prefs.difficulty)) {
                Difficulty.EASY -> R.id.rbEasy
                Difficulty.NORMAL -> R.id.rbNormal
                Difficulty.HELL -> R.id.rbHell
            }
        )

        btnToggle.setOnClickListener {
            if (prefs.enabled) disableAlarm() else enableAlarm()
        }
        findViewById<Button>(R.id.btnTest).setOnClickListener { testRing() }

        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    private fun selectedDifficulty(): Difficulty = when (radio.checkedRadioButtonId) {
        R.id.rbEasy -> Difficulty.EASY
        R.id.rbHell -> Difficulty.HELL
        else -> Difficulty.NORMAL
    }

    private fun saveSettings() {
        prefs.hour = timePicker.hour
        prefs.minute = timePicker.minute
        prefs.repeatDaily = checkRepeat.isChecked
        prefs.difficulty = selectedDifficulty().name
    }

    private fun enableAlarm() {
        saveSettings()
        requestFullScreenIntentIfNeeded()
        prefs.enabled = true
        AlarmScheduler.schedule(this, prefs)
        refreshStatus()
    }

    private fun disableAlarm() {
        AlarmScheduler.cancel(this)
        prefs.enabled = false
        refreshStatus()
    }

    private fun testRing() {
        saveSettings()
        ContextCompat.startForegroundService(
            this, Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_START)
        )
        startActivity(Intent(this, AlarmActivity::class.java))
    }

    /** Android 14+ ではロック画面への全画面表示が許可制 */
    private fun requestFullScreenIntentIfNeeded() {
        if (Build.VERSION.SDK_INT >= 34) {
            val nm = getSystemService(NotificationManager::class.java)
            if (!nm.canUseFullScreenIntent()) {
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                        Uri.parse("package:$packageName")
                    )
                )
            }
        }
    }

    private fun refreshStatus() {
        if (prefs.enabled) {
            val t = AlarmScheduler.nextTriggerMillis(prefs.hour, prefs.minute)
            val text = SimpleDateFormat("M/d (E) HH:mm", Locale.JAPAN).format(Date(t))
            statusText.text = getString(R.string.status_on, text)
            btnToggle.setText(R.string.btn_cancel)
        } else {
            statusText.setText(R.string.status_off)
            btnToggle.setText(R.string.btn_set)
        }
    }
}
