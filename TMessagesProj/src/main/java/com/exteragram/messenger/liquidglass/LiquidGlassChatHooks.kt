package com.exteragram.messenger.liquidglass

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsAnimation

object LiquidGlassChatHooks {
    @JvmStatic
    fun bindChatInputCapsule(inputBar: View, chatListView: View?) {
        val dp = inputBar.resources.displayMetrics.density
        if (LiquidGlassIosConfig.isActive() && LiquidGlassConfig.iosChatInput) {
            val lp = inputBar.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null) {
                val m = (10 * dp).toInt()
                lp.setMargins(m, 0, m, (8 * dp).toInt())
                inputBar.layoutParams = lp
            }
        }
        LiquidGlassGlobalHooks.applyChatInputGlass(inputBar, chatListView)
    }

    @JvmStatic
    fun styleBubbleOverlay(bubbleView: View, isOut: Boolean) {
        if (!LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneChatBubbles) return
        val dp = bubbleView.resources.displayMetrics.density
        val r = (if (LiquidGlassIosConfig.isActive()) 18f else 14f) * dp
        val tail = if (LiquidGlassIosConfig.isActive() && LiquidGlassConfig.iosBubbleTails) 4f * dp else r
        val radii = if (isOut) floatArrayOf(r, r, r, r, tail, tail, r, r)
            else floatArrayOf(r, r, r, r, r, r, tail, tail)
        val fill = if (isOut) Color.argb(190, 14, 72, 148) else Color.argb(180, 18, 22, 30)
        bubbleView.background = GradientDrawable().apply {
            cornerRadii = radii; setColor(fill)
            setStroke((1 * dp).toInt().coerceAtLeast(1), 0x38FFFFFF)
        }
    }

    @JvmStatic
    @SuppressLint("NewApi")
    fun attachSmoothChatIme(rootView: View, targetShiftView: View) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || !LiquidGlassIosConfig.smoothKeyboardIme) return
        rootView.setWindowInsetsAnimationCallback(object : WindowInsetsAnimation.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            override fun onProgress(insets: WindowInsets, running: MutableList<WindowInsetsAnimation>): WindowInsets {
                val ime = insets.getInsets(WindowInsets.Type.ime()).bottom
                val nav = insets.getInsets(WindowInsets.Type.navigationBars()).bottom
                targetShiftView.translationY = -((ime - nav).coerceAtLeast(0)).toFloat() * 0.06f
                return insets
            }
            override fun onEnd(animation: WindowInsetsAnimation) {
                targetShiftView.translationY = 0f
            }
        })
    }
}
