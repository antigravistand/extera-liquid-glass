package com.exteragram.messenger.liquidglass

import android.view.*
import kotlin.math.abs
import kotlin.math.tanh

class LiquidGlassSpring(private val target: View, private val isCircle: Boolean = false) : Choreographer.FrameCallback {
    private var sx = 1f; private var sy = 1f; private var tx = 0f; private var ty = 0f
    private var vsx = 0f; private var vsy = 0f; private var vtx = 0f; private var vty = 0f
    private var tsx = 1f; private var tsy = 1f; private var ttx = 0f; private var tty = 0f
    private var downX = 0f; private var downY = 0f; private var lastNs = 0L; private var running = false

    fun onTouch(ev: MotionEvent) {
        if (!LiquidGlassConfig.enabled) { resetImmediate(); return }
        val base = (if (isCircle) LiquidGlassConfig.circlePressScale else LiquidGlassConfig.pressScale) / 100f
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.rawX; downY = ev.rawY; tsx = base; tsy = base; ttx = 0f; tty = 0f
                if (LiquidGlassConfig.hapticTap) target.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                start()
            }
            MotionEvent.ACTION_MOVE -> {
                val pull = (LiquidGlassConfig.dragPull / 100f) * 14f * target.resources.displayMetrics.density
                val dx = ev.rawX - downX; val dy = ev.rawY - downY
                ttx = (tanh((dx / 120f).toDouble()) * pull).toFloat()
                tty = (tanh((dy / 120f).toDouble()) * pull).toFloat()
                val vxN = tanh((abs(dx) / 160f).toDouble()).toFloat() * (LiquidGlassConfig.swipeStretch / 100f) * 0.06f
                tsx = base + vxN; tsy = (base - vxN * 0.7f).coerceAtLeast(0.95f); start()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { tsx = 1f; tsy = 1f; ttx = 0f; tty = 0f; start() }
        }
    }

    fun resetImmediate() {
        running = false; Choreographer.getInstance().removeFrameCallback(this)
        sx = 1f; sy = 1f; tx = 0f; ty = 0f; vsx = 0f; vsy = 0f; vtx = 0f; vty = 0f
        target.scaleX = 1f; target.scaleY = 1f; target.translationX = 0f; target.translationY = 0f
    }

    private fun start() {
        if (running) return
        running = true; lastNs = System.nanoTime(); Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(ns: Long) {
        if (!running || !LiquidGlassConfig.enabled) { resetImmediate(); return }
        val dt = ((ns - lastNs) / 1e9f).coerceIn(0.001f, 0.032f); lastNs = ns
        val k = 140f + LiquidGlassConfig.springStiffness * 4.2f; val d = 10f + LiquidGlassConfig.springDamping * 0.32f
        vsx += ((tsx - sx) * k - vsx * d) * dt; sx += vsx * dt
        vsy += ((tsy - sy) * k - vsy * d) * dt; sy += vsy * dt
        vtx += ((ttx - tx) * k - vtx * d) * dt; tx += vtx * dt
        vty += ((tty - ty) * k - vty * d) * dt; ty += vty * dt
        target.scaleX = sx; target.scaleY = sy; target.translationX = tx; target.translationY = ty
        if (abs(tsx - sx) < 0.001f && abs(tsy - sy) < 0.001f && abs(ttx - tx) < 0.2f && abs(vsx) < 0.01f) running = false
        else Choreographer.getInstance().postFrameCallback(this)
    }
}
