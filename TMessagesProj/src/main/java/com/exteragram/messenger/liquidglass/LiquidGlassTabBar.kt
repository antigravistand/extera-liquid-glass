package com.exteragram.messenger.liquidglass

import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class LiquidGlassTabBar(ctx: Context) : View(ctx), Choreographer.FrameCallback {
    data class TabItem(val id: Int, val title: String)

    private val dp = resources.displayMetrics.density
    private val items = ArrayList<TabItem>()
    private var selectedIdx = 0
    private var contentRef: View? = null

    var onTabSelected: ((Int) -> Unit)? = null
    var onSearchClick: (() -> Unit)? = null

    private val barRect = RectF()
    private val pillRect = RectF()
    private val searchRect = RectF()
    private val shaderBarRect = RectF()
    private val shaderPillRect = RectF()
    private val locC = IntArray(2)
    private val locV = IntArray(2)

    private val fillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val pillFillP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pillRimP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 13.5f * dp
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    private val iconP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2f * dp
        color = 0xEEFFFFFF.toInt()
    }

    private var pillCx = 0f
    private var targetCx = 0f
    private var velCx = 0f
    private var hold = 0f
    private var targetHold = 0f
    private var searchHold = 0f
    private var targetSearchHold = 0f
    private var touchX = -1000f
    private var touchY = -1000f
    private var touchGlow = 0f
    private var dragging = false
    private var inSearch = false
    private var running = false
    private var lastNs = 0L

    fun setTabs(list: List<TabItem>, selected: Int = 0) {
        items.clear()
        items.addAll(list)
        selectedIdx = selected.coerceIn(0, max(0, items.size - 1))
        post { syncGeometry(snap = true) }
    }

    fun bindContentView(v: View) {
        contentRef = v
        post { syncGeometry(snap = true) }
    }

    fun refreshStyle() {
        updateShader()
        invalidate()
    }

    override fun onMeasure(wSpec: Int, hSpec: Int) {
        val w = MeasureSpec.getSize(wSpec)
        setMeasuredDimension(w, (60 * dp).toInt())
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        syncGeometry(snap = true)
    }

    private fun syncGeometry(snap: Boolean) {
        val h = height.toFloat()
        val w = width.toFloat()
        if (w <= 0f || h <= 0f) return
        val vPad = 4f * dp
        val circleSize = h - vPad * 2f
        val gap = 10f * dp
        searchRect.set(w - circleSize, vPad, w, h - vPad)
        barRect.set(0f, vPad, max(circleSize, searchRect.left - gap), h - vPad)
        if (items.isNotEmpty()) {
            val slot = barRect.width() / items.size
            targetCx = barRect.left + slot * (selectedIdx + 0.5f)
            if (snap || pillCx <= 0f) pillCx = targetCx
        }
        updateShader()
        invalidate()
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val n = items.size
        if (n == 0) return false
        val slot = barRect.width() / n
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                touchX = ev.x; touchY = ev.y; touchGlow = 1f
                inSearch = searchRect.contains(ev.x, ev.y)
                if (inSearch) {
                    targetSearchHold = 1f
                } else {
                    dragging = true
                    targetHold = 1f
                    targetCx = ev.x.coerceIn(barRect.left + slot * 0.45f, barRect.right - slot * 0.45f)
                    if (LiquidGlassConfig.hapticTap) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                }
                startAnim()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                touchX = ev.x; touchY = ev.y
                if (dragging && !inSearch) {
                    targetCx = ev.x.coerceIn(barRect.left + slot * 0.45f, barRect.right - slot * 0.45f)
                    val hover = ((ev.x - barRect.left) / slot).toInt().coerceIn(0, n - 1)
                    if (hover != selectedIdx) {
                        selectedIdx = hover
                        if (LiquidGlassConfig.hapticSwipe) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        onTabSelected?.invoke(items[selectedIdx].id)
                    }
                    startAnim()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (inSearch && ev.actionMasked == MotionEvent.ACTION_UP && searchRect.contains(ev.x, ev.y)) {
                    if (LiquidGlassConfig.hapticTap) performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onSearchClick?.invoke()
                } else if (dragging) {
                    val next = ((ev.x - barRect.left) / slot).toInt().coerceIn(0, n - 1)
                    if (next != selectedIdx) {
                        selectedIdx = next
                        onTabSelected?.invoke(items[selectedIdx].id)
                    }
                    targetCx = barRect.left + slot * (selectedIdx + 0.5f)
                }
                dragging = false; inSearch = false
                targetHold = 0f; targetSearchHold = 0f; touchGlow = 0f
                startAnim()
                return true
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun computePillRect() {
        val n = max(1, items.size)
        val slot = barRect.width() / n
        val pad = 4f * dp
        val grow = 1f + hold * 0.08f
        val halfW = (slot * 0.5f - pad * 0.6f) * grow
        val halfH = (barRect.height() * 0.5f - pad) * (1f + hold * 0.05f)
        val cx = pillCx.coerceIn(barRect.left + halfW + 2f * dp, barRect.right - halfW - 2f * dp)
        val cy = barRect.centerY()
        pillRect.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    }

    private fun updateShader() {
        val target = contentRef ?: return
        if (!isAttachedToWindow || !target.isAttachedToWindow || barRect.isEmpty) return
        computePillRect()
        target.getLocationOnScreen(locC)
        getLocationOnScreen(locV)
        val ox = (locV[0] - locC[0]).toFloat()
        val oy = (locV[1] - locC[1]).toFloat()
        shaderBarRect.set(ox + barRect.left, oy + barRect.top, ox + barRect.right, oy + barRect.bottom)
        shaderPillRect.set(ox + pillRect.left, oy + pillRect.top, ox + pillRect.right, oy + pillRect.bottom)
        LiquidGlassShader.applyToContentView(
            contentView = target,
            panelRect = shaderBarRect,
            panelRadiusPx = barRect.height() * 0.5f,
            pillRect = shaderPillRect,
            pillRadiusPx = pillRect.height() * 0.5f,
            touchX = ox + touchX,
            touchY = oy + touchY,
            touchGlow = touchGlow,
            zoneEnabled = LiquidGlassConfig.zoneTabs
        )
    }

    override fun onDraw(c: Canvas) {
        if (barRect.isEmpty) return
        computePillRect()
        val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs
        val agsl = glassOn && LiquidGlassShader.isAgslSupported() && contentRef != null
        val r = barRect.height() * 0.5f

        fillP.color = Color.argb(if (agsl) 18 else if (glassOn) 178 else 235, 24, 24, 28)
        c.drawRoundRect(barRect, r, r, fillP)
        if (!agsl) {
            rimP.strokeWidth = 1f * dp
            rimP.color = if (glassOn) 0x48FFFFFF else 0x22FFFFFF
            c.drawRoundRect(barRect, r, r, rimP)
        }

        val pr = pillRect.height() * 0.5f
        pillFillP.color = if (glassOn) Color.argb((34 + hold * 28).toInt(), 255, 255, 255) else 0x2AFFFFFF
        c.drawRoundRect(pillRect, pr, pr, pillFillP)
        if (!agsl || hold > 0.05f) {
            pillRimP.strokeWidth = 1f * dp
            pillRimP.shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.right, pillRect.bottom,
                0x88FFFFFF.toInt(), 0x22FFFFFF, Shader.TileMode.CLAMP
            )
            c.drawRoundRect(pillRect, pr, pr, pillRimP)
            pillRimP.shader = null
        }

        if (items.isNotEmpty()) {
            val slot = barRect.width() / items.size
            val baseY = barRect.centerY() - (textP.descent() + textP.ascent()) * 0.5f
            items.forEachIndexed { idx, item ->
                val cx = barRect.left + slot * (idx + 0.5f)
                val dist = abs(cx - pillCx) / max(1f, slot)
                val focus = (1f - min(1f, dist)).coerceIn(0f, 1f)
                val sc = 1f + focus * (0.06f + hold * 0.06f)
                textP.color = if (focus > 0.45f) Color.WHITE else 0xB8FFFFFF.toInt()
                c.save()
                c.scale(sc, sc, cx, barRect.centerY())
                c.drawText(item.title, cx, baseY, textP)
                c.restore()
            }
        }

        val sr = searchRect.width() * 0.5f
        val sScale = 1f + searchHold * 0.10f
        c.save()
        c.scale(sScale, sScale, searchRect.centerX(), searchRect.centerY())
        fillP.color = Color.argb(if (glassOn) 168 else 235, 28, 28, 32)
        c.drawCircle(searchRect.centerX(), searchRect.centerY(), sr, fillP)
        rimP.strokeWidth = 1f * dp
        rimP.shader = LinearGradient(
            searchRect.left, searchRect.top, searchRect.right, searchRect.bottom,
            0x78FFFFFF, 0x20FFFFFF, Shader.TileMode.CLAMP
        )
        c.drawCircle(searchRect.centerX(), searchRect.centerY(), sr - 0.5f * dp, rimP)
        rimP.shader = null
        val ir = 6.2f * dp
        val icx = searchRect.centerX() - 1.5f * dp
        val icy = searchRect.centerY() - 1.5f * dp
        c.drawCircle(icx, icy, ir, iconP)
        c.drawLine(icx + ir * 0.72f, icy + ir * 0.72f, icx + ir * 1.45f, icy + ir * 1.45f, iconP)
        c.restore()
    }

    private fun startAnim() {
        if (running) return
        running = true
        lastNs = System.nanoTime()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(ns: Long) {
        val dt = ((ns - lastNs) / 1e9f).coerceIn(0.001f, 0.032f)
        lastNs = ns
        val k = 220f + LiquidGlassConfig.springStiffness * 4.5f
        val d = 18f + LiquidGlassConfig.springDamping * 0.28f
        velCx += ((targetCx - pillCx) * k - velCx * d) * dt
        pillCx += velCx * dt
        hold += (targetHold - hold) * (dt * 18f).coerceAtMost(1f)
        searchHold += (targetSearchHold - searchHold) * (dt * 18f).coerceAtMost(1f)
        updateShader()
        invalidate()
        val done = abs(targetCx - pillCx) < 0.35f && abs(velCx) < 2f &&
            abs(targetHold - hold) < 0.005f && abs(targetSearchHold - searchHold) < 0.005f
        if (done) {
            pillCx = targetCx; hold = targetHold; searchHold = targetSearchHold; running = false
        } else {
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        if (running) {
            running = false
            Choreographer.getInstance().removeFrameCallback(this)
        }
        contentRef?.let { LiquidGlassShader.clear(it) }
    }
}
