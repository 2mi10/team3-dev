package com.example.tiltalarm

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.View
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * 傾き迷路。毎回ランダムに迷路を生成（深さ優先探索）し、Canvas で描画・物理演算する。
 */
class MazeView(
    context: Context,
    private val difficulty: Difficulty,
    private val onCleared: () -> Unit
) : View(context) {

    private class Wall(val l: Float, val t: Float, val r: Float, val b: Float)

    private val density = resources.displayMetrics.density
    private val walls = ArrayList<Wall>()

    private var cols = 0
    private var rows = 0
    private var cell = 0f
    private var offX = 0f
    private var offY = 0f
    private var wallT = 0f
    private var radius = 0f

    private var bx = 0f
    private var by = 0f
    private var vx = 0f
    private var vy = 0f
    private var goalX = 0f
    private var goalY = 0f

    private var tiltX = 0f
    private var tiltY = 0f

    private var running = false
    private var cleared = false
    private var lastNs = 0L
    private var graceUntilNs = 0L
    private var timeLeft = difficulty.timeLimitSeconds.toFloat()
    private var anim = 0f

    private val bgPaint = Paint().apply { color = 0xFF0A0E27.toInt() }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x4400E5FF }
    private val wallPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF00E5FF.toInt() }
    private val ballPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE8E8E8.toInt() }
    private val shinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    private val goalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00E676.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 3 * density
    }
    private val infoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 15 * density
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF00E5FF.toInt()
        textSize = 26 * density
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE040FB.toInt()
        textSize = 20 * density
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val hintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xAAFFFFFF.toInt()
        textSize = 12 * density
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    fun setTilt(ax: Float, ay: Float) {
        tiltX = ax
        tiltY = ay
    }

    fun resume() {
        if (cleared) return
        running = true
        lastNs = System.nanoTime()
        invalidate()
    }

    fun pause() {
        running = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        generate()
    }

    // ---------------------------------------------------------------- 迷路生成
    private fun generate() {
        if (width == 0 || height == 0) return
        val margin = 12 * density
        val hudTop = 100 * density
        val hudBottom = 40 * density

        cols = (1f / difficulty.pathWidthRatio).roundToInt().coerceAtLeast(3)
        cell = (width - 2 * margin) / cols
        val availH = height - hudTop - hudBottom
        val fitRows = (availH / cell).toInt()
        rows = min(fitRows, (cols * 1.5f).toInt()).coerceAtLeast(3)

        offX = margin
        offY = hudTop + (availH - rows * cell) / 2f
        wallT = cell * 0.12f
        radius = cell * 0.25f

        // 各マスの右壁・下壁。最初は全て壁ありにして掘り進める
        val rightWall = Array(rows) { BooleanArray(cols) { true } }
        val bottomWall = Array(rows) { BooleanArray(cols) { true } }
        val visited = Array(rows) { BooleanArray(cols) }
        val stack = ArrayList<Int>()
        visited[0][0] = true
        stack.add(0)
        while (stack.isNotEmpty()) {
            val cur = stack.last()
            val r = cur / cols
            val c = cur % cols
            val nb = ArrayList<IntArray>()
            if (r > 0 && !visited[r - 1][c]) nb.add(intArrayOf(r - 1, c, 0))
            if (r < rows - 1 && !visited[r + 1][c]) nb.add(intArrayOf(r + 1, c, 1))
            if (c > 0 && !visited[r][c - 1]) nb.add(intArrayOf(r, c - 1, 2))
            if (c < cols - 1 && !visited[r][c + 1]) nb.add(intArrayOf(r, c + 1, 3))
            if (nb.isEmpty()) {
                stack.removeAt(stack.size - 1)
            } else {
                val n = nb[Random.nextInt(nb.size)]
                when (n[2]) {
                    0 -> bottomWall[r - 1][c] = false
                    1 -> bottomWall[r][c] = false
                    2 -> rightWall[r][c - 1] = false
                    else -> rightWall[r][c] = false
                }
                visited[n[0]][n[1]] = true
                stack.add(n[0] * cols + n[1])
            }
        }

        // 壁を矩形リストへ変換（グリッド線上に厚み wallT で配置）
        walls.clear()
        val half = wallT / 2f
        for (r in 0..rows) {
            for (c in 0 until cols) {
                if (r == 0 || r == rows || bottomWall[r - 1][c]) {
                    val y = offY + r * cell
                    val x = offX + c * cell
                    walls.add(Wall(x - half, y - half, x + cell + half, y + half))
                }
            }
        }
        for (c in 0..cols) {
            for (r in 0 until rows) {
                if (c == 0 || c == cols || rightWall[r][c - 1]) {
                    val x = offX + c * cell
                    val y = offY + r * cell
                    walls.add(Wall(x - half, y - half, x + half, y + cell + half))
                }
            }
        }

        goalX = offX + cols * cell - cell / 2f
        goalY = offY + rows * cell - cell / 2f
        resetBall()
    }

    private fun resetBall() {
        bx = offX + cell / 2f
        by = offY + cell / 2f
        vx = 0f
        vy = 0f
        graceUntilNs = System.nanoTime() + 600_000_000L
    }

    // ---------------------------------------------------------------- 物理演算
    private fun step(dt: Float) {
        anim += dt
        timeLeft -= dt
        if (timeLeft <= 0f) {
            // 時間切れ: 新しい迷路で最初から
            timeLeft = difficulty.timeLimitSeconds.toFloat()
            generate()
            return
        }

        vx += tiltX * difficulty.sensitivity * cell * dt
        vy += tiltY * difficulty.sensitivity * cell * dt
        val damp = 0.96f.pow(dt * 60f) // 摩擦（氷の上のような慣性）
        vx *= damp
        vy *= damp
        val maxSpeed = cell * 9f
        val sp = hypot(vx, vy)
        if (sp > maxSpeed) {
            vx *= maxSpeed / sp
            vy *= maxSpeed / sp
        }

        bx += vx * dt
        by += vy * dt

        if (collide() && difficulty.resetOnWall && System.nanoTime() > graceUntilNs) {
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            if (difficulty.regenerateOnFail) generate() else resetBall()
            return
        }

        if (hypot(bx - goalX, by - goalY) < cell * 0.3f) {
            cleared = true
            running = false
            onCleared()
        }
    }

    /** 円と壁矩形の衝突解決。接触したら true */
    private fun collide(): Boolean {
        var hit = false
        for (w in walls) {
            val cx = bx.coerceIn(w.l, w.r)
            val cy = by.coerceIn(w.t, w.b)
            val dx = bx - cx
            val dy = by - cy
            val d2 = dx * dx + dy * dy
            if (d2 >= radius * radius) continue
            hit = true
            if (d2 > 1e-6f) {
                val d = sqrt(d2)
                val nx = dx / d
                val ny = dy / d
                val push = radius - d
                bx += nx * push
                by += ny * push
                val vn = vx * nx + vy * ny
                if (vn < 0f) { // 反発係数 0.5
                    vx -= 1.5f * vn * nx
                    vy -= 1.5f * vn * ny
                }
            } else {
                // 中心が壁の内部に入ってしまった場合は最も近い辺の外へ押し出す
                val toL = bx - w.l
                val toR = w.r - bx
                val toT = by - w.t
                val toB = w.b - by
                val m = min(min(toL, toR), min(toT, toB))
                when (m) {
                    toL -> bx = w.l - radius
                    toR -> bx = w.r + radius
                    toT -> by = w.t - radius
                    else -> by = w.b + radius
                }
            }
        }
        return hit
    }

    // ---------------------------------------------------------------- 描画
    override fun onDraw(canvas: Canvas) {
        canvas.drawPaint(bgPaint)
        if (running) {
            val now = System.nanoTime()
            val dt = ((now - lastNs) / 1_000_000_000f).coerceIn(0f, 0.033f)
            lastNs = now
            step(dt)
        }

        val glow = wallT * 0.7f
        for (w in walls) {
            rect.set(w.l - glow, w.t - glow, w.r + glow, w.b + glow)
            canvas.drawRoundRect(rect, glow, glow, glowPaint)
        }
        for (w in walls) {
            rect.set(w.l, w.t, w.r, w.b)
            canvas.drawRect(rect, wallPaint)
        }

        // ゴール（脈動するリング）
        val pulse = 1f + 0.12f * sin(anim * 4f)
        canvas.drawCircle(goalX, goalY, cell * 0.3f * pulse, goalPaint)
        canvas.drawCircle(goalX, goalY, cell * 0.15f, goalPaint)
        canvas.drawText("GOAL", goalX - infoPaint.measureText("GOAL") / 2f, goalY - cell * 0.4f, infoPaint)

        // ボール（復活直後は半透明）
        val inGrace = System.nanoTime() < graceUntilNs
        ballPaint.alpha = if (inGrace) 120 else 255
        canvas.drawCircle(bx, by, radius, ballPaint)
        shinePaint.alpha = if (inGrace) 120 else 255
        canvas.drawCircle(bx - radius * 0.3f, by - radius * 0.3f, radius * 0.3f, shinePaint)

        // HUD
        val m = 16 * density
        canvas.drawText("LEVEL: ${difficulty.name}", m, 28 * density, infoPaint)
        val t = max(0, timeLeft.toInt())
        val timeText = "TIME %02d:%02d".format(t / 60, t % 60)
        canvas.drawText(timeText, width - m - infoPaint.measureText(timeText), 28 * density, infoPaint)
        canvas.drawText("傾き迷路 3D", width / 2f, 62 * density, titlePaint)
        canvas.drawText("TILT MAZE", width / 2f, 88 * density, subTitlePaint)
        canvas.drawText(context.getString(R.string.maze_hint), width / 2f, height - 20 * density, hintPaint)

        if (running) postInvalidateOnAnimation()
    }
}
