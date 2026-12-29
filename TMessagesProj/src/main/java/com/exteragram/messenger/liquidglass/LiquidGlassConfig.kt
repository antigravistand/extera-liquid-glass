package com.exteragram.messenger.liquidglass

import android.content.Context
import android.content.SharedPreferences
import java.util.concurrent.CopyOnWriteArrayList

object LiquidGlassConfig {
    private const val PREFS = "extera_liquid_glass_cfg"
    private var sp: SharedPreferences? = null
    private val listeners = CopyOnWriteArrayList<() -> Unit>()

    const val BG_AMBIENT_LIGHT = 0
    const val BG_AURORA = 1
    const val BG_SOFT_ORBS = 2
    const val BG_DEEP_GRADIENT = 3
    const val BG_PURE_MATTE = 4

    // Master & Optical
    var enabled = true
    var glassIntensity = 78        // 0..100
    var tabFrostEnabled = true
    var tabFrost = 52              // 0..100
    var refractionDepth = 75       // 0..100
    var dispersionStrength = 65    // 0..100
    var specularIntensity = 80     // 0..100
    var darkTintAlpha = 42         // 0..100
    var lensZoom = 85              // 0..100

    // Per-Zone Switches
    var zoneTabs = true
    var zoneActionBar = true
    var zoneSearch = true
    var zoneButtons = true
    var zoneChatInput = true
    var zoneChatBubbles = true
    var zoneContextMenus = true
    var zoneControls = true
    var zoneSheets = true

    // Physics & Actions
    var pressScale = 109           // 100..114 (1.09x)
    var circlePressScale = 113     // 100..118 (1.13x)
    var dragPull = 75              // 0..100
    var swipeStretch = 80          // 0..100
    var springStiffness = 70       // 20..100
    var springDamping = 62         // 20..100
    var touchGlow = true
    var hapticTap = true
    var hapticHold = true
    var hapticSwipe = true
    var hapticSwitch = true

    // iOS Mode
    var iosMode = true
    var iosFloatingTabBar = true
    var iosLargeTitles = true
    var iosGroupedSettings = true
    var iosChatInput = true
    var iosBubbleTails = true
    var iosBlurContextMenu = true
    var iosSwipeBack = true

    // Appearance & Backgrounds
    var backgroundMode = BG_AMBIENT_LIGHT
    var controlAccentColor = 0xFF34C759.toInt() // iOS green default

    fun init(ctx: Context) {
        if (sp != null) return
        sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
    }

    fun addListener(l: () -> Unit) { listeners.addIfAbsent(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    fun notifyChanged() { save(); listeners.forEach { it.invoke() } }

    fun load() {
        val p = sp ?: return
        enabled = p.getBoolean("enabled", true)
        glassIntensity = p.getInt("glassIntensity", 78)
        tabFrostEnabled = p.getBoolean("tabFrostEnabled", true)
        tabFrost = p.getInt("tabFrost", 52)
        refractionDepth = p.getInt("refractionDepth", 75)
        dispersionStrength = p.getInt("dispersionStrength", 65)
        specularIntensity = p.getInt("specularIntensity", 80)
        darkTintAlpha = p.getInt("darkTintAlpha", 42)
        lensZoom = p.getInt("lensZoom", 85)
        zoneTabs = p.getBoolean("zoneTabs", true)
        zoneActionBar = p.getBoolean("zoneActionBar", true)
        zoneSearch = p.getBoolean("zoneSearch", true)
        zoneButtons = p.getBoolean("zoneButtons", true)
        zoneChatInput = p.getBoolean("zoneChatInput", true)
        zoneChatBubbles = p.getBoolean("zoneChatBubbles", true)
        zoneContextMenus = p.getBoolean("zoneContextMenus", true)
        zoneControls = p.getBoolean("zoneControls", true)
        zoneSheets = p.getBoolean("zoneSheets", true)
        pressScale = p.getInt("pressScale", 109)
        circlePressScale = p.getInt("circlePressScale", 113)
        dragPull = p.getInt("dragPull", 75)
        swipeStretch = p.getInt("swipeStretch", 80)
        springStiffness = p.getInt("springStiffness", 70)
        springDamping = p.getInt("springDamping", 62)
        touchGlow = p.getBoolean("touchGlow", true)
        hapticTap = p.getBoolean("hapticTap", true)
        hapticHold = p.getBoolean("hapticHold", true)
        hapticSwipe = p.getBoolean("hapticSwipe", true)
        hapticSwitch = p.getBoolean("hapticSwitch", true)
        iosMode = p.getBoolean("iosMode", true)
        iosFloatingTabBar = p.getBoolean("iosFloatingTabBar", true)
        iosLargeTitles = p.getBoolean("iosLargeTitles", true)
        iosGroupedSettings = p.getBoolean("iosGroupedSettings", true)
        iosChatInput = p.getBoolean("iosChatInput", true)
        iosBubbleTails = p.getBoolean("iosBubbleTails", true)
        iosBlurContextMenu = p.getBoolean("iosBlurContextMenu", true)
        iosSwipeBack = p.getBoolean("iosSwipeBack", true)
        backgroundMode = p.getInt("backgroundMode", BG_AMBIENT_LIGHT)
        controlAccentColor = p.getInt("controlAccentColor", 0xFF34C759.toInt())
    }

    fun save() {
        val e = sp?.edit() ?: return
        e.putBoolean("enabled", enabled).putInt("glassIntensity", glassIntensity)
            .putBoolean("tabFrostEnabled", tabFrostEnabled).putInt("tabFrost", tabFrost)
            .putInt("refractionDepth", refractionDepth).putInt("dispersionStrength", dispersionStrength)
            .putInt("specularIntensity", specularIntensity).putInt("darkTintAlpha", darkTintAlpha)
            .putInt("lensZoom", lensZoom).putBoolean("zoneTabs", zoneTabs)
            .putBoolean("zoneActionBar", zoneActionBar).putBoolean("zoneSearch", zoneSearch)
            .putBoolean("zoneButtons", zoneButtons).putBoolean("zoneChatInput", zoneChatInput)
            .putBoolean("zoneChatBubbles", zoneChatBubbles).putBoolean("zoneContextMenus", zoneContextMenus)
            .putBoolean("zoneControls", zoneControls).putBoolean("zoneSheets", zoneSheets)
            .putInt("pressScale", pressScale).putInt("circlePressScale", circlePressScale)
            .putInt("dragPull", dragPull).putInt("swipeStretch", swipeStretch)
            .putInt("springStiffness", springStiffness).putInt("springDamping", springDamping)
            .putBoolean("touchGlow", touchGlow).putBoolean("hapticTap", hapticTap)
            .putBoolean("hapticHold", hapticHold).putBoolean("hapticSwipe", hapticSwipe)
            .putBoolean("hapticSwitch", hapticSwitch).putBoolean("iosMode", iosMode)
            .putBoolean("iosFloatingTabBar", iosFloatingTabBar).putBoolean("iosLargeTitles", iosLargeTitles)
            .putBoolean("iosGroupedSettings", iosGroupedSettings).putBoolean("iosChatInput", iosChatInput)
            .putBoolean("iosBubbleTails", iosBubbleTails).putBoolean("iosBlurContextMenu", iosBlurContextMenu)
            .putBoolean("iosSwipeBack", iosSwipeBack).putInt("backgroundMode", backgroundMode)
            .putInt("controlAccentColor", controlAccentColor).apply()
    }
}
