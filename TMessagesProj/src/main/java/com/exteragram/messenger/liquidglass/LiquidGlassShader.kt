package com.exteragram.messenger.liquidglass

import android.annotation.SuppressLint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View

object LiquidGlassShader {
    private const val AGSL_SOURCE = """
        uniform shader content;
        uniform float2 resolution;
        uniform float4 panelRect;
        uniform float panelRadius;
        uniform float4 pillRect;
        uniform float pillRadius;
        uniform float intensity;
        uniform float frost;
        uniform float dispersion;
        uniform float specular;
        uniform float tintAlpha;
        uniform float lensZoom;
        uniform float2 touchPos;
        uniform float touchGlow;

        float sdRoundBox(float2 p, float2 b, float r) {
            float2 q = abs(p) - b + float2(r);
            return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
        }
        float2 boxNormal(float2 p, float2 b, float r) {
            float dx = sdRoundBox(p + float2(1.0, 0.0), b, r) - sdRoundBox(p - float2(1.0, 0.0), b, r);
            float dy = sdRoundBox(p + float2(0.0, 1.0), b, r) - sdRoundBox(p - float2(0.0, 1.0), b, r);
            return normalize(float2(dx, dy) + float2(1e-5));
        }
        half4 sampleBlur5x5(float2 uv, float stepPx) {
            float2 lim = resolution - float2(1.0);
            if (stepPx < 0.08) return content.eval(clamp(uv, float2(0.0), lim));
            half4 acc = half4(0.0); float wSum = 0.0;
            for (int y = -2; y <= 2; y++) {
                float wy = (y == 0) ? 0.375 : (abs(y) == 1 ? 0.25 : 0.0625);
                for (int x = -2; x <= 2; x++) {
                    float w = ((x == 0) ? 0.375 : (abs(x) == 1 ? 0.25 : 0.0625)) * wy;
                    acc += content.eval(clamp(uv + float2(float(x), float(y)) * stepPx, float2(0.0), lim)) * half(w);
                    wSum += w;
                }
            }
            return acc / half(wSum);
        }
        half4 main(float2 fc) {
            float2 pC = (panelRect.xy + panelRect.zw) * 0.5;
            float2 pH = max((panelRect.zw - panelRect.xy) * 0.5, float2(1.0));
            float d = sdRoundBox(fc - pC, pH, panelRadius);
            if (d > 0.5 || intensity <= 0.005) return content.eval(fc);

            float inset = max(0.0, -d);
            float u = clamp(inset / max(14.0, min(pH.x, pH.y) * 0.42), 0.0, 1.0);
            float h = pow(max(0.0, 1.0 - pow(1.0 - u, 4.0)), 0.25);
            float slope = clamp(pow(1.0 - u, 3.0) / max(0.18, pow(max(0.001, h), 3.0)), 0.0, 3.2);
            float2 n = boxNormal(fc - pC, pH, panelRadius);
            float sinI = clamp(slope * 0.32, 0.0, 0.92);
            float2 refrUv = fc - n * ((sinI - sinI / 1.5) * 34.0 * intensity);

            float2 cC = (pillRect.xy + pillRect.zw) * 0.5;
            float2 cH = max((pillRect.zw - pillRect.xy) * 0.5, float2(1.0));
            float dP = sdRoundBox(fc - cC, cH, pillRadius);
            float inP = smoothstep(1.5, -1.5, dP);
            if (inP > 0.01 && (pillRect.z - pillRect.x) > 4.0) {
                float2 rel = fc - cC; float2 pN = boxNormal(rel, cH, pillRadius);
                float pu = clamp(max(0.0, -dP) / max(10.0, cH.y * 0.55), 0.0, 1.0);
                refrUv = mix(refrUv, cC + rel * (1.0 - 0.11 * lensZoom * intensity) - pN * (1.0 - pu) * 10.0 * intensity, inP);
            }

            half4 col = sampleBlur5x5(refrUv, clamp(frost * 2.15, 0.0, 2.2));
            float disp = (1.0 - u) * 3.2 * dispersion * intensity;
            if (disp > 0.05) {
                float2 tang = float2(-n.y, n.x); float2 lim = resolution - float2(1.0);
                half rC = content.eval(clamp(refrUv + tang * disp, float2(0.0), lim)).r;
                half bC = content.eval(clamp(refrUv - tang * disp, float2(0.0), lim)).b;
                col.rgb = mix(col.rgb, half3(rC, col.g, bC), half(clamp(0.75 * dispersion, 0.0, 0.85)));
            }

            col.rgb = mix(col.rgb, half3(0.031, 0.047, 0.063), half(clamp(tintAlpha * 0.62, 0.0, 0.72)));
            float rim = exp(-pow((inset - 1.1) / 1.5, 2.0));
            float topL = clamp(dot(-n, normalize(float2(-0.45, -0.89))) * 0.5 + 0.5, 0.0, 1.0);
            float caust = (rim * (0.35 + 0.65 * topL) + pow(1.0 - u, 3.0) * 0.22 * topL) * specular * intensity;
            col.rgb += half3(caust * 0.82, caust * 0.90, caust);
            if (inP > 0.01 && (pillRect.z - pillRect.x) > 4.0) col.rgb += half3(exp(-pow((max(0.0, -dP) - 1.0) / 1.4, 2.0)) * 0.32 * specular * intensity);
            if (touchGlow > 0.01) { float dt = length(fc - touchPos); col.rgb += half3(exp(-dt * dt / 3800.0) * touchGlow * 0.28); }
            return mix(content.eval(fc), col, half(smoothstep(0.5, -0.8, d)));
        }
    """
    private var cached: Any? = null
    fun isAgslSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @SuppressLint("NewApi")
    fun applyToContentView(
        contentView: View, panelRect: RectF, panelRadiusPx: Float,
        pillRect: RectF = RectF(), pillRadiusPx: Float = 0f,
        touchX: Float = -1000f, touchY: Float = -1000f, touchGlow: Float = 0f, zoneEnabled: Boolean = true
    ) {
        if (!LiquidGlassConfig.enabled || !zoneEnabled || !isAgslSupported() || contentView.width <= 0 || contentView.height <= 0) {
            clear(contentView); return
        }
        val s = (cached as? RuntimeShader) ?: RuntimeShader(AGSL_SOURCE).also { cached = it }
        val inten = (LiquidGlassConfig.glassIntensity / 100f) * (LiquidGlassConfig.refractionDepth / 100f)
        val fr = if (LiquidGlassConfig.tabFrostEnabled) LiquidGlassConfig.tabFrost / 100f else 0f
        s.setFloatUniform("resolution", contentView.width.toFloat(), contentView.height.toFloat())
        s.setFloatUniform("panelRect", panelRect.left, panelRect.top, panelRect.right, panelRect.bottom)
        s.setFloatUniform("panelRadius", panelRadiusPx)
        s.setFloatUniform("pillRect", pillRect.left, pillRect.top, pillRect.right, pillRect.bottom)
        s.setFloatUniform("pillRadius", pillRadiusPx)
        s.setFloatUniform("intensity", inten.coerceIn(0f, 1.2f))
        s.setFloatUniform("frost", fr.coerceIn(0f, 1f))
        s.setFloatUniform("dispersion", (LiquidGlassConfig.dispersionStrength / 100f).coerceIn(0f, 1f))
        s.setFloatUniform("specular", (LiquidGlassConfig.specularIntensity / 100f).coerceIn(0f, 1f))
        s.setFloatUniform("tintAlpha", (LiquidGlassConfig.darkTintAlpha / 100f).coerceIn(0f, 1f))
        s.setFloatUniform("lensZoom", (LiquidGlassConfig.lensZoom / 100f).coerceIn(0f, 1f))
        s.setFloatUniform("touchPos", touchX, touchY)
        s.setFloatUniform("touchGlow", if (LiquidGlassConfig.touchGlow) touchGlow else 0f)
        contentView.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s, "content"))
    }

    @SuppressLint("NewApi")
    fun clear(view: View) { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) view.setRenderEffect(null) }
}
