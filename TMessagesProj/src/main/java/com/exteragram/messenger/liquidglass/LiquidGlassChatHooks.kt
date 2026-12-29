package com.exteragram.messenger.liquidglass

import android.annotation.SuppressLint
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsAnimation
import androidx.recyclerview.widget.RecyclerView
import java.util.WeakHashMap

object LiquidGlassChatHooks {
    private val animatedLists = WeakHashMap<RecyclerView, Boolean>()
    private var lastAnimatedNs = 0L

    @JvmStatic
    fun bindChatInputCapsule(inputBar: View, chatListView: View?) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode()) return
            val dp = inputBar.resources.displayMetrics.density
            if (LiquidGlassIosConfig.isActive() && LiquidGlassConfig.iosChatInput) {
                val lp = inputBar.layoutParams as? ViewGroup.MarginLayoutParams
                if (lp != null) {
                    val m = (10 * dp).toInt()
                    val b = (8 * dp).toInt()
                    if (lp.leftMargin != m || lp.rightMargin != m || lp.bottomMargin != b) {
                        lp.setMargins(m, lp.topMargin, m, b)
                        inputBar.layoutParams = lp
                    }
                }
            }
            LiquidGlassGlobalHooks.applyChatInputGlass(inputBar, chatListView)
            if (inputBar is ViewGroup && LiquidGlassConfig.zoneButtons) {
                for (i in 0 until inputBar.childCount) {
                    val ch = inputBar.getChildAt(i) ?: continue
                    val n = ch.javaClass.simpleName
                    if (ch.isClickable && (n.contains("Image") || n.contains("Button") || ch.width in 1..(64 * dp).toInt())) {
                        LiquidGlassIosEngine.attachButtonPhysics(ch, isCircle = true)
                    }
                }
            }
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("ChatHooks:capsule", t, false)
        }
    }

    @JvmStatic
    fun attachMessageSendSpring(rv: RecyclerView) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode() || animatedLists.containsKey(rv)) return
            animatedLists[rv] = true
            val dp = rv.resources.displayMetrics.density
            rv.addOnChildAttachStateChangeListener(object : RecyclerView.OnChildAttachStateChangeListener {
                override fun onChildViewAttachedToWindow(view: View) {
                    if (!LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.pageTransitions) return
                    val now = System.nanoTime()
                    if (rv.scrollState != RecyclerView.SCROLL_STATE_IDLE) return
                    val nearBottom = view.top >= (rv.height * 0.58f).toInt() || rv.height == 0
                    if (!nearBottom || (now - lastAnimatedNs) < 60_000_000L) return
                    lastAnimatedNs = now
                    view.translationY = 24f * dp
                    view.scaleX = 0.94f
                    view.scaleY = 0.94f
                    view.alpha = 0.25f
                    view.animate()
                        .translationY(0f).scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(LiquidGlassIosEngine.scaledDuration(260L))
                        .setInterpolator(LiquidGlassIosEngine.iosSpringCurve)
                        .start()
                }
                override fun onChildViewDetachedFromWindow(view: View) {}
            })
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("ChatHooks:sendSpring", t, false)
        }
    }

    @JvmStatic
    fun onScrimHighlight(scrimView: View?, value: Float) {
        try {
            if (scrimView == null || LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassIosConfig.isActive()) return
            val targetScale = if (value > 0.01f) 1.025f else 1f
            scrimView.animate()
                .scaleX(targetScale).scaleY(targetScale)
                .setDuration(LiquidGlassIosEngine.scaledDuration(220L))
                .setInterpolator(LiquidGlassIosEngine.iosSpringCurve)
                .start()
        } catch (_: Throwable) {}
    }

    @JvmStatic
    fun styleBubbleOverlay(bubbleView: View, isOut: Boolean) {
        if (!LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneChatBubbles) return
        val dp = bubbleView.resources.displayMetrics.density
        val r = (if (LiquidGlassIosConfig.isActive()) 20f else 14f) * dp
        val tail = if (LiquidGlassIosConfig.isActive() && LiquidGlassConfig.iosBubbleTails) 5f * dp else r
        val radii = if (isOut) floatArrayOf(r, r, r, r, tail, tail, r, r)
            else floatArrayOf(r, r, r, r, r, r, tail, tail)
        val fill = if (isOut) Color.argb(198, 18, 92, 196) else Color.argb(188, 26, 26, 30)
        bubbleView.background = GradientDrawable().apply {
            cornerRadii = radii; setColor(fill)
            setStroke((1 * dp).toInt().coerceAtLeast(1), 0x36FFFFFF)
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
