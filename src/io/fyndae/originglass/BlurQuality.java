/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * High-Resolution Dual-Kawase GPU Blur Quality Engine (iOS 27 Quality + High FPS)
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 * Upstream base: FucSuperX by LuZe0y (GPL-3.0)
 */
package io.fyndae.originglass;

import android.graphics.PointF;
import android.util.Log;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;

/**
 * Eliminates pixelated low-res blur & full-screen NPU downsampling artifacts across SystemUI,
 * SystemUIPlugin, Atomic Island, Launcher2, Installer, and all OriginOS apps.
 *
 * Uses the exact verified OriginOS 7 IVivoBlurRender$BlurGeometry field names:
 * - mOptimizedKawaseBlurEnabled (true = smooth multi-pass dual-Kawase anti-aliasing)
 * - mVibrancyUseNearest (false = bilinear smooth sampling instead of nearest-neighbor blocks)
 * - mUseNpu (false = bypass Vivo's 128px/224px NPU downsampled buffer for crisp GPU blur)
 * - mScale (1.0f for foreground Liquid Glass cards; quality-tiered 0.55–1.00 for full-screen backdrops)
 * - mBlurLevel (bitmask for RenderNode.setBlurIterationLevel)
 * - mNeedNoDelayBlur (true = instant first-frame blur without pop-in)
 */
final class BlurQuality {
    static final String PROP_QUALITY = "persist.land.og_blur_quality";

    static final String MODE_LOW = "low";       // Lightweight stock path (zero overhead)
    static final String MODE_MEDIUM = "medium"; // Smooth Dual-Kawase GPU + bilinear vibrancy
    static final String MODE_HIGH = "high";     // Default: High-iteration Dual-Kawase GPU + 1.0x fg cards
    static final String MODE_ULTRA = "ultra";   // High + Frame-0 GPU-only NPU bypass

    private static final String TAG = "OriginGlass";

    private static volatile boolean hqEnabled = true;
    private static volatile String mode = MODE_HIGH;
    private static volatile int configGen = 1;
    private static volatile boolean subscribed;
    private static volatile boolean npuHooked;
    private static volatile boolean fieldsReady;

    private static final Map<Object, Integer> APPLIED_GEN =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Object, Integer> UPGRADED_BBD =
            Collections.synchronizedMap(new WeakHashMap<>());

    private static Field fOptKawase, fBlurLevel, fScale, fUseNpu, fGeoStyle, fGeoWave;
    private static Field fVibType, fVibNearest, fHasFusion, fLayersX, fLayersY, fUnderlay;
    private static Field fGradStart, fGradEnd;

    private static Field fVviBlurGeo, fVviSfGeo;
    private static Field fBbdStyle, fBbdBlurLevel, fBbdPerfLevel, fBbdLayersX, fBbdLayersY;
    private static Field fBbdGradStartX, fBbdGradStartY, fBbdGradEndX, fBbdGradEndY;
    private static Field fBbdHasFusion, fBbdWaveStyle;
    private static Method mBbdChooseIter;

    private BlurQuality() {}

    static void init() {
        reload();
        if (!subscribed) {
            synchronized (BlurQuality.class) {
                if (!subscribed) {
                    subscribed = true;
                    Conf.subscribe(k -> {
                        if ("og_hq_blur".equals(k) || "og_blur_quality".equals(k)) {
                            reload();
                        }
                    });
                }
            }
        }
    }

    static void reload() {
        hqEnabled = !"0".equals(Conf.get(AppGlassEngine.PROP_HQ_BLUR, "1").trim());
        String m = Conf.get(PROP_QUALITY, MODE_HIGH).trim().toLowerCase(java.util.Locale.US);
        if (MODE_LOW.equals(m) || "stock".equals(m)) {
            mode = MODE_LOW;
        } else if (MODE_MEDIUM.equals(m) || "balanced".equals(m)) {
            mode = MODE_MEDIUM;
        } else if (MODE_ULTRA.equals(m) || "native1x".equals(m)) {
            mode = MODE_ULTRA;
        } else {
            mode = MODE_HIGH;
        }
        configGen++;
        APPLIED_GEN.clear();
    }

    static boolean isActive() {
        return hqEnabled;
    }

    static boolean isUltraMode() {
        return hqEnabled && MODE_ULTRA.equals(mode);
    }

    /**
     * Installs process-wide blur quality & Frame-0 NPU gates once per process:
     * 1. Ultra mode NPU gates across VivoViewImpl, VivoViewRootImplImpl, IVivoBlurRender, and
     *    VivoBlurRender (blocks 1/8-res 128x224 NPU LayerRecorder downsampling from Frame 0).
     * 2. Anti-downgrade mBlurLevel protection on VivoViewImpl.chooseBlurIteration /
     *    chooseWindowBlurIteration so apps passing 8 (0.10x mosaic) or 0 (0.125x 1-pass Kawase)
     *    always receive 12 (0x0C = native 0.50x/0.25x High-Res Separable Gaussian).
     * 3. SurfaceFlinger BackgroundBlurDrawable high-res material upgrade for floating sheets,
     *    Share sheets (IntentResolver), Biometric prompts, and system dialogs while preserving
     *    gradient blurs, vibrancy, liquid fusion, wave effects, and extension blurs untouched.
     */
    static void hookNpuGate(XposedModule module) {
        if (module == null || npuHooked) return;
        init();
        synchronized (BlurQuality.class) {
            if (npuHooked) return;
            npuHooked = true;
        }
        int npuHits = 0;
        int iterHits = 0;
        int bbdHits = 0;

        // 1. Frame-0 NPU gates across all 3 framework classes + VivoBlurRender runtime checks
        npuHits += hookIntZeroGate(module, StrVault.s(StrVault.CLS_VIVO_VIEW_IMPL), "getSupportNpuBlur");
        npuHits += hookIntZeroGate(module, "android.view.VivoViewRootImplImpl", "getSupportNpuBlur");
        npuHits += hookIntZeroGate(module, "android.view.blur.IVivoBlurRender", "getSupportNpuBlur");
        try {
            Class<?> vbr = Class.forName("android.view.blur.VivoBlurRender");
            for (Method m : vbr.getDeclaredMethods()) {
                if (isSkippable(m)) continue;
                String name = m.getName();
                if ("isNpuGeometryEligible".equals(name) && m.getReturnType() == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                            .intercept(chain -> isUltraMode() ? Boolean.FALSE : chain.proceed());
                    npuHits++;
                } else if ("canNpuBlur".equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == float.class && m.getReturnType() == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                            .intercept(chain -> isUltraMode() ? Boolean.FALSE : chain.proceed());
                    npuHits++;
                } else if ("setWindowBlurUseNpu".equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (isUltraMode() && Boolean.TRUE.equals(chain.getArg(0))) {
                            return chain.proceed(new Object[]{Boolean.FALSE});
                        }
                        return chain.proceed();
                    });
                    npuHits++;
                } else if ("setMaterialUseNpu".equals(name) && m.getParameterCount() == 2
                        && m.getParameterTypes()[1] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (isUltraMode() && Boolean.TRUE.equals(chain.getArg(1))) {
                            return chain.proceed(new Object[]{chain.getArg(0), Boolean.FALSE});
                        }
                        return chain.proceed();
                    });
                    npuHits++;
                } else if ("isDownsampleTarget".equals(name) && m.getParameterCount() == 0
                        && m.getReturnType() == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain ->
                            (hqEnabled && (MODE_HIGH.equals(mode) || MODE_ULTRA.equals(mode)))
                                    ? Boolean.FALSE : chain.proceed());
                    npuHits++;
                } else if ("chooseBlurIteration".equals(name) && m.getParameterCount() == 2
                        && m.getParameterTypes()[0] == View.class && m.getParameterTypes()[1] == int.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (hqEnabled && !MODE_LOW.equals(mode) && chain.getArg(1) instanceof Integer lvl) {
                            int next = upgradeBlurLevel(lvl);
                            if (next != lvl) {
                                View v = chain.getArg(0) instanceof View vv ? vv : null;
                                if (!OriginUiBlurBypass.isGradientBlurView(v)) {
                                    return chain.proceed(new Object[]{chain.getArg(0), next});
                                }
                            }
                        }
                        return chain.proceed();
                    });
                    iterHits++;
                } else if ("setBlurGeometryToRenderNode".equals(name) && m.getParameterCount() == 3
                        && m.getParameterTypes()[0] == android.graphics.RenderNode.class
                        && m.getParameterTypes()[2] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object g = chain.getArg(1);
                        if (g != null && hqEnabled && !MODE_LOW.equals(mode)) {
                            apply(g, true, false, null, false);
                        }
                        return chain.proceed();
                    });
                    iterHits++;
                }
            }
        } catch (Throwable ignored) {
        }

        // 2. VivoViewImpl chooseBlurIteration / chooseWindowBlurIteration anti-downgrade protection
        try {
            Class<?> vvi = Class.forName(StrVault.s(StrVault.CLS_VIVO_VIEW_IMPL));
            fVviBlurGeo = findField(vvi, "mBlurGeometry");
            fVviSfGeo = findField(vvi, "mSFBlurGeometryCache");
            for (Method m : vvi.getDeclaredMethods()) {
                if (isSkippable(m) || m.getParameterCount() != 1 || m.getParameterTypes()[0] != int.class) continue;
                String name = m.getName();
                if ("chooseBlurIteration".equals(name) || "chooseWindowBlurIteration".equals(name)) {
                    final boolean isWin = "chooseWindowBlurIteration".equals(name);
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (hqEnabled && !MODE_LOW.equals(mode) && chain.getArg(0) instanceof Integer lvl) {
                            Object g = getVviGeometry(chain.getThisObject(), isWin);
                            if (g == null || isEligibleForHighRes(g, null)) {
                                int next = upgradeBlurLevel(lvl);
                                if (next != lvl) return chain.proceed(new Object[]{next});
                            }
                        }
                        return chain.proceed();
                    });
                    iterHits++;
                }
            }
        } catch (Throwable ignored) {
        }

        // 3. SurfaceFlinger BackgroundBlurDrawable high-res separable Gaussian upgrade
        try {
            Class<?> bbd = Class.forName("com.android.internal.graphics.drawable.BackgroundBlurDrawable");
            fBbdStyle = findField(bbd, "mStyle");
            fBbdBlurLevel = findField(bbd, "mBlurLevel");
            fBbdPerfLevel = findField(bbd, "mPerfLevel");
            fBbdLayersX = findField(bbd, "mIsUseBlurLayersX");
            fBbdLayersY = findField(bbd, "mIsUseBlurLayersY");
            fBbdGradStartX = findField(bbd, "mGradientStartX");
            fBbdGradStartY = findField(bbd, "mGradientStartY");
            fBbdGradEndX = findField(bbd, "mGradientEndX");
            fBbdGradEndY = findField(bbd, "mGradientEndY");
            fBbdHasFusion = findField(bbd, "mHasLiquidFusion");
            fBbdWaveStyle = findField(bbd, "mWaveStyle");

            for (Method m : bbd.getDeclaredMethods()) {
                if (isSkippable(m)) continue;
                String name = m.getName();
                if ("chooseWindowBlurIteration".equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == int.class) {
                    m.setAccessible(true);
                    mBbdChooseIter = m;
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object self = chain.getThisObject();
                        if (hqEnabled && !MODE_LOW.equals(mode) && chain.getArg(0) instanceof Integer lvl
                                && isEligibleBbd(self, null)) {
                            int next = upgradeBlurLevel(lvl);
                            if (next != lvl) {
                                UPGRADED_BBD.put(self, lvl);
                                return chain.proceed(new Object[]{next});
                            }
                        }
                        return chain.proceed();
                    });
                    bbdHits++;
                } else if ("setCustomMaterial".equals(name) && m.getParameterCount() == 1) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object r = chain.proceed();
                        Object self = chain.getThisObject();
                        Object g = chain.getArg(0);
                        if (hqEnabled && !MODE_LOW.equals(mode) && isEligibleBbd(self, g)) {
                            maybeUpgradeBbd(self);
                        }
                        return r;
                    });
                    bbdHits++;
                } else if ("setStyle".equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == int.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object r = chain.proceed();
                        if (hqEnabled && !MODE_LOW.equals(mode) && chain.getArg(0) instanceof Integer st && st >= 0) {
                            Object self = chain.getThisObject();
                            if (isEligibleBbd(self, null)) {
                                maybeUpgradeBbd(self);
                            }
                        }
                        return r;
                    });
                    bbdHits++;
                } else if ("setBlurRadius".equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == int.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object r = chain.proceed();
                        if (hqEnabled && !MODE_LOW.equals(mode) && chain.getArg(0) instanceof Integer rad && rad > 0) {
                            Object self = chain.getThisObject();
                            if (isEligibleBbd(self, null)) {
                                maybeUpgradeBbd(self);
                            }
                        }
                        return r;
                    });
                    bbdHits++;
                } else if ("setGradient".equals(name) || "setGradientLayers".equals(name)
                        || "setWaveEffect".equals(name) || "setWindowLiquidFusionEnabled".equals(name)) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object r = chain.proceed();
                        Object self = chain.getThisObject();
                        if (self != null && !isEligibleBbd(self, null)) {
                            Integer orig = UPGRADED_BBD.remove(self);
                            if (orig != null && mBbdChooseIter != null) {
                                try {
                                    mBbdChooseIter.invoke(self, orig);
                                } catch (Throwable ignored) {
                                }
                            }
                        }
                        return r;
                    });
                    bbdHits++;
                }
            }
        } catch (Throwable ignored) {
        }

        if (npuHits > 0 || iterHits > 0 || bbdHits > 0) {
            Log.i(TAG, "BlurQuality GPU High-Res ready (npu=" + npuHits + ", iter=" + iterHits
                    + ", sfBbd=" + bbdHits + ", mode=" + mode + ")");
        }
    }

    private static boolean isSkippable(Method m) {
        int mod = m.getModifiers();
        return m.isSynthetic() || m.isBridge() || Modifier.isAbstract(mod) || Modifier.isNative(mod);
    }

    private static int hookIntZeroGate(XposedModule module, String clsName, String methodName) {
        int hits = 0;
        try {
            Class<?> c = Class.forName(clsName);
            for (Method m : c.getDeclaredMethods()) {
                if (isSkippable(m)) continue;
                if (methodName.equals(m.getName()) && m.getParameterCount() == 0 && m.getReturnType() == int.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                            .intercept(chain -> isUltraMode() ? 0 : chain.proceed());
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        return hits;
    }

    private static Object getVviGeometry(Object vvi, boolean sf) {
        if (vvi == null) return null;
        Field f = sf ? fVviSfGeo : fVviBlurGeo;
        if (f == null) return null;
        try {
            return f.get(vvi);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void maybeUpgradeBbd(Object bbd) {
        if (bbd == null || fBbdBlurLevel == null || mBbdChooseIter == null) return;
        try {
            int cur = fBbdBlurLevel.getInt(bbd);
            int next = upgradeBlurLevel(cur);
            if (next != cur) {
                UPGRADED_BBD.put(bbd, cur);
                mBbdChooseIter.invoke(bbd, next);
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isBbdGradient(Object bbd) {
        if (bbd == null) return false;
        try {
            if (fBbdLayersX != null && fBbdLayersX.getBoolean(bbd)) return true;
            if (fBbdLayersY != null && fBbdLayersY.getBoolean(bbd)) return true;
            if (fBbdGradStartX != null && fBbdGradEndX != null
                    && Float.compare(fBbdGradStartX.getFloat(bbd), fBbdGradEndX.getFloat(bbd)) != 0) {
                return true;
            }
            if (fBbdGradStartY != null && fBbdGradEndY != null
                    && Float.compare(fBbdGradStartY.getFloat(bbd), fBbdGradEndY.getFloat(bbd)) != 0) {
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isEligibleBbd(Object bbd, Object geo) {
        if (bbd == null) return false;
        try {
            if (fBbdStyle != null && fBbdStyle.getInt(bbd) < 0) return false;
            if (fBbdPerfLevel != null && fBbdPerfLevel.getInt(bbd) != 1) return false;
            if (fBbdHasFusion != null && fBbdHasFusion.getBoolean(bbd)) return false;
            if (fBbdWaveStyle != null && fBbdWaveStyle.getInt(bbd) >= 0) return false;
            if (isBbdGradient(bbd)) return false;
            if (geo != null && !isEligibleForHighRes(geo, null)) return false;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static int upgradeBlurLevel(int cur) {
        if ((cur & 2) != 0) return cur;
        return (cur & ~1) | 12;
    }

    static void ensureFields(Class<?> gc) {
        if (fieldsReady || gc == null) return;
        synchronized (BlurQuality.class) {
            if (fieldsReady) return;
            fOptKawase = findField(gc, StrVault.s(StrVault.FLD_OPT_KAWASE));
            fBlurLevel = findField(gc, "mBlurLevel");
            fScale = findField(gc, "mScale");
            fUseNpu = findField(gc, "mUseNpu");
            fGeoStyle = findField(gc, "mStyle");
            fGeoWave = findField(gc, "mWaveEffectStyle");
            fVibType = findField(gc, StrVault.s(StrVault.FLD_VIB_TYPE));
            fVibNearest = findField(gc, StrVault.s(StrVault.FLD_VIB_NEAREST));
            fHasFusion = findField(gc, "mHasLiquidFusion");
            fLayersX = findField(gc, StrVault.s(StrVault.FLD_LAYERS_X));
            fLayersY = findField(gc, StrVault.s(StrVault.FLD_LAYERS_Y));
            fGradStart = findField(gc, "mGradientStartPoint");
            fGradEnd = findField(gc, "mGradientEndPoint");
            fUnderlay = findField(gc, StrVault.s(StrVault.FLD_UNDERLAY));
            fieldsReady = true;
        }
    }

    static boolean isGradientGeometry(Object g) {
        if (g == null) return false;
        ensureFields(g.getClass());
        try {
            if (fLayersX != null && fLayersX.getBoolean(g)) return true;
            if (fLayersY != null && fLayersY.getBoolean(g)) return true;
            if (fGradStart != null && fGradEnd != null) {
                Object sp = fGradStart.get(g);
                Object ep = fGradEnd.get(g);
                if (sp instanceof PointF a && ep instanceof PointF b) {
                    if (Float.compare(a.x, b.x) != 0 || Float.compare(a.y, b.y) != 0) return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isEligibleForHighRes(Object g, View curV) {
        if (g == null) return false;
        ensureFields(g.getClass());
        try {
            // mStyle: -2 = unset yet during BlurMaterial.resolve*, -1 = extension blur, >= 0 = material/glass
            if (fGeoStyle != null && fGeoStyle.getInt(g) == -1) return false;
            if (fGeoWave != null && fGeoWave.getInt(g) >= 0) return false;
            // mVibrancyEffectType defaults to -1 (disabled); >= 0 means active vibrancy effect
            if (fVibType != null && fVibType.getInt(g) >= 0) return false;
            if (fHasFusion != null && fHasFusion.getBoolean(g)) return false;
            if (isGradientGeometry(g) || OriginUiBlurBypass.isGradientBlurView(curV)) return false;
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    static boolean isDrawOnUnderlay(Object g) {
        if (g == null) return false;
        ensureFields(g.getClass());
        try {
            return fUnderlay != null && fUnderlay.getBoolean(g);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * Applies glitch-free Dual-Kawase GPU blur quality to any BlurGeometry:
     * - NEVER shrinks mScale (< 1.0f), because mScale is Vivo's visual windowScale zoom transform!
     * - NEVER flips mUseNpu mid-animation on full-screen backdrops (eliminates pull-down background flash/glitch).
     *
     * Quality tiers:
     * - Low: lightweight stock path (zero overhead)
     * - Medium: smooth Dual-Kawase anti-aliasing + bilinear vibrancy sampling
     * - High (default): Medium + high-iteration Kawase passes (mBlurLevel |= 12) + crisp 1.0x foreground cards
     * - Ultra: High + GPU-only NPU bypass from frame 0
     */
    static void apply(Object g, boolean isBackdrop, boolean allowFullRes, View curV) {
        apply(g, isBackdrop, allowFullRes, curV, false);
    }

    static void apply(Object g, boolean isBackdrop, boolean allowFullRes, View curV, boolean force) {
        if (g == null || !hqEnabled || MODE_LOW.equals(mode)) return;
        final int sig = (configGen << 2) | (isBackdrop ? 2 : 0) | (allowFullRes ? 1 : 0);
        ensureFields(g.getClass());
        try {
            if (!force) {
                Integer prev = APPLIED_GEN.get(g);
                if (prev != null && prev == sig) {
                    if (fBlurLevel == null) return;
                    int cur = fBlurLevel.getInt(g);
                    if (upgradeBlurLevel(cur) == cur || !isEligibleForHighRes(g, curV)) return;
                }
            }
            // 1. Kill pixelated nearest-neighbor sampling on vibrancy/glass layers
            if (fVibNearest != null && fVibNearest.getBoolean(g)) {
                fVibNearest.setBoolean(g, false);
            }

            // 2. Enable smooth GPU dual-pass anti-aliasing + native 0.50x/0.25x High-Res Separable Gaussian
            if (isEligibleForHighRes(g, curV)) {
                if (fOptKawase != null && !fOptKawase.getBoolean(g)) {
                    fOptKawase.setBoolean(g, true);
                }
                if (fBlurLevel != null) {
                    int cur = fBlurLevel.getInt(g);
                    int next = upgradeBlurLevel(cur);
                    if (next != cur) {
                        fBlurLevel.setInt(g, next);
                    }
                }
            }

            // 3. Foreground cards only: keep 1.0x unshrunk & GPU-rendered (NEVER shrink or tear down backdrops!)
            if (!isBackdrop && allowFullRes && (MODE_HIGH.equals(mode) || MODE_ULTRA.equals(mode))) {
                if (fUseNpu != null && fUseNpu.getBoolean(g)) {
                    fUseNpu.setBoolean(g, false);
                }
                if (fScale != null) {
                    float cur = fScale.getFloat(g);
                    if (cur <= 0f || cur < 1.0f) {
                        fScale.setFloat(g, 1.0f);
                    }
                }
            }
            APPLIED_GEN.put(g, sig);
        } catch (Throwable ignored) {
        }
    }

    private static Field findField(Class<?> c, String name) {
        for (; c != null; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        return null;
    }
}
