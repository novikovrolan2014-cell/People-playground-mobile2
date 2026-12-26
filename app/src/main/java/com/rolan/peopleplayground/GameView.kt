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
    private var selected: PhysicsParticle? = null
    private var initialized = false
    private var paused = false
    private var slowMotion = false

    private var lastPointerX = 0f
    private var lastPointerY = 0f
    private var lastPointerTime = 0L
    private var throwVelocityX = 0f
    private var throwVelocityY = 0f

    private data class UiButton(val id: String, val bounds: RectF, val action: () -> Unit)
    private val buttons = mutableListOf<UiButton>()

    private val background = Color.rgb(13, 17, 24)
    private val grid = Color.rgb(25, 32, 42)
    private val mint = Color.rgb(103, 226, 190)

    init {
        isFocusable = true
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        world.setBounds(w.toFloat(), h - dp(39f))
        if (!initialized && w > 0 && h > 0) {
            world.spawnRagdoll(w * 0.48f, spawnCenterY())
            initialized = true
        }
        buildButtons(w)
    }

    private fun buildButtons(w: Int) {
        buttons.clear()
        val ids = listOf("DUMMY", "BOX", "BALL", "PLATFORM", "PAUSE", "SLOW", "DELETE", "RESET")
        val margin = dp(10f)
        val gap = dp(7f)
        val buttonHeight = dp(34f)
        val cellWidth = (w.toFloat() - margin * 2f - gap * 3f) / 4f
        val top = dp(8f)
        val secondRow = top + buttonHeight + dp(7f)

        val actions = listOf<() -> Unit>(
            { world.spawnRagdoll(width * 0.48f, spawnCenterY()) },
            { world.spawnCrate(width * 0.68f, spawnCenterY() - dp(18f)) },
            { world.spawnBall(width * 0.68f, spawnCenterY() - dp(52f)) },
            { world.spawnPlatform(width * 0.68f, floorY() - dp(100f)) },
            { paused = !paused },
            { slowMotion = !slowMotion },
            {
                selected?.let { world.removeParticle(it) }
                selected = null
                dragged = null
            },
            {
                world.clear()
                world.spawnRagdoll(width * 0.48f, spawnCenterY())
                selected = null
                dragged = null
                paused = false
                slowMotion = false
            }
        )

        for (i in ids.indices) {
            val row = if (i < 4) 0 else 1
            val column = i % 4
            val left = margin + column * (cellWidth + gap)
            val topY = if (row == 0) top else secondRow
            buttons += UiButton(
                ids[i],
                RectF(left, topY, left + cellWidth, topY + buttonHeight),
                actions[i]
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(background)
        world.setBounds(width.toFloat(), floorY())
        drawGrid(canvas)

        val now = System.nanoTime()
        val delta = if (lastFrameNanos == 0L) 1f / 60f
        else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNanos = now

        if (!paused) world.step(delta, if (slowMotion) 0.35f else 1f)

        drawPlatforms(canvas)
        drawCrates(canvas)
        drawBalls(canvas)
        drawRagdolls(canvas)
        drawSelection(canvas)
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
            canvas.drawLine(x, dp(91f), x, height.toFloat(), paint)
            x += step
        }
        var y = dp(96f)
        while (y < height) {
            canvas.drawLine(0f, y, width.toFloat(), y, paint)
            y += step
        }
    }

    private fun drawFloor(canvas: Canvas) {
        val y = floorY()
        paint.color = Color.rgb(39, 49, 62)
        canvas.drawRect(0f, y, width.toFloat(), height.toFloat(), paint)
        paint.color = Color.rgb(63, 81, 99)
        canvas.drawRect(0f, y + dp(3f), width.toFloat(), y + dp(7f), paint)
        paint.color = mint
        paint.strokeWidth = dp(2f)
        canvas.drawLine(0f, y, width.toFloat(), y, paint)
    }

    private fun drawPlatforms(canvas: Canvas) {
        for (platform in world.platforms) {
            paint.color = Color.argb(65, 0, 0, 0)
            paint.strokeWidth = dp(17f)
            paint.strokeCap = Paint.Cap.ROUND
            canvas.drawLine(platform.left, platform.y + dp(4f), platform.right, platform.y + dp(4f), paint)
            paint.color = Color.rgb(103, 120, 139)
            paint.strokeWidth = dp(13f)
            canvas.drawLine(platform.left, platform.y, platform.right, platform.y, paint)
            paint.color = Color.rgb(183, 199, 215)
            paint.strokeWidth = dp(3f)
            canvas.drawLine(platform.left + dp(8f), platform.y - dp(2f),
                platform.right - dp(8f), platform.y - dp(2f), paint)
            paint.color = Color.rgb(58, 72, 88)
            paint.strokeWidth = dp(5f)
            canvas.drawLine(platform.left + dp(14f), platform.y + dp(7f),
                platform.left + dp(14f), platform.y + dp(23f), paint)
            canvas.drawLine(platform.right - dp(14f), platform.y + dp(7f),
                platform.right - dp(14f), platform.y + dp(23f), paint)
        }
        paint.strokeCap = Paint.Cap.BUTT
    }

    private fun drawCrates(canvas: Canvas) {
        for (crate in world.crates) {
            val points = crate.points
            val path = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
                close()
            }
            val centerX = points.map { it.x }.average().toFloat()
            val centerY = points.map { it.y }.average().toFloat()
            paint.color = Color.argb(65, 0, 0, 0)
            canvas.drawCircle(centerX + dp(5f), centerY + dp(8f), dp(39f), paint)
            paint.color = Color.rgb(103, 72, 45)
            canvas.drawPath(path, paint)
            paint.color = Color.rgb(198, 145, 88)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(3f)
            canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
            paint.color = Color.rgb(77, 54, 38)
            canvas.drawLine(points[0].x, points[0].y, points[2].x, points[2].y, paint)
            canvas.drawLine(points[1].x, points[1].y, points[3].x, points[3].y, paint)
            paint.color = Color.rgb(218, 172, 115)
            paint.strokeWidth = dp(2f)
            canvas.drawLine(points[0].x, points[0].y,
                (points[0].x + points[1].x) * 0.5f,
                (points[0].y + points[1].y) * 0.5f, paint)
        }
    }

    private fun drawBalls(canvas: Canvas) {
        for (ball in world.balls) {
            paint.color = Color.argb(55, 0, 0, 0)
            canvas.drawCircle(ball.x + dp(5f), ball.y + dp(8f), ball.radius * 1.02f, paint)
            paint.color = Color.rgb(52, 65, 81)
            canvas.drawCircle(ball.x, ball.y, ball.radius + dp(2f), paint)
            paint.color = Color.rgb(105, 127, 151)
            canvas.drawCircle(ball.x, ball.y, ball.radius, paint)
            paint.color = Color.rgb(165, 187, 208)
            canvas.drawCircle(ball.x - ball.radius * 0.27f, ball.y - ball.radius * 0.31f,
                ball.radius * 0.25f, paint)
            paint.color = Color.rgb(40, 53, 68)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(2f)
            canvas.drawCircle(ball.x, ball.y, ball.radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawRagdolls(canvas: Canvas) {
        val widths = listOf(11f, 19f, 10f, 8f, 10f, 8f, 13f, 11f, 13f, 11f)

        for (ragdoll in world.ragdolls) {
            paint.strokeCap = Paint.Cap.ROUND
            paint.style = Paint.Style.STROKE
            for ((index, pair) in ragdoll.bones.withIndex()) {
                val (a, b) = pair
                val width = dp(widths[index.coerceAtMost(widths.lastIndex)])
                paint.color = Color.rgb(31, 39, 50)
                paint.strokeWidth = width + dp(4f)
                canvas.drawLine(a.x, a.y, b.x, b.y, paint)
                paint.color = when (index) {
                    0, 1 -> Color.rgb(162, 178, 195)
                    in 2..5 -> Color.rgb(194, 207, 220)
                    else -> Color.rgb(143, 161, 181)
                }
                paint.strokeWidth = width
                canvas.drawLine(a.x, a.y, b.x, b.y, paint)
                paint.color = Color.argb(145, 235, 242, 248)
                paint.strokeWidth = max(dp(1.5f), width * 0.19f)
                canvas.drawLine(a.x - dp(1f), a.y - dp(1f), b.x - dp(1f), b.y - dp(1f), paint)
            }

            paint.style = Paint.Style.FILL
            for (point in ragdoll.points.drop(1)) {
                paint.color = Color.rgb(35, 44, 56)
                canvas.drawCircle(point.x, point.y, point.radius + dp(2.5f), paint)
                paint.color = Color.rgb(175, 192, 209)
                canvas.drawCircle(point.x, point.y, point.radius, paint)
                paint.color = Color.rgb(225, 233, 241)
                canvas.drawCircle(point.x - dp(2f), point.y - dp(2f), point.radius * 0.30f, paint)
            }

            val head = ragdoll.points.first()
            paint.color = Color.rgb(35, 44, 56)
            canvas.drawCircle(head.x, head.y, head.radius + dp(2.5f), paint)
            paint.color = Color.rgb(210, 221, 231)
            canvas.drawCircle(head.x, head.y, head.radius, paint)
            paint.color = Color.rgb(244, 248, 251)
            canvas.drawCircle(head.x - dp(4f), head.y - dp(5f), dp(4f), paint)
            paint.color = Color.rgb(64, 77, 91)
            canvas.drawCircle(head.x + dp(5f), head.y - dp(1f), dp(2f), paint)
            paint.style = Paint.Style.STROKE
            paint.color = Color.rgb(125, 145, 164)
            paint.strokeWidth = dp(1.5f)
            canvas.drawCircle(head.x, head.y, head.radius, paint)
            paint.style = Paint.Style.FILL
        }
    }

    private fun drawSelection(canvas: Canvas) {
        val particle = selected ?: return
        paint.color = Color.argb(50, 103, 226, 190)
        canvas.drawCircle(particle.x, particle.y, particle.radius + dp(7f), paint)
        paint.color = mint
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = dp(2f)
        canvas.drawCircle(particle.x, particle.y, particle.radius + dp(8f), paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawButtons(canvas: Canvas) {
        for (button in buttons) {
            val isDanger = button.id == "RESET"
            val isActive = (button.id == "PAUSE" && paused) ||
                (button.id == "SLOW" && slowMotion) ||
                (button.id == "DELETE" && selected != null)

            paint.color = when {
                isDanger -> Color.rgb(65, 43, 52)
                isActive -> Color.rgb(30, 78, 70)
                else -> Color.rgb(29, 39, 52)
            }
            canvas.drawRoundRect(button.bounds, dp(9f), dp(9f), paint)
            paint.color = when {
                isDanger -> Color.rgb(229, 143, 157)
                isActive -> mint
                else -> Color.rgb(83, 106, 128)
            }
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(1.2f)
            canvas.drawRoundRect(button.bounds, dp(9f), dp(9f), paint)
            paint.style = Paint.Style.FILL

            paint.color = if (button.id == "DELETE" && selected == null) {
                Color.rgb(116, 128, 141)
            } else {
                Color.rgb(239, 244, 249)
            }
            paint.textSize = dp(10f)
            paint.typeface = android.graphics.Typeface.create(
                "sans-serif-medium", android.graphics.Typeface.BOLD
            )
            paint.textAlign = Paint.Align.CENTER
            val label = when (button.id) {
                "PAUSE" -> if (paused) "RESUME" else "PAUSE"
                "SLOW" -> if (slowMotion) "0.35X" else "SLOW"
                else -> button.id
            }
            val baseline = button.bounds.centerY() - (paint.ascent() + paint.descent()) / 2f
            canvas.drawText(label, button.bounds.centerX(), baseline, paint)
        }

        paint.textAlign = Paint.Align.LEFT
        paint.color = Color.rgb(160, 177, 195)
        paint.textSize = dp(10f)
        paint.typeface = android.graphics.Typeface.create(
            "sans-serif", android.graphics.Typeface.NORMAL
        )
        val status = buildString {
            append(world.objectCount.toString())
            append(" OBJECTS")
            if (paused) append("  •  PAUSED")
            if (slowMotion) append("  •  0.35X")
            append("  •  DRAG TO MOVE / THROW")
        }
        canvas.drawText(status, dp(12f), height - dp(13f), paint)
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
                selected = dragged
                throwVelocityX = 0f
                throwVelocityY = 0f
                lastPointerX = x
                lastPointerY = y
                lastPointerTime = event.eventTime
                dragged?.let {
                    it.x = x
                    it.y = y
                    it.oldX = x
                    it.oldY = y
                }
                invalidate()
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                dragged?.let { particle ->
                    val elapsedMs = max(1L, event.eventTime - lastPointerTime).toFloat()
                    val frameFactor = (16.67f / elapsedMs).coerceIn(0.15f, 3.5f)
                    throwVelocityX = (x - lastPointerX) * frameFactor
                    throwVelocityY = (y - lastPointerY) * frameFactor
                    particle.x = x
                    particle.y = y
                    particle.oldX = x
                    particle.oldY = y
                    lastPointerX = x
                    lastPointerY = y
                    lastPointerTime = event.eventTime
                }
                return true
            }

            MotionEvent.ACTION_UP -> {
                dragged?.let { particle ->
                    particle.oldX = particle.x - throwVelocityX * 0.68f
                    particle.oldY = particle.y - throwVelocityY * 0.68f
                }
                dragged = null
                performClick()
                invalidate()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                dragged = null
                throwVelocityX = 0f
                throwVelocityY = 0f
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    private fun floorY(): Float = height.toFloat() - dp(39f)

    private fun spawnCenterY(): Float {
        val sceneTop = dp(95f)
        return (sceneTop + floorY()) * 0.5f
    }

    private fun dp(value: Float): Float = value * densityScale
}
