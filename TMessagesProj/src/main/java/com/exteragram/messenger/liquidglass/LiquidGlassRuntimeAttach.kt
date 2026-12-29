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
            if (!root.isAttachedToWindow) return@post
            val content = findPrimaryList(root)
            if (actionBar != null && content != null && markOnce(actionBar)) {
                LiquidGlassGlobalHooks.applyActionBarGlass(actionBar, content)
            }
            scanTree(root, content)
        }
    }

    @JvmStatic
    fun attachTabOverlay(tabView: View?, contentBelow: View?, cornerDp: Float) {
        if (tabView == null || contentBelow == null || !markOnce(tabView)) return
        LiquidGlassTabsBridge(tabView, contentBelow, cornerDp).attach()
    }

    private fun scanTree(node: View, primaryContent: View?) {
        val name = node.javaClass.simpleName
        when {
            name == "MainTabsLayout" || name == "FilterTabsView" -> {
                val behind = findSiblingBehind(node) ?: primaryContent
                val r = if (name == "MainTabsLayout") 27f else 20f
                attachTabOverlay(node, behind, r)
            }
            name == "ChatActivityEnterView" -> {
                if (markOnce(node)) {
                    LiquidGlassChatHooks.bindChatInputCapsule(node, primaryContent)
                    val parent = node.parent as? View ?: node
                    LiquidGlassChatHooks.attachSmoothChatIme(parent, node)
                }
            }
            node is RecyclerView -> {
                if (markOnce(node)) LiquidGlassIosLayoutHelper.attachRubberBand(node)
            }
        }
        if (node is ViewGroup) {
            for (i in 0 until node.childCount) {
                scanTree(node.getChildAt(i), primaryContent)
            }
        }
    }

    private fun findPrimaryList(root: View): View? {
        if (root is RecyclerView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                val found = findPrimaryList(root.getChildAt(i))
                if (found != null) return found
            }
        }
        return null
    }

    private fun findSiblingBehind(v: View): View? {
        val p = v.parent as? ViewGroup ?: return null
        val idx = p.indexOfChild(v)
        for (i in idx - 1 downTo 0) {
            val cand = p.getChildAt(i)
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
