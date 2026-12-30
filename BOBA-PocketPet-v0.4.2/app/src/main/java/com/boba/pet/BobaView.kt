package com.boba.pet

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.util.LongSparseArray
import android.view.View
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

enum class State { IDLE, OBSERVE, WALK, HAPPY, SURPRISED, PLAYFUL, PETTING, DRAG, SLEEPING, STRETCH, PEEK }

/** Vector capybara on a transparent 100 x 115 grid, shaded with gradients. */
class BobaView(context: Context) : View(context) {
    var state = State.IDLE
        private set
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shaders = LongSparseArray<Shader>()
    private var since = now()
    var kind = AppKind.OTHER
    var gazeX = 0f   // direction toward the middle of the screen
    var gazeY = 0f
    var atEdge = false
    private var nextCute = now() + 20_000
    private var nextBlink = now() + 3000
    private var nextLook = now() + 6000
    private var nextEar = now() + 4000
    private var earSide = 0
    private var targetX = 0f
    private var targetY = 0f
    private var lookX = 0f
    private var lookY = 0f
    private var tilt = 0f
    private var running = false

    private fun now() = SystemClock.uptimeMillis()

    private val tick = object : Runnable {
        override fun run() {
            update()
            invalidate()
            postDelayed(this, if (state == State.SLEEPING) 100L else 33L)
        }
    }

    fun start() { running = true; removeCallbacks(tick); post(tick) }
    fun stop() { running = false; removeCallbacks(tick) }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        removeCallbacks(tick)
        if (visibility == VISIBLE && running) post(tick)
    }

    override fun onDetachedFromWindow() { removeCallbacks(tick); shaders.clear(); super.onDetachedFromWindow() }

    private fun change(s: State) { state = s; since = now() }

    fun react(s: State) {
        change(s)
        targetX = 0f; targetY = 0f
        invalidate()
    }

    fun curious() {
        if (state != State.IDLE && state != State.OBSERVE) return
        change(State.OBSERVE); targetX = gazeX * 1.8f; targetY = gazeY
    }

    fun sleep() { change(State.SLEEPING); targetX = 0f; targetY = 0f; invalidate() }
    fun wake() { if (state == State.SLEEPING) change(State.STRETCH) }
    fun walk(direction: Float) { change(State.WALK); targetX = direction * 4f; targetY = 0f }
    fun arrive() { if (state == State.WALK) { change(State.IDLE); targetX = 0f } }

    private fun update() {
        val t = now()
        val limit = when (state) {
            State.HAPPY, State.PETTING -> 2000L
            State.SURPRISED -> 900L
            State.PLAYFUL -> 1800L
            State.OBSERVE -> 1800L
            State.STRETCH -> 1600L
            State.PEEK -> 2400L
            else -> Long.MAX_VALUE
        }
        if (t - since > limit) { change(State.IDLE); targetX = 0f; targetY = 0f }
        if (state == State.IDLE && t > nextLook) {
            nextLook = t + Random.nextLong(3500, 9000)
            val roll = Random.nextInt(10)
            if (roll == 0) change(State.STRETCH)
            else if (roll == 9 && atEdge) change(State.PEEK)
            else {
                change(State.OBSERVE)
                // center, center with a peek, left, right, up, down, head tilt
                val peek = if (kind == AppKind.SOCIAL) 2.2f else 1.6f
                val (x, y) = when (roll) {
                    1, 2, 3 -> gazeX to gazeY
                    4 -> gazeX * peek to 0f
                    5 -> -3.5f to 0f
                    6 -> 3.5f to 0f
                    7 -> 0f to -3f
                    8 -> 0f to 3f
                    else -> (if (Random.nextBoolean()) 4.5f else -4.5f) to 0f
                }
                targetX = x; targetY = y
            }
        }
        if (state == State.IDLE && t > nextCute) {
            nextCute = t + Random.nextLong(30_000, 70_000)
            if (kind == AppKind.SOCIAL || kind == AppKind.HOME) change(State.HAPPY)
        }
        if (t > nextBlink + 150)
            nextBlink = t + if (Random.nextInt(6) == 0) 250L else Random.nextLong(2500, 6000)
        if (t > nextEar + 300) { nextEar = t + Random.nextLong(3000, 9000); earSide = Random.nextInt(2) }
        // Ease toward targets so changes are never abrupt
        lookX += (targetX - lookX) * 0.15f
        lookY += (targetY - lookY) * 0.15f
        val wantTilt = if (state == State.PETTING) 7f else if (state == State.OBSERVE) targetX else 0f
        tilt += (wantTilt - tilt) * 0.12f
    }

    // One gradient per colour pair on a fixed circle, scaled to size: the cache cannot grow
    private fun ball(c: Canvas, light: Long, dark: Long, x: Float, y: Float, rx: Float, ry: Float) {
        paint.style = Paint.Style.FILL
        paint.color = -0x1000000
        val key = light * 31 + dark
        paint.shader = shaders.get(key) ?: RadialGradient(-30f, -40f, 150f,
            light.toInt(), dark.toInt(), Shader.TileMode.CLAMP).also { shaders.put(key, it) }
        c.save()
        c.translate(x, y)
        c.scale(rx / 100f, ry / 100f)
        c.drawOval(-100f, -100f, 100f, 100f, paint)
        c.restore()
        paint.shader = null
    }

    private fun dot(c: Canvas, color: Long, x: Float, y: Float, rx: Float, ry: Float = rx) {
        paint.style = Paint.Style.FILL; paint.color = color.toInt()
        c.drawOval(x - rx, y - ry, x + rx, y + ry, paint)
    }

    private fun arc(c: Canvas, x: Float, y: Float, r: Float, start: Float) {
        paint.color = 0xFF3B2417.toInt(); paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.8f; paint.strokeCap = Paint.Cap.ROUND
        c.drawArc(x - r, y - r, x + r, y + r, start, 180f, false, paint)
    }

    override fun onDraw(c: Canvas) {
        val t = now()
        val sleeping = state == State.SLEEPING
        val happy = state == State.HAPPY || state == State.PETTING
        val walking = state == State.WALK
        val step = if (walking) sin(t / 110.0).toFloat() else 0f
        val jump = if (state == State.SURPRISED)
            sin(((t - since) / 900f).coerceIn(0f, 1f) * 3.14f) * 10f else 0f
        val breath = sin(t / if (sleeping) 1000.0 else 550.0).toFloat()

        c.save()
        c.scale(width / 100f, height / 115f)
        dot(c, 0x33000000, 50f, 110f, 30f - jump, 4f)      // ground shadow
        c.translate(0f, 12f - jump - abs(step) * 2f)
        val stretching = state == State.STRETCH
        val reach = if (stretching) sin(((t - since) / 1600f).coerceIn(0f, 1f) * 3.14f) else 0f
        c.scale(1f - reach * 0.06f, 1f + reach * 0.1f, 50f, 98f)
        if (state == State.PEEK) {
            // Slide partly past the screen edge, then come back
            val p = sin(((t - since) / 2400f).coerceIn(0f, 1f) * 3.14f)
            c.translate((if (gazeX > 0) -1f else 1f) * 38f * p, 0f)
        }
        if (state == State.DRAG) c.rotate(sin(t / 130.0).toFloat() * 7f, 50f, 10f)
        if (state == State.PLAYFUL) c.rotate(sin(t / 95.0).toFloat() * 9f, 50f, 90f)
        if (walking) c.rotate(step * 3f, 50f, 90f)

        ball(c, 0xFFD89A5B, 0xFF94602F, 50f, 73f, 33f + breath, 25f - breath * 0.5f)
        ball(c, 0xFFF0C994, 0xFFCB955C, 50f, 80f, 19f, 15f)     // tummy
        for (i in 0..1) {
            val x = if (i == 0) 33f else 67f
            val lift = maxOf(0f, if (i == 0) step else -step) * 5f
            ball(c, 0xFFA66D3E, 0xFF6E4223, x, 95f - lift, 10f, 6f)
        }

        c.save()
        c.translate(lookX, lookY + if (sleeping) 15f else breath * 0.8f)
        c.rotate(tilt, 50f, 60f)
        for (i in 0..1) {
            val x = if (i == 0) 23f else 77f
            var twitch = if (i == earSide && t in nextEar..(nextEar + 300))
                sin((t - nextEar) / 300f * 6.28f) * 3f else 0f
            if (state == State.HAPPY) twitch = sin(t / 80.0).toFloat() * 3f
            ball(c, 0xFFB57843, 0xFF744722, x, 17f + twitch, 9f, 10f)
            ball(c, 0xFFF2B59B, 0xFFC9806A, x, 18f + twitch, 4.5f, 5.5f)
        }
        ball(c, 0xFFE6AC6C, 0xFFA76C38, 50f, 40f, 33f, 31f)     // head
        dot(c, 0xFFC98D52, 46f, 10f, 2f, 5f)                    // fur tuft
        dot(c, 0xFFD9A065, 51f, 9f, 2f, 6f)
        ball(c, 0xFFF3CD97, 0xFFC9925A, 50f, 54f, 21f, 15f)     // muzzle
        ball(c, 0xFF8A5638, 0xFF45281A, 50f, 47f, 7.5f, 4.5f)   // nose
        dot(c, 0x66FFFFFF, 48f, 45.5f, 2.5f, 1.2f)
        if (state == State.SURPRISED || reach > 0.5f) dot(c, 0xFF5A2E22, 50f, 59f, 3.5f, 4f)
        else { arc(c, 46f, 56f, 4f, 0f); arc(c, 54f, 56f, 4f, 0f) }

        val blink = t in nextBlink..(nextBlink + 150)
        for (i in 0..1) { val x = if (i == 0) 32f else 68f; when {
            happy -> arc(c, x, 36f, 6f, 180f)
            sleeping || blink || stretching -> arc(c, x, 33f, 6f, 0f)
            else -> {
                val r = if (state == State.SURPRISED) 8f else 7f
                val ex = x + lookX * 0.5f
                val ey = 34f + lookY * 0.5f
                c.save()
                c.translate(ex - x, ey - 34f)
                ball(c, 0xFF5B3520, 0xFF160B05, x, 34f, r, r)
                c.restore()
                dot(c, 0xFFFFFFFF, ex + 2.4f, ey - 2.6f, 2.4f)
                dot(c, 0xBBFFFFFF, ex - 2.2f, ey + 2.8f, 1.1f)
            }
        } }
        val blush = if (happy) 0x99F27C73L else 0x55F27C73L
        dot(c, blush, 23f, 48f, 6f, 3.5f)
        dot(c, blush, 77f, 48f, 6f, 3.5f)
        c.restore()

        if (sleeping) {
            paint.style = Paint.Style.FILL; paint.color = 0xFF6B4A36.toInt(); paint.textSize = 14f
            c.drawText("z", 84f, 14f - (t / 200 % 8), paint)
        }
        c.restore()
    }
}
