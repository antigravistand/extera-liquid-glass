package com.exteragram.messenger.liquidglass

import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewTreeObserver

object LiquidGlassOverlayController {
    fun applyPanelBackground(panel: View, cornerDp: Float, zoneEnabled: Boolean) {
        val dp = panel.resources.displayMetrics.density
        val glassOn = LiquidGlassConfig.enabled && zoneEnabled
        val alpha = if (glassOn) (if (LiquidGlassShader.isAgslSupported()) 28 else 186) else 246
        panel.background = GradientDrawable().apply {
            cornerRadius = cornerDp * dp
            setColor(Color.argb(alpha, 10, 14, 20))
            val strokeCol = if (glassOn) 0x48FFFFFF else 0x20FFFFFF
            setStroke((1f * dp).toInt().coerceAtLeast(1), strokeCol)
        }
    }

    fun bindFloatingPanel(
        panel: View,
        contentBelow: View?,
        cornerDp: Float,
        zoneProvider: () -> Boolean
    ) {
        val dp = panel.resources.displayMetrics.density
        val rect = RectF()
        val locC = IntArray(2)
        val locP = IntArray(2)

        fun sync() {
            val zOn = zoneProvider()
            applyPanelBackground(panel, cornerDp, zOn)
            val target = contentBelow ?: return
            if (!LiquidGlassConfig.enabled || !zOn || !panel.isAttachedToWindow || panel.width <= 0 || target.width <= 0) {
                LiquidGlassShader.clear(target)
                return
            }
            target.getLocationOnScreen(locC)
            panel.getLocationOnScreen(locP)
            val ox = (locP[0] - locC[0]).toFloat()
            val oy = (locP[1] - locC[1]).toFloat()
            rect.set(ox, oy, ox + panel.width, oy + panel.height)
            LiquidGlassShader.applyToContentView(
                contentView = target,
                panelRect = rect,
                panelRadiusPx = cornerDp * dp,
                zoneEnabled = zOn
            )
        }

        val cfgListener: () -> Unit = { panel.post { sync() } }
        val preDraw = ViewTreeObserver.OnPreDrawListener { sync(); true }
        panel.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                LiquidGlassConfig.addListener(cfgListener)
                v.viewTreeObserver.addOnPreDrawListener(preDraw)
                v.post { sync() }
            }
            override fun onViewDetachedFromWindow(v: View) {
                LiquidGlassConfig.removeListener(cfgListener)
                if (v.viewTreeObserver.isAlive) v.viewTreeObserver.removeOnPreDrawListener(preDraw)
                contentBelow?.let { LiquidGlassShader.clear(it) }
            }
        })
        if (panel.isAttachedToWindow) {
            LiquidGlassConfig.addListener(cfgListener)
            panel.viewTreeObserver.addOnPreDrawListener(preDraw)
            panel.post { sync() }
        }
    }
}
