package com.rolan.peopleplayground

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import kotlin.math.max
import kotlin.math.min

internal class GameView(context: Context) : View(context) {
    private val world = PhysicsWorld()
    private val densityScale = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var lastFrameNanos = 0L
    private var dragged: PhysicsParticle? = null
    private var initialized = false

    private data class UiButton(val label: String, val bounds: RectF, val action: () -> Unit)
    private val buttons = mutableListOf<UiButton>()

    private val background = Color.rgb(14, 17, 23)
    private val grid = Color.rgb(27, 33, 42)
    private val mint = Color.rgb(102, 217, 184)
    private val bodyColor = Color.rgb(222, 226, 231)
    private val lineColor = Color.rgb(142, 155, 169)

    init {
        isFocusable = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        world.setBounds(w.toFloat(), h - dp(34f))
        if (!initialized && w > 0 && h > 0) {
            world.spawnRagdoll(w * 0.48f, h * 0.48f)
            initialized = true
        }
        buildButtons(w, h)
    }

    private fun buildButtons(w: Int, h: Int) {
        buttons.clear()
        val labels = listOf("MANNEQUIN", "CRATE", "BALL", "PLATFORM", "CLEAR")
        val gap = dp(7f)
        val buttonHeight = dp(42f)
        val top = dp(12f)
        var left = dp(12f)
        val available = (w.toFloat() - dp(24f) - gap * 4f).coerceAtLeast(dp(220f))
        val widths = listOf(0.27f, 0.16f, 0.15f, 0.24f, 0.18f).map { available * it }
        val actions = listOf<() -> Unit>(
            { world.spawnRagdoll(width * 0.52f, height * 0.48f) },
            { world.spawnCrate(width * 0.70f, height * 0.48f) },
            { world.spawnBall(width * 0.70f, height * 0.42f) },
            { world.spawnPlatform(width * 0.66f, height * 0.70f) },
            { world.clear() }
        )
        for (i in labels.indices) {
            val right = min(w - dp(8f), left + widths[i])
            buttons += UiButton(labels[i], RectF(left, top, right, top + buttonHeight), actions[i])
            left = right + gap
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(background)
        drawGrid(canvas)

        if (height > 0) {
            world.setBounds(width.toFloat(), height - dp(34f))
            val now = System.nanoTime()
            val delta = if (lastFrameNanos == 0L) 0.016f
            else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.033f)
            lastFrameNanos = now
            world.step(delta)
        }

        drawPlatforms(canvas)
        drawCrates(canvas)
        drawBalls(canvas)
        drawRagdolls(canvas)
        drawFloor(canvas)
        drawButtons(canvas)
        postInvalidateOnAnimation()
    }

    private fun drawGrid(canvas: Canvas) {
        paint.color = grid
        paint.strokeWidth = dp(1f)
        val step = dp(34f)
        var x = 0f
        while (x < width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), paint)
            x += step
        }
        var y = dp(65f)
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, paint)
            y += step
        }
    }

    private fun drawFloor(canvas: Canvas) {
        val y = height - dp(34f)
        paint.color = Color.rgb(47, 57, 69)
        canvas.drawRect(0f, y, width.toFloat(), height.toFloat(), paint)
        paint.color = mint
        paint.strokeWidth = dp(2f)
        canvas.drawLine(0f, y, width.toFloat(), y, paint)
    }

    private fun drawPlatforms(canvas: Canvas) {
        for (platform in world.platforms) {
            paint.color = Color.rgb(104, 119, 135)
            paint.strokeWidth = dp(12f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(platform.left, platform.y, platform.right, platform.y, paint)
            paint.color = Color.rgb(57, 69, 82)
            paint.strokeWidth = dp(4f)
            canvas.drawLine(platform.left + dp(12f), platform.y + dp(7f),
                platform.left + dp(12f), platform.y + dp(25f), paint)
            canvas.drawLine(platform.right - dp(12f), platform.y + dp(7f),
                platform.right - dp(12f), platform.y + dp(25f), paint)
        }
    }

    private fun drawCrates(canvas: Canvas) {
        for (crate in world.crates) {
            val points = crate.points
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                close()
            }
            paint.color = Color.rgb(139, 103, 65)
            canvas.drawPath(path, paint)
            paint.color = Color.rgb(202, 158, 103)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(3f)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(94, 68, 46)
            canvas.drawLine(points[0].x, points[0].y, points[2].x, points[2].y, paint)
            canvas.drawLine(points[1].x, points[1].y, points[3].x, points[3].y, paint)
        }
    }

    private fun drawBalls(canvas: Canvas) {
        for (ball in world.balls) {
            paint.color = Color.rgb(103, 119, 137)
            canvas.drawCircle(ball.x, ball.y, ball.radius, paint)
            paint.color = Color.rgb(193, 205, 217)
            canvas.drawCircle(ball.x - ball.radius * 0.28f, ball.y - ball.radius * 0.3f,
                ball.radius * 0.22f, paint)
            paint.color = Color.rgb(57, 68, 81)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2f)
            canvas.drawCircle(ball.x, ball.y, ball.radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawRagdolls(canvas: Canvas) {
        for (ragdoll in world.ragdolls) {
            // Rounded, shaded body segments create a more readable mannequin silhouette.
            paint.strokeCap = Paint.Cap.ROUND
            paint.style = Paint.Style.STROKE
            val widths = listOf(11f, 19f, 10f, 8f, 10f, 8f, 13f, 11f, 13f, 11f)
            for ((index, pair) in ragdoll.bones.withIndex()) {
                val (a, b) = pair
                val width = dp(widths[index.coerceAtMost(widths.lastIndex)])
                paint.color = Color.rgb(35, 42, 51)
                paint.strokeWidth = width + dp(3f)
                canvas.drawLine(a.x, a.y, b.x, b.y, paint)
                paint.color = when (index) {
                    0, 1 -> Color.rgb(176, 190, 202)
                    in 2..5 -> Color.rgb(205, 213, 221)
                    else -> Color.rgb(157, 172, 187)
                }
                paint.strokeWidth = width
                canvas.drawLine(a.x, a.y, b.x, b.y, paint)
                paint.color = Color.rgb(230, 235, 240)
                paint.strokeWidth = max(dp(2f), width * 0.22f)
                canvas.drawLine(a.x - dp(1f), a.y - dp(1f), b.x - dp(1f), b.y - dp(1f), paint)
            }
            paint.style = Paint.Style.FILL
            for (point in ragdoll.points.drop(1)) {
                paint.color = Color.rgb(45, 54, 65)
                canvas.drawCircle(point.x, point.y, point.radius + dp(2f), paint)
                paint.color = Color.rgb(190, 202, 214)
                canvas.drawCircle(point.x, point.y, point.radius, paint)
                paint.color = Color.rgb(224, 231, 238)
                canvas.drawCircle(point.x - dp(2f), point.y - dp(2f), point.radius * 0.32f, paint)
            }
            val head = ragdoll.points.first()
            paint.color = Color.rgb(39, 47, 57)
            canvas.drawCircle(head.x, head.y, head.radius + dp(2f), paint)
            paint.color = Color.rgb(215, 223, 231)
            canvas.drawCircle(head.x, head.y, head.radius, paint)
            paint.color = Color.rgb(242, 246, 249)
            canvas.drawCircle(head.x - dp(4f), head.y - dp(5f), dp(4f), paint)
            paint.color = Color.rgb(63, 74, 86)
            canvas.drawCircle(head.x + dp(5f), head.y - dp(1f), dp(2f), paint)
            paint.style = Paint.Style.STROKE
            paint.color = Color.rgb(128, 144, 160)
            paint.strokeWidth = dp(1.5f)
            canvas.drawCircle(head.x, head.y, head.radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawButtons(canvas: Canvas) {
        for (button in buttons) {
            paint.color = if (button.label == "CLEAR") Color.rgb(75, 52, 58) else Color.rgb(34, 43, 54)
            canvas.drawRoundRect(button.bounds, dp(9f), dp(9f), paint)
            paint.color = if (button.label == "CLEAR") Color.rgb(255, 170, 176) else mint
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1f)
            canvas.drawRoundRect(button.bounds, dp(9f), dp(9f), paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.textSize = dp(11f)
            paint.typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD)
            paint.textAlign = Paint.Align.CENTER
            val baseline = button.bounds.centerY() - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(button.label, button.bounds.centerX(), baseline, paint)
        }
        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.rgb(151, 165, 181)
        paint.textSize = dp(11f)
        canvas.drawText("DRAG BODY PARTS  •  EXPERIMENT", dp(14f), height - dp(12f), paint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val button = buttons.firstOrNull { it.bounds.contains(x, y) }
                if (button != null) {
                    button.action()
                    invalidate()
                    return true
                }
                dragged = world.nearestParticle(x, y, dp(48f))
                if (dragged != null) {
                    dragged!!.x = x
                    dragged!!.y = y
                    dragged!!.oldX = x
                    dragged!!.oldY = y
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                dragged?.let {
                    it.x = x
                    it.y = y
                    it.oldX = x
                    it.oldY = y
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                dragged = null
                performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun dp(value: Float): Float = value * densityScale
}
