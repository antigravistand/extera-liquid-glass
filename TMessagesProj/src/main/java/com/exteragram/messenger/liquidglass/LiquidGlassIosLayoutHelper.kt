package com.exteragram.messenger.liquidglass

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import java.util.WeakHashMap

object LiquidGlassIosLayoutHelper {
    private val styledLists = WeakHashMap<RecyclerView, Boolean>()

    @JvmStatic
    fun applyScreenBackground(root: View) {
        if (LiquidGlassConfig.enabled) root.background = LiquidGlassBackgroundDrawable()
        else root.setBackgroundColor(0xFF000000.toInt())
    }

    @JvmStatic
    fun applyCompactChatsList(rv: RecyclerView) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassIosConfig.isActive() || styledLists.containsKey(rv)) return
            styledLists[rv] = true
            val dp = rv.resources.displayMetrics.density
            rv.overScrollMode = View.OVER_SCROLL_NEVER
            val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x22FFFFFF
                strokeWidth = (0.65f * dp).coerceAtLeast(1f)
            }
            rv.addItemDecoration(object : RecyclerView.ItemDecoration() {
                override fun getItemOffsets(outRect: Rect, view: View, parent: RecyclerView, state: RecyclerView.State) {
                    if (!LiquidGlassIosConfig.isActive()) return
                    if (view.javaClass.simpleName == "DialogCell") {
                        outRect.top = (-3 * dp).toInt()
                        outRect.bottom = (-3 * dp).toInt()
                    }
                }
                override fun onDrawOver(c: Canvas, parent: RecyclerView, state: RecyclerView.State) {
                    if (!LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.insetDividers) return
                    val leftInset = 76f * dp
                    val rightInset = 14f * dp
                    for (i in 0 until parent.childCount - 1) {
                        val ch = parent.getChildAt(i) ?: continue
                        if (ch.javaClass.simpleName != "DialogCell") continue
                        val y = ch.bottom.toFloat() - 1f
                        c.drawLine(leftInset, y, parent.width - rightInset, y, divPaint)
                    }
                }
            })
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("IosHelper:compactChats", t, false)
        }
    }

    @JvmStatic
    fun styleIosSearchField(v: View) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneSearch) return
            val dp = v.resources.displayMetrics.density
            v.background = LiquidGlassSurfaceDrawable(
                cornerDp = -1f, density = dp, fillAlpha = 188, fillRgb = 0x222226, borderBright = true
            )
            val lp = v.layoutParams as? ViewGroup.MarginLayoutParams
            if (lp != null && lp.leftMargin == 0 && lp.rightMargin == 0) {
                val m = (12 * dp).toInt()
                lp.setMargins(m, lp.topMargin, m, lp.bottomMargin)
                v.layoutParams = lp
            }
            if (LiquidGlassConfig.zoneButtons) LiquidGlassIosEngine.attachButtonPhysics(v, isCircle = false)
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("IosHelper:search", t, false)
        }
    }

    @JvmStatic
    fun styleFloatingGlassPill(v: View, isCircle: Boolean = false) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneButtons) return
            val dp = v.resources.displayMetrics.density
            v.background = LiquidGlassSurfaceDrawable(
                cornerDp = -1f, density = dp, fillAlpha = 182, fillRgb = 0x1E1E22, borderBright = true
            )
            LiquidGlassIosEngine.attachButtonPhysics(v, isCircle = isCircle)
        } catch (_: Throwable) {}
    }

    @JvmStatic
    fun styleActionModeBar(bar: View) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode() || !LiquidGlassConfig.enabled || !LiquidGlassIosConfig.isActive()) return
            val dp = bar.resources.displayMetrics.density
            bar.background = LiquidGlassSurfaceDrawable(
                cornerDp = 24f, density = dp, fillAlpha = 205, fillRgb = 0x1C1C1E, borderBright = true
            )
            if (bar is ViewGroup) {
                for (i in 0 until bar.childCount) {
                    val ch = bar.getChildAt(i) ?: continue
                    if (ch.isClickable) styleFloatingGlassPill(ch, isCircle = ch.width in 1..(56 * dp).toInt())
                }
            }
            LiquidGlassIosEngine.applyModalPop(bar)
        } catch (_: Throwable) {}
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
        fun handle(v: View, ev: MotionEvent) {
            if (!LiquidGlassIosConfig.isActive() || !LiquidGlassIosConfig.rubberOverscroll) {
                if (v.translationY != 0f) v.translationY = 0f
                return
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
        }
        if (listView is RecyclerView) {
            listView.addOnItemTouchListener(object : RecyclerView.SimpleOnItemTouchListener() {
                override fun onInterceptTouchEvent(rv: RecyclerView, e: MotionEvent): Boolean {
                    handle(rv, e)
                    return false
                }
            })
        } else {
            listView.setOnTouchListener { v, ev -> handle(v, ev); false }
        }
    }

    @JvmStatic
    fun styleSettingsCell(cell: View) {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassConfig.iosGroupedSettings) return
        cell.background = LiquidGlassIosEngine.insetCardDrawable(cell.context, 0xFF1C1C1E.toInt())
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
