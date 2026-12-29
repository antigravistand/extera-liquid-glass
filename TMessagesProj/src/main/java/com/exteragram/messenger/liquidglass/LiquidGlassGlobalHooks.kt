package com.exteragram.messenger.liquidglass

import android.animation.Animator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.*
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import kotlin.math.abs
import kotlin.math.min

object LiquidGlassGlobalHooks {
    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dropRect = RectF()
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val thumbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val swTrackRect = RectF()
    private val swThumbRect = RectF()
    private val popupRect = RectF()
    private val popupFill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val popupRim = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    @JvmStatic
    fun onAppCreate(ctx: Context) {
        try { LiquidGlassConfig.init(ctx) } catch (_: Throwable) {}
        try { LiquidGlassIosConfig.init(ctx) } catch (_: Throwable) {}
        LiquidGlassCrashGuard.install(ctx)
    }

    @JvmStatic
    fun isTabsGlassActive(): Boolean =
        try { !LiquidGlassCrashGuard.isSafeMode() && LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs }
        catch (_: Throwable) { false }

    @JvmStatic
    fun isIosSwipeBackFull(): Boolean =
        try { !LiquidGlassCrashGuard.isSafeMode() && LiquidGlassIosConfig.isActive() && LiquidGlassIosConfig.fullScreenSwipeBack }
        catch (_: Throwable) { false }

    @JvmStatic
    fun shouldBlurMessageMenu(): Boolean =
        try { !LiquidGlassCrashGuard.isSafeMode() && LiquidGlassConfig.enabled && LiquidGlassConfig.iosBlurContextMenu }
        catch (_: Throwable) { false }

    @JvmStatic
    fun getAccentColor(fallback: Int): Int {
        return try {
            if (!LiquidGlassCrashGuard.isSafeMode() && LiquidGlassConfig.enabled && LiquidGlassConfig.zoneControls && LiquidGlassIosConfig.globalControlsOverride) {
                LiquidGlassConfig.controlAccentColor
            } else fallback
        } catch (_: Throwable) { fallback }
    }

    @JvmStatic
    fun hookPageAnimator(anim: Animator?, baseDurationMs: Long) {
        try {
            if (anim == null || LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.pageTransitions) return
            val base = if (baseDurationMs < 280L) 320L else baseDurationMs
            anim.duration = LiquidGlassIosEngine.scaledDuration(base)
            anim.interpolator = LiquidGlassIosEngine.iosEaseOut
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("Global:anim", t, false)
        }
    }

    @JvmStatic
    fun drawIosSwitch(v: View, canvas: Canvas, progress: Float, pressed: Float): Boolean {
        return try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneControls || !LiquidGlassIosConfig.globalControlsOverride) {
                return false
            }
            val dp = v.resources.displayMetrics.density
            val w = v.width.toFloat()
            val h = v.height.toFloat()
            if (w <= 4f || h <= 4f) return false
            val tH = min(h - 2f * dp, 30f * dp)
            val tW = min(w - 2f * dp, tH * 1.68f)
            val left = (w - tW) * 0.5f
            val top = (h - tH) * 0.5f
            val rad = tH * 0.5f
            swTrackRect.set(left, top, left + tW, top + tH)

            val p = progress.coerceIn(0f, 1f)
            val offCol = 0xFF39393D.toInt()
            val onCol = LiquidGlassConfig.controlAccentColor
            val cr = (Color.red(offCol) + (Color.red(onCol) - Color.red(offCol)) * p).toInt()
            val cg = (Color.green(offCol) + (Color.green(onCol) - Color.green(offCol)) * p).toInt()
            val cb = (Color.blue(offCol) + (Color.blue(onCol) - Color.blue(offCol)) * p).toInt()
            trackPaint.color = Color.rgb(cr, cg, cb)
            canvas.drawRoundRect(swTrackRect, rad, rad, trackPaint)

            val pr = pressed.coerceIn(0f, 1f)
            val pad = 2.1f * dp
            val baseR = rad - pad
            val stretchX = baseR * (1f + pr * 0.34f)
            val stretchY = baseR * (1f + pr * 0.10f)
            val cx = (left + rad) + ((left + tW - rad) - (left + rad)) * p
            val cy = top + rad
            swThumbRect.set(cx - stretchX, cy - stretchY, cx + stretchX, cy + stretchY)

            if (pr > 0.08f) {
                val alpha = (255 - (pr * 165).toInt()).coerceIn(80, 255)
                thumbPaint.color = Color.argb(alpha, 244, 249, 255)
                canvas.drawRoundRect(swThumbRect, stretchY, stretchY, thumbPaint)
                rimPaint.strokeWidth = 1.2f * dp
                rimPaint.shader = LinearGradient(
                    swThumbRect.left, swThumbRect.top, swThumbRect.right, swThumbRect.bottom,
                    0xEEFFFFFF.toInt(), 0x44A0E0FF.toInt(), Shader.TileMode.CLAMP
                )
                canvas.drawRoundRect(swThumbRect, stretchY, stretchY, rimPaint)
                rimPaint.shader = null
            } else {
                thumbPaint.color = Color.WHITE
                canvas.drawRoundRect(swThumbRect, stretchY, stretchY, thumbPaint)
            }
            true
        } catch (_: Throwable) { false }
    }

    @JvmStatic
    fun drawGlassPopupBg(view: View, canvas: Canvas, bounds: Rect, alpha: Int): Boolean {
        return try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneContextMenus) {
                return false
            }
            val dp = view.resources.displayMetrics.density
            val pad = 4f * dp
            popupRect.set(bounds.left + pad, bounds.top + pad, bounds.right - pad, bounds.bottom - pad)
            if (popupRect.width() <= 8f || popupRect.height() <= 8f) return false
            val r = (LiquidGlassIosConfig.cardCornerDp.coerceIn(16, 26) * dp)
                .coerceAtMost(min(popupRect.width(), popupRect.height()) * 0.5f)
            val aScale = (alpha.coerceIn(0, 255) / 255f)
            val fillA = (212 * aScale).toInt().coerceIn(0, 255)
            popupFill.color = Color.argb(fillA, 28, 28, 32)
            canvas.drawRoundRect(popupRect, r, r, popupFill)

            popupRim.strokeWidth = (1f * dp).coerceAtLeast(1.5f)
            popupRim.alpha = alpha.coerceIn(0, 255)
            popupRim.shader = LinearGradient(
                popupRect.left, popupRect.top, popupRect.right, popupRect.bottom,
                intArrayOf(0x78FFFFFF, 0x16FFFFFF, 0x44FFFFFF),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(popupRect, r, r, popupRim)
            popupRim.shader = null
            true
        } catch (_: Throwable) { false }
    }

    @JvmStatic
    fun applyActionBarGlass(actionBar: View, contentBelow: View?) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) return
            if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneActionBar && LiquidGlassIosConfig.blurHeadersAll) {
                LiquidGlassOverlayController.bindFloatingPanel(actionBar, contentBelow, 0f) {
                    LiquidGlassConfig.zoneActionBar && LiquidGlassIosConfig.blurHeadersAll
                }
            }
        } catch (t: Throwable) { LiquidGlassCrashGuard.record("Global:ab", t, false) }
    }

    @JvmStatic
    fun applyChatInputGlass(inputBar: View, chatList: View?) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) return
            val corner = if (LiquidGlassIosConfig.isActive() && LiquidGlassConfig.iosChatInput) -1f else 16f
            LiquidGlassOverlayController.bindFloatingPanel(inputBar, chatList, corner) {
                LiquidGlassConfig.zoneChatInput
            }
        } catch (t: Throwable) { LiquidGlassCrashGuard.record("Global:input", t, false) }
    }

    @JvmStatic
    fun applyContextMenuGlass(menuView: View, behindView: View?) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) return
            val corner = if (LiquidGlassIosConfig.isActive()) LiquidGlassIosConfig.cardCornerDp.toFloat() else 16f
            LiquidGlassOverlayController.bindFloatingPanel(menuView, behindView, corner) {
                LiquidGlassConfig.zoneContextMenus
            }
            LiquidGlassIosEngine.applyModalPop(menuView)
        } catch (t: Throwable) { LiquidGlassCrashGuard.record("Global:menu", t, false) }
    }

    @JvmStatic
    @SuppressLint("NewApi")
    fun applySheetAndImePhysics(sheetView: View) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) return
            if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneSheets) {
                val r = if (LiquidGlassIosConfig.isActive()) LiquidGlassIosConfig.cardCornerDp.toFloat() else 18f
                LiquidGlassOverlayController.applyPanelBackground(sheetView, r, true)
                LiquidGlassIosEngine.applyModalPop(sheetView)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && LiquidGlassIosConfig.smoothKeyboardIme) {
                sheetView.setWindowInsetsAnimationCallback(object : WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
                    override fun onProgress(insets: WindowInsets, running: MutableList<WindowInsetsAnimation>): WindowInsets {
                        val imeBottom = insets.getInsets(WindowInsets.Type.ime()).bottom
                        val navBottom = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                        sheetView.translationY = -((imeBottom - navBottom).coerceAtLeast(0)).toFloat() * 0.12f
                        return insets
                    }
                    override fun onEnd(animation: WindowInsetsAnimation) { sheetView.translationY = 0f }
                })
            }
        } catch (t: Throwable) { LiquidGlassCrashGuard.record("Global:sheet", t, false) }
    }

    @JvmStatic
    fun drawNativeControlDroplet(
        canvas: Canvas, cx: Float, cy: Float, baseRadius: Float,
        holdProgress: Float, velocityStretch: Float, density: Float
    ): Boolean {
        return try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneControls || !LiquidGlassIosConfig.globalControlsOverride) {
                return false
            }
            if (holdProgress <= 0.04f) return false
            val sc = 1f + holdProgress * 0.30f
            val st = abs(velocityStretch).coerceIn(0f, 0.32f)
            val rx = baseRadius * sc * (1f + st)
            val ry = baseRadius * sc * (1f - st * 0.4f)
            dropRect.set(cx - rx, cy - ry, cx + rx, cy + ry)
            val alpha = (255 - (holdProgress * 185).toInt()).coerceIn(58, 255)
            dropPaint.color = Color.argb(alpha, 240, 248, 255)
            canvas.drawRoundRect(dropRect, ry, ry, dropPaint)
            rimPaint.strokeWidth = 1.4f * density
            rimPaint.shader = LinearGradient(
                dropRect.left, dropRect.top, dropRect.right, dropRect.bottom,
                0xF0FFFFFF.toInt(), 0x5580D8FF.toInt(), Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(dropRect, ry, ry, rimPaint)
            rimPaint.shader = null
            true
        } catch (_: Throwable) { false }
    }

    @JvmStatic
    fun performSwitchHaptic(v: View) {
        try {
            if (!LiquidGlassCrashGuard.isSafeMode() && LiquidGlassConfig.hapticSwitch) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        } catch (_: Throwable) {}
    }
}
