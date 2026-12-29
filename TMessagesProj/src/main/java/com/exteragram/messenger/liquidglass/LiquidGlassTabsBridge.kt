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

    private val cfgListener: () -> Unit = { tabPanel.post { sync() } }
    private val preDraw = ViewTreeObserver.OnPreDrawListener { sync(); true }

    fun attach() {
        if (attached) return
        attached = true
        tabPanel.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) {
                LiquidGlassConfig.addListener(cfgListener)
                v.viewTreeObserver.addOnPreDrawListener(preDraw)
                v.post { sync() }
            }
            override fun onViewDetachedFromWindow(v: View) {
                LiquidGlassConfig.removeListener(cfgListener)
                if (v.viewTreeObserver.isAlive) v.viewTreeObserver.removeOnPreDrawListener(preDraw)
                LiquidGlassShader.clear(contentBelow)
            }
        })
        if (tabPanel.isAttachedToWindow) {
            LiquidGlassConfig.addListener(cfgListener)
            tabPanel.viewTreeObserver.addOnPreDrawListener(preDraw)
            tabPanel.post { sync() }
        }
    }

    fun updateActivePill(leftPx: Float, rightPx: Float) {
        pillLeft = leftPx; pillRight = rightPx; sync()
    }

    fun onPanelTouch(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                touchX = ev.x; touchY = ev.y; touchGlow = 1f; sync()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchGlow = 0f; sync()
            }
        }
    }

    fun sync() {
        val active = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs
        if (!active || !tabPanel.isAttachedToWindow || tabPanel.width <= 0 || contentBelow.width <= 0) {
            LiquidGlassShader.clear(contentBelow)
            return
        }
        val bgAlpha = if (LiquidGlassShader.isAgslSupported()) 24 else 184
        tabPanel.background = GradientDrawable().apply {
            cornerRadius = cornerDp * dp
            setColor(Color.argb(bgAlpha, 10, 14, 20))
            setStroke((1f * dp).toInt().coerceAtLeast(1), 0x48FFFFFF)
        }
        contentBelow.getLocationOnScreen(locC)
        tabPanel.getLocationOnScreen(locP)
        val ox = (locP[0] - locC[0]).toFloat()
        val oy = (locP[1] - locC[1]).toFloat()
        panelRect.set(ox, oy, ox + tabPanel.width, oy + tabPanel.height)
        val pad = 4f * dp
        if (pillRight > pillLeft + 4f) {
            pillRect.set(ox + pillLeft, oy + pad, ox + pillRight, oy + tabPanel.height - pad)
        } else {
            pillRect.setEmpty()
        }
        LiquidGlassShader.applyToContentView(
            contentView = contentBelow,
            panelRect = panelRect,
            panelRadiusPx = cornerDp * dp,
            pillRect = pillRect,
            pillRadiusPx = (cornerDp - 4f).coerceAtLeast(8f) * dp,
            touchX = ox + touchX,
            touchY = oy + touchY,
            touchGlow = touchGlow,
            zoneEnabled = LiquidGlassConfig.zoneTabs
        )
    }
}
