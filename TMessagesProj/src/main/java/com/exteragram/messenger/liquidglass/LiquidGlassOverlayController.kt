package com.exteragram.messenger.liquidglass

import android.graphics.RectF
import android.view.View
import android.view.ViewTreeObserver
import java.util.WeakHashMap

object LiquidGlassOverlayController {
    private val lastBgKeys = WeakHashMap<View, Int>()
    private val boundPanels = WeakHashMap<View, Boolean>()

    private fun isAncestor(anc: View, node: View): Boolean {
        var p = node.parent
        while (p != null) { if (p === anc) return true; p = p.parent }
        return false
    }

    fun applyPanelBackground(panel: View, cornerDp: Float, zoneEnabled: Boolean) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) return
            val dp = panel.resources.displayMetrics.density
            val glassOn = LiquidGlassConfig.enabled && zoneEnabled
            val alpha = if (glassOn) (if (LiquidGlassShader.isAgslSupported()) 26 else 192) else 242
            val key = (alpha shl 3) or (if (glassOn) 2 else 0) or (cornerDp.toInt() shl 11)
            if (lastBgKeys[panel] == key) return
            lastBgKeys[panel] = key
            panel.background = LiquidGlassSurfaceDrawable(
                cornerDp = cornerDp, density = dp, fillAlpha = alpha, fillRgb = 0x1C1C1E, borderBright = glassOn
            )
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("Overlay:bg", t, false)
        }
    }

    fun bindFloatingPanel(panel: View, contentBelow: View?, cornerDp: Float, zoneProvider: () -> Boolean) {
        if (LiquidGlassCrashGuard.isSafeMode() || boundPanels.containsKey(panel)) return
        boundPanels[panel] = true
        val dp = panel.resources.displayMetrics.density
        val rect = RectF()
        val locC = IntArray(2)
        val locP = IntArray(2)
        var preDrawOn = false

        fun sync() {
            try {
                if (LiquidGlassCrashGuard.isSafeMode()) { contentBelow?.let { LiquidGlassShader.clear(it) }; return }
                val zOn = zoneProvider()
                applyPanelBackground(panel, cornerDp, zOn)
                val target = contentBelow ?: return
                val ok = target !== panel && !isAncestor(target, panel) && LiquidGlassConfig.enabled && zOn &&
                    panel.isAttachedToWindow && target.isAttachedToWindow && panel.width > 0 && panel.height > 0 && target.width > 0 && target.height > 0
                if (!ok) { LiquidGlassShader.clear(target); return }
                val radPx = if (cornerDp < 0f) panel.height * 0.5f else (cornerDp * dp).coerceAtMost(panel.height * 0.5f)
                target.getLocationOnScreen(locC); panel.getLocationOnScreen(locP)
                val ox = (locP[0] - locC[0]).toFloat(); val oy = (locP[1] - locC[1]).toFloat()
                rect.set(ox, oy, ox + panel.width, oy + panel.height)
                LiquidGlassShader.applyToContentView(contentView = target, panelRect = rect, panelRadiusPx = radPx, zoneEnabled = zOn)
            } catch (t: Throwable) {
                contentBelow?.let { LiquidGlassShader.clear(it) }
                LiquidGlassCrashGuard.record("Overlay:sync", t, false)
            }
        }

        val cfgListener: () -> Unit = { panel.post { if (panel.isAttachedToWindow) sync() } }
        val preDraw = ViewTreeObserver.OnPreDrawListener { sync(); true }
        fun reg(v: View) {
            if (preDrawOn) return; preDrawOn = true
            LiquidGlassConfig.addListener(cfgListener)
            if (v.viewTreeObserver.isAlive) v.viewTreeObserver.addOnPreDrawListener(preDraw)
        }
        fun unreg(v: View) {
            if (!preDrawOn) return; preDrawOn = false
            LiquidGlassConfig.removeListener(cfgListener)
            if (v.viewTreeObserver.isAlive) v.viewTreeObserver.removeOnPreDrawListener(preDraw)
        }
        try {
            panel.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {
                    try { reg(v); v.post { if (v.isAttachedToWindow) sync() } } catch (t: Throwable) { LiquidGlassCrashGuard.record("Overlay:attach", t, false) }
                }
                override fun onViewDetachedFromWindow(v: View) {
                    try { unreg(v); contentBelow?.let { LiquidGlassShader.clear(it) } } catch (_: Throwable) {}
                }
            })
            if (panel.isAttachedToWindow) { reg(panel); panel.post { if (panel.isAttachedToWindow) sync() } }
        } catch (t: Throwable) { LiquidGlassCrashGuard.record("Overlay:bind", t, false) }
    }
}
