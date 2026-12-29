package com.exteragram.messenger.liquidglass

import android.content.Context
import android.view.View
import org.telegram.messenger.R
import org.telegram.ui.ActionBar.ActionBar
import org.telegram.ui.ActionBar.BaseFragment

class LiquidGlassPreferencesActivity : BaseFragment() {
    override fun createView(context: Context): View {
        LiquidGlassConfig.init(context)
        LiquidGlassIosConfig.init(context)
        actionBar.setBackButtonImage(R.drawable.ic_ab_back)
        actionBar.setAllowOverlayTitle(true)
        actionBar.setTitle("Настройки Liquid Glass")
        actionBar.setBackgroundColor(0xFF04060A.toInt())
        actionBar.setTitleColor(0xFFFFFFFF.toInt())
        actionBar.setItemsColor(0xFFFFFFFF.toInt(), false)
        actionBar.setActionBarMenuOnItemClick(object : ActionBar.ActionBarMenuOnItemClick() {
            override fun onItemClick(id: Int) {
                if (id == -1) finishFragment()
            }
        })
        fragmentView = LiquidGlassSettingsView(context)
        return fragmentView
    }
}
