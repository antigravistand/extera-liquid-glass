package com.exteragram.messenger.liquidglass

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class GlassPreset(
    val id: String, val name: String, val builtIn: Boolean,
    val enabled: Boolean, val intensity: Int, val frostEnabled: Boolean, val frost: Int,
    val refraction: Int, val dispersion: Int, val specular: Int, val tintAlpha: Int,
    val bgMode: Int, val accent: Int, val iosMode: Boolean
)

object LiquidGlassPresets {
    private const val PREFS = "extera_lg_presets"
    private const val KEY = "custom_presets_json"

    val builtInPresets = listOf(
        GlassPreset("bi_ios26", "iOS 26 Liquid", true, true, 82, true, 48, 80, 70, 85, 38, 0, 0xFF34C759.toInt(), true),
        GlassPreset("bi_crystal", "AMOLED Crystal", true, true, 92, true, 24, 92, 85, 92, 28, 1, 0xFF0A84FF.toInt(), true),
        GlassPreset("bi_frost", "Soft Frost", true, true, 60, true, 82, 55, 40, 62, 58, 2, 0xFFBF5AF2.toInt(), true),
        GlassPreset("bi_flat", "Flat Pure AMOLED", true, false, 0, false, 0, 0, 0, 0, 0, 4, 0xFF0A84FF.toInt(), false)
    )

    fun all(ctx: Context): List<GlassPreset> = builtInPresets + loadCustom(ctx)

    fun loadCustom(ctx: Context): List<GlassPreset> {
        val raw = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "[]") ?: "[]"
        val arr = JSONArray(raw); val out = ArrayList<GlassPreset>(arr.length())
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(GlassPreset(
                o.getString("id"), o.getString("name"), false,
                o.optBoolean("enabled", true), o.optInt("intensity", 78),
                o.optBoolean("frostEnabled", true), o.optInt("frost", 52),
                o.optInt("refraction", 75), o.optInt("dispersion", 65),
                o.optInt("specular", 80), o.optInt("tintAlpha", 42),
                o.optInt("bgMode", 0), o.optInt("accent", 0xFF34C759.toInt()), o.optBoolean("iosMode", true)
            ))
        }
        return out
    }

    fun saveCurrentAs(ctx: Context, name: String): GlassPreset {
        val c = LiquidGlassConfig
        val p = GlassPreset("usr_${System.currentTimeMillis()}", name.trim().ifEmpty { "My Glass" }, false,
            c.enabled, c.glassIntensity, c.tabFrostEnabled, c.tabFrost,
            c.refractionDepth, c.dispersionStrength, c.specularIntensity, c.darkTintAlpha,
            c.backgroundMode, c.controlAccentColor, c.iosMode)
        persist(ctx, loadCustom(ctx) + p); return p
    }

    fun deleteByIds(ctx: Context, ids: Set<String>) = persist(ctx, loadCustom(ctx).filterNot { it.id in ids })

    fun apply(p: GlassPreset) {
        LiquidGlassConfig.apply {
            enabled = p.enabled; glassIntensity = p.intensity; tabFrostEnabled = p.frostEnabled; tabFrost = p.frost
            refractionDepth = p.refraction; dispersionStrength = p.dispersion; specularIntensity = p.specular
            darkTintAlpha = p.tintAlpha; backgroundMode = p.bgMode; controlAccentColor = p.accent; iosMode = p.iosMode
            notifyChanged()
        }
    }

    private fun persist(ctx: Context, list: List<GlassPreset>) {
        val arr = JSONArray()
        list.forEach { p ->
            arr.put(JSONObject().put("id", p.id).put("name", p.name).put("enabled", p.enabled)
                .put("intensity", p.intensity).put("frostEnabled", p.frostEnabled).put("frost", p.frost)
                .put("refraction", p.refraction).put("dispersion", p.dispersion).put("specular", p.specular)
                .put("tintAlpha", p.tintAlpha).put("bgMode", p.bgMode).put("accent", p.accent).put("iosMode", p.iosMode))
        }
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}
