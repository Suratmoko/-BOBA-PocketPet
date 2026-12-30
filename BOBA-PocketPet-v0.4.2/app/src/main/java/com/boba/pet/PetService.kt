package com.boba.pet

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.view.WindowInsets
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.view.*
import kotlin.math.hypot

class PetService : Service() {
    companion object { var running = false }

    private lateinit var wm: WindowManager
    private var pet: BobaView? = null
    private lateinit var lp: WindowManager.LayoutParams
    private val prefs by lazy { getSharedPreferences("boba", MODE_PRIVATE) }

    private val handler = Handler(Looper.getMainLooper())
    private var walker: ValueAnimator? = null
    private var touching = false
    private val screenContext by lazy { ScreenContext(this) }
    private var placed: AppKind? = null
    private var movedAt = 0L
    private var lastApp: String? = null

    // Screen area without status bar, navigation bar and display cutout
    private fun safeArea(): Rect {
        if (Build.VERSION.SDK_INT >= 30) {
            val m = wm.currentWindowMetrics
            val i = m.windowInsets.getInsetsIgnoringVisibility(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            val b = m.bounds
            return Rect(i.left, i.top, b.width() - i.right, b.height() - i.bottom)
        }
        val d = resources.displayMetrics
        return Rect(0, (32 * d.density).toInt(), d.widthPixels, d.heightPixels - (56 * d.density).toInt())
    }

    // Checks the app in front; BOBA moves only when the kind of app changes
    private val watch = object : Runnable {
        override fun run() {
            val v = pet ?: return
            // Permission can be revoked while running
            if (!Settings.canDrawOverlays(this@PetService)) { stopSelf(); return }
            handler.postDelayed(this, 3000)
            val kind = screenContext.current()
            v.kind = kind
            val area = safeArea()
            val left = lp.x + lp.width / 2 < area.centerX()
            v.gazeX = if (left) 3f else -3f
            v.gazeY = if (lp.y < area.centerY()) 2f else -2f
            v.atEdge = lp.x <= area.left || lp.x >= area.right - lp.width
            val app = screenContext.front
            if (app != lastApp && !touching) { lastApp = app; v.curious() }
            val calm = v.state == State.IDLE || v.state == State.OBSERVE
            if (!prefs.getBoolean("auto", true) || touching || !calm ||
                kind == placed || SystemClock.uptimeMillis() - movedAt < 8000) return
            placed = kind
            movedAt = SystemClock.uptimeMillis()
            val right = area.right - lp.width
            val high = area.top + area.height() / 10
            when (kind) {
                AppKind.HOME -> walkTo(v, right, area.top + area.height() * 62 / 100)
                AppKind.SOCIAL, AppKind.MESSAGING -> walkTo(v, area.left, high)
                AppKind.OTHER -> walkTo(v, if (left) area.left else right, high)
            }
        }
    }

    private val wakeUp = Runnable { pet?.wake() }

    private fun walkTo(v: BobaView, toX: Int, toY: Int) {
        if (hypot((toX - lp.x).toFloat(), (toY - lp.y).toFloat()) < lp.width / 4) return
        val d = resources.displayMetrics
        walker?.cancel()
        val fromX = lp.x
        val fromY = lp.y
        val distance = hypot((toX - fromX).toFloat(), (toY - fromY).toFloat())
        v.walk(if (toX > fromX) 1f else if (toX < fromX) -1f else 0f)
        walker = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = (distance / (90 * d.density) * 1000).toLong().coerceAtLeast(600)
            addUpdateListener {
                val f = it.animatedValue as Float
                lp.x = fromX + ((toX - fromX) * f).toInt()
                lp.y = fromY + ((toY - fromY) * f).toInt()
                clamp()
                move(v)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) { v.arrive() }
            })
            start()
        }
    }

    private fun locked() = getSystemService(KeyguardManager::class.java).isKeyguardLocked

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            handler.removeCallbacks(watch)
            handler.removeCallbacks(wakeUp)
            touching = false
            if (i.action == Intent.ACTION_SCREEN_OFF) { walker?.cancel(); pet?.sleep(); pet?.stop() }
            else if (!locked()) {
                pet?.start()
                handler.postDelayed(wakeUp, 1200)
                handler.postDelayed(watch, 2000)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Enter the foreground first: stopping before this can crash a startForegroundService call
        if (runCatching { startInForeground() }.isFailure || intent?.action == "STOP" ||
            !Settings.canDrawOverlays(this)) {
            stopSelf(); return START_NOT_STICKY
        }
        if (pet == null && runCatching { show() }.isFailure) { stopSelf(); return START_NOT_STICKY }
        return START_STICKY
    }

    private fun startInForeground() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("pet", "BOBA", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(this, 0,
            Intent(this, PetService::class.java).setAction("STOP"), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, "pet")
            .setSmallIcon(android.R.drawable.star_on)
            .setContentTitle("BOBA sedang menemanimu")
            .addAction(Notification.Action.Builder(null, "Sembunyikan", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34)
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun show() {
        wm = getSystemService(WindowManager::class.java)
        val d = resources.displayMetrics
        val size = (96 * d.density).toInt()
        // Window is only as big as BOBA, so other touches reach the app below
        lp = WindowManager.LayoutParams(size, size * 115 / 100,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT)
        // Coordinates are full-screen; safeArea() applies the insets
        if (Build.VERSION.SDK_INT >= 30) lp.fitInsetsTypes = 0
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = prefs.getInt("x", d.widthPixels - size)
        lp.y = prefs.getInt("y", d.heightPixels - size * 2)
        clamp()
        val v = BobaView(this)
        attachTouch(v)
        wm.addView(v, lp)
        pet = v
        running = true
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        })
        if (getSystemService(PowerManager::class.java).isInteractive && !locked()) {
            v.start()
            handler.postDelayed(watch, 1000)
        } else v.sleep()
    }

    private fun clamp() {
        val area = safeArea()
        lp.x = lp.x.coerceIn(area.left, (area.right - lp.width).coerceAtLeast(area.left))
        lp.y = lp.y.coerceIn(area.top, (area.bottom - lp.height).coerceAtLeast(area.top))
    }

    private fun move(v: View) { if (v.isAttachedToWindow) runCatching { wm.updateViewLayout(v, lp) } }

    private fun attachTouch(v: BobaView) {
        var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
        var farthest = 0f; var dragging = false
        val slop = ViewConfiguration.get(this).scaledTouchSlop.toFloat()
        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean { v.react(State.SURPRISED); return true }
            override fun onDoubleTap(e: MotionEvent): Boolean { v.react(State.HAPPY); return true }
            override fun onLongPress(e: MotionEvent) { if (farthest <= slop) v.react(State.PLAYFUL) }
        })
        fun savePosition() {
            // A hand-picked spot pins BOBA there until auto movement is switched on again
            prefs.edit().putInt("x", lp.x).putInt("y", lp.y).putBoolean("auto", false).apply()
            v.react(State.IDLE)
        }
        v.setOnTouchListener { _, e ->
            gestures.onTouchEvent(e)
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    touching = true; walker?.cancel()
                    downX = e.rawX; downY = e.rawY; startX = lp.x; startY = lp.y
                    farthest = 0f; dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - downX; val dy = e.rawY - downY
                    farthest = maxOf(farthest, hypot(dx, dy))
                    if (classifyMove(farthest, slop, lp.width * 0.4f) == Move.DRAG) {
                        if (!dragging) { dragging = true; v.react(State.DRAG) }
                        lp.x = startX + dx.toInt(); lp.y = startY + dy.toInt()
                        clamp()
                        move(v)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    touching = false
                    if (dragging) savePosition()
                    else if (classifyMove(farthest, slop, lp.width * 0.4f) == Move.PET) v.react(State.PETTING)
                }
                MotionEvent.ACTION_CANCEL -> {
                    touching = false
                    if (dragging) savePosition()
                }
            }
            true
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        walker?.cancel()
        placed = null
        pet?.let {
            // A pinned spot is restored from storage, so rotating back does not lose it
            if (!prefs.getBoolean("auto", true)) { lp.x = prefs.getInt("x", lp.x); lp.y = prefs.getInt("y", lp.y) }
            clamp(); move(it)
        }
    }

    override fun onDestroy() {
        handler.removeCallbacks(watch)
        handler.removeCallbacks(wakeUp)
        walker?.cancel()
        pet?.let {
            it.stop()
            runCatching { wm.removeView(it) }
            runCatching { unregisterReceiver(screen) }
        }
        pet = null
        running = false
        super.onDestroy()
    }
}
