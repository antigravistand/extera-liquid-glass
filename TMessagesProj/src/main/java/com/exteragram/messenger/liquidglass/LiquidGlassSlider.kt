package com.exteragram.messenger.liquidglass

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

class LiquidGlassSlider(ctx: Context) : View(ctx), Choreographer.FrameCallback {
    private val dp = resources.displayMetrics.density
    private val bgTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF262B35.toInt() }
    private val fillTrack = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rect = RectF(); private val thumbRect = RectF()

    var minVal = 0; var maxVal = 100
    var value = 50
        set(v) { field = v.coerceIn(minVal, maxVal); invalidate() }
    var onValueChange: ((Int) -> Unit)? = null

    private var hold = 0f; private var targetHold = 0f
    private var stretch = 0f; private var edgePull = 0f
    private var lastX = 0f; private var lastNs = 0L; private var running = false

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(wSpec), (36 * dp).toInt())
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneControls
        val pad = 16f * dp; val span = (width - pad * 2f).coerceAtLeast(1f)
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                lastX = ev.x
                if (glassOn) { targetHold = 1f; startAnim() }
                updateFromX(ev.x, pad, span, glassOn); return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - lastX; lastX = ev.x
                if (glassOn) stretch = tanh((dx / (14f * dp)).toDouble()).toFloat() * (LiquidGlassConfig.swipeStretch / 100f)
                updateFromX(ev.x, pad, span, glassOn); startAnim(); return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                targetHold = 0f; edgePull = 0f; stretch = 0f; startAnim(); return true
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun updateFromX(x: Float, pad: Float, span: Float, glassOn: Boolean) {
        val raw = (x - pad) / span
        edgePull = if (glassOn && raw < 0f) tanh(raw.toDouble()).toFloat() * 7f * dp
            else if (glassOn && raw > 1f) tanh((raw - 1f).toDouble()).toFloat() * 7f * dp else 0f
        val next = (minVal + (maxVal - minVal) * raw.coerceIn(0f, 1f)).roundToInt()
        if (next != value) {
            value = next
            if ((next == minVal || next == maxVal) && LiquidGlassConfig.hapticSwipe) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            onValueChange?.invoke(value)
        }
        invalidate()
    }

    override fun onDraw(c: Canvas) {
        val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneControls
        val pad = 16f * dp; val cy = height * 0.5f; val th = 6f * dp
        val frac = ((value - minVal).toFloat() / (maxVal - minVal).coerceAtLeast(1)).coerceIn(0f, 1f)
        rect.set(pad, cy - th * 0.5f, width - pad, cy + th * 0.5f)
        c.drawRoundRect(rect, th, th, bgTrack)

        val thumbCx = pad + (width - pad * 2f) * frac + edgePull
        if (frac > 0f) { // Strictly empty at 0%
            fillTrack.color = LiquidGlassConfig.controlAccentColor
            rect.set(pad, cy - th * 0.5f, thumbCx.coerceIn(pad, width - pad), cy + th * 0.5f)
            c.drawRoundRect(rect, th, th, fillTrack)
        }

        val baseR = 10f * dp; val sc = if (glassOn) 1f + hold * 0.34f else 1f
        val stX = if (glassOn) abs(stretch) * 0.28f else 0f
        val rx = baseR * sc * (1f + stX); val ry = baseR * sc * (1f - stX * 0.38f)
        thumbRect.set(thumbCx - rx, cy - ry, thumbCx + rx, cy + ry)

        if (glassOn && hold > 0.05f) {
            thumbP.color = Color.argb((255 - (hold * 185).toInt()).coerceIn(55, 255), 240, 248, 255)
            c.drawRoundRect(thumbRect, ry, ry, thumbP)
            rimP.strokeWidth = 1.5f * dp
            rimP.shader = LinearGradient(thumbRect.left, thumbRect.top, thumbRect.right, thumbRect.bottom,
                0xF0FFFFFF.toInt(), 0x5580D8FF.toInt(), Shader.TileMode.CLAMP)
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
        hold += (targetHold - hold) * (dt * 16f).coerceAtMost(1f)
        stretch *= (1f - dt * 11f).coerceAtLeast(0f)
        if (targetHold == 0f) edgePull *= (1f - dt * 14f).coerceAtLeast(0f)
        invalidate()
        if (abs(targetHold - hold) < 0.005f && abs(stretch) < 0.005f && abs(edgePull) < 0.2f) {
            hold = targetHold; running = false
        } else Choreographer.getInstance().postFrameCallback(this)
    }
}
