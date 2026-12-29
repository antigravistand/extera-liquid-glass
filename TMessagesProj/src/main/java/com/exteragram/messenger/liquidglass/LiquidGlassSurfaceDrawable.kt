package com.exteragram.messenger.liquidglass

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.min

class LiquidGlassSurfaceDrawable(
    private val cornerDp: Float,
    private val density: Float,
    private val fillAlpha: Int,
    private val fillRgb: Int = 0x1C1C1E,
    private val borderBright: Boolean = true
) : Drawable() {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = (1.0f * density).coerceAtLeast(1.5f)
    }
    private val rect = RectF()
    private val strokeRect = RectF()
    private var radius = 0f

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        rect.set(bounds)
        val half = rimPaint.strokeWidth * 0.5f
        strokeRect.set(rect.left + half, rect.top + half, rect.right - half, rect.bottom - half)
        val maxR = min(rect.width(), rect.height()) * 0.5f
        radius = if (cornerDp < 0f) maxR else (cornerDp * density).coerceAtMost(maxR)

        val r = (fillRgb shr 16) and 0xFF
        val g = (fillRgb shr 8) and 0xFF
        val b = fillRgb and 0xFF
        fillPaint.color = Color.argb(fillAlpha.coerceIn(0, 255), r, g, b)

        if (rect.height() > 0f) {
            sheenPaint.shader = LinearGradient(
                0f, rect.top, 0f, rect.top + rect.height() * 0.48f,
                if (borderBright) 0x1AFFFFFF else 0x0AFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP
            )
            rimPaint.shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(
                    if (borderBright) 0x80FFFFFF.toInt() else 0x36FFFFFF,
                    0x14FFFFFF,
                    0x10FFFFFF,
                    if (borderBright) 0x4AFFFFFF else 0x26FFFFFF
                ),
                floatArrayOf(0f, 0.38f, 0.66f, 1f),
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun draw(canvas: Canvas) {
        if (rect.isEmpty) return
        canvas.drawRoundRect(rect, radius, radius, fillPaint)
        canvas.drawRoundRect(rect, radius, radius, sheenPaint)
        val sr = (radius - rimPaint.strokeWidth * 0.5f).coerceAtLeast(0f)
        canvas.drawRoundRect(strokeRect, sr, sr, rimPaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = (fillAlpha * alpha) / 255
        rimPaint.alpha = alpha
        sheenPaint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        rimPaint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
