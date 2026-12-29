package com.exteragram.messenger.liquidglass

import android.content.Context
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.view.*
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

class LiquidGlassTabBar(ctx: Context) : FrameLayout(ctx), Choreographer.FrameCallback {
    data class TabItem(val id: Int, val label: String)

    private val dp = resources.displayMetrics.density
    private val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val tabsRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private val pillContainer = FrameLayout(ctx)
    private val searchBtn = TextView(ctx)
    private val searchSpring = LiquidGlassSpring(searchBtn, isCircle = true)

    private var tabs: List<TabItem> = emptyList()
    private val labels = ArrayList<TextView>()
    private var selectedIndex = 0
    private var pillIdx = 0f; private var targetIdx = 0f; private var velIdx = 0f
    private var stretch = 0f; private var touchX = -1000f; private var touchY = -1000f; private var touchGlow = 0f
    private var lastX = 0f; private var lastNs = 0L; private var running = false
    private var boundContent: View? = null

    var onTabSelected: ((Int, TabItem) -> Unit)? = null
    var onSearchClick: (() -> Unit)? = null

    private val panelRect = RectF(); private val pillRect = RectF()

    init {
        setWillNotDraw(false)
        val rootRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        pillContainer.setWillNotDraw(false)
        pillContainer.addView(tabsRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        rootRow.addView(pillContainer, LinearLayout.LayoutParams(0, (54 * dp).toInt(), 1f))

        searchBtn.text = "⌕"; searchBtn.textSize = 21f; searchBtn.gravity = Gravity.CENTER
        searchBtn.setTextColor(Color.WHITE)
        searchBtn.setOnTouchListener { _, ev ->
            searchSpring.onTouch(ev)
            if (ev.actionMasked == MotionEvent.ACTION_UP) onSearchClick?.invoke()
            true
        }
        val sp = LinearLayout.LayoutParams((54 * dp).toInt(), (54 * dp).toInt()).apply { marginStart = (10 * dp).toInt() }
        rootRow.addView(searchBtn, sp)
        addView(rootRow, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        refreshStyle()
    }

    fun bindContentView(content: View?) { boundContent = content; post { syncShader() } }

    fun setTabs(items: List<TabItem>, active: Int = 0) {
        tabs = items; selectedIndex = active.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        pillIdx = selectedIndex.toFloat(); targetIdx = pillIdx
        tabsRow.removeAllViews(); labels.clear()
        items.forEachIndexed { idx, item ->
            val tv = TextView(context).apply {
                text = item.label; textSize = 12.5f; gravity = Gravity.CENTER; maxLines = 1
                setPadding((6 * dp).toInt(), 0, (6 * dp).toInt(), 0)
            }
            labels.add(tv)
            tabsRow.addView(tv, LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1f))
        }
        updateLabelColors(); post { syncShader() }
    }

    fun refreshStyle() {
        val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs
        val showSearch = LiquidGlassConfig.iosMode && LiquidGlassConfig.iosFloatingTabBar
        searchBtn.visibility = if (showSearch) VISIBLE else GONE
        val bgAlpha = if (glassOn) (if (LiquidGlassShader.isAgslSupported()) 26 else 180) else 242
        pillContainer.background = GradientDrawable().apply {
            cornerRadius = 27f * dp
            setColor(Color.argb(bgAlpha, 12, 16, 22))
            setStroke((1 * dp).toInt().coerceAtLeast(1), if (glassOn) 0x44FFFFFF else 0x26FFFFFF)
        }
        searchBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.argb(if (glassOn) 150 else 242, 14, 18, 26))
            setStroke((1 * dp).toInt().coerceAtLeast(1), if (glassOn) 0x55FFFFFF else 0x26FFFFFF)
        }
        if (!glassOn) { boundContent?.let { LiquidGlassShader.clear(it) }; searchSpring.resetImmediate() }
        else post { syncShader() }
        invalidate()
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = ev.x <= pillContainer.right
    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (tabs.isEmpty()) return false
        val w = pillContainer.width.coerceAtLeast(1).toFloat()
        val tabW = w / tabs.size
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastX = ev.x; touchX = ev.x; touchY = ev.y; touchGlow = 1f
                selectIdx(((ev.x - pillContainer.left) / tabW).toInt(), fromSwipe = false)
                startAnim(); return true
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.x - lastX; lastX = ev.x; touchX = ev.x; touchY = ev.y
                val raw = ((ev.x - pillContainer.left) / tabW) - 0.5f
                targetIdx = raw.coerceIn(-0.18f, tabs.size - 0.82f)
                if (LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs) {
                    stretch = tanh((dx / (18f * dp)).toDouble()).toFloat() * (LiquidGlassConfig.swipeStretch / 100f)
                }
                val snapped = raw.roundToInt().coerceIn(0, tabs.size - 1)
                if (snapped != selectedIndex) selectIdx(snapped, fromSwipe = true)
                startAnim(); return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                targetIdx = selectedIndex.toFloat(); stretch = 0f; touchGlow = 0f
                startAnim(); return true
            }
        }
        return super.onTouchEvent(ev)
    }

    private fun selectIdx(idx: Int, fromSwipe: Boolean) {
        val c = idx.coerceIn(0, tabs.size - 1)
        val changed = c != selectedIndex
        selectedIndex = c; if (!fromSwipe) targetIdx = c.toFloat()
        if (changed) {
            if (if (fromSwipe) LiquidGlassConfig.hapticSwipe else LiquidGlassConfig.hapticTap) {
                performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
            updateLabelColors(); onTabSelected?.invoke(c, tabs[c])
        }
    }

    private fun updateLabelColors() {
        labels.forEachIndexed { i, tv ->
            tv.setTextColor(if (i == selectedIndex) Color.WHITE else 0xAAFFFFFF.toInt())
            tv.paint.isFakeBoldText = (i == selectedIndex)
        }
    }

    override fun dispatchDraw(c: Canvas) {
        if (tabs.isNotEmpty() && pillContainer.width > 0) {
            val glassOn = LiquidGlassConfig.enabled && LiquidGlassConfig.zoneTabs
            val tabW = pillContainer.width.toFloat() / tabs.size
            val pad = 4f * dp
            val stPx = if (glassOn) abs(stretch) * tabW * 0.22f else 0f
            val left = pillContainer.left + pillIdx * tabW + pad - stPx * 0.5f
            val right = left + tabW - pad * 2f + stPx
            pillRect.set(left, pillContainer.top + pad, right, pillContainer.bottom - pad)
            pillPaint.color = if (glassOn) 0x33FFFFFF else 0x26FFFFFF
            c.drawRoundRect(pillRect, 23f * dp, 23f * dp, pillPaint)
            if (glassOn) {
                rimPaint.strokeWidth = 1.2f * dp; rimPaint.color = 0x77FFFFFF
                c.drawRoundRect(pillRect, 23f * dp, 23f * dp, rimPaint)
            }
        }
        super.dispatchDraw(c)
    }

    private fun syncShader() {
        val target = boundContent ?: return
        if (!LiquidGlassConfig.enabled || !LiquidGlassConfig.zoneTabs || pillContainer.width <= 0) {
            LiquidGlassShader.clear(target); return
        }
        val locC = IntArray(2); val locP = IntArray(2)
        target.getLocationOnScreen(locC); pillContainer.getLocationOnScreen(locP)
        val ox = (locP[0] - locC[0]).toFloat(); val oy = (locP[1] - locC[1]).toFloat()
        panelRect.set(ox, oy, ox + pillContainer.width, oy + pillContainer.height)
        val tabW = pillContainer.width.toFloat() / tabs.size.coerceAtLeast(1)
        val pad = 4f * dp
        val pr = RectF(ox + pillIdx * tabW + pad, oy + pad, ox + (pillIdx + 1f) * tabW - pad, oy + pillContainer.height - pad)
        LiquidGlassShader.applyToContentView(
            target, panelRect, 27f * dp, pr, 23f * dp,
            ox + touchX, oy + touchY, touchGlow, LiquidGlassConfig.zoneTabs
        )
    }

    private fun startAnim() {
        if (running) return
        running = true; lastNs = System.nanoTime()
        Choreographer.getInstance().postFrameCallback(this)
    }

    override fun doFrame(ns: Long) {
        val dt = ((ns - lastNs) / 1e9f).coerceIn(0.001f, 0.032f); lastNs = ns
        val k = 160f + LiquidGlassConfig.springStiffness * 4f
        val d = 14f + LiquidGlassConfig.springDamping * 0.28f
        velIdx += ((targetIdx - pillIdx) * k - velIdx * d) * dt; pillIdx += velIdx * dt
        stretch *= (1f - dt * 10f).coerceAtLeast(0f)
        invalidate(); syncShader()
        if (abs(targetIdx - pillIdx) < 0.002f && abs(velIdx) < 0.01f && abs(stretch) < 0.005f) {
            pillIdx = targetIdx; running = false
        } else Choreographer.getInstance().postFrameCallback(this)
    }
}
