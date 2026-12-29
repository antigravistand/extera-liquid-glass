package com.exteragram.messenger.liquidglass

import android.graphics.RectF
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver

class LiquidGlassTabsBridge(
    private val tabPanel: View,
    private val contentBelow: View,
    private val cornerDp: Float = -1f
) {
    private val dp = tabPanel.resources.displayMetrics.density
    private val panelRect = RectF()
    private val pillRect = RectF()
    private val locC = IntArray(2)
    private val locP = IntArray(2)
    private var pillLeft = 0f
    private var pillRight = 0f
    private var smoothLeft = 0f
    private var smoothRight = 0f
    private var touchX = -1000f
    private var touchY = -1000f
    private var touchGlow = 0f
    private var touching = false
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
            tabPanel.setOnTouchListener { _, ev ->
                onPanelTouch(ev)
                false
            }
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
            MotionEvent.ACTION_DOWN -> {
                touching = true; touchX = ev.x; touchY = ev.y; touchGlow = 1f
                if (LiquidGlassConfig.hapticTap) tabPanel.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                sync()
            }
            MotionEvent.ACTION_MOVE -> {
                touching = true; touchX = ev.x; touchY = ev.y; touchGlow = 1f
                sync()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touching = false; touchGlow = 0f
                sync()
            }
        }
    }

    private fun resolveActivePill(ox: Float, oy: Float, pad: Float) {
        val w = tabPanel.width.toFloat()
        val h = tabPanel.height.toFloat()
        var l = pillLeft
        var r = pillRight
        if (touching && w > 20f) {
            val vg = tabPanel as? ViewGroup
            val count = (vg?.childCount ?: 4).coerceIn(2, 6)
            val halfW = (w / count) * 0.52f
            l = (touchX - halfW).coerceIn(pad, (w - halfW * 2f).coerceAtLeast(pad))
            r = (l + halfW * 2f).coerceAtMost(w - pad)
        } else if (r <= l + 4f && tabPanel is ViewGroup) {
            for (i in 0 until tabPanel.childCount) {
                val ch = tabPanel.getChildAt(i) ?: continue
                if (ch.visibility == View.VISIBLE && ch.width > 8 && (ch.isSelected || ch.isActivated)) {
                    l = ch.left.toFloat(); r = ch.right.toFloat(); break
                }
            }
        }
        if (r > l + 4f) {
            if (smoothRight <= smoothLeft + 1f) { smoothLeft = l; smoothRight = r }
            else { smoothLeft += (l - smoothLeft) * 0.35f; smoothRight += (r - smoothRight) * 0.35f }
            pillRect.set(ox + smoothLeft, oy + pad, ox + smoothRight, oy + h - pad)
        } else {
            pillRect.setEmpty()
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
            val bgAlpha = if (canShader) 20 else 192
            val bgKey = (bgAlpha shl 2) or (if (canShader) 1 else 2)
            if (bgKey != lastBgKey) {
                lastBgKey = bgKey
                tabPanel.background = LiquidGlassSurfaceDrawable(
                    cornerDp = cornerDp, density = dp, fillAlpha = bgAlpha, fillRgb = 0x1C1C1E, borderBright = !canShader
                )
            }
            if (!canShader) { LiquidGlassShader.clear(contentBelow); return }
            val radiusPx = if (cornerDp < 0f) tabPanel.height * 0.5f else (cornerDp * dp).coerceAtMost(tabPanel.height * 0.5f)
            contentBelow.getLocationOnScreen(locC)
            tabPanel.getLocationOnScreen(locP)
            val ox = (locP[0] - locC[0]).toFloat()
            val oy = (locP[1] - locC[1]).toFloat()
            panelRect.set(ox, oy, ox + tabPanel.width, oy + tabPanel.height)
            val pad = 4f * dp
            resolveActivePill(ox, oy, pad)
            LiquidGlassShader.applyToContentView(
                contentView = contentBelow, panelRect = panelRect, panelRadiusPx = radiusPx,
                pillRect = pillRect, pillRadiusPx = (tabPanel.height * 0.5f - pad).coerceAtLeast(10f * dp),
                touchX = ox + touchX, touchY = oy + touchY, touchGlow = touchGlow, zoneEnabled = LiquidGlassConfig.zoneTabs
            )
        } catch (t: Throwable) {
            LiquidGlassShader.clear(contentBelow)
            LiquidGlassCrashGuard.record("TabsBridge:sync", t, false)
        }
    }
}
