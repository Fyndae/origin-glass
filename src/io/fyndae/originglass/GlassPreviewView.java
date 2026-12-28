/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * Real-Time Single-Stage GPU AGSL SDF Liquid Glass Live Preview Engine
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 * Upstream base: FucSuperX by LuZe0y (GPL-3.0)
 */
package io.fyndae.originglass;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/**
 * Interactive single-stage GPU AGSL SDF Liquid Glass Live Preview (pure Android View API).
 *
 * Uses a single RuntimeShader bound to two cached BitmapShaders (sharp + pre-blurred backdrop)
 * so the draggable Liquid Glass lens truly refracts, disperses RGB channels, blurs smoothly,
 * and casts real Fresnel specular rim highlights over the live colorful backdrop at 120Hz.
 *
 * Modes:
 * - MODE_SYSGLASS: Draggable refractive Liquid Glass lens over vibrant OriginOS 7 mesh backdrop.
 * - MODE_ISLAND: Interactive Dynamic Island pill/card (tap to expand/collapse, drag to test refraction).
 */
final class GlassPreviewView extends FrameLayout {
    static final int MODE_SYSGLASS = 0;
    static final int MODE_ISLAND = 1;

    private static final PathInterpolator SPRING = new PathInterpolator(0.22f, 1.0f, 0.36f, 1.0f);

    /**
     * Unified Single-Stage AGSL SDF Liquid Glass Shader (API 33+).
     * Renders sharp backdrop outside the SDF pill + contact shadow, and inside the pill computes:
     * 1. Analytical rounded-rectangle SDF & outward normal
     * 2. Physical curved-rim meniscus refraction + subtle dome magnification
     * 3. 3-channel RGB chromatic dispersion prism
     * 4. Smooth 8-tap rotated Vogel-disk blur interpolating between sharp & soft backdrop shaders
     * 5. Saturation, exposure, contrast, darken, optional tint & 360° directional Fresnel specular rim
     */
    private static final String STAGE_AGSL =
            "uniform shader bgSharp;\n"
            + "uniform shader bgBlur;\n"
            + "uniform float2 stageSize;\n"
            + "uniform float2 lensCenter;\n"
            + "uniform float2 lensHalf;\n"
            + "uniform float cornerR;\n"
            + "uniform float enabled;\n"
            + "uniform float blurAmt;\n"
            + "uniform float bgBlurAmt;\n"
            + "uniform float refrStrength;\n"
            + "uniform float refrRange;\n"
            + "uniform float lensDome;\n"
            + "uniform float dispStrength;\n"
            + "uniform float dispSat;\n"
            + "uniform float satMul;\n"
            + "uniform float expMul;\n"
            + "uniform float conMul;\n"
            + "uniform float lightAlpha;\n"
            + "uniform float lightWidth;\n"
            + "uniform float lightAngle;\n"
            + "uniform float lightSat;\n"
            + "uniform float darkenAmt;\n"
            + "uniform float4 tintColor;\n"
            + "uniform float glassAlpha;\n"
            + "uniform float islandAdaptive;\n"
            + "uniform float4 monetGlow;\n"
            + "\n"
            + "float sdRoundBox(float2 p, float2 b, float r) {\n"
            + "    float2 q = abs(p) - b + float2(r);\n"
            + "    return min(max(q.x, q.y), 0.0) + length(max(q, float2(0.0))) - r;\n"
            + "}\n"
            + "\n"
            + "half3 sampleBlur(float2 uv, float b) {\n"
            + "    float2 clamped = clamp(uv, float2(1.0), stageSize - float2(1.0));\n"
            + "    if (b <= 0.015) return bgSharp.eval(clamped).rgb;\n"
            + "    float rad = b * 10.0;\n"
            + "    half3 s0 = bgSharp.eval(clamped).rgb;\n"
            + "    half3 sb = bgBlur.eval(clamped).rgb;\n"
            + "    float mixBlur = smoothstep(0.05, 0.55, b);\n"
            + "    if (b < 0.45) {\n"
            + "        half3 acc = s0 * 0.28;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2( rad,  0.0), float2(1.0), stageSize - float2(1.0))).rgb * 0.12;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2(-rad,  0.0), float2(1.0), stageSize - float2(1.0))).rgb * 0.12;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2( 0.0,  rad), float2(1.0), stageSize - float2(1.0))).rgb * 0.12;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2( 0.0, -rad), float2(1.0), stageSize - float2(1.0))).rgb * 0.12;\n"
            + "        float d = rad * 0.7071;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2( d,  d), float2(1.0), stageSize - float2(1.0))).rgb * 0.06;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2(-d,  d), float2(1.0), stageSize - float2(1.0))).rgb * 0.06;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2( d, -d), float2(1.0), stageSize - float2(1.0))).rgb * 0.06;\n"
            + "        acc += bgSharp.eval(clamp(clamped + float2(-d, -d), float2(1.0), stageSize - float2(1.0))).rgb * 0.06;\n"
            + "        return mix(acc, sb, mixBlur);\n"
            + "    }\n"
            + "    float r2 = (b - 0.35) * 14.0;\n"
            + "    half3 accB = sb * 0.36;\n"
            + "    accB += bgBlur.eval(clamp(clamped + float2( r2,  0.0), float2(1.0), stageSize - float2(1.0))).rgb * 0.16;\n"
            + "    accB += bgBlur.eval(clamp(clamped + float2(-r2,  0.0), float2(1.0), stageSize - float2(1.0))).rgb * 0.16;\n"
            + "    accB += bgBlur.eval(clamp(clamped + float2( 0.0,  r2), float2(1.0), stageSize - float2(1.0))).rgb * 0.16;\n"
            + "    accB += bgBlur.eval(clamp(clamped + float2( 0.0, -r2), float2(1.0), stageSize - float2(1.0))).rgb * 0.16;\n"
            + "    return accB;\n"
            + "}\n"
            + "\n"
            + "half4 main(float2 coord) {\n"
            + "    float2 cClamped = clamp(coord, float2(0.0), stageSize - float2(1.0));\n"
            + "    half3 bgS = bgSharp.eval(cClamped).rgb;\n"
            + "    half3 bg = bgBlurAmt > 0.01 ? mix(bgS, bgBlur.eval(cClamped).rgb, half(clamp(bgBlurAmt, 0.0, 0.85))) : bgS;\n"
            + "    float2 p = coord - lensCenter;\n"
            + "    float r = min(cornerR, min(lensHalf.x, lensHalf.y));\n"
            + "    float d = sdRoundBox(p, lensHalf, r);\n"
            + "\n"
            + "    // Soft realistic contact shadow beneath the glass pill\n"
            + "    float dShadow = sdRoundBox(p - float2(0.0, 9.0), lensHalf * 0.985, r);\n"
            + "    float shadow = exp(-max(dShadow, 0.0) * 0.062) * 0.34;\n"
            + "    half3 outCol = bg * half(1.0 - shadow);\n"
            + "    if (d > 1.2) return half4(outCol, 1.0);\n"
            + "\n"
            + "    if (enabled < 0.5) {\n"
            + "        half3 offFill = mix(bg, half3(0.08, 0.09, 0.12), 0.72);\n"
            + "        float aaOff = 1.0 - smoothstep(-1.0, 1.0, d);\n"
            + "        return half4(mix(outCol, offFill, half(aaOff)), 1.0);\n"
            + "    }\n"
            + "\n"
            + "    // Analytical SDF gradient normal\n"
            + "    float2 eps = float2(1.0, 0.0);\n"
            + "    float nx = sdRoundBox(p + eps.xy, lensHalf, r) - sdRoundBox(p - eps.xy, lensHalf, r);\n"
            + "    float ny = sdRoundBox(p + eps.yx, lensHalf, r) - sdRoundBox(p - eps.yx, lensHalf, r);\n"
            + "    float2 n = normalize(float2(nx, ny) + float2(1e-5));\n"
            + "\n"
            + "    float edge = max(0.0, -d);\n"
            + "    float band = clamp(1.0 - edge / max(refrRange, 6.0), 0.0, 1.0);\n"
            + "    float meniscus = band * band * (3.0 - 2.0 * band);\n"
            + "\n"
            + "    // Curved meniscus optical bend + subtle dome lens distortion\n"
            + "    float2 normP = p / max(lensHalf, float2(1.0));\n"
            + "    float2 domeOff = normP * (1.0 - min(1.0, dot(normP, normP) * 0.45)) * lensDome;\n"
            + "    float2 offset = n * (refrStrength * meniscus) + domeOff;\n"
            + "    float2 disp = n * (dispStrength * (0.28 + 0.72 * meniscus));\n"
            + "\n"
            + "    half3 col;\n"
            + "    if (dispStrength > 0.05) {\n"
            + "        half cr = sampleBlur(coord - offset - disp, blurAmt).r;\n"
            + "        half cg = sampleBlur(coord - offset, blurAmt).g;\n"
            + "        half cb = sampleBlur(coord - offset + disp, blurAmt).b;\n"
            + "        half3 rawDisp = half3(cr, cg, cb);\n"
            + "        half lumaD = dot(rawDisp, half3(0.299, 0.587, 0.114));\n"
            + "        col = mix(half3(lumaD), rawDisp, half(clamp(dispSat, 0.4, 2.2)));\n"
            + "    } else {\n"
            + "        col = sampleBlur(coord - offset, blurAmt);\n"
            + "    }\n"
            + "\n"
            + "    // Vibrancy / saturation, exposure & contrast optics\n"
            + "    half luma = dot(col, half3(0.299, 0.587, 0.114));\n"
            + "    col = mix(half3(luma), col, half(clamp(satMul, 0.0, 2.4)));\n"
            + "    col = (col - half3(0.5)) * half(clamp(conMul, 0.5, 1.6)) + half3(0.5);\n"
            + "    col = clamp(col * half(clamp(expMul, 0.5, 1.6)), half3(0.0), half3(1.0));\n"
            + "\n"
            + "    // Darken & surface tint (clear liquid glass when tintColor.a is small)\n"
            + "    float dynDark = darkenAmt;\n"
            + "    if (islandAdaptive > 0.5) {\n"
            + "        float yNorm = clamp((p.y + lensHalf.y) / max(lensHalf.y * 2.0, 1.0), 0.0, 1.0);\n"
            + "        dynDark = mix(min(0.86, darkenAmt + 0.24), max(0.06, darkenAmt * 0.38), smoothstep(0.15, 0.92, yNorm));\n"
            + "    }\n"
            + "    col = mix(col, half3(0.03, 0.04, 0.06), half(clamp(dynDark, 0.0, 0.90)));\n"
            + "    col = mix(col, half3(tintColor.rgb), half(clamp(tintColor.a, 0.0, 0.85)));\n"
            + "\n"
            + "    // Optional Monet bottom ambient glow for Atomic Island\n"
            + "    if (monetGlow.a > 0.01) {\n"
            + "        float yB = clamp((p.y + lensHalf.y) / max(lensHalf.y * 2.0, 1.0), 0.0, 1.0);\n"
            + "        float glowMask = smoothstep(0.42, 1.0, yB) * (1.0 - abs(normP.x) * 0.45);\n"
            + "        col += half3(monetGlow.rgb) * half(glowMask * monetGlow.a * 0.48);\n"
            + "    }\n"
            + "\n"
            + "    // 360° directional Fresnel specular rim highlight + opposite bounce catchlight\n"
            + "    float2 lDir = float2(cos(lightAngle), sin(lightAngle));\n"
            + "    float frontDot = max(0.0, dot(n, lDir));\n"
            + "    float backDot = max(0.0, dot(n, -lDir));\n"
            + "    float dirLight = 0.24 + 0.76 * pow(max(frontDot, 0.0001), 1.35) + 0.36 * pow(max(backDot, 0.0001), 1.8);\n"
            + "    float rimLine = smoothstep(-max(1.4, lightWidth), 0.0, d);\n"
            + "    float innerFresnel = smoothstep(-max(10.0, lightWidth * 5.2), 0.0, d) * 0.24;\n"
            + "    half3 baseRim = monetGlow.a > 0.01 ? mix(half3(1.0), half3(monetGlow.rgb), half(0.32)) : half3(1.0);\n"
            + "    half3 satRim = mix(baseRim, clamp(col * half(1.35) + half3(0.20), half3(0.0), half3(1.0)), half(clamp((lightSat - 1.0) * 0.65, 0.0, 0.72)));\n"
            + "    col += satRim * half((rimLine * 0.88 + innerFresnel) * lightAlpha * dirLight);\n"
            + "\n"
            + "    col = clamp(col, half3(0.0), half3(1.0));\n"
            + "    col = mix(bg, col, half(clamp(glassAlpha, 0.0, 1.0)));\n"
            + "    float aa = 1.0 - smoothstep(-1.1, 0.8, d);\n"
            + "    return half4(mix(outCol, col, half(aa)), 1.0);\n"
            + "}\n";

    private final SettingsActivity ui;
    private final int mode;
    private final boolean dark;
    private final float density;
    private final float scaledDensity;
    private final TextView badgeView;
    private final TextView toggleBtn;
    private final GradientDrawable badgeBg = new GradientDrawable();
    private final StageView stageView;
    private final OpticsState opticsBuf = new OpticsState();
    private final Map<String, String> liveOverrides = new HashMap<>();

    private float lensOffsetX = 0f, lensOffsetY = 0f;
    private boolean islandExpanded = false;
    private boolean collapsed = false;
    private float expandAnim = 0f;
    private ValueAnimator expandAnimator;
    private ValueAnimator recenterAnimator;

    GlassPreviewView(SettingsActivity ui, int mode) {
        super(ui);
        this.ui = ui;
        this.mode = mode;
        android.util.DisplayMetrics dm = ui.getResources().getDisplayMetrics();
        this.density = dm.density;
        this.scaledDensity = dm.scaledDensity;
        this.dark = (ui.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;

        LinearLayout card = new LinearLayout(ui);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(12), dp(10), dp(12), dp(12));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(dark ? 0xFF1C1C1E : 0xFFFFFFFF);
        cardBg.setCornerRadius(dp(18));
        cardBg.setStroke(Math.max(1, dp(0.5f)), dark ? 0x1AFFFFFF : 0x10000000);
        card.setBackground(cardBg);
        card.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        card.setClipToOutline(true);

        // Header Row: Title + Subtitle + ACTIVE Badge + Collapse/Expand Pill
        LinearLayout header = new LinearLayout(ui);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(ui);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(ui);
        title.setText(I18n.t(mode == MODE_ISLAND ? "原子岛实时预览" : "液态玻璃实时预览"));
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        title.setTextColor(dark ? 0xF2FFFFFF : 0xFF000000);
        title.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        titles.addView(title);

        TextView sub = new TextView(ui);
        sub.setText(I18n.t(mode == MODE_ISLAND
                ? "拖动测试折射，轻点切换小胶囊 / 大卡"
                : "拖动下方透镜 — 实时镜像当前液态玻璃滑块"));
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        sub.setTextColor(dark ? 0x80FFFFFF : 0x80000000);
        sub.setSingleLine(true);
        sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        titles.addView(sub);
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, -2, 1f);
        tLp.rightMargin = dp(6);
        header.addView(titles, tLp);

        badgeView = new TextView(ui);
        badgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        badgeView.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
        badgeView.setPadding(dp(8), dp(3f), dp(8), dp(3f));
        badgeBg.setCornerRadius(dp(8));
        badgeView.setBackground(badgeBg);
        header.addView(badgeView, new LinearLayout.LayoutParams(-2, -2));

        toggleBtn = new TextView(ui);
        toggleBtn.setText(I18n.t("收起"));
        toggleBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        toggleBtn.setTypeface(Typeface.create(Typeface.DEFAULT, 600, false));
        toggleBtn.setTextColor(dark ? 0xB3FFFFFF : 0x99000000);
        toggleBtn.setPadding(dp(8), dp(3f), dp(8), dp(3f));
        GradientDrawable toggleBg = new GradientDrawable();
        toggleBg.setCornerRadius(dp(8));
        toggleBg.setColor(dark ? 0x1AFFFFFF : 0x10000000);
        toggleBtn.setBackground(toggleBg);
        LinearLayout.LayoutParams tgLp = new LinearLayout.LayoutParams(-2, -2);
        tgLp.leftMargin = dp(6);
        header.addView(toggleBtn, tgLp);

        final LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(-1, -2);
        hLp.bottomMargin = dp(8);
        card.addView(header, hLp);

        // Unified GPU AGSL Stage (compact sticky height so sliders scroll cleanly underneath!)
        stageView = new StageView(ui);
        GradientDrawable stageClip = new GradientDrawable();
        stageClip.setCornerRadius(dp(14));
        stageClip.setColor(0xFF091224);
        stageView.setBackground(stageClip);
        stageView.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
        stageView.setClipToOutline(true);
        card.addView(stageView, new LinearLayout.LayoutParams(-1, dp(148)));

        toggleBtn.setOnClickListener(v -> {
            collapsed = !collapsed;
            stageView.setVisibility(collapsed ? GONE : VISIBLE);
            toggleBtn.setText(I18n.t(collapsed ? "展开" : "收起"));
            hLp.bottomMargin = collapsed ? 0 : dp(8);
            header.setLayoutParams(hLp);
        });

        LayoutParams rootLp = new LayoutParams(-1, -2);
        rootLp.leftMargin = dp(20);
        rootLp.rightMargin = dp(20);
        rootLp.topMargin = dp(2);
        rootLp.bottomMargin = dp(6);
        addView(card, rootLp);

        refresh();
    }

    /** Instant 0ms live refresh during continuous slider drag (zero per-drag allocations). */
    void onLiveValue(String key, String value) {
        if (key != null && value != null) {
            liveOverrides.put(key, value);
        }
        refresh();
    }

    void refresh() {
        OpticsState st = readOptics(opticsBuf);
        if (mode == MODE_SYSGLASS && st.enabled) {
            String qLabel = switch (st.blurQuality) {
                case BlurQuality.MODE_LOW -> "LOW";
                case BlurQuality.MODE_MEDIUM -> "MED";
                case BlurQuality.MODE_ULTRA -> "ULTRA";
                default -> "HIGH";
            };
            badgeView.setText("ACTIVE · " + qLabel);
        } else {
            badgeView.setText(st.enabled ? "ACTIVE" : "OFF");
        }
        badgeView.setTextColor(st.enabled ? 0xFF34C759 : (dark ? 0x80FFFFFF : 0x80000000));
        badgeBg.setColor(st.enabled ? 0x2234C759 : (dark ? 0x1AFFFFFF : 0x14000000));
        stageView.updateOptics(st);
    }

    @Override
    protected void onDetachedFromWindow() {
        if (expandAnimator != null) {
            expandAnimator.cancel();
            expandAnimator = null;
        }
        if (recenterAnimator != null) {
            recenterAnimator.cancel();
            recenterAnimator = null;
        }
        stageView.releaseBitmaps();
        super.onDetachedFromWindow();
    }

    private String readProp(String key, String def) {
        String ov = liveOverrides.get(key);
        if (ov != null) return ov;
        return SettingsActivity.Prop.get(key, def);
    }

    private boolean readFlag(String key, String def) {
        return !"0".equals(readProp(key, def).trim());
    }

    private float readNum(String key, float def) {
        try {
            float v = Float.parseFloat(readProp(key, String.valueOf(def)).trim());
            return Float.isFinite(v) ? v : def;
        } catch (Throwable ignored) {
            return def;
        }
    }

    private static final class OpticsState {
        boolean enabled;
        float blur;          // 0..1 normalized blur amount
        float bgBlur;        // 0..0.85 outer backdrop blur amount
        float tintAlpha;     // 0..0.85 surface tint alpha
        int tintRgb;         // surface tint RGB
        float refrStrength;  // px optical displacement
        float refrRange;     // px meniscus band width
        float lensDome;      // px dome refraction curvature
        float dispStrength;  // px chromatic aberration split
        float dispSat;       // dispersion saturation
        float satMul;        // color saturation multiplier
        float expMul;        // exposure multiplier
        float conMul;        // contrast multiplier
        float lightAlpha;    // 0..1 specular rim intensity
        float lightWidth;    // px specular rim stroke width
        float lightAngleRad; // radians light rotation
        float lightSat;      // specular rim color saturation
        float darkenAmt;     // 0..0.90 base darkening
        float glassAlpha;    // 0..1 overall glass opacity
        String blurQuality = BlurQuality.MODE_HIGH;
        boolean islandAdaptive;
        boolean islandMonet;
        boolean islandAutoInvert;
    }

    private OpticsState readOptics(OpticsState s) {
        s.bgBlur = 0f;
        s.lightSat = 1f;
        s.blurQuality = BlurQuality.MODE_HIGH;
        if (mode == MODE_ISLAND) {
            s.enabled = readFlag(IslandGlass.PROP_ON, "1");
            float trans = clamp(readNum(IslandGlass.PROP_TRANSPARENCY, 68f), 0f, 100f);
            float blurRaw = clamp(readNum(IslandGlass.PROP_BLUR, 0.11f), 0f, 0.30f);
            float satRaw = clamp(readNum(IslandGlass.PROP_SAT, 38f), 0f, 100f);
            float refrRaw = clamp(readNum(IslandGlass.PROP_REFR, 55f), 0f, 300f);
            float refrRRaw = clamp(readNum(IslandGlass.PROP_REFR_R, 22f), 0f, 120f);
            float lightRaw = clamp(readNum(IslandGlass.PROP_LIGHT, 0.14f), 0f, 1.0f);
            float lightWRaw = clamp(readNum(IslandGlass.PROP_LIGHT_W, 5f), 0f, 8f);
            float dispMul = clamp(readNum(IslandGlass.PROP_DISPERSION, 1.0f), 0f, 3.0f);
            float lensMul = clamp(readNum(IslandGlass.PROP_LENS, 1.0f), 0f, 3.0f);

            s.blur = clamp(blurRaw / 0.24f, 0f, 1f);
            s.darkenAmt = clamp((1f - trans / 100f) * 0.88f, 0.04f, 0.88f);
            s.tintRgb = 0x0A0C12;
            s.tintAlpha = clamp((1f - trans / 100f) * 0.25f, 0f, 0.30f);
            s.satMul = 0.85f + (satRaw / 100f) * 0.95f;
            s.expMul = 1.0f;
            s.conMul = 1.04f;
            s.refrStrength = dpf(clamp((refrRaw / 55f) * 14f, 0f, 34f));
            s.refrRange = dpf(clamp(8f + (refrRRaw / 22f) * 16f, 6f, 44f));
            s.lensDome = dpf(clamp(lensMul * 5.5f, 0f, 16f));
            s.dispStrength = dpf(clamp(dispMul * 2.2f, 0f, 9f));
            s.dispSat = 1.25f;
            s.lightAlpha = clamp((lightRaw / 0.14f) * 0.42f, 0f, 0.98f);
            s.lightWidth = Math.max(1.2f, lightWRaw * 0.65f * density / 2.2f);
            s.lightAngleRad = (float) Math.toRadians(-45f);
            s.glassAlpha = 1.0f;
            s.islandAdaptive = readFlag(IslandGlass.PROP_ADAPTIVE, "1");
            s.islandMonet = readFlag(IslandGlass.PROP_MONET, "1");
            s.islandAutoInvert = readFlag(IslandGlass.PROP_AUTO_INVERT, "0");
            return s;
        }

        // MODE_SYSGLASS: pure clear iOS Liquid Glass preview mirroring ALL System Glass sliders live!
        s.enabled = readFlag("persist.land.sysglass", "1");
        float blurMul = clamp(readNum("persist.land.sysglass_blur", 1.0f), 0f, 3f);
        float zBlurMul = clamp(readNum("persist.land.sysglass_zero_blur", 1.0f), 0f, 3f);
        float tintMul = clamp(readNum("persist.land.sysglass_tint", 1.0f), 0f, 3f);
        float zTintMul = clamp(readNum("persist.land.sysglass_zero_tint", 1.0f), 0f, 3f);
        float satMul = clamp(readNum("persist.land.sysglass_sat", 1.0f), 0f, 3f);
        float alphaMul = clamp(readNum("persist.land.sysglass_alpha", 1.0f), 0f, 1f);
        float refrMul = clamp(readNum("persist.land.sysglass_refr", 1.0f), 0f, 3f);
        float refrRMul = clamp(readNum("persist.land.sysglass_refr_r", 1.0f), 0f, 3f);
        float lightMul = clamp(readNum("persist.land.sysglass_light", 1.0f), 0f, 3f);
        float lightWMul = clamp(readNum("persist.land.sysglass_light_w", 1.0f), 0f, 3f);
        float lightSatMul = clamp(readNum("persist.land.sysglass_light_sat", 1.0f), 0f, 2f);
        float dispMul = clamp(readNum("persist.land.sysglass_dispersion", 1.0f), 0f, 3f);
        float dispSat = clamp(readNum("persist.land.sysglass_disp_sat", 1.0f), 0f, 2.5f);
        float lensMul = clamp(readNum("persist.land.sysglass_lens", 1.0f), 0f, 3f);
        float angleDeg = clamp(readNum("persist.land.sysglass_light_angle", 0f), -180f, 180f);
        float darkenMul = clamp(readNum("persist.land.sysglass_darken", 1.0f), 0f, 2f);
        float expMul = clamp(readNum("persist.land.sysglass_exposure", 1.0f), 0.50f, 1.50f);
        float conMul = clamp(readNum("persist.land.sysglass_contrast", 1.0f), 0.50f, 1.50f);
        float bgBlurMul = clamp(readNum("persist.land.sysglass_bg_blur", 1.0f), 0.05f, 5f);
        boolean darkGlass = readFlag(PanelDarkGlass.CONTROL_KEY, "0") || readFlag(PanelDarkGlass.NOTIFICATION_KEY, "0");
        float darkDepth = darkGlass ? clamp(readNum(PanelDarkGlass.DEPTH_KEY, 45f) / 100f, 0f, 0.72f) : 0f;
        String tone = readProp(SystemGlass.PROP_TONE, "auto").trim().toLowerCase(java.util.Locale.US);
        float tileLvl = clamp(readNum(SystemGlass.PROP_TILE_TINT, 100f) / 100f, 0f, 2f);
        String bq = readProp(BlurQuality.PROP_QUALITY, BlurQuality.MODE_HIGH).trim().toLowerCase(java.util.Locale.US);
        s.blurQuality = (BlurQuality.MODE_LOW.equals(bq) || BlurQuality.MODE_MEDIUM.equals(bq)
                || BlurQuality.MODE_ULTRA.equals(bq)) ? bq : BlurQuality.MODE_HIGH;

        float effBlurPreview = blurMul * (0.75f + 0.25f * zBlurMul);
        float effTintPreview = tintMul * (0.75f + 0.25f * zTintMul);
        s.blur = clamp(effBlurPreview * 0.36f, 0f, 1.0f);
        s.bgBlur = bgBlurMul > 1.05f ? clamp((bgBlurMul - 1.0f) * 0.22f, 0f, 0.72f) : 0f;
        if ("clear".equals(tone)) {
            s.tintRgb = 0xFFFFFF;
            s.tintAlpha = clamp(effTintPreview * tileLvl * 0.025f, 0f, 0.10f);
            s.darkenAmt = 0f;
        } else if ("white".equals(tone)) {
            s.tintRgb = 0xFFFFFF;
            s.tintAlpha = clamp(0.18f * tileLvl + effTintPreview * 0.14f, 0.05f, 0.72f);
            s.darkenAmt = 0f;
        } else if ("dark".equals(tone)) {
            s.tintRgb = 0x0A0C12;
            s.tintAlpha = clamp(0.22f * tileLvl + effTintPreview * 0.14f, 0.05f, 0.78f);
            s.darkenAmt = clamp(0.24f * tileLvl + darkDepth * 0.35f, 0f, 0.75f);
        } else {
            s.tintRgb = darkGlass ? 0x10131C : 0xFFFFFF;
            s.tintAlpha = clamp(effTintPreview * tileLvl * (darkGlass ? 0.12f : 0.07f), 0f, 0.45f);
            s.darkenAmt = clamp(darkDepth * 0.45f + Math.max(0f, darkenMul - 1f) * 0.22f, 0f, 0.65f);
        }
        s.satMul = clamp(0.65f + satMul * 0.45f, 0f, 2.2f);
        s.expMul = expMul;
        s.conMul = conMul;
        s.refrStrength = dpf(clamp(refrMul * 16f, 0f, 40f));
        s.refrRange = dpf(clamp(12f + refrRMul * 18f, 6f, 48f));
        s.lensDome = dpf(clamp(lensMul * 6.5f, 0f, 18f));
        s.dispStrength = dpf(clamp(dispMul * 3.0f, 0f, 11f));
        s.dispSat = dispSat;
        s.lightAlpha = clamp(lightMul * 0.58f, 0f, 1.0f);
        s.lightWidth = dpf(clamp(1.2f * lightWMul, 0.5f, 4.5f));
        s.lightAngleRad = (float) Math.toRadians(angleDeg - 45f);
        s.lightSat = lightSatMul;
        s.tintAlpha = clamp(s.tintAlpha * alphaMul, 0f, 0.85f);
        s.glassAlpha = alphaMul <= 0.01f ? 0f : clamp(0.42f + 0.58f * alphaMul, 0f, 1.0f);
        return s;
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private float dpf(float v) {
        return v * density;
    }

    private float spf(float v) {
        return v * scaledDensity;
    }

    private int dp(float v) {
        return Math.round(v * density);
    }

    /** Unified GPU AGSL Stage rendering backdrop + real refractive glass lens + crisp foreground overlay. */
    private final class StageView extends View {
        private final RuntimeShader runtimeShader;
        private final Paint shaderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint artPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final LinearGradient artGrad = new LinearGradient(0f, 0f, 1f, 1f,
                new int[]{0xFFFF5E62, 0xFFFF9966, 0xFFA855F7}, null, Shader.TileMode.CLAMP);
        private final Matrix artMatrix = new Matrix();
        private final Typeface tfSemiBold = Typeface.create(Typeface.DEFAULT, 600, false);
        private final Typeface tfBold = Typeface.create(Typeface.DEFAULT, 700, false);
        private final float[] eqHeights = new float[4];
        private final RectF tmpRect = new RectF();
        private final Matrix blurMatrix = new Matrix();
        private final int slop;

        private Bitmap sharpBmp;
        private Bitmap blurBmp;
        private BitmapShader sharpShader;
        private BitmapShader blurShader;
        private int cachedW, cachedH;

        private OpticsState cur = new OpticsState();
        private float downX, downY, startOx, startOy;
        private boolean dragging;

        StageView(Context c) {
            super(c);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            RuntimeShader rs = null;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                try {
                    rs = new RuntimeShader(STAGE_AGSL);
                } catch (Throwable t) {
                    android.util.Log.e("OriginGlass", "GlassPreviewView AGSL compile failed: " + t);
                }
            }
            runtimeShader = rs;
            if (runtimeShader != null) {
                shaderPaint.setShader(runtimeShader);
            }
            artPaint.setShader(artGrad);
            eqHeights[0] = dpf(7f);
            eqHeights[1] = dpf(13f);
            eqHeights[2] = dpf(9f);
            eqHeights[3] = dpf(11f);
        }

        void updateOptics(OpticsState st) {
            this.cur = st;
            invalidate();
        }

        void releaseBitmaps() {
            if (sharpBmp != null) {
                sharpBmp.recycle();
                sharpBmp = null;
            }
            if (blurBmp != null) {
                blurBmp.recycle();
                blurBmp = null;
            }
            sharpShader = null;
            blurShader = null;
            cachedW = cachedH = 0;
        }

        private void ensureBackdropBitmaps(int w, int h) {
            if (w <= 0 || h <= 0) return;
            if (sharpBmp != null && cachedW == w && cachedH == h) return;
            releaseBitmaps();
            cachedW = w;
            cachedH = h;

            sharpBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            Canvas bc = new Canvas(sharpBmp);
            drawBackdropScene(bc, w, h);

            // Fast downsampled separable 2-pass blur for buttery zero-pixelation high-radius blur
            int bw = Math.max(48, w / 3);
            int bh = Math.max(24, h / 3);
            Bitmap small = Bitmap.createScaledBitmap(sharpBmp, bw, bh, true);
            blurBmp = fastBoxBlur(small, 6);
            if (blurBmp != small) small.recycle();

            sharpShader = new BitmapShader(sharpBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            blurShader = new BitmapShader(blurBmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            blurMatrix.reset();
            blurMatrix.setScale((float) w / blurBmp.getWidth(), (float) h / blurBmp.getHeight());
            blurShader.setLocalMatrix(blurMatrix);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader != null) {
                runtimeShader.setInputShader("bgSharp", sharpShader);
                runtimeShader.setInputShader("bgBlur", blurShader);
            }
        }

        private void drawBackdropScene(Canvas c, float w, float h) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            RectF r = new RectF();
            float pad = dp(14);

            if (mode == MODE_ISLAND) {
                // Rich copper/violet/cyan wallpaper backdrop with luminous light wave
                p.setShader(new LinearGradient(0, 0, w, h,
                        new int[]{0xFF140B1F, 0xFF3E1F47, 0xFF8C3B2B, 0xFFD97736, 0xFFF2C57C},
                        null, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(new RadialGradient(w * 0.52f, h * 0.42f, w * 0.48f,
                        new int[]{0xCCFFE4B5, 0x55FF7A59, 0x00000000}, null, Shader.TileMode.CLAMP));
                c.drawRect(0, 0, w, h, p);
                p.setShader(null);

                // Top status strip mock
                p.setColor(0xE6FFFFFF);
                p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11.5f, getResources().getDisplayMetrics()));
                p.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
                p.setTextAlign(Paint.Align.LEFT);
                c.drawText("9:41", pad, pad + dp(10), p);
                p.setTextAlign(Paint.Align.RIGHT);
                c.drawText("5G  100%", w - pad, pad + dp(10), p);

                // Subtle colorful app tiles below so dragging Island shows crisp refraction
                float tileS = dp(34);
                float tileY = h - pad - tileS;
                int[] tileCols = {0xFFFF4D6D, 0xFF2EC4B6, 0xFF4A86FF, 0xFFFFBE0B, 0xFFA855F7};
                float step = (w - pad * 2f - tileS * tileCols.length) / (tileCols.length - 1);
                for (int i = 0; i < tileCols.length; i++) {
                    float tx = pad + i * (tileS + step);
                    p.setColor(tileCols[i]);
                    r.set(tx, tileY, tx + tileS, tileY + tileS);
                    c.drawRoundRect(r, dp(10), dp(10), p);
                }
                // Light & dark contrast test bars for Auto-Invert preview
                p.setColor(0xE8FFFFFF);
                r.set(pad, h * 0.56f, w * 0.48f, h * 0.56f + dp(18));
                c.drawRoundRect(r, dp(9), dp(9), p);
                p.setColor(0xD812141E);
                r.set(w * 0.52f, h * 0.56f, w - pad, h * 0.56f + dp(18));
                c.drawRoundRect(r, dp(9), dp(9), p);
                return;
            }

            // MODE_SYSGLASS: iconic vibrant Liquid Optics mesh + shapes + crisp label + light/dark pills
            p.setShader(new LinearGradient(0, 0, w, h,
                    new int[]{0xFF0A2463, 0xFF3E92CC, 0xFF7B2CBF, 0xFFFF6B6B, 0xFFFFD166},
                    null, Shader.TileMode.CLAMP));
            c.drawRect(0, 0, w, h, p);
            p.setShader(null);

            p.setColor(0xFFFF4D6D);
            c.drawCircle(pad + dp(24), pad + dp(24), dp(23), p);
            p.setColor(0xFF2EC4B6);
            r.set(w / 2f - dp(32), pad + dp(4), w / 2f + dp(32), pad + dp(40));
            c.drawRoundRect(r, dp(12), dp(12), p);
            p.setColor(0xFFFFBE0B);
            c.drawCircle(w - pad - dp(22), pad + dp(23), dp(21), p);

            p.setColor(0xF2FFFFFF);
            p.setTextAlign(Paint.Align.CENTER);
            p.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 12.5f, getResources().getDisplayMetrics()));
            p.setTypeface(Typeface.create(Typeface.DEFAULT, 700, false));
            c.drawText("LIQUID OPTICS • AGSL SDF • ORIGINOS 7", w / 2f, h / 2f + dp(4), p);

            float pillH = dp(24);
            float pillY = h - pad - pillH;
            float gap = dp(10);
            float pillW = (w - pad * 2f - gap) / 2f;
            p.setColor(0xE0FFFFFF);
            r.set(pad, pillY, pad + pillW, pillY + pillH);
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, p);
            p.setColor(0xD6111118);
            r.set(pad + pillW + gap, pillY, w - pad, pillY + pillH);
            c.drawRoundRect(r, pillH / 2f, pillH / 2f, p);
        }

        private float curLensW() {
            if (mode == MODE_ISLAND) {
                return dpf(180f + expandAnim * 88f);
            }
            return dpf(168f);
        }

        private float curLensH() {
            if (mode == MODE_ISLAND) {
                return dpf(36f + expandAnim * 56f);
            }
            return dpf(80f);
        }

        private float curCornerR() {
            if (mode == MODE_ISLAND) {
                return dpf(18f + expandAnim * 8f);
            }
            return dpf(24f);
        }

        private float curCenterX(float w) {
            return w * 0.5f + lensOffsetX;
        }

        private float curCenterY(float h) {
            if (mode == MODE_ISLAND) {
                float base = dpf(25f) + expandAnim * dpf(28f);
                return base + lensOffsetY;
            }
            return h * 0.5f + lensOffsetY;
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            ensureBackdropBitmaps(w, h);

            float lw = curLensW();
            float lh = curLensH();
            float cx = curCenterX(w);
            float cy = curCenterY(h);
            float cr = curCornerR();

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && runtimeShader != null && sharpShader != null) {
                runtimeShader.setFloatUniform("stageSize", (float) w, (float) h);
                runtimeShader.setFloatUniform("lensCenter", cx, cy);
                runtimeShader.setFloatUniform("lensHalf", lw * 0.5f, lh * 0.5f);
                runtimeShader.setFloatUniform("cornerR", cr);
                runtimeShader.setFloatUniform("enabled", cur.enabled ? 1f : 0f);
                runtimeShader.setFloatUniform("blurAmt", cur.blur);
                runtimeShader.setFloatUniform("bgBlurAmt", cur.bgBlur);
                runtimeShader.setFloatUniform("refrStrength", cur.refrStrength);
                runtimeShader.setFloatUniform("refrRange", cur.refrRange);
                runtimeShader.setFloatUniform("lensDome", cur.lensDome);
                runtimeShader.setFloatUniform("dispStrength", cur.dispStrength);
                runtimeShader.setFloatUniform("dispSat", cur.dispSat);
                runtimeShader.setFloatUniform("satMul", cur.satMul);
                runtimeShader.setFloatUniform("expMul", cur.expMul);
                runtimeShader.setFloatUniform("conMul", cur.conMul);
                runtimeShader.setFloatUniform("lightAlpha", cur.lightAlpha);
                runtimeShader.setFloatUniform("lightWidth", cur.lightWidth);
                runtimeShader.setFloatUniform("lightAngle", cur.lightAngleRad);
                runtimeShader.setFloatUniform("lightSat", cur.lightSat);
                runtimeShader.setFloatUniform("darkenAmt", cur.darkenAmt);
                runtimeShader.setFloatUniform("tintColor",
                        Color.red(cur.tintRgb) / 255f,
                        Color.green(cur.tintRgb) / 255f,
                        Color.blue(cur.tintRgb) / 255f,
                        cur.tintAlpha);
                runtimeShader.setFloatUniform("glassAlpha", cur.glassAlpha);
                runtimeShader.setFloatUniform("islandAdaptive",
                        (mode == MODE_ISLAND && cur.islandAdaptive && expandAnim > 0.15f) ? 1f : 0f);
                if (mode == MODE_ISLAND && cur.islandMonet) {
                    runtimeShader.setFloatUniform("monetGlow", 1.0f, 0.56f, 0.34f, 0.40f + 0.50f * expandAnim);
                } else {
                    runtimeShader.setFloatUniform("monetGlow", 0f, 0f, 0f, 0f);
                }
                // Rebind shader to force HWUI RecordingCanvas to snapshot updated AGSL uniforms on every slider frame!
                shaderPaint.setShader(runtimeShader);
                c.drawRect(0, 0, w, h, shaderPaint);
            } else if (sharpBmp != null) {
                // Graceful API 31-32 fallback
                c.drawBitmap(sharpBmp, 0, 0, null);
                tmpRect.set(cx - lw * 0.5f, cy - lh * 0.5f, cx + lw * 0.5f, cy + lh * 0.5f);
                fgPaint.setStyle(Paint.Style.FILL);
                fgPaint.setColor(cur.enabled ? 0x33FFFFFF : 0xB814161E);
                c.drawRoundRect(tmpRect, cr, cr, fgPaint);
                fgPaint.setStyle(Paint.Style.STROKE);
                fgPaint.setStrokeWidth(dp(1.2f));
                fgPaint.setColor(0x99FFFFFF);
                c.drawRoundRect(tmpRect, cr, cr, fgPaint);
            }

            // Draw crisp foreground text/icons ON TOP of the refractive glass lens
            drawLensForeground(c, cx, cy, lw, lh);
        }

        private void drawLensForeground(Canvas c, float cx, float cy, float lw, float lh) {
            fgPaint.setStyle(Paint.Style.FILL);
            fgPaint.clearShadowLayer();
            if (mode == MODE_ISLAND) {
                boolean invertText = cur.enabled && cur.islandAutoInvert && cur.darkenAmt < 0.32f
                        && cy > getHeight() * 0.45f && cx < getWidth() * 0.52f;
                int mainCol = invertText ? 0xF011131A : 0xF5FFFFFF;
                int subCol = invertText ? 0x9911131A : 0xA8FFFFFF;

                float left = cx - lw * 0.5f;
                float top = cy - lh * 0.5f;
                float artSize = dpf(22f + expandAnim * 22f);
                float artPad = dpf(9f + expandAnim * 7f);
                float artY = top + (expandAnim > 0.35f ? dpf(14f) : (lh - artSize) * 0.5f);

                // Mini album cover art squircle (zero per-frame allocations via cached shader matrix)
                artMatrix.reset();
                artMatrix.setScale(artSize, artSize);
                artMatrix.postTranslate(left + artPad, artY);
                artGrad.setLocalMatrix(artMatrix);
                tmpRect.set(left + artPad, artY, left + artPad + artSize, artY + artSize);
                float artR = dpf(6f + expandAnim * 5f);
                c.drawRoundRect(tmpRect, artR, artR, artPaint);

                // Track title
                fgPaint.setColor(mainCol);
                fgPaint.setTextAlign(Paint.Align.LEFT);
                fgPaint.setTextSize(spf(11.5f + expandAnim * 2.0f));
                fgPaint.setTypeface(tfSemiBold);
                float textX = left + artPad + artSize + dpf(9f);
                float titleY = expandAnim > 0.35f ? (artY + dpf(16f)) : (cy + dpf(4f));
                c.drawText(cur.enabled ? "Liquid Optics" : "Island Off", textX, titleY, fgPaint);

                if (expandAnim > 0.45f) {
                    int subAlpha = Math.round(Color.alpha(subCol) * ((expandAnim - 0.45f) / 0.55f));
                    fgPaint.setColor((subCol & 0x00FFFFFF) | (subAlpha << 24));
                    fgPaint.setTextSize(spf(10.5f));
                    fgPaint.setTypeface(Typeface.DEFAULT);
                    c.drawText("OriginOS 7 · Spatial Glass", textX, titleY + dpf(15f), fgPaint);

                    // Progress bar at bottom of expanded Island card
                    float barY = top + lh - dpf(22f);
                    float barL = left + artPad;
                    float barR = left + lw - artPad;
                    float barH = dpf(3.5f);
                    float barRad = dpf(2f);
                    fgPaint.setColor((mainCol & 0x00FFFFFF) | (Math.round(55 * expandAnim) << 24));
                    tmpRect.set(barL, barY, barR, barY + barH);
                    c.drawRoundRect(tmpRect, barRad, barRad, fgPaint);
                    fgPaint.setColor(mainCol);
                    tmpRect.set(barL, barY, barL + (barR - barL) * 0.62f, barY + barH);
                    c.drawRoundRect(tmpRect, barRad, barRad, fgPaint);
                } else {
                    // Equalizer bars on right side of compact pill
                    float eqR = left + lw - dpf(12f);
                    float eqStep = dpf(4.2f);
                    float eqHalfW = dpf(1.3f);
                    fgPaint.setColor(cur.islandMonet ? 0xFFFFB27A : mainCol);
                    for (int i = 0; i < eqHeights.length; i++) {
                        float bx = eqR - (eqHeights.length - 1 - i) * eqStep;
                        tmpRect.set(bx - eqHalfW, cy - eqHeights[i] * 0.5f, bx + eqHalfW, cy + eqHeights[i] * 0.5f);
                        c.drawRoundRect(tmpRect, eqHalfW, eqHalfW, fgPaint);
                    }
                }
                return;
            }

            // MODE_SYSGLASS: crisp centered "Liquid Glass" label
            fgPaint.setColor(0xFFFFFFFF);
            fgPaint.setTextAlign(Paint.Align.CENTER);
            fgPaint.setTextSize(spf(13.5f));
            fgPaint.setTypeface(tfSemiBold);
            fgPaint.setShadowLayer(dpf(3f), 0f, dpf(1f), 0x55000000);
            Paint.FontMetrics fm = fgPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) * 0.5f;
            c.drawText(cur.enabled ? "Liquid Glass" : "Disabled", cx, baseline, fgPaint);
            fgPaint.clearShadowLayer();
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            int w = getWidth(), h = getHeight();
            float lw = curLensW(), lh = curLensH();
            float margin = dpf(6f);
            float maxDx = Math.max(0f, (w - lw) * 0.5f - margin);
            float baseCy = mode == MODE_ISLAND ? (dpf(25f) + expandAnim * dpf(28f)) : (h * 0.5f);
            float minOy = (lh * 0.5f + margin) - baseCy;
            float maxOy = (h - lh * 0.5f - margin) - baseCy;

            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    if (recenterAnimator != null) recenterAnimator.cancel();
                    downX = e.getX();
                    downY = e.getY();
                    startOx = lensOffsetX;
                    startOy = lensOffsetY;
                    dragging = false;
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    float dx = e.getX() - downX;
                    float dy = e.getY() - downY;
                    if (!dragging && (Math.abs(dx) > slop || Math.abs(dy) > slop)) {
                        dragging = true;
                    }
                    if (dragging) {
                        lensOffsetX = clamp(startOx + dx, -maxDx, maxDx);
                        lensOffsetY = clamp(startOy + dy, minOy, maxOy);
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (!dragging) {
                        if (mode == MODE_ISLAND) {
                            toggleIslandExpand();
                        } else {
                            animateRecenter();
                        }
                    }
                    dragging = false;
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    return true;
            }
            return false;
        }
    }

    private void toggleIslandExpand() {
        islandExpanded = !islandExpanded;
        if (expandAnimator != null) expandAnimator.cancel();
        expandAnimator = ValueAnimator.ofFloat(expandAnim, islandExpanded ? 1f : 0f);
        expandAnimator.setDuration(280);
        expandAnimator.setInterpolator(SPRING);
        expandAnimator.addUpdateListener(a -> {
            expandAnim = (float) a.getAnimatedValue();
            // Keep Island inside bounds when expanding
            int w = stageView.getWidth(), h = stageView.getHeight();
            if (w > 0 && h > 0) {
                float margin = dpf(6f);
                float maxDx = Math.max(0f, (w - stageView.curLensW()) * 0.5f - margin);
                lensOffsetX = clamp(lensOffsetX, -maxDx, maxDx);
                float baseCy = dpf(25f) + expandAnim * dpf(28f);
                float lh = stageView.curLensH();
                lensOffsetY = clamp(lensOffsetY, (lh * 0.5f + margin) - baseCy, (h - lh * 0.5f - margin) - baseCy);
            }
            stageView.invalidate();
        });
        expandAnimator.start();
    }

    private void animateRecenter() {
        final float sx = lensOffsetX, sy = lensOffsetY;
        if (Math.abs(sx) < 0.5f && Math.abs(sy) < 0.5f) return;
        if (recenterAnimator != null) recenterAnimator.cancel();
        recenterAnimator = ValueAnimator.ofFloat(0f, 1f);
        recenterAnimator.setDuration(260);
        recenterAnimator.setInterpolator(SPRING);
        recenterAnimator.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            lensOffsetX = sx * (1f - t);
            lensOffsetY = sy * (1f - t);
            stageView.invalidate();
        });
        recenterAnimator.start();
    }

    /** Fast 2-pass separable box blur in pure Java (runs once on resize in <1ms). */
    private static Bitmap fastBoxBlur(Bitmap src, int radius) {
        int w = src.getWidth(), h = src.getHeight();
        int[] pix = new int[w * h];
        int[] tmp = new int[w * h];
        src.getPixels(pix, 0, w, 0, 0, w, h);
        for (int pass = 0; pass < 2; pass++) {
            boxBlurH(pix, tmp, w, h, radius);
            boxBlurV(tmp, pix, w, h, radius);
        }
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        out.setPixels(pix, 0, w, 0, 0, w, h);
        return out;
    }

    private static void boxBlurH(int[] src, int[] dst, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int y = 0; y < h; y++) {
            int row = y * w;
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[row + Math.max(0, Math.min(w - 1, i))];
                sr += (c >> 16) & 0xFF;
                sg += (c >> 8) & 0xFF;
                sb += c & 0xFF;
            }
            for (int x = 0; x < w; x++) {
                dst[row + x] = 0xFF000000 | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                int cOut = src[row + Math.max(0, x - r)];
                int cIn = src[row + Math.min(w - 1, x + r + 1)];
                sr += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                sg += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                sb += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }

    private static void boxBlurV(int[] src, int[] dst, int w, int h, int r) {
        int div = r * 2 + 1;
        for (int x = 0; x < w; x++) {
            int sr = 0, sg = 0, sb = 0;
            for (int i = -r; i <= r; i++) {
                int c = src[Math.max(0, Math.min(h - 1, i)) * w + x];
                sr += (c >> 16) & 0xFF;
                sg += (c >> 8) & 0xFF;
                sb += c & 0xFF;
            }
            for (int y = 0; y < h; y++) {
                dst[y * w + x] = 0xFF000000 | ((sr / div) << 16) | ((sg / div) << 8) | (sb / div);
                int cOut = src[Math.max(0, y - r) * w + x];
                int cIn = src[Math.min(h - 1, y + r + 1) * w + x];
                sr += ((cIn >> 16) & 0xFF) - ((cOut >> 16) & 0xFF);
                sg += ((cIn >> 8) & 0xFF) - ((cOut >> 8) & 0xFF);
                sb += (cIn & 0xFF) - (cOut & 0xFF);
            }
        }
    }
}
