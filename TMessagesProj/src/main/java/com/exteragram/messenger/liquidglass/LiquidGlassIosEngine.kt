package com.exteragram.messenger.liquidglass

import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.view.MotionEvent
import android.view.View
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator
import kotlin.math.abs
import kotlin.math.sign

object LiquidGlassIosEngine {
    val iosEaseOut: Interpolator = PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f)
    val iosSpringCurve: Interpolator = PathInterpolator(0.18f, 1.12f, 0.32f, 1.0f)

    fun scaledDuration(baseMs: Long): Long {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.pageTransitions) return baseMs
        val pct = LiquidGlassIosConfig.transitionSpeed.coerceIn(50, 150)
        return (baseMs * 100L / pct).coerceIn(120L, 650L)
    }

    // Authentic iOS UIScrollView rubber-band overscroll formula
    fun rubberBand(overscrollPx: Float, dimensionPx: Float): Float {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.rubberOverscroll) return 0f
        if (dimensionPx <= 1f || overscrollPx == 0f) return 0f
        val k = (LiquidGlassIosConfig.overscrollStrength / 100f) * 0.55f
        val x = abs(overscrollPx)
        val damped = (1f - (1f / ((x * k / dimensionPx) + 1f))) * dimensionPx
        return sign(overscrollPx) * damped
    }

    fun applyModalPop(view: View) {
        if (!LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneSheets) return
        view.scaleX = 0.92f; view.scaleY = 0.92f; view.alpha = 0f
        view.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(scaledDuration(260L))
            .setInterpolator(iosSpringCurve).start()
    }

    fun squircleIcon(ctx: Context, bgColor: Int, icon: Drawable?): Drawable {
        val dp = ctx.resources.displayMetrics.density
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 7.5f * dp
            setColor(bgColor)
        }
        if (icon == null) return bg
        val pad = (5f * dp).toInt()
        return LayerDrawable(arrayOf(bg, icon)).apply {
            setLayerInset(1, pad, pad, pad, pad)
        }
    }

    fun insetCardDrawable(ctx: Context, fillColor: Int = 0xFF10141C.toInt()): GradientDrawable {
        val dp = ctx.resources.displayMetrics.density
        val r = if (LiquidGlassIosConfig.isActive()) LiquidGlassIosConfig.cardCornerDp * dp else 12f * dp
        return GradientDrawable().apply {
            cornerRadius = r; setColor(fillColor)
            setStroke((1f * dp).toInt().coerceAtLeast(1), if (LiquidGlassConfig.enabled) 0x2AFFFFFF else 0x18FFFFFF)
        }
    }

    fun attachButtonPhysics(view: View, isCircle: Boolean = false) {
        val spring = LiquidGlassSpring(view, isCircle)
        view.setOnTouchListener { v, ev ->
            if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneButtons) spring.onTouch(ev)
            if (ev.actionMasked == MotionEvent.ACTION_UP) v.performClick()
            false
        }
    }
}
