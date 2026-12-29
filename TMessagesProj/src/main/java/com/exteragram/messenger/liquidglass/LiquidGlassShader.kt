package com.exteragram.messenger.liquidglass

import android.annotation.SuppressLint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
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
            float2 g = float2(dx, dy);
            return g / max(1e-4, length(g));
        }
        float snellDefl(float sinI, float cosI, float n2, float thick) {
            float sinT = sinI / n2;
            float cosT = sqrt(max(0.01, 1.0 - sinT * sinT));
            return ((sinI * cosT - cosI * sinT) / max(0.28, cosT)) * thick;
        }
        half4 sampleFrosted(float2 uv, float radiusPx, float2 fc) {
            float2 lim = max(resolution - float2(1.0), float2(1.0));
            if (radiusPx < 0.25) return content.eval(clamp(uv, float2(0.0), lim));
            float ign = fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715))));
            float a0 = ign * 6.2831853;
            float2 dir = float2(cos(a0), sin(a0));
            half4 acc = content.eval(clamp(uv, float2(0.0), lim)) * half(1.25);
            float wSum = 1.25;
            for (int i = 0; i < 16; i++) {
                float fi = (float(i) + 0.5) / 16.0;
                float r = sqrt(fi) * radiusPx;
                float w = exp(-fi * 1.55);
                acc += content.eval(clamp(uv + dir * r, float2(0.0), lim)) * half(w);
                wSum += w;
                float nx = dir.x * -0.7373688 - dir.y * 0.6754903;
                float ny = dir.x * 0.6754903 + dir.y * -0.7373688;
                dir = float2(nx, ny);
            }
            return acc / half(max(0.001, wSum));
        }
        half4 main(float2 fc) {
            float2 pC = (panelRect.xy + panelRect.zw) * 0.5;
            float2 pH = max((panelRect.zw - panelRect.xy) * 0.5, float2(1.0));
            float d = sdRoundBox(fc - pC, pH, clamp(panelRadius, 0.0, min(pH.x, pH.y)));
            if (d > 0.6 || intensity <= 0.005) return content.eval(fc);

            float2 lim = max(resolution - float2(1.0), float2(1.0));
            float inset = max(0.0, -d);
            float bezel = clamp(min(pH.x, pH.y) * 0.62, 18.0, 54.0);
            float u = clamp(inset / bezel, 0.0, 1.0);
            float om = 1.0 - u;
            float om2 = om * om;
            float om3 = om2 * om;
            float om4 = om2 * om2;
            float h = pow(max(0.0001, 1.0 - om4), 0.25);
            float slope = clamp(om3 / max(0.16, h * h * h), 0.0, 3.6);
            float2 n = boxNormal(fc - pC, pH, clamp(panelRadius, 0.0, min(pH.x, pH.y)));
            float sinI = clamp(slope * 0.46, 0.0, 0.94);
            float cosI = sqrt(max(0.01, 1.0 - sinI * sinI));
            float thick = 36.0 * intensity;
            float deflG = snellDefl(sinI, cosI, 1.52, thick);
            float2 refrUv = fc - n * deflG;
            float edgeDisp = om;

            float2 cC = (pillRect.xy + pillRect.zw) * 0.5;
            float2 cH = max((pillRect.zw - pillRect.xy) * 0.5, float2(1.0));
            float pr = min(pillRadius, min(cH.x, cH.y));
            float dP = sdRoundBox(fc - cC, cH, pr);
            float inP = ((pillRect.z - pillRect.x) > 4.0) ? (1.0 - smoothstep(-1.5, 1.5, dP)) : 0.0;
            if (inP > 0.01) {
                float2 rel = fc - cC;
                float2 pN = boxNormal(rel, cH, pr);
                float pInset = max(0.0, -dP);
                float pu = clamp(pInset / max(12.0, cH.y * 0.65), 0.0, 1.0);
                float pom = 1.0 - pu;
                float pSin = clamp(pom * pom * 0.92, 0.0, 0.94);
                float pCos = sqrt(max(0.01, 1.0 - pSin * pSin));
                float pDefl = snellDefl(pSin, pCos, 1.55, 28.0 * intensity);
                float z = clamp(0.14 * lensZoom * intensity, 0.0, 0.28);
                float2 pUv = cC + rel * (1.0 - z) - pN * pDefl;
                refrUv = mix(refrUv, pUv, inP);
                edgeDisp = max(edgeDisp, pom * inP);
            }

            float frostPx = clamp(frost * 26.0, 0.0, 26.0);
            if (inP > 0.25) frostPx *= mix(1.0, 0.58, inP);
            half4 col = sampleFrosted(refrUv, frostPx, fc);

            float dispAmt = edgeDisp * dispersion * intensity;
            if (dispAmt > 0.03) {
                float dR = snellDefl(sinI, cosI, 1.48 - 0.14 * dispersion, thick);
                float dB = snellDefl(sinI, cosI, 1.56 + 0.18 * dispersion, thick);
                half rC = content.eval(clamp(refrUv - n * (dR - deflG) * (1.0 + dispersion), float2(0.0), lim)).r;
                half bC = content.eval(clamp(refrUv - n * (dB - deflG) * (1.0 + dispersion), float2(0.0), lim)).b;
                col.rgb = mix(col.rgb, half3(rC, col.g, bC), half(clamp(0.75 * dispAmt, 0.0, 0.82)));
            }

            half luma = dot(col.rgb, half3(0.2126, 0.7152, 0.0722));
            col.rgb = mix(half3(luma), col.rgb, half(1.22));
            col.rgb = mix(col.rgb, half3(0.09, 0.09, 0.105), half(clamp(tintAlpha * 0.52, 0.0, 0.62)));

            float r1 = (inset - 1.2) / 1.5;
            float rim = exp(-(r1 * r1));
            float lTop = clamp(dot(-n, normalize(float2(-0.55, -0.83))) * 0.5 + 0.5, 0.0, 1.0);
            float lBot = clamp(dot(-n, normalize(float2(0.55, 0.83))) * 0.5 + 0.5, 0.0, 1.0);
            float caust = (rim * (0.18 + 0.72 * lTop * lTop + 0.36 * lBot * lBot) + om3 * 0.14 * lTop) * specular * intensity;
            col.rgb += half3(caust * 0.94, caust * 0.96, caust);
            if (inP > 0.01) {
                float r2 = (max(0.0, -dP) - 1.1) / 1.4;
                float pRim = exp(-(r2 * r2)) * 0.38 * specular * intensity;
                col.rgb += half3(pRim * 0.95, pRim * 0.97, pRim);
            }
            if (touchGlow > 0.01) {
                float dt = length(fc - touchPos);
                col.rgb += half3(exp(-dt * dt / 4600.0) * touchGlow * 0.24);
            }
            return mix(content.eval(fc), col, half(1.0 - smoothstep(-0.8, 0.6, d)));
        }
    """

    @Volatile private var shaderFailed = false
    private val shaders = WeakHashMap<View, Any>()
    private val lastState = WeakHashMap<View, FloatArray>()
    private val blurState = WeakHashMap<View, Float>()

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
            clear(contentView); return
        }
        val inten = ((LiquidGlassConfig.glassIntensity / 100f) * (LiquidGlassConfig.refractionDepth / 100f)).coerceIn(0f, 1.35f)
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
            shaders.clear(); lastState.clear(); clear(contentView)
            LiquidGlassCrashGuard.record("Shader", t, fatal = false)
        }
    }

    @SuppressLint("NewApi")
    fun applyBackdropBlur(view: View?, radiusPx: Float) {
        if (view == null || LiquidGlassCrashGuard.isSafeMode() || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val r = radiusPx.coerceIn(0f, 64f)
        if (r < 1f) { clearBackdropBlur(view); return }
        if (blurState[view] == r) return
        try {
            view.setRenderEffect(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP))
            blurState[view] = r
        } catch (t: Throwable) {
            LiquidGlassCrashGuard.record("BackdropBlur", t, fatal = false)
        }
    }

    @SuppressLint("NewApi")
    fun clearBackdropBlur(view: View?) {
        if (view == null) return
        try {
            if (blurState.remove(view) != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                view.setRenderEffect(null)
            }
        } catch (_: Throwable) {}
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
