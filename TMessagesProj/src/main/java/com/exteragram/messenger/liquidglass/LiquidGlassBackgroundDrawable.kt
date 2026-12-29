package com.exteragram.messenger.liquidglass

import android.graphics.*
import android.graphics.drawable.Drawable
import kotlin.math.cos
import kotlin.math.sin

class LiquidGlassBackgroundDrawable : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val startMs = System.currentTimeMillis()

    override fun draw(canvas: Canvas) {
        val b = bounds; val w = b.width().toFloat(); val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return
        val mode = if (!LiquidGlassConfig.enabled) LiquidGlassConfig.BG_PURE_MATTE else LiquidGlassConfig.backgroundMode
        canvas.drawColor(0xFF04060A.toInt())
        if (mode == LiquidGlassConfig.BG_PURE_MATTE) return
        val t = (System.currentTimeMillis() - startMs) / 1000f
        when (mode) {
            LiquidGlassConfig.BG_DEEP_GRADIENT -> {
                paint.shader = LinearGradient(0f, 0f, w, h,
                    intArrayOf(0xFF060B18.toInt(), 0xFF0E1B36.toInt(), 0xFF05080F.toInt()),
                    floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP)
                canvas.drawRect(b, paint)
            }
            LiquidGlassConfig.BG_AURORA -> {
                orb(canvas, w * (0.28f + 0.16f * sin(t * 0.45f)), h * 0.24f, w * 0.85f, 0x4412D6A0)
                orb(canvas, w * (0.72f + 0.15f * cos(t * 0.35f)), h * 0.58f, w * 0.90f, 0x443B82F6); invalidateSelf()
            }
            LiquidGlassConfig.BG_SOFT_ORBS -> {
                orb(canvas, w * (0.35f + 0.22f * cos(t * 0.32f)), h * (0.30f + 0.12f * sin(t * 0.27f)), w * 0.65f, 0x487C3AED)
                orb(canvas, w * (0.68f + 0.18f * sin(t * 0.29f)), h * (0.68f + 0.10f * cos(t * 0.31f)), w * 0.72f, 0x400EA5E9); invalidateSelf()
            }
            else -> {
                orb(canvas, w * (0.5f + 0.28f * sin(t * 0.38f)), h * (0.22f + 0.10f * cos(t * 0.26f)), w * 0.95f, 0x4A2563EB)
                orb(canvas, w * (0.5f + 0.24f * cos(t * 0.31f)), h * (0.76f + 0.12f * sin(t * 0.24f)), w * 0.90f, 0x3D14B8A6); invalidateSelf()
            }
        }
    }

    private fun orb(c: Canvas, cx: Float, cy: Float, r: Float, inner: Int) {
        paint.shader = RadialGradient(cx, cy, r.coerceAtLeast(1f), inner, 0x0004060A, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r, paint)
    }
    override fun setAlpha(a: Int) { paint.alpha = a }
    override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
    @Deprecated("Deprecated in Java") override fun getOpacity(): Int = PixelFormat.OPAQUE
}
