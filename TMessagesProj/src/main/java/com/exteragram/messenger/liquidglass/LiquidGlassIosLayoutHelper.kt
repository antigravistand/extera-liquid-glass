package com.exteragram.messenger.liquidglass

import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView

object LiquidGlassIosLayoutHelper {
    @JvmStatic
    fun applyScreenBackground(root: View) {
        if (LiquidGlassConfig.enabled) {
            root.background = LiquidGlassBackgroundDrawable()
        } else {
            root.setBackgroundColor(0xFF000000.toInt())
        }
    }

    @JvmStatic
    fun applyInsetGroupedRecycler(rv: RecyclerView) {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassConfig.iosGroupedSettings) return
        val dp = rv.resources.displayMetrics.density
        val side = (12 * dp).toInt()
        rv.setPadding(side, rv.paddingTop, side, rv.paddingBottom)
        rv.clipToPadding = false
        rv.overScrollMode = View.OVER_SCROLL_NEVER
        attachRubberBand(rv)
    }

    @JvmStatic
    fun attachRubberBand(listView: View) {
        var downY = 0f
        var pulling = false
        listView.setOnTouchListener { v, ev ->
            if (!LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.rubberOverscroll) {
                if (v.translationY != 0f) v.translationY = 0f
                return@setOnTouchListener false
            }
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> { downY = ev.rawY; pulling = false }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - downY
                    val atTop = !v.canScrollVertically(-1) && dy > 0f
                    val atBot = !v.canScrollVertically(1) && dy < 0f
                    if (atTop || atBot) {
                        pulling = true
                        v.translationY = LiquidGlassIosEngine.rubberBand(dy, v.height.coerceAtLeast(400).toFloat())
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (pulling || v.translationY != 0f) {
                        v.animate().translationY(0f)
                            .setDuration(LiquidGlassIosEngine.scaledDuration(280L))
                            .setInterpolator(LiquidGlassIosEngine.iosSpringCurve).start()
                    }
                    pulling = false
                }
            }
            false
        }
    }

    @JvmStatic
    fun styleSettingsCell(cell: View) {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassConfig.iosGroupedSettings) return
        cell.background = LiquidGlassIosEngine.insetCardDrawable(cell.context)
    }

    @JvmStatic
    fun getIosCardMarginPx(v: View): Int {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassConfig.iosGroupedSettings) return 0
        return (12 * v.resources.displayMetrics.density).toInt()
    }

    @JvmStatic
    fun applyMargins(v: View, rect: Rect) {
        val lp = v.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        lp.setMargins(rect.left, rect.top, rect.right, rect.bottom)
        v.layoutParams = lp
    }
}
