package com.exteragram.messenger.liquidglass

import android.content.Context
import android.content.SharedPreferences

object LiquidGlassIosConfig {
    private const val PREFS = "extera_lg_ios_cfg"
    private var sp: SharedPreferences? = null

    var pageTransitions = true
    var rubberOverscroll = true
    var fullScreenSwipeBack = true
    var squircleIcons = true
    var alertsAndSheets = true
    var smoothKeyboardIme = true
    var globalControlsOverride = true
    var blurHeadersAll = true
    var insetDividers = true
    var transitionSpeed = 100      // 50..150%
    var overscrollStrength = 75    // 0..100%
    var cardCornerDp = 20          // 10..28 dp

    fun init(ctx: Context) {
        if (sp != null) return
        sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    fun isActive(): Boolean = LiquidGlassConfig.enabled && LiquidGlassConfig.iosMode

    fun load() {
        val p = sp ?: return
        pageTransitions = p.getBoolean("pageTransitions", true)
        rubberOverscroll = p.getBoolean("rubberOverscroll", true)
        fullScreenSwipeBack = p.getBoolean("fullScreenSwipeBack", true)
        squircleIcons = p.getBoolean("squircleIcons", true)
        alertsAndSheets = p.getBoolean("alertsAndSheets", true)
        smoothKeyboardIme = p.getBoolean("smoothKeyboardIme", true)
        globalControlsOverride = p.getBoolean("globalControlsOverride", true)
        blurHeadersAll = p.getBoolean("blurHeadersAll", true)
        insetDividers = p.getBoolean("insetDividers", true)
        transitionSpeed = p.getInt("transitionSpeed", 100)
        overscrollStrength = p.getInt("overscrollStrength", 75)
        cardCornerDp = p.getInt("cardCornerDp", 20)
    }

    fun saveAndNotify() {
        val e = sp?.edit()
        if (e != null) {
            e.putBoolean("pageTransitions", pageTransitions)
                .putBoolean("rubberOverscroll", rubberOverscroll)
                .putBoolean("fullScreenSwipeBack", fullScreenSwipeBack)
                .putBoolean("squircleIcons", squircleIcons)
                .putBoolean("alertsAndSheets", alertsAndSheets)
                .putBoolean("smoothKeyboardIme", smoothKeyboardIme)
                .putBoolean("globalControlsOverride", globalControlsOverride)
                .putBoolean("blurHeadersAll", blurHeadersAll)
                .putBoolean("insetDividers", insetDividers)
                .putInt("transitionSpeed", transitionSpeed)
                .putInt("overscrollStrength", overscrollStrength)
                .putInt("cardCornerDp", cardCornerDp).apply()
        }
        LiquidGlassConfig.notifyChanged()
    }
}
