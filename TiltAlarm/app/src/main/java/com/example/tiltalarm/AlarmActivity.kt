package com.example.tiltalarm

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** アラーム鳴動中に表示される傾き迷路画面。ゴールするまで閉じられない。 */
class AlarmActivity : AppCompatActivity() {

    private lateinit var mazeView: MazeView
    private lateinit var tilt: TiltSensorManager
    private val handler = Handler(Looper.getMainLooper())
    private val emergencyStop = Runnable { stopAlarmAndFinish() }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())

        val difficulty = Difficulty.fromName(AlarmPrefs(this).difficulty)
        mazeView = MazeView(this, difficulty) { stopAlarmAndFinish() }
        tilt = TiltSensorManager(this) { ax, ay -> mazeView.setTilt(ax, ay) }

        val emergency = TextView(this).apply {
            text = getString(R.string.emergency)
            setTextColor(Color.argb(100, 255, 255, 255))
            textSize = 11f
            setPadding(32, 24, 32, 24)
            // 緊急解除: 10秒間の長押し（センサー故障・外出先などの救済措置）
            setOnTouchListener { _, ev ->
                when (ev.action) {
                    MotionEvent.ACTION_DOWN -> handler.postDelayed(emergencyStop, 10_000)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> handler.removeCallbacks(emergencyStop)
                }
                true
            }
        }

        val root = FrameLayout(this)
        root.addView(mazeView, FrameLayout.LayoutParams(-1, -1))
        root.addView(
            emergency,
            FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.END)
        )
        setContentView(root)

        // 戻るボタンを無効化
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { /* 何もしない */ }
        })
    }

    override fun onResume() {
        super.onResume()
        tilt.start()
        mazeView.resume()
    }

    override fun onPause() {
        tilt.stop()
        mazeView.pause()
        super.onPause()
    }

    override fun onDestroy() {
        handler.removeCallbacks(emergencyStop)
        super.onDestroy()
    }

    private fun stopAlarmAndFinish() {
        startService(Intent(this, AlarmService::class.java).setAction(AlarmService.ACTION_STOP))
        finish()
    }
}
