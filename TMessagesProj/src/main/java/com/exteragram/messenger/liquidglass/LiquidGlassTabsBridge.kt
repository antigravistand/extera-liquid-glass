package com.exteragram.messenger.liquidglass

import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.MotionEvent
import android.view.View
import android.view.ViewTreeObserver

class LiquidGlassTabsBridge(
    private val tabPanel: View,
    private val contentBelow: View,
    private val cornerDp: Float = 27f
) {
    private val dp = tabPanel.resources.displayMetrics.density
    private val panelRect = RectF()
    private val pillRect = RectF()
    private val locC = IntArray(2)
    private val locP = IntArray(2)
    private var pillLeft = 0f
    private var pillRight = 0f
    private var touchX = -1000f
    private var touchY = -1000f
    private var touchGlow = 0f
    private var attached = false
    private var preDrawOn = false
    private var lastBgKey = 0

    private val cfgListener: () -> Unit = { tabPanel.post { if (tabPanel.isAttachedToWindow) sync() } }
    private val preDraw = ViewTreeObserver.OnPreDrawListener { sync(); true }

    private fun isAncestor(anc: View, node: View): Boolean {
        var p = node.parent
        while (p != null) { if (p === anc) return true; p = p.parent }
        return false
    }

    private fun reg(v: View) {
        if (preDrawOn) return
        preDrawOn = true
        LiquidGlassConfig.addListener(cfgListener)
        if (v.viewTreeObserver.isAlive) v.viewTreeObserver.addOnPreDrawListener(preDraw)
    }

    private fun unreg(v: View) {
        if (!preDrawOn) return
        preDrawOn = false
        LiquidGlassConfig.removeListener(cfgListener)
        if (v.viewTreeObserver.isAlive) v.viewTreeObserver.removeOnPreDrawListener(preDraw)
    }

    fun attach() {
        if (attached || LiquidGlassCrashGuard.isSafeMode()) return
        attached = true
        try {
            tabPanel.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    try { reg(v); v.post { if (v.isAttachedToWindow) sync() } }
                    catch (t: Throwable) { LiquidGlassCrashGuard.record("TabsBridge:attach", t, false) }
                }
                override fun onViewDetachedFromWindow(v: View) {
                    try { unreg(v); LiquidGlassShader.clear(contentBelow) } catch (_: Throwable) {}
                }
            })
            if (tabPanel.isAttachedToWindow) { reg(tabPanel); tabPanel.post { if (tabPanel.isAttachedToWindow) sync() } }
        } catch (t: Throwable) { LiquidGlassCrashGuard.record("TabsBridge:init", t, false) }
    }

    fun updateActivePill(leftPx: Float, rightPx: Float) { pillLeft = leftPx; pillRight = rightPx; sync() }

    fun onPanelTouch(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> { touchX = ev.x; touchY = ev.y; touchGlow = 1f; sync() }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { touchGlow = 0f; sync() }
        }
    }

    fun sync() {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) { LiquidGlassShader.clear(contentBelow); return }
            val active = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs
            if (!active || !tabPanel.isAttachedToWindow || tabPanel.width <= 0 || tabPanel.height <= 0) {
                LiquidGlassShader.clear(contentBelow); return
            }
            val canShader = contentBelow !== tabPanel && !isAncestor(contentBelow, tabPanel) &&
                contentBelow.isAttachedToWindow && contentBelow.width > 0 && contentBelow.height > 0 &&
                LiquidGlassShader.isAgslSupported()
            val bgAlpha = if (canShader) 24 else 184
            val bgKey = (bgAlpha shl 1) or 1
            if (bgKey != lastBgKey) {
                lastBgKey = bgKey
                tabPanel.background = GradientDrawable().apply {
                    cornerRadius = cornerDp * dp
                    setColor(Color.argb(bgAlpha, 10, 14, 20))
                    setStroke((1f * dp).toInt().coerceAtLeast(1), 0x48FFFFFF)
                }
            }
            if (!canShader) { LiquidGlassShader.clear(contentBelow); return }
            contentBelow.getLocationOnScreen(locC)
            tabPanel.getLocationOnScreen(locP)
            val ox = (locP[0] - locC[0]).toFloat()
            val oy = (locP[1] - locC[1]).toFloat()
            panelRect.set(ox, oy, ox + tabPanel.width, oy + tabPanel.height)
            val pad = 4f * dp
            if (pillRight > pillLeft + 4f) pillRect.set(ox + pillLeft, oy + pad, ox + pillRight, oy + tabPanel.height - pad)
            else pillRect.setEmpty()
            LiquidGlassShader.applyToContentView(
                contentView = contentBelow, panelRect = panelRect, panelRadiusPx = cornerDp * dp,
                pillRect = pillRect, pillRadiusPx = (cornerDp - 4f).coerceAtLeast(8f) * dp,
                touchX = ox + touchX, touchY = oy + touchY, touchGlow = touchGlow, zoneEnabled = LiquidGlassConfig.zoneTabs
            )
        } catch (t: Throwable) {
            LiquidGlassShader.clear(contentBelow)
            LiquidGlassCrashGuard.record("TabsBridge:sync", t, false)
        }
    }
}
