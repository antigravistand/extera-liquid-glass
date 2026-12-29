package com.exteragram.messenger.liquidglass

import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import java.util.WeakHashMap

object LiquidGlassRuntimeAttach {
    private val boundViews = WeakHashMap<View, Boolean>()

    @JvmStatic
    fun attachToFragment(root: View?, actionBar: View?) {
        if (root == null) return
        root.post {
            try {
                LiquidGlassCrashGuard.maybeShowLastCrash(LiquidGlassCrashGuard.unwrapActivity(root.context))
                if (LiquidGlassCrashGuard.isSafeMode() || !root.isAttachedToWindow) return@post
                val content = findPrimaryList(root)
                if (actionBar != null && content != null && markOnce(actionBar)) {
                    LiquidGlassGlobalHooks.applyActionBarGlass(actionBar, content)
                    styleActionBarButtons(actionBar)
                }
                scanTree(root, content)
            } catch (t: Throwable) {
                LiquidGlassCrashGuard.record("Attach:frag", t, false)
            }
        }
    }

    @JvmStatic
    fun attachTabOverlay(tabView: View?, contentBelow: View?, cornerDp: Float) {
        try {
            if (LiquidGlassCrashGuard.isSafeMode() || tabView == null || !markOnce(tabView)) return
            val safeBelow = when {
                contentBelow != null && contentBelow !== tabView && !isAncestor(contentBelow, tabView) -> contentBelow
                else -> findSiblingBehind(tabView) ?: tabView
            }
            LiquidGlassTabsBridge(tabView, safeBelow, cornerDp).attach()
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("Attach:tabs", t, false)
        }
    }

    private fun styleActionBarButtons(actionBar: View) {
        if (!LiquidGlassIosConfig.isActive() || !LiquidGlassConfig.zoneButtons || actionBar !is ViewGroup) return
        for (i in 0 until actionBar.childCount) {
            val ch = actionBar.getChildAt(i) ?: continue
            val n = ch.javaClass.simpleName
            if (n.contains("ActionBarMenu") && ch is ViewGroup) {
                if (ch.visibility == View.VISIBLE && n.contains("ActionMode")) {
                    LiquidGlassIosLayoutHelper.styleActionModeBar(ch)
                }
                for (j in 0 until ch.childCount) {
                    val btn = ch.getChildAt(j) ?: continue
                    if (btn.isClickable && markOnce(btn)) {
                        LiquidGlassIosEngine.attachButtonPhysics(btn, isCircle = true)
                    }
                }
            } else if (ch.isClickable && markOnce(ch)) {
                LiquidGlassIosEngine.attachButtonPhysics(ch, isCircle = true)
            }
        }
    }

    private fun isAncestor(anc: View, node: View): Boolean {
        var p = node.parent
        while (p != null) { if (p === anc) return true; p = p.parent }
        return false
    }

    private fun scanTree(node: View, primaryContent: View?) {
        try {
            val name = node.javaClass.simpleName
            when {
                name == "MainTabsLayout" || name == "FilterTabsView" -> {
                    val behind = findSiblingBehind(node) ?: primaryContent
                    attachTabOverlay(node, behind, -1f)
                }
                name == "FragmentSearchField" || name == "SearchField" -> {
                    if (markOnce(node)) LiquidGlassIosLayoutHelper.styleIosSearchField(node)
                }
                name == "ChatActivityEnterView" -> {
                    if (markOnce(node)) {
                        LiquidGlassChatHooks.bindChatInputCapsule(node, primaryContent)
                        val parent = node.parent as? View ?: node
                        LiquidGlassChatHooks.attachSmoothChatIme(parent, node)
                    }
                }
                name == "ChatListView" && node is RecyclerView -> {
                    if (markOnce(node)) {
                        LiquidGlassIosLayoutHelper.attachRubberBand(node)
                        LiquidGlassChatHooks.attachMessageSendSpring(node)
                    }
                }
                node is RecyclerView -> {
                    if (markOnce(node)) {
                        LiquidGlassIosLayoutHelper.attachRubberBand(node)
                        val hasDialogs = (0 until node.childCount).any {
                            node.getChildAt(it)?.javaClass?.simpleName == "DialogCell"
                        }
                        if (hasDialogs) LiquidGlassIosLayoutHelper.applyCompactChatsList(node)
                    }
                }
                name.contains("FloatingButton") || (name == "RLottieImageView" && node.isClickable) -> {
                    if (markOnce(node)) LiquidGlassIosEngine.attachButtonPhysics(node, isCircle = true)
                }
            }
            if (node is ViewGroup) {
                for (i in 0 until node.childCount) {
                    val child = node.getChildAt(i) ?: continue
                    scanTree(child, primaryContent)
                }
            }
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("Attach:scan", t, false)
        }
    }

    private fun findPrimaryList(root: View): View? {
        if (root is RecyclerView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val child = root.getChildAt(i) ?: continue
                val found = findPrimaryList(child)
                if (found != null) return found
            }
        }
        return null
    }

    private fun findSiblingBehind(v: View): View? {
        val p = v.parent as? ViewGroup ?: return null
        val idx = p.indexOfChild(v)
        for (i in idx - 1 downTo 0) {
            val cand = p.getChildAt(i) ?: continue
            if (cand.visibility == View.VISIBLE && cand.width > 0) return cand
        }
        return null
    }

    private fun markOnce(v: View): Boolean {
        if (boundViews.containsKey(v)) return false
        boundViews[v] = true
        return true
    }
}
