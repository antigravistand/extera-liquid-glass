package com.exteragram.messenger.liquidglass

import android.annotation.SuppressLint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.view.View
import java.util.WeakHashMap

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
        half4 sampleBlur3x3(float2 uv, float stepPx) {
            float2 lim = max(resolution - float2(1.0), float2(1.0));
            if (stepPx < 0.08) return content.eval(clamp(uv, float2(0.0), lim));
            half4 acc = half4(0.0);
            for (int y = -1; y <= 1; y++) {
                float wy = (y == 0) ? 0.5 : 0.25;
                for (int x = -1; x <= 1; x++) {
                    float wx = (x == 0) ? 0.5 : 0.25;
                    acc += content.eval(clamp(uv + float2(float(x), float(y)) * stepPx, float2(0.0), lim)) * half(wx * wy);
                }
            }
            return acc;
        }
        half4 main(float2 fc) {
            float2 pC = (panelRect.xy + panelRect.zw) * 0.5;
            float2 pH = max((panelRect.zw - panelRect.xy) * 0.5, float2(1.0));
            float d = sdRoundBox(fc - pC, pH, panelRadius);
            if (d > 0.5 || intensity <= 0.005) return content.eval(fc);

            float inset = max(0.0, -d);
            float u = clamp(inset / max(14.0, min(pH.x, pH.y) * 0.42), 0.0, 1.0);
            float om = clamp(1.0 - u, 0.0, 1.0);
            float om2 = om * om;
            float om3 = om2 * om;
            float om4 = om2 * om2;
            float h = pow(max(0.0001, 1.0 - om4), 0.25);
            float h3 = max(0.18, h * h * h);
            float slope = clamp(om3 / h3, 0.0, 3.2);
            float2 n = boxNormal(fc - pC, pH, panelRadius);
            float sinI = clamp(slope * 0.32, 0.0, 0.92);
            float2 refrUv = fc - n * ((sinI - sinI / 1.5) * 34.0 * intensity);

            float2 cC = (pillRect.xy + pillRect.zw) * 0.5;
            float2 cH = max((pillRect.zw - pillRect.xy) * 0.5, float2(1.0));
            float dP = sdRoundBox(fc - cC, cH, pillRadius);
            float inP = 1.0 - smoothstep(-1.5, 1.5, dP);
            if (inP > 0.01 && (pillRect.z - pillRect.x) > 4.0) {
                float2 rel = fc - cC;
                float2 pN = boxNormal(rel, cH, pillRadius);
                float pu = clamp(max(0.0, -dP) / max(10.0, cH.y * 0.55), 0.0, 1.0);
                refrUv = mix(refrUv, cC + rel * (1.0 - 0.11 * lensZoom * intensity) - pN * (1.0 - pu) * 10.0 * intensity, inP);
            }

            half4 col = sampleBlur3x3(refrUv, clamp(frost * 2.15, 0.0, 2.2));
            float disp = om * 3.2 * dispersion * intensity;
            if (disp > 0.05) {
                float2 tang = float2(-n.y, n.x);
                float2 lim = max(resolution - float2(1.0), float2(1.0));
                half rC = content.eval(clamp(refrUv + tang * disp, float2(0.0), lim)).r;
                half bC = content.eval(clamp(refrUv - tang * disp, float2(0.0), lim)).b;
                col.rgb = mix(col.rgb, half3(rC, col.g, bC), half(clamp(0.75 * dispersion, 0.0, 0.85)));
            }

            col.rgb = mix(col.rgb, half3(0.031, 0.047, 0.063), half(clamp(tintAlpha * 0.62, 0.0, 0.72)));
            float t1 = (inset - 1.1) / 1.5;
            float rim = exp(-(t1 * t1));
            float topL = clamp(dot(-n, normalize(float2(-0.45, -0.89))) * 0.5 + 0.5, 0.0, 1.0);
            float caust = (rim * (0.35 + 0.65 * topL) + om3 * 0.22 * topL) * specular * intensity;
            col.rgb += half3(caust * 0.82, caust * 0.90, caust);
            if (inP > 0.01 && (pillRect.z - pillRect.x) > 4.0) {
                float t2 = (max(0.0, -dP) - 1.0) / 1.4;
                col.rgb += half3(exp(-(t2 * t2)) * 0.32 * specular * intensity);
            }
            if (touchGlow > 0.01) {
                float dt = length(fc - touchPos);
                col.rgb += half3(exp(-dt * dt / 3800.0) * touchGlow * 0.28);
            }
            float edgeMask = 1.0 - smoothstep(-0.8, 0.5, d);
            return mix(content.eval(fc), col, half(edgeMask));
        }
    """

    @Volatile private var shaderFailed = false
    private val shaders = WeakHashMap<View, Any>()
    private val lastState = WeakHashMap<View, FloatArray>()

    fun isAgslSupported(): Boolean =
        !shaderFailed && !LiquidGlassCrashGuard.isSafeMode() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    @SuppressLint("NewApi")
    fun applyToContentView(
        contentView: View, panelRect: RectF, panelRadiusPx: Float,
        pillRect: RectF = RectF(), pillRadiusPx: Float = 0f,
        touchX: Float = -1000f, touchY: Float = -1000f, touchGlow: Float = 0f, zoneEnabled: Boolean = true
    ) {
        if (!LiquidGlassConfig.enabled || !zoneEnabled || !isAgslSupported() ||
            !contentView.isAttachedToWindow || contentView.width <= 0 || contentView.height <= 0
        ) {
            clear(contentView)
            return
        }
        val inten = ((LiquidGlassConfig.glassIntensity / 100f) * (LiquidGlassConfig.refractionDepth / 100f)).coerceIn(0f, 1.2f)
        val fr = (if (LiquidGlassConfig.tabFrostEnabled) LiquidGlassConfig.tabFrost / 100f else 0f).coerceIn(0f, 1f)
        val disp = (LiquidGlassConfig.dispersionStrength / 100f).coerceIn(0f, 1f)
        val spec = (LiquidGlassConfig.specularIntensity / 100f).coerceIn(0f, 1f)
        val tint = (LiquidGlassConfig.darkTintAlpha / 100f).coerceIn(0f, 1f)
        val zoom = (LiquidGlassConfig.lensZoom / 100f).coerceIn(0f, 1f)
        val tGlow = if (LiquidGlassConfig.touchGlow) touchGlow else 0f

        val sig = floatArrayOf(
            contentView.width.toFloat(), contentView.height.toFloat(),
            panelRect.left, panelRect.top, panelRect.right, panelRect.bottom, panelRadiusPx,
            pillRect.left, pillRect.top, pillRect.right, pillRect.bottom, pillRadiusPx,
            inten, fr, disp, spec, tint, zoom, touchX, touchY, tGlow
        )
        val prev = lastState[contentView]
        if (prev != null && prev.contentEquals(sig)) return

        try {
            val s = (shaders[contentView] as? RuntimeShader) ?: RuntimeShader(AGSL_SOURCE).also { shaders[contentView] = it }
            s.setFloatUniform("resolution", sig[0], sig[1])
            s.setFloatUniform("panelRect", sig[2], sig[3], sig[4], sig[5])
            s.setFloatUniform("panelRadius", sig[6])
            s.setFloatUniform("pillRect", sig[7], sig[8], sig[9], sig[10])
            s.setFloatUniform("pillRadius", sig[11])
            s.setFloatUniform("intensity", inten)
            s.setFloatUniform("frost", fr)
            s.setFloatUniform("dispersion", disp)
            s.setFloatUniform("specular", spec)
            s.setFloatUniform("tintAlpha", tint)
            s.setFloatUniform("lensZoom", zoom)
            s.setFloatUniform("touchPos", touchX, touchY)
            s.setFloatUniform("touchGlow", tGlow)
            contentView.setRenderEffect(RenderEffect.createRuntimeShaderEffect(s, "content"))
            lastState[contentView] = sig
        } catch (t: Throwable) {
            shaderFailed = true
            shaders.clear()
            lastState.clear()
            clear(contentView)
            LiquidGlassCrashGuard.record("Shader", t, fatal = false)
        }
    }

    @SuppressLint("NewApi")
    fun clear(view: View) {
        try {
            if (lastState.remove(view) != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.setRenderEffect(null)
            }
        } catch (_: Throwable) {}
    }
}
