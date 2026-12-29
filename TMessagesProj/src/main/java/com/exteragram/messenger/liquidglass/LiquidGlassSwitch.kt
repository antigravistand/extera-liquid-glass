package com.exteragram.messenger.liquidglass

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.tanh

class LiquidGlassSwitch(ctx: Context) : View(ctx), Choreographer.FrameCallback {
    private val dp = resources.displayMetrics.density
    private val trackP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF()
    private val thumbRect = RectF()

    var isChecked = false
        set(v) { field = v; targetPos = if (v) 1f else 0f; startAnim() }
    var onCheckedChange: ((Boolean) -> Unit)? = null

    private var pos = 0f; private var targetPos = 0f; private var velPos = 0f
    private var hold = 0f; private var targetHold = 0f; private var stretch = 0f
    private var downX = 0f; private var lastX = 0f; private var dragged = false
    private var lastNs = 0L; private var running = false

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension((58 * dp).toInt(), (34 * dp).toInt())
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneControls
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = ev.x; lastX = ev.x; dragged = false
                if (glassOn) { targetHold = 1f; startAnim() }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - lastX; lastX = ev.x
                if (abs(ev.x - downX) > 4 * dp) dragged = true
                if (dragged) {
                    val span = (width - height).coerceAtLeast(1).toFloat()
                    val raw = ((ev.x - height * 0.5f) / span)
                    targetPos = if (glassOn) raw.coerceIn(-0.12f, 1.12f) else raw.coerceIn(0f, 1f)
                    if (glassOn) stretch = tanh((dx / (14f * dp)).toDouble()).toFloat() * (LiquidGlassConfig.swipeStretch / 100f)
                    startAnim()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                val next = if (dragged) targetPos >= 0.5f else !isChecked
                val changed = next != isChecked
                isChecked = next; targetHold = 0f; stretch = 0f
                if (changed) {
                    if (LiquidGlassConfig.hapticSwitch) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onCheckedChange?.invoke(isChecked)
                }
                startAnim(); return true
            }
        }
        return super.onTouchEvent(ev)
    }

    override fun onDraw(c: Canvas) {
        val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneControls
        val pad = 3f * dp; val r = (height - pad * 2f) * 0.5f
        rect.set(pad, pad, width - pad, height - pad)
        val pClamp = pos.coerceIn(0f, 1f)
        trackP.color = blendColor(0xFF272C36.toInt(), LiquidGlassConfig.controlAccentColor, pClamp)
        c.drawRoundRect(rect, r, r, trackP)

        val baseR = r - 2.2f * dp
        val scale = if (glassOn) 1f + hold * 0.24f else 1f
        val stX = if (glassOn) abs(stretch) * 0.24f else 0f
        val rx = baseR * scale * (1f + stX); val ry = baseR * scale * (1f - stX * 0.45f)
        val minCx = pad + r; val maxCx = width - pad - r
        val overshoot = if (pos < 0f) tanh(pos.toDouble()).toFloat() * 6f * dp else if (pos > 1f) tanh((pos - 1f).toDouble()).toFloat() * 6f * dp else 0f
        val cx = minCx + (maxCx - minCx) * pClamp + overshoot; val cy = height * 0.5f
        thumbRect.set(cx - rx, cy - ry, cx + rx, cy + ry)

        if (glassOn && hold > 0.05f) {
            val alpha = (255 - (hold * 175).toInt()).coerceIn(65, 255)
            thumbP.color = Color.argb(alpha, 240, 248, 255)
            c.drawRoundRect(thumbRect, ry, ry, thumbP)
            rimP.strokeWidth = 1.4f * dp
            rimP.shader = LinearGradient(thumbRect.left, thumbRect.top, thumbRect.right, thumbRect.bottom,
                0xE6FFFFFF.toInt(), 0x4480D4FF.toInt(), Shader.TileMode.CLAMP)
            c.drawRoundRect(thumbRect, ry, ry, rimP)
            rimP.shader = null
        } else {
            thumbP.color = 0xFFFFFFFF.toInt()
            c.drawRoundRect(thumbRect, ry, ry, thumbP)
        }
    }

    private fun startAnim() {
        if (running) return
        running = true; lastNs = System.nanoTime()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(ns: Long) {
        val dt = ((ns - lastNs) / 1e9f).coerceIn(0.001f, 0.032f); lastNs = ns
        val k = 180f + LiquidGlassConfig.springStiffness * 4f
        val d = 14f + LiquidGlassConfig.springDamping * 0.3f
        velPos += ((targetPos - pos) * k - velPos * d) * dt; pos += velPos * dt
        hold += (targetHold - hold) * (dt * 16f).coerceAtMost(1f)
        stretch *= (1f - dt * 10f).coerceAtLeast(0f)
        invalidate()
        val done = abs(targetPos - pos) < 0.002f && abs(velPos) < 0.01f && abs(targetHold - hold) < 0.005f
        if (done) { pos = targetPos; hold = targetHold; running = false }
        else Choreographer.getInstance().postFrameCallback(this)
    }

    private fun blendColor(a: Int, b: Int, t: Float): Int {
        val r = (Color.red(a) + (Color.red(b) - Color.red(a)) * t).toInt()
        val g = (Color.green(a) + (Color.green(b) - Color.green(a)) * t).toInt()
        val bl = (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t).toInt()
        return Color.rgb(r, g, bl)
    }
}
