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

object LiquidGlassGlobalHooks {
    private val dropPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val dropRect = RectF()

    @JvmStatic
    fun onAppCreate(ctx: Context) {
        LiquidGlassConfig.init(ctx)
        LiquidGlassIosConfig.init(ctx)
    }

    @JvmStatic
    fun isTabsGlassActive(): Boolean = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs

    @JvmStatic
    fun isIosSwipeBackFull(): Boolean = LiquidGlassIosConfig.isActive() && LiquidGlassIosConfig.fullScreenSwipeBack

    @JvmStatic
    fun getAccentColor(fallback: Int): Int {
        return if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneControls && LiquidGlassIosConfig.globalControlsOverride) {
            LiquidGlassConfig.controlAccentColor
        } else fallback
    }

    @JvmStatic
    fun hookPageAnimator(anim: Animator?, baseDurationMs: Long) {
        if (anim == null || !LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.pageTransitions) return
        anim.duration = LiquidGlassIosEngine.scaledDuration(baseDurationMs)
        anim.interpolator = LiquidGlassIosEngine.iosEaseOut
    }

    @JvmStatic
    fun applyActionBarGlass(actionBar: View, contentBelow: View?) {
        if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneActionBar && LiquidGlassIosConfig.blurHeadersAll) {
            LiquidGlassOverlayController.bindFloatingPanel(actionBar, contentBelow, 0f) {
                LiquidGlassConfig.zoneActionBar && LiquidGlassIosConfig.blurHeadersAll
            }
        }
    }

    @JvmStatic
    fun applyChatInputGlass(inputBar: View, chatList: View?) {
        val corner = if (LiquidGlassIosConfig.isActive() && LiquidGlassConfig.iosChatInput) 24f else 14f
        LiquidGlassOverlayController.bindFloatingPanel(inputBar, chatList, corner) {
            LiquidGlassConfig.zoneChatInput
        }
    }

    @JvmStatic
    fun applyContextMenuGlass(menuView: View, behindView: View?) {
        val corner = if (LiquidGlassIosConfig.isActive()) LiquidGlassIosConfig.cardCornerDp.toFloat() else 14f
        LiquidGlassOverlayController.bindFloatingPanel(menuView, behindView, corner) {
            LiquidGlassConfig.zoneContextMenus
        }
        LiquidGlassIosEngine.applyModalPop(menuView)
    }

    @JvmStatic
    @SuppressLint("NewApi")
    fun applySheetAndImePhysics(sheetView: View) {
        if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneSheets) {
            val r = if (LiquidGlassIosConfig.isActive()) LiquidGlassIosConfig.cardCornerDp.toFloat() else 16f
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
                override fun onEnd(animation: WindowInsetsAnimation) {
                    sheetView.translationY = 0f
                }
            })
        }
    }

    @JvmStatic
    fun drawNativeControlDroplet(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        baseRadius: Float,
        holdProgress: Float,
        velocityStretch: Float,
        density: Float
    ): Boolean {
        if (!LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneControls || !LiquidGlassIosConfig.globalControlsOverride) {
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
        return true
    }

    @JvmStatic
    fun performSwitchHaptic(v: View) {
        if (LiquidGlassConfig.hapticSwitch) {
            v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }
    }
}
