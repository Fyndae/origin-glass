/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 * Upstream base: FucSuperX by LuZe0y (GPL-3.0)
 */
package io.fyndae.originglass;

import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.ProgressBar;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;

/**
 * 系统液态玻璃调节：作用于 SystemUI / 插件主进程内除原子岛以外的全部材质
 * （控制中心、通知中心、通知、锁屏通知等）。原子岛跑在 :island 独立进程，不安装本 Hook。
 *
 * 1. BlurMaterial.resolveGlassEffectBlurGeometryByStyle(geometry, style)：液态玻璃预设 401~434
 *    解析后按倍数缩放模糊 / 饱和 / 染色层 / 折射 / 边缘高光。每个几何对象记住「原值」和「上次写出值」：
 *    解析器没重写的字段从原值重新计算，所以重复解析不会叠乘，倍数改回 1 也能恢复原样。
 * 2. VivoViewImpl.setMaterialCustomized(10 参 / 14 参)：所有自定义材质的汇合点（重载互相转调时只处理最外层）。
 *    style 401~434 用液态玻璃倍数，style 0（控制中心等三层材质）用「样式 0」倍数，其他预设不动。
 *    取不到当前 style 时用该位置最近一次 setMaterialForce 的 style 兜底。
 * 3. getGlassEffectParamsByStyle 内部解析不缩放：OriginUI 取这份参数后会走 setMaterialCustomized(Bundle)，
 *    由 2 统一缩放一次，避免双重生效。
 * 4. 实时生效：记录每个材质最近一次 setMaterialForce / setMaterialCustomized 的原始参数，
 *    配置变更后在 View 线程重放一遍，已显示的界面立即套用新倍数，无需重启 SystemUI。
 * 5. 排除音量面板（按键调出的 VOLUME_OVERLAY 窗口）：其材质保持系统原样，不缩放、不记录。
 * 6. 排除其他系统弹窗（sysglass_excl_other，默认开）：材质所在窗口不是通知栏 / 控制中心 / 锁屏
 *    （NOTIFICATION_SHADE）或状态栏时保持系统原样，例如指纹验证弹窗（BiometricPrompt）、
 *    小窗 / 分屏菜单（Split ListPopMenu）、原子工作台 / 小窗常驻入口（RESIDENT_ENTRANCE）。仍记录原始调用，开关切换可实时生效。
 *    材质设置时 View 还没挂到窗口则先按普通处理，挂上窗口后判定需要排除再用原始参数重放一次。
 * 7. 状态栏胶囊（SbCapsule）的背景视图与音量面板同样处理：它的参数由自己的页面独立调节。
 *
 * 键（远程偏好 / persist.land.*），倍数 1 = 系统原值：
 *   sysglass             1 开 / 0 关（关闭即完全不干预）
 *   sysglass_excl_other  1=排除通知栏 / 控制中心 / 锁屏以外的系统弹窗（默认），0=一并调节
 *   sysglass_tint        染色层不透明度（材质强度）     sysglass_blur     模糊半径
 *   sysglass_sat         饱和度                         sysglass_alpha    最终不透明度
 *   sysglass_refr        折射强度                       sysglass_refr_r   折射范围
 *   sysglass_light       边缘高光强度                   sysglass_light_w  边缘高光宽度
 *   sysglass_zero_tint   样式 0 染色层不透明度          sysglass_zero_blur 样式 0 模糊半径
 *   sysglass_bg_blur     下拉通知 / 控制中心背后的全屏背景模糊（VivoDynamicBlurBg.setBlurRadius，0~1 比例，结果上限 1）
 *   sysglass_bg_no_scale 1=关闭下拉背景缩放（锁定 1.0，消除四周镜像收缩，默认），0=系统原样（独立于 sysglass 总开关）
 */
final class SystemGlass {
    static final String PROP_BG_NO_SCALE = "persist.land.sysglass_bg_no_scale";
    static final String PROP_CC_CUSTOM = "persist.land.cc_custom_style";
    static final String PROP_ADAPTIVE_TINT = "persist.land.sysglass_adaptive_tint";
    static final String PROP_TONE = "persist.land.sysglass_tone";
    static final String PROP_TILE_TINT = "persist.land.sysglass_tile_tint";
    private static final String KEY_BG_NO_SCALE = "sysglass_bg_no_scale";
    private static final String TAG = "OriginGlass";
    private static final int GLASS_MIN = 401, GLASS_MAX = 434;
    private static final int MAX_POS = 8;
    // 与 factor() 下标一一对应
    private static final String[] GEO = {"mBlurRadius", "mSaturation", "mMaskOpacity_1", "mMaskOpacity_2",
            "mMaskOpacity_3", "mFinalOpacity", "mRefractionIntensity", "mRefractionRange", "mLight1Intensity",
            "mLight1StrokeWidth"};
    private static final String[] OPT_FLOATS = {"mDispersionIntensity", "mDispersionSaturation", "mLensRefractionScale",
            "mLight1Rotation", "mLight1Saturation", "mDarkenPercent", "mGainExposure", "mGainContrast"};
    // VivoViewImpl 中各 materialPositionType 对应的几何字段（contentType 0 走窗口模糊缓存）
    private static final String[] POS_GEO = {"mBlurGeometry", "mForegroundBlurGeometry", "mBackgroundBlurGeometry",
            "mAfterBackgroundBlurGeometry", "mAfterForegroundBlurGeometry"};
    private static final ThreadLocal<Boolean> IN_PARAMS = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Integer> C_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<Boolean> SKIP = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Boolean> IN_VOLUME_SCALE = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<View> CURRENT_VIEW = new ThreadLocal<>();
    private static final int TYPE_VOLUME_OVERLAY = 2020; // WindowManager.LayoutParams.TYPE_VOLUME_OVERLAY
    private static final int TYPE_STATUS_BAR = 2000, TYPE_NOTIFICATION_SHADE = 2040;
    private static final int TYPE_TOAST = 2005;
    // 材质所在窗口的分类：普通（通知栏 / 控制中心 / 锁屏 / 状态栏 / 电源与胶囊弹窗）、音量面板、其他系统弹窗、状态栏胶囊、尚未挂到窗口
    private static final int CAT_UNKNOWN = -1, CAT_NORMAL = 0, CAT_VOLUME = 1, CAT_OTHER = 2, CAT_CAPSULE = 3;

    private static final int CC_FILL_RGB = 0xFFFFFFFF;
    private static final int CC_FILL_DARK_RGB = 0xFF2A2E38;
    private static final int CC_TRACK_RGB = 0xFF000000;
    private static final float CC_FILL_ALPHA = 0.90f; // 浅色模式 #E6FFFFFF / 深色模式 #E62A2E38
    private static final float CC_TRACK_ALPHA = 0.15f;
    private static final int CC_ICON_DARK = 0xFF111111;
    private static final int CC_ICON_LIGHT = 0xFFFFFFFF;

    /** 每个 VivoViewImpl 各位置最近一次的原始调用（缩放前）。 */
    private static final class Rec {
        final int[] style = new int[MAX_POS];
        final Object[][] force = new Object[MAX_POS][];
        final Method[] cm = new Method[MAX_POS];
        final Object[][] cargs = new Object[MAX_POS][];

        Rec() {
            Arrays.fill(style, -1);
        }
    }

    /** 几何对象各字段的原值与上次写出值（含光学参数与遮罩层1，杜绝反复叠乘且支持无损热还原）。 */
    private static final class GeoState {
        final float[] orig, out;
        final float[] optOrig, optOut;
        int origMaskColor1, outMaskColor1;
        int origMaskFusion1, outMaskFusion1;
        boolean hasMask1;

        GeoState(int n, int nOpt) {
            orig = new float[n];
            out = new float[n];
            optOrig = new float[nOpt];
            optOut = new float[nOpt];
        }
    }

    private final XposedModule module;
    private volatile boolean on = true, hqBlur = true;
    private volatile float tint = 1, blur = 1, sat = 1, alpha = 1, refr = 1, refrR = 1, light = 1, lightW = 1;
    private volatile float zTint = 1, zBlur = 1;
    private volatile float dispersion = 1, dispSat = 1, lensRefr = 1, lightAngle = 0, darkenMul = 1;
    private volatile float gainExposure = 1, gainContrast = 1, lightSat = 1;
    private volatile String surfaceTone = "auto"; // clear / auto / white / dark
    private volatile float tileTintLevel = 1.0f;  // 0.0 (crystal clear) .. 1.0 (stock) .. 2.0 (strong)
    private volatile int globalBlurFps = 0;
    private volatile boolean ccCustomStyle = false, adaptiveTint = false;
    private volatile float ccFillOpacity = CC_FILL_ALPHA, ccTrackOpacity = CC_TRACK_ALPHA;
    private volatile boolean ccAutoIcon = true, ccSliderRim = true;
    private final java.util.concurrent.ConcurrentHashMap<Class<?>, Integer> classFlagsCache =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final int SCF_FULLSCREEN = 1, SCF_SLIDER_FILL = 2, SCF_SLIDER_TRACK = 4, SCF_POPUP = 8,
            SCF_PROTECTED = 16, SCF_QS_TILE = 32, SCF_FLASHLIGHT = 64;

    private Field[] geo;
    private Field[] optGeo;
    private Field fStyle, fSfGeo, fContentType, fView;
    private Field fNeedGlass;
    private Field fLightColor, fL1LenL, fL1LenR;
    private Field fMaskColor1, fMaskFusion1, fMaskColor2, fMaskFusion2;
    private Method mGlobalBlurFps;
    private final Field[] posGeo = new Field[POS_GEO.length];
    private Method mForce, mGlassCustom, mInnerLight;
    private final Set<ClassLoader> pluginHooked = Collections.newSetFromMap(new WeakHashMap<>());
    private final Map<View, Boolean> ccListenerAttached = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<Object, Boolean> qsTileHelperActive = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View, Boolean> qsTileViewActive = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<View, Boolean> backdropContainers = Collections.synchronizedMap(new WeakHashMap<>());
    private volatile Field fHelperView, fHelperBuilder, fHelperForceCt1;
    private volatile Field fParamBlurRadius, fParamMaskOp1, fParamGroupId;
    private volatile Method mHelperSetActive, mHelperSupportGlass, mBridgeGet, mBridgeRefresh;
    private volatile Method mQsInactiveLight, mQsInactiveDark;

    private final Map<Object, Rec> recs = new WeakHashMap<>();
    private final Map<Object, Integer> cats = new WeakHashMap<>(); // 已挂到窗口的材质 -> 分类
    private final Map<View, Boolean> attachWatch = new WeakHashMap<>(); // 等待挂到窗口后再判定的 View
    private final java.util.Set<String> loggedExcl = java.util.Collections.synchronizedSet(new java.util.HashSet<>());
    private volatile boolean exclOther = false;
    private final Map<Object, GeoState> geoStates = new WeakHashMap<>();
    private final Map<Object, Boolean> upgradedGeos = Collections.synchronizedMap(new WeakHashMap<>());
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable replayAll = this::replayAll;

    // 下拉面板背景模糊：VivoDynamicBlurBg 实例 -> 最近一次系统传入的原始值
    private static volatile SystemGlass instance;
    private volatile float bgBlur = 1;
    // 背景模糊倍数下限：传给 VivoDynamicBlurBg.setBlurRadius 的值变成 0 会导致 SystemUI 崩溃
    private static final float BG_BLUR_MIN = 0.05f;
    private final Map<Object, Float> bgLast = new WeakHashMap<>();
    private volatile Method mBgSet;
    // 关闭下拉面板背景缩放（默认开启，独立于 sysglass 总开关）：VivoDynamicBlurBg 实例 -> 最近一次原始 scale
    private volatile boolean bgNoScale = true;
    private final Map<Object, Float> bgScaleLast = new WeakHashMap<>();
    private volatile Method mBgScaleSet;
    private final Runnable replayBgScaleTask = () -> {
        int n = replayBgScale();
        Log.i(TAG, "system glass bg scale live reapply x" + n + " (noScale=" + bgNoScale + ")");
    };

    SystemGlass(XposedModule module) {
        this.module = module;
    }

    /** SystemUI 及插件的非原子岛进程。 */
    static boolean wants(String process) {
        if (process == null || process.endsWith(":island")) return false;
        return process.startsWith("com.android.systemui") || process.startsWith("com.vivo.systemuiplugin");
    }

    /** 按当前系统玻璃背景模糊倍数换算 VivoDynamicBlurBg.setBlurRadius 的实际有效值。 */
    static float scaleBgBlurRadius(float raw) {
        if (raw <= 0f || Float.isNaN(raw)) return raw;
        SystemGlass sg = instance;
        float k;
        if (sg != null) {
            k = sg.on ? sg.bgBlur : 1f;
        } else if ("0".equals(Conf.get("persist.land.sysglass", "1").trim())) {
            k = 1f;
        } else {
            k = Math.max(BG_BLUR_MIN, num("sysglass_bg_blur", 5f));
        }
        if (k == 1f) return raw;
        return Math.min(1f, Math.max(raw * BG_BLUR_MIN, raw * k));
    }

    void install() throws Throwable {
        instance = this;
        load();
        Conf.subscribe(k -> {
            if (k != null && ((k.startsWith("sysglass") && !"sysglass_panel_fps".equals(k))
                    || k.startsWith("og_vol_") || k.startsWith("cc_slider_") || "cc_custom_style".equals(k)
                    || "og_hq_blur".equals(k) || "og_blur_quality".equals(k)
                    || "og_bg_blur_scale".equals(k) || "og_force_blur".equals(k))) {
                load();
                BlurQuality.reload();
                VolumeGlass.load();
                applyGlobalBlurFps();
                Log.i(TAG, "system glass config changed: " + k);
                if (KEY_BG_NO_SCALE.equals(k)) {
                    main.removeCallbacks(replayBgScaleTask);
                    main.post(replayBgScaleTask);
                    return;
                }
                main.removeCallbacks(replayAll); // 连续拖动滑块时合并为一次重放
                main.postDelayed(replayAll, 30);
            }
        });

        Class<?> bm = Class.forName("android.view.blur.BlurMaterial");
        Method resolve = null, resolveBlur = null, params = null;
        for (Method x : bm.getDeclaredMethods()) {
            if (!Modifier.isStatic(x.getModifiers())) continue;
            if (x.getName().equals("resolveGlassEffectBlurGeometryByStyle") && x.getParameterCount() == 2) resolve = x;
            else if (x.getName().equals("resolveBlurGeometryByStyle") && x.getParameterCount() == 2) resolveBlur = x;
            else if (x.getName().equals("getGlassEffectParamsByStyle") && x.getParameterCount() == 1) params = x;
        }
        if (resolve == null) throw new NoSuchMethodException("resolveGlassEffectBlurGeometryByStyle");

        Class<?> gc = resolve.getParameterTypes()[0];
        geo = new Field[GEO.length];
        for (int i = 0; i < GEO.length; i++) {
            try {
                Field f = gc.getField(GEO[i]);
                if (f.getType() == float.class) geo[i] = f;
            } catch (NoSuchFieldException ignored) {
            }
        }
        try {
            fStyle = gc.getField("mStyle");
        } catch (NoSuchFieldException ignored) {
        }
        BlurQuality.ensureFields(gc);
        fNeedGlass = findField(gc, "mNeedGlassEffect");
        if (fNeedGlass == null) fNeedGlass = findField(gc, "mNeedGlass");
        fLightColor = findField(gc, "mLight1Color");
        fL1LenL = findField(gc, StrVault.s(StrVault.FLD_L1_LEN_L));
        fL1LenR = findField(gc, StrVault.s(StrVault.FLD_L1_LEN_R));
        fMaskColor1 = findField(gc, "mMaskColor_1");
        fMaskFusion1 = findField(gc, "mMaskFusion_1");
        fMaskColor2 = findField(gc, "mMaskColor_2");
        fMaskFusion2 = findField(gc, "mMaskFusion_2");
        optGeo = new Field[OPT_FLOATS.length];
        for (int i = 0; i < OPT_FLOATS.length; i++) {
            Field f = findField(gc, OPT_FLOATS[i]);
            if (f != null && f.getType() == float.class) optGeo[i] = f;
        }
        try {
            Class<?> brc = Class.forName("com.vivo.blur.VivoBlurRenderController");
            mGlobalBlurFps = findMethod(brc, "setGlobalBlurFrameRate", int.class);
        } catch (Throwable ignored) {
        }
        applyGlobalBlurFps();

        module.hook(resolve).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object g = chain.getArg(0);
            Object s = chain.getArg(1);
            if (IN_PARAMS.get() || g == null || !(s instanceof Integer)) return chain.proceed();
            int style = (Integer) s;
            if (style < GLASS_MIN || style > GLASS_MAX) return chain.proceed();
            Object r = chain.proceed();
            if (SKIP.get()) {
                restore(g);
                return r;
            }
            View curV = CURRENT_VIEW.get();
            if (curV != null && VolumeGlass.isVolumeProgressView(curV)) {
                restore(g);
                return r;
            }
            if (curV != null && isCcSliderProgress(curV)) {
                restore(g);
                if (ccCustomStyle) {
                    forceProgressFillGeometry(g, curV);
                }
                return r;
            }
            Float textBlur = NcTextGlass.applyingBlur();
            if (textBlur == null) {
                scale(g);
                if (adaptiveTint) guardDarkModePopupMask(g, curV);
            } else if (geo[0] != null && textBlur != 1f) {
                geo[0].setFloat(g, geo[0].getFloat(g) * textBlur);
            }
            return r;
        });

        if (resolveBlur != null) {
            module.hook(resolveBlur).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Object g = chain.getArg(0);
                Object s = chain.getArg(1);
                Object r = chain.proceed();
                if (IN_PARAMS.get() || SKIP.get() || g == null || !(s instanceof Integer style)) return r;
                if (style <= 0 || (style >= GLASS_MIN && style <= GLASS_MAX)) return r;
                if (!on && !IN_VOLUME_SCALE.get()) return r;
                View curV = CURRENT_VIEW.get();
                boolean full = isFullScreenView(null, curV);
                if (hqBlur) BlurQuality.apply(g, full, !full, curV, true);
                if (!ccCustomStyle || isProtectedFrosted(curV, g)) {
                    return r;
                }
                upgradeFrostedGeometry(g, curV, style);
                return r;
            });
        }

        if (params != null) {
            module.hook(params).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                boolean prev = IN_PARAMS.get();
                IN_PARAMS.set(true);
                try {
                    return chain.proceed();
                } finally {
                    IN_PARAMS.set(prev);
                }
            });
        }

        Class<?> vi = Class.forName("android.view.VivoViewImpl");
        fSfGeo = findField(vi, "mSFBlurGeometryCache");
        fContentType = findField(vi, "mMaterialContentType");
        fView = findField(vi, "mView");
        for (int i = 0; i < POS_GEO.length; i++) posGeo[i] = findField(vi, POS_GEO[i]);
        try {
            mGlassCustom = View.class.getMethod("setGlassEffectCustomized", float.class, float.class);
            mInnerLight = View.class.getMethod("setGlassEffectInnerStrokeLight",
                    int.class, float.class, float.class, float.class, float.class, int.class, float.class);
        } catch (Throwable ignored) {
        }
        hookWindowAndBackdropBlur(vi);
        hookMaterialRegion(vi);
        int n = hookCustomized(vi);
        hookForce(vi);
        int rn = hookBlurRenderNode();
        Log.i(TAG, "system glass hooks installed (customized x" + n + ", renderNode x" + rn + ", live reapply)");
    }

    private void hookWindowAndBackdropBlur(Class<?> vi) {
        Method mWinBlur = findMethod(vi, "setWindowBlurEffect", int.class, boolean.class);
        if (mWinBlur != null) {
            module.hook(mWinBlur).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                View prevV = CURRENT_VIEW.get();
                View v = viewOf(chain.getThisObject());
                CURRENT_VIEW.set(v);
                boolean prevSkip = SKIP.get();
                int cat = category(chain.getThisObject());
                if (skip(cat)) SKIP.set(true);
                try {
                    return chain.proceed();
                } finally {
                    SKIP.set(prevSkip);
                    CURRENT_VIEW.set(prevV);
                }
            });
        }
        for (Method m : vi.getDeclaredMethods()) {
            if (!"setBackdropBlurEffect".equals(m.getName())) continue;
            if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
            int pc = m.getParameterCount();
            if (pc != 7 && pc != 8 && pc != 9) continue;
            m.setAccessible(true);
            module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                View prevV = CURRENT_VIEW.get();
                View v = viewOf(chain.getThisObject());
                CURRENT_VIEW.set(v);
                boolean prevSkip = SKIP.get();
                int cat = category(chain.getThisObject());
                if (skip(cat)) SKIP.set(true);
                try {
                    return chain.proceed();
                } finally {
                    SKIP.set(prevSkip);
                    CURRENT_VIEW.set(prevV);
                }
            });
        }
    }

    /** SystemUI / Plugin 保守 RenderNode 兜底：绝不触碰音量面板、状态栏胶囊、滑块前景填充与全屏/渐进模糊，仅升级漏网磨砂卡片。 */
    private int hookBlurRenderNode() {
        int hits = 0;
        try {
            Class<?> brCls = Class.forName("android.view.blur.VivoBlurRender");
            for (Method m : brCls.getDeclaredMethods()) {
                if (!"setBlurGeometryToRenderNode".equals(m.getName())) continue;
                if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
                Class<?>[] ps = m.getParameterTypes();
                if (ps.length == 3 && ps[0] == View.class && ps[2] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (chain.getArg(0) instanceof View v) {
                            Object g = chain.getArg(1);
                            if (g != null && hqBlur) {
                                boolean full = isFullScreenView(null, v);
                                BlurQuality.apply(g, full, !full, v, false);
                            }
                            if (ccCustomStyle && on && !SKIP.get()) {
                                maybePromoteSystemRenderNode(v, g);
                            }
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        return hits;
    }

    private void maybePromoteSystemRenderNode(View v, Object g) {
        if (v == null || g == null) return;
        if (Boolean.TRUE.equals(upgradedGeos.get(g))) return;
        try {
            float br = geo[0] != null ? geo[0].getFloat(g) : 0f;
            if (br <= 0.005f) return;
            if (SbCapsule.owns(v) || isVolumeOverlayWindow(v) || isProtectedFrosted(v, g)
                    || (exclOther && isExcludedOtherWindow(v))) {
                upgradedGeos.put(g, Boolean.TRUE);
                return;
            }
            if (hqBlur) BlurQuality.apply(g, false, true, v);
            upgradeFrostedGeometry(g, v, 0);
            upgradedGeos.put(g, Boolean.TRUE);
        } catch (Throwable ignored) {
        }
    }

    private static boolean isVolumeOverlayWindow(View v) {
        if (VolumeGlass.isVolumeView(v)) return true;
        try {
            View root = v.getRootView();
            if (root != null && root.getLayoutParams() instanceof WindowManager.LayoutParams w) {
                return w.type == TYPE_VOLUME_OVERLAY;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean containsIgnoreCase(CharSequence hay, String needleLower) {
        if (hay == null) return false;
        int nLen = needleLower.length();
        int hLen = hay.length();
        if (nLen == 0) return true;
        if (hLen < nLen) return false;
        char first = needleLower.charAt(0);
        int max = hLen - nLen;
        for (int i = 0; i <= max; i++) {
            if (Character.toLowerCase(hay.charAt(i)) != first) continue;
            int j = 1;
            while (j < nLen && Character.toLowerCase(hay.charAt(i + j)) == needleLower.charAt(j)) j++;
            if (j == nLen) return true;
        }
        return false;
    }

    private static boolean isExcludedOtherWindow(View v) {
        try {
            if (!v.isAttachedToWindow()) return false;
            View root = v.getRootView();
            if (root != null && root.getLayoutParams() instanceof WindowManager.LayoutParams w) {
                if (w.type == TYPE_NOTIFICATION_SHADE || w.type == TYPE_STATUS_BAR || w.type == TYPE_TOAST
                        || w.type == 2003 || w.type == 2008 || w.type == 2009 || w.type == 2010 || w.type == 2024) {
                    return false;
                }
                CharSequence title = w.getTitle();
                if (containsIgnoreCase(title, "globalactions") || containsIgnoreCase(title, "power")
                        || containsIgnoreCase(title, "shutdown") || containsIgnoreCase(title, "toast")
                        || containsIgnoreCase(title, "pill")) {
                    return false;
                }
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** SystemUIPlugin ClassLoader 就绪后安装：保护渐进模糊、解锁 QsUtils 色彩模糊、并托管插件内动态背景模糊。 */
    void installPlugin(ClassLoader cl) {
        if (cl == null) return;
        synchronized (pluginHooked) {
            if (!pluginHooked.add(cl)) return;
        }
        try {
            Class<?> beaCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.utils.effect.BlurEffectApplier");
            Method mGrad = findMethod(beaCls, "applyGradientBlur", View.class);
            if (mGrad != null) {
                module.hook(mGrad).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    if (chain.getArg(0) instanceof View v) OriginUiBlurBypass.markGradientBlurView(v);
                    return chain.proceed();
                });
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> qsCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.utils.QsUtils");
            Method mColor = findMethod(qsCls, "colorSupportBlur", int.class, Context.class);
            if (mColor != null) {
                module.hook(mColor).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> on ? Boolean.TRUE : chain.proceed());
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> delegator = cl.loadClass("com.vivo.blur.VivoMaterialBlurDelegator");
            Method mRec = findMethod(delegator, "setRecorderBlurredBackground", View.class, boolean.class);
            if (mRec != null) {
                module.hook(mRec).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    if (BlurQuality.isUltraMode()
                            && Boolean.TRUE.equals(chain.getArg(1))
                            && chain.getArg(0) instanceof View bv
                            && Boolean.TRUE.equals(backdropContainers.get(bv))) {
                        return chain.proceed(new Object[]{bv, Boolean.FALSE});
                    }
                    return chain.proceed();
                });
            }
        } catch (Throwable ignored) {
        }
        installActiveTileGlassHooks(cl);
        for (String cand : new String[]{
                "com.vivo.systemuiplugin.systemui.statusbar.panel.background.VivoDynamicBlurBg",
                "com.vivo.systemuiplugin.systemui.statusbar.blur.VivoDynamicBlurBg"
        }) {
            try {
                hookDynamicBlurBg(cl.loadClass(cand));
                break;
            } catch (Throwable ignored) {
            }
        }
    }

    /** SystemUI 主进程 ClassLoader 就绪后安装：下拉面板背景模糊倍数与背景缩放锁定。 */
    void installSysui(ClassLoader cl) throws Throwable {
        Class<?> c = cl.loadClass("com.vivo.systemui.statusbar.panel.background.VivoDynamicBlurBg");
        hookDynamicBlurBg(c);
    }

    private void registerBackdropContainer(Object bgObj, Field fContainer) {
        if (bgObj == null || fContainer == null) return;
        try {
            Object cv = fContainer.get(bgObj);
            if (cv instanceof View v) backdropContainers.put(v, Boolean.TRUE);
        } catch (Throwable ignored) {
        }
    }

    private void hookDynamicBlurBg(Class<?> c) throws Throwable {
        final Field fContainer = findField(c, "mContainer");
        final Field fForceNoNpu = findField(c, "mForceNotUseNpu");

        Method m = c.getDeclaredMethod("setBlurRadius", float.class);
        m.setAccessible(true);
        module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            registerBackdropContainer(chain.getThisObject(), fContainer);
            Object a = chain.getArg(0);
            if (!(a instanceof Float)) return chain.proceed();
            float raw = (Float) a;
            synchronized (bgLast) {
                bgLast.put(chain.getThisObject(), raw);
            }
            float k = on ? bgBlur : 1f;
            if (k == 1f || raw <= 0f || Float.isNaN(raw)) return chain.proceed();
            return chain.proceed(new Object[]{Math.min(1f, Math.max(raw * BG_BLUR_MIN, raw * k))});
        });
        if (mBgSet == null) mBgSet = m;
        Log.i(TAG, "system glass bg blur hook installed in " + c.getSimpleName());

        try {
            Method mApply = findMethod(c, "applyMaterial");
            if (mApply != null) {
                module.hook(mApply).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object self = chain.getThisObject();
                    registerBackdropContainer(self, fContainer);
                    if (fForceNoNpu != null && self != null) {
                        try {
                            fForceNoNpu.setBoolean(self, BlurQuality.isUltraMode());
                        } catch (Throwable ignored) {
                        }
                    }
                    return chain.proceed();
                });
            }
        } catch (Throwable ignored) {
        }

        try {
            Method mEnScale = findMethod(c, "enableBlurScale");
            if (mEnScale != null && mEnScale.getReturnType() == boolean.class) {
                module.hook(mEnScale).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> bgNoScale ? Boolean.FALSE : chain.proceed());
            }
        } catch (Throwable ignored) {
        }

        try {
            Method ms = findMethod(c, "setMaterialScale", float.class);
            if (ms == null) return;
            module.hook(ms).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                boolean forceOne = false;
                try {
                    Object self = chain.getThisObject();
                    registerBackdropContainer(self, fContainer);
                    Object a = chain.getArg(0);
                    if (self != null && c.isInstance(self) && a instanceof Float) {
                        float raw = (Float) a;
                        if (Float.isFinite(raw)) {
                            synchronized (bgScaleLast) {
                                bgScaleLast.put(self, raw);
                            }
                            forceOne = bgNoScale && raw != 1.0f;
                        }
                    }
                } catch (Throwable t) {
                    Log.w(TAG, "system glass bg scale intercept failed", t);
                }
                return forceOne ? chain.proceed(new Object[]{1.0f}) : chain.proceed();
            });
            if (mBgScaleSet == null) mBgScaleSet = ms;
        } catch (Throwable t) {
            Log.w(TAG, "system glass bg scale hook install failed", t);
        }
    }

    private int replayBg() {
        Method m = mBgSet;
        if (m == null) return 0;
        List<Object> objs = new ArrayList<>();
        List<Float> vals = new ArrayList<>();
        synchronized (bgLast) {
            for (Map.Entry<Object, Float> e : bgLast.entrySet()) {
                Object obj = e.getKey();
                Float val = e.getValue();
                if (obj != null && val != null) {
                    objs.add(obj);
                    vals.add(val);
                }
            }
        }
        for (int i = 0; i < objs.size(); i++) {
            try {
                m.invoke(objs.get(i), vals.get(i)); // 经过上面的 Hook，按新倍数重新设置
            } catch (Throwable t) {
                Log.w(TAG, "system glass bg blur reapply failed", t);
            }
        }
        return objs.size();
    }

    private int replayBgScale() {
        Method m = mBgScaleSet;
        if (m == null) return 0;
        List<Object> objs = new ArrayList<>();
        List<Float> vals = new ArrayList<>();
        synchronized (bgScaleLast) {
            for (Map.Entry<Object, Float> e : bgScaleLast.entrySet()) {
                Object obj = e.getKey();
                Float val = e.getValue();
                if (obj != null && val != null) {
                    objs.add(obj);
                    vals.add(val);
                }
            }
        }
        for (int i = 0; i < objs.size(); i++) {
            try {
                m.invoke(objs.get(i), vals.get(i)); // 经过 Hook，按当前 bgNoScale 实时切换 1.0f 或原值
            } catch (Throwable t) {
                Log.w(TAG, "system glass bg scale reapply failed", t);
            }
        }
        return objs.size();
    }

    private int hookCustomized(Class<?> vi) {
        int count = 0;
        for (Method x : vi.getDeclaredMethods()) {
            String mn = x.getName();
            if (!"setMaterialCustomized".equals(mn) && !"setBlurCustomized".equals(mn)
                    && !"setWindowBlurCustomized".equals(mn)) continue;
            final int n = x.getParameterCount();
            if (n != 10 && n != 13 && n != 14) continue;
            Class<?>[] ps = x.getParameterTypes();
            final int fin = n == 10 ? 8 : 11;
            final int[] ops = n == 10 ? new int[]{3, 6} : new int[]{3, 6, 9};
            if (ps[0] != float.class || ps[1] != float.class || ps[fin] != float.class) continue;
            boolean opsOk = true;
            for (int idx : ops) if (ps[idx] != float.class) { opsOk = false; break; }
            if (!opsOk) continue;
            final Method mx = x;
            final boolean isDirectBlur = !"setMaterialCustomized".equals(mn);
            mx.setAccessible(true);
            module.hook(x).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                int depth = C_DEPTH.get();
                if (depth > 0) return chain.proceed(); // 外层已处理，重载内部转调不再缩放
                C_DEPTH.set(1);
                Object self = chain.getThisObject();
                View v = viewOf(self);
                View prevV = CURRENT_VIEW.get();
                CURRENT_VIEW.set(v);
                try {
                    int pos = 0;
                    if (n == 14 && chain.getArg(13) instanceof Integer) pos = (Integer) chain.getArg(13);
                    int cat = category(self);
                    if (cat == CAT_CAPSULE) return skipping(chain);
                    int style = styleOf(self, pos);
                    if (style < 0) style = lastStyle(self, pos);
                    boolean glass = style >= GLASS_MIN && style <= GLASS_MAX;
                    boolean frosted = style > 0 && style < GLASS_MIN;
                    if (!glass && !frosted && style != 0 && !isDirectBlur) return chain.proceed();
                    if (!isDirectBlur) recordCustom(self, pos, mx, chain.getArgs().toArray());

                    boolean floatVol = VolumeGlass.isVolumeProgressView(v);
                    if (cat == CAT_VOLUME || floatVol) {
                        if (isDirectBlur) return chain.proceed();
                        if (!VolumeGlass.isEnabled()) return skipping(chain);
                        // 音量填充条与轨道保持 100% 原生默认外观，绝不覆盖填充或额外描边
                        if (floatVol || VolumeGlass.isExpandedVolumeGroove(v)) {
                            return chain.proceed();
                        }
                        Object[] a = chain.getArgs().toArray();
                        float vb = VolumeGlass.blurFactor(), vt = VolumeGlass.tintFactor();
                        if (vb == 1f && vt == 1f) return chain.proceed();
                        a[0] = (Float) a[0] * vb;
                        for (int i : ops) a[i] = Math.min(1f, (Float) a[i] * vt);
                        return chain.proceed(a);
                    }
                    if (skip(cat)) return skipping(chain);
                    if (!on) return chain.proceed();

                    boolean gradView = OriginUiBlurBypass.isGradientBlurView(v);
                    Object[] rawArgs = chain.getArgs().toArray();
                    if (ccCustomStyle) {
                        boolean ccSlider = !gradView && isCcSliderProgress(v);
                        boolean ccTrack = !gradView && !ccSlider && isCcSliderTrack(v);
                        if (ccSlider) {
                            Object[] a = rawArgs.clone();
                            rewriteProgressFillArgs(a, ops, fin, ccFillOpacity, false, isDarkModeView(v));
                            Object r = chain.proceed(a);
                            disableGlassRefractionOnFill(self, pos);
                            ensureCcSliderIconWatcher(v);
                            return r;
                        }
                        if (ccTrack) {
                            Object[] a = rawArgs.clone();
                            float trOp = clamp(ccTrackOpacity * Math.max(0.85f, Math.min(1.25f, zTint)), 0.05f, 0.65f);
                            rewriteDarkTrackArgs(a, ops, fin, trOp);
                            Object r = chain.proceed(a);
                            if (ccSliderRim) {
                                applyLiquidGlassToStyleZero(self, pos, false);
                            }
                            attachCcSliderLayoutWatcher(v);
                            return r;
                        }
                        boolean activeTile = !glass && !isDirectBlur && style == 0 && !gradView && isActiveOpaqueStyleZero(v, rawArgs);
                        if (activeTile) {
                            Object[] a = rawArgs.clone();
                            float effBlur = blur * zBlur;
                            float effTint = tint * zTint;
                            a[0] = clamp(Math.max((Float) a[0], 0.085f) * effBlur, 0.05f, 0.42f);
                            a[1] = clamp(Math.max((Float) a[1], 24f) * sat, -100f, 65f);
                            for (int i : ops) {
                                float origOp = (Float) a[i];
                                if (origOp > 0.05f) {
                                    a[i] = clamp(origOp * Math.min(0.62f, 0.40f * effTint + 0.14f), 0.32f, 0.60f);
                                }
                            }
                            a[fin] = clamp((Float) a[fin] * alpha, 0.70f, 1.0f);
                            Object r = chain.proceed(a);
                            applyLiquidGlassToStyleZero(self, pos, true);
                            return r;
                        }
                    }

                    // 保护控制中心亮度/音量滑块前景填充条：绝不被低 sysglass_alpha / sysglass_tint 压成暗灰泥团或破坏太阳/喇叭图标对比度
                    if (!ccCustomStyle && !gradView && isCcSliderProgress(v)) {
                        if ("auto".equals(surfaceTone) && tileTintLevel == 1f) {
                            return chain.proceed();
                        }
                        Object[] a = rawArgs.clone();
                        if ("clear".equals(surfaceTone)) {
                            for (int i : ops) a[i] = clamp((Float) a[i] * Math.max(0.45f, tileTintLevel * 0.60f), 0.36f, 0.85f);
                        } else if ("white".equals(surfaceTone)) {
                            a[2] = 0xFFFFFFFF;
                            a[4] = 0;
                            a[3] = clamp(0.84f * Math.max(0.65f, tileTintLevel), 0.55f, 0.96f);
                        } else if ("dark".equals(surfaceTone)) {
                            a[2] = 0xFF282D38;
                            a[4] = 0;
                            a[3] = clamp(0.84f * Math.max(0.65f, tileTintLevel), 0.55f, 0.94f);
                            for (int i : ops) if (i != 3) a[i] = 0f;
                        } else {
                            for (int i : ops) a[i] = clamp((Float) a[i] * Math.max(0.55f, tileTintLevel), 0.48f, 0.95f);
                        }
                        a[fin] = Math.max(0.88f, (Float) a[fin]);
                        return chain.proceed(a);
                    }

                    // Pure clear Liquid Glass scaling + unified Surface Tone (Clear / Auto / White / Dark) across BOTH 401-434 & Style 0 tiles/sliders!
                    float kt = glass ? (tint * tileTintLevel) : (tint * zTint * tileTintLevel);
                    float kb = glass ? blur : (blur * zBlur);
                    if (!ccCustomStyle && !glass && style != 0) {
                        return chain.proceed();
                    }
                    boolean customTone = !"auto".equals(surfaceTone);
                    boolean isSliderTrack = !gradView && isCcSliderTrack(v);
                    Object r;
                    if (!customTone && kt == 1f && kb == 1f && sat == 1f && alpha == 1f && (!ccCustomStyle || (!frosted && !isDirectBlur))) {
                        r = chain.proceed();
                    } else {
                        Object[] a = rawArgs.clone();
                        float origBlur = (Float) a[0];
                        if (isDirectBlur && origBlur <= 0.005f) return chain.proceed();
                        a[0] = (ccCustomStyle && (frosted || isDirectBlur) && origBlur < 0.03f)
                                ? clamp(0.08f * kb, 0.04f, 0.40f) : origBlur * kb;
                        a[1] = (Float) a[1] * sat;
                        if ("clear".equals(surfaceTone)) {
                            // Strip milky white/gray mask fog from active tiles, sliders & cards for water-clear iOS 27 glass
                            for (int i : ops) a[i] = Math.min(0.16f, (Float) a[i] * kt * 0.25f);
                            if (a.length > 4 && a[4] instanceof Integer f1 && f1 == 6) a[4] = 0;
                        } else if ("white".equals(surfaceTone)) {
                            a[2] = 0xFFFFFFFF;
                            a[4] = 0;
                            float wOp = clamp(((Float) a[3]) * kt + 0.36f * tileTintLevel, 0f, 0.92f);
                            a[3] = wOp;
                            for (int i : ops) if (i != 3) a[i] = Math.min(1f, (Float) a[i] * kt * 0.35f);
                        } else if ("dark".equals(surfaceTone)) {
                            a[2] = 0xFF0A0C12;
                            a[4] = 0;
                            float dOp = clamp(((Float) a[3]) * kt + 0.40f * tileTintLevel, 0f, 0.92f);
                            a[3] = dOp;
                            for (int i : ops) if (i != 3) a[i] = 0f;
                        } else {
                            for (int i : ops) a[i] = Math.min(1f, (Float) a[i] * kt);
                        }
                        float finAlpha = isSliderTrack ? Math.max(0.65f, alpha) : alpha;
                        a[fin] = Math.min(1f, (Float) a[fin] * finAlpha);
                        r = chain.proceed(a);
                    }
                    if (!glass && ccCustomStyle && (style == 0 || frosted || isDirectBlur)
                            && (cat == CAT_NORMAL || cat == CAT_UNKNOWN)
                            && !gradView && !isFullScreenView(self, v)
                            && !isCcSliderProgress(v) && !isCcSliderTrack(v)) {
                        applyLiquidGlassToStyleZero(self, pos, false);
                    }
                    return r;
                } finally {
                    CURRENT_VIEW.set(prevV);
                    C_DEPTH.set(depth);
                }
            });
            count++;
        }
        return count;
    }

    /** 重写控制中心/音量激活进度填充条：浅色模式保持凝光白，深色模式保持深炭灰填充，关闭折射避免溶入背景。 */
    private void rewriteProgressFillArgs(Object[] a, int[] ops, int fin, float fillOpacity, boolean isVol, boolean darkMode) {
        int fillRgb = darkMode ? CC_FILL_DARK_RGB : CC_FILL_RGB;
        a[0] = isVol ? 0.04f : clamp((Float) a[0], 0.02f, 0.05f);
        a[1] = 0f;
        a[2] = fillRgb;
        a[3] = fillOpacity;
        a[4] = 0; // SrcOver
        a[5] = fillRgb;
        a[6] = 0.0f;
        a[7] = 0;
        if (ops.length >= 3) {
            a[8] = fillRgb;
            a[9] = 0.0f;
            a[10] = 0;
        }
        a[fin] = 1.0f;
    }

    /** 控制中心/音量底层深色玻璃轨道：#26000000 暗色玻璃底衬 + 边缘微弱白光边框。 */
    private void rewriteDarkTrackArgs(Object[] a, int[] ops, int fin, float trackOpacity) {
        float origBlur = (Float) a[0];
        a[0] = clamp(Math.max(origBlur, 0.09f) * Math.max(0.55f, blur * zBlur), 0.05f, 0.34f);
        a[1] = clamp((Float) a[1] * Math.min(sat, 1.15f), -100f, 36f);
        a[2] = CC_TRACK_RGB;
        a[3] = trackOpacity;
        a[4] = 0;
        a[5] = CC_TRACK_RGB;
        a[6] = 0.0f;
        a[7] = 0;
        if (ops.length >= 3) {
            a[8] = CC_TRACK_RGB;
            a[9] = 0.0f;
            a[10] = 0;
        }
        a[fin] = clamp((Float) a[fin] * alpha, 0.85f, 1.0f);
    }

    private void disableGlassRefractionOnFill(Object impl, int pos) {
        try {
            Field f = (pos >= 0 && pos < posGeo.length) ? posGeo[pos] : null;
            Object g = f == null ? null : f.get(impl);
            if (g != null && fNeedGlass != null) {
                fNeedGlass.setBoolean(g, false);
            }
            if (mGlassCustom != null) {
                View v = viewOf(impl);
                if (v != null) mGlassCustom.invoke(v, 0f, 0f);
            }
        } catch (Throwable ignored) {
        }
    }

    /** 控制中心开启态磁贴与常规 Style 0 容器主动补齐液态玻璃折射与边缘高光使其与未开启态磁贴一致。 */
    private void applyLiquidGlassToStyleZero(Object impl, int pos, boolean activeTile) {
        try {
            View v = viewOf(impl);
            if (v == null || OriginUiBlurBypass.isGradientBlurView(v) || isProtectedFrosted(v, null)) return;
            Field f = (pos >= 0 && pos < posGeo.length) ? posGeo[pos] : null;
            Object g = f == null ? null : f.get(impl);
            if (g != null && fNeedGlass != null) {
                fNeedGlass.setBoolean(g, true);
            }
            if (mGlassCustom != null) {
                float baseR = activeTile ? 76f : 95f;
                float baseRg = activeTile ? 22f : 24f;
                mGlassCustom.invoke(v, Math.min(240f, baseR * refr), Math.min(84f, baseRg * refrR));
            }
            if (mInnerLight != null) {
                float baseL = activeTile ? 0.50f : 0.52f;
                mInnerLight.invoke(v, -1, Math.min(1f, baseL * light), 0f, -1f, -1f,
                        Math.max(1, Math.min(8, Math.round(2.4f * lightW))), 0.62f);
            }
        } catch (Throwable ignored) {
        }
    }

    /** setMaterial 的汇合点：记录并在释放时维护 CURRENT_VIEW 以便 resolveBlurGeometryByStyle 精准判定视图。 */
    private void hookForce(Class<?> vi) throws Throwable {
        Method force = vi.getDeclaredMethod("setMaterialForce", int.class, int.class, int.class);
        force.setAccessible(true);
        mForce = force;
        module.hook(force).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            if (NcTextGlass.applyingBlur() != null) return chain.proceed();
            Object[] args = chain.getArgs().toArray();
            Object me = chain.getThisObject();
            View prevV = CURRENT_VIEW.get();
            CURRENT_VIEW.set(viewOf(me));
            try {
                int cat = category(me);
                if (cat == CAT_CAPSULE) {
                    Object r0 = skipping(chain);
                    if (args[2] instanceof Integer) clearRec(me, (Integer) args[2]);
                    return r0;
                }
                Object r;
                if (cat == CAT_VOLUME) {
                    if (VolumeGlass.isEnabled()) {
                        boolean prevVol = IN_VOLUME_SCALE.get();
                        IN_VOLUME_SCALE.set(true);
                        try {
                            r = chain.proceed();
                        } finally {
                            IN_VOLUME_SCALE.set(prevVol);
                        }
                    } else {
                        r = skipping(chain);
                    }
                } else {
                    r = skip(cat) ? skipping(chain) : chain.proceed();
                }
                if (args[0] instanceof Integer && args[2] instanceof Integer) {
                    int style = (Integer) args[0], pos = (Integer) args[2];
                    if (Boolean.TRUE.equals(r) && style >= 0)
                        recordForce(me, pos, args, style);
                    else
                        clearRec(me, pos);
                }
                return r;
            } finally {
                CURRENT_VIEW.set(prevV);
            }
        });
    }

    private boolean skip(int cat) {
        return cat == CAT_CAPSULE || (cat == CAT_VOLUME && !VolumeGlass.isEnabled()) || (cat == CAT_OTHER && exclOther);
    }

    private View viewOf(Object impl) {
        try {
            Object vv = (fView == null || impl == null) ? null : fView.get(impl);
            return vv instanceof View v ? v : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private boolean isActiveQsOpaqueParam(Object p) {
        if (p == null) return false;
        try {
            Field fGid = fParamGroupId;
            if (fGid != null) {
                Object gid = fGid.get(p);
                if (gid instanceof Integer ig && ig == 6001) return true;
            }
            Field fBr = fParamBlurRadius;
            Field fOp1 = fParamMaskOp1;
            if (fBr != null && fOp1 != null) {
                return fBr.getFloat(p) <= 0.001f && fOp1.getFloat(p) >= 0.85f;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private Object inactiveQsParam(boolean darkMode) {
        try {
            Method m = darkMode ? mQsInactiveDark : mQsInactiveLight;
            if (m != null) return m.invoke(null);
        } catch (Throwable ignored) {
        }
        return null;
    }

    private View helperViewOf(Object helper) {
        try {
            Field fv = fHelperView;
            Object mv = (fv != null && helper != null) ? fv.get(helper) : null;
            return mv instanceof View vv ? vv : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * OriginOS 7 开启态控制中心磁贴原生液态玻璃修复（全链路防退化）：
     * 1. 拦截 VivoEffectHelper.setTileActive(true) -> false（放行亮度/音量滑块与手电筒档位条）；
     * 2. 拦截 setLightAndDarkMaterialParam / setMaterialParam，把 getQsActiveMaterialParam() (groupId=6001, style=0 扁平不透明白灰)
     *    替换为原生非激活态液态玻璃参数，杜绝 forceUseContentType1 / updateBlurUiMode / onSceneChanged 覆盖为灰白扁平圆；
     * 3. 拦截 forceUseContentType1(boolean)，对已启用原生液态玻璃的 QS 磁贴跳过 applyBlurBg 退化；
     * 4. 拦截 QSTileAnimHelper.updateBgColor 与旧版 getCircleColorFromParams，杜绝纯蓝/纯灰底色回退。
     */
    private void installActiveTileGlassHooks(ClassLoader cl) {
        int hits = 0;
        try {
            Class<?> paramCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.ui.VivoThreeLayerMaterialParams");
            fParamBlurRadius = findField(paramCls, "blurRadius");
            fParamMaskOp1 = findField(paramCls, "maskOpacity1");
            fParamGroupId = findField(paramCls, "materialGroupId");
            Class<?> ktCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.ui.VivoThreeLayerMaterialParamsKt");
            mQsInactiveLight = findMethod(ktCls, "getQsInActiveMaterialParam");
            mQsInactiveDark = findMethod(ktCls, "getQsInActiveMaterialParamDark");
        } catch (Throwable ignored) {
        }
        try {
            Class<?> ehCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.utils.VivoEffectHelper");
            Field fv = findField(ehCls, "mView");
            Field fb = findField(ehCls, "mBuilder");
            Field fCt1 = findField(ehCls, "mForceUseContentType1");
            Method mSetActive = findMethod(ehCls, "setTileActive", boolean.class);
            Method mSupGlass = findMethod(ehCls, "supportGlass");
            if (fv != null) fHelperView = fv;
            if (fb != null) fHelperBuilder = fb;
            if (fCt1 != null) fHelperForceCt1 = fCt1;
            if (mSupGlass != null) mHelperSupportGlass = mSupGlass;
            if (mSetActive != null) {
                mHelperSetActive = mSetActive;
                module.hook(mSetActive).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object self = chain.getThisObject();
                    boolean wantActive = Boolean.TRUE.equals(chain.getArg(0));
                    View v = helperViewOf(self);
                    if (v != null && isQsTileEffectView(v)) {
                        qsTileHelperActive.put(self, wantActive);
                        qsTileViewActive.put(v, wantActive);
                        if (on && !ccCustomStyle && wantActive) {
                            return chain.proceed(new Object[]{Boolean.FALSE});
                        }
                    }
                    return chain.proceed();
                });
                hits++;
            }
            for (Method m : ehCls.getDeclaredMethods()) {
                if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers())) continue;
                String mn = m.getName();
                if ("setLightAndDarkMaterialParam".equals(mn) && m.getParameterCount() == 3
                        && m.getParameterTypes()[2] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (on && !ccCustomStyle) {
                            View v = helperViewOf(chain.getThisObject());
                            if (v != null && isQsTileEffectView(v)) {
                                Object pL = chain.getArg(0);
                                Object pD = chain.getArg(1);
                                boolean repL = isActiveQsOpaqueParam(pL);
                                boolean repD = isActiveQsOpaqueParam(pD);
                                if (repL || repD) {
                                    Object nL = repL ? inactiveQsParam(false) : pL;
                                    Object nD = repD ? inactiveQsParam(true) : pD;
                                    if (nL != null && nD != null) {
                                        return chain.proceed(new Object[]{nL, nD, chain.getArg(2)});
                                    }
                                }
                            }
                        }
                        return chain.proceed();
                    });
                    hits++;
                } else if ("setMaterialParam".equals(mn) && m.getParameterCount() == 2
                        && m.getParameterTypes()[1] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (on && !ccCustomStyle) {
                            View v = helperViewOf(chain.getThisObject());
                            if (v != null && isQsTileEffectView(v) && isActiveQsOpaqueParam(chain.getArg(0))) {
                                Object sub = inactiveQsParam(isDarkModeView(v));
                                if (sub != null) {
                                    return chain.proceed(new Object[]{sub, chain.getArg(1)});
                                }
                            }
                        }
                        return chain.proceed();
                    });
                    hits++;
                } else if ("forceUseContentType1".equals(mn) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (on && !ccCustomStyle) {
                            Object self = chain.getThisObject();
                            View v = helperViewOf(self);
                            if (v != null && isQsTileEffectView(v)) {
                                boolean glassOk = true;
                                try {
                                    if (mHelperSupportGlass != null) {
                                        glassOk = Boolean.TRUE.equals(mHelperSupportGlass.invoke(self));
                                    }
                                } catch (Throwable ignored) {
                                }
                                if (glassOk) {
                                    try {
                                        if (fHelperForceCt1 != null) {
                                            fHelperForceCt1.setBoolean(self, Boolean.TRUE.equals(chain.getArg(0)));
                                        }
                                    } catch (Throwable ignored) {
                                    }
                                    return null;
                                }
                            }
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> animCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.anim.QSTileAnimHelper");
            for (Method m : animCls.getDeclaredMethods()) {
                if ("updateBgColor".equals(m.getName()) && m.getParameterCount() >= 3
                        && m.getParameterTypes()[0] == View.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (on && !ccCustomStyle && chain.getArg(0) instanceof View bgv && isQsTileEffectView(bgv)) {
                            bgv.setBackgroundColor(0);
                            return null;
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> bfCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.utils.effect.materialsdk.MaterialSdkBridgeFactory");
            Class<?> bCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.utils.effect.materialsdk.MaterialSdkBridge");
            Method mGet = findMethod(bfCls, "getBridge");
            Method mRef = findMethod(bCls, "refreshSceneChanged", Object.class);
            if (mGet != null && mRef != null) {
                mBridgeGet = mGet;
                mBridgeRefresh = mRef;
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> legacyTile = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.tileimpl.VivoQSTileBaseViewImpl");
            final Method mIsAct = findMethod(legacyTile, "isActive");
            for (Method m : legacyTile.getDeclaredMethods()) {
                if ("getCircleColorFromParams".equals(m.getName()) && m.getReturnType() == int.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (on && !ccCustomStyle && mIsAct != null) {
                            try {
                                if (Boolean.TRUE.equals(mIsAct.invoke(chain.getThisObject()))) return 0;
                            } catch (Throwable ignored) {
                            }
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        if (hits > 0) {
            Log.i(TAG, "active QS tile native Liquid Glass hooks installed (" + hits + ")");
        }
    }

    private boolean isQsTileEffectView(View v) {
        if (v == null || isCcSliderProgress(v) || isCcSliderTrack(v)) return false;
        Object cur = v;
        boolean matchedTile = false;
        for (int i = 0; i < 5 && cur instanceof View cv; i++) {
            int fl = sysClassFlags(cv.getClass());
            if ((fl & (SCF_SLIDER_TRACK | SCF_FLASHLIGHT)) != 0) return false;
            if ((fl & SCF_QS_TILE) != 0) matchedTile = true;
            cur = cv.getParent();
        }
        return matchedTile;
    }

    private int replayActiveTileHelpers() {
        Method mSet = mHelperSetActive;
        if (mSet == null) return 0;
        List<Object> helpers = new ArrayList<>();
        List<Boolean> states = new ArrayList<>();
        synchronized (qsTileHelperActive) {
            for (Map.Entry<Object, Boolean> e : qsTileHelperActive.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    helpers.add(e.getKey());
                    states.add(e.getValue());
                }
            }
        }
        int n = 0;
        for (int i = 0; i < helpers.size(); i++) {
            Object h = helpers.get(i);
            boolean realAct = states.get(i);
            try {
                View v = fHelperView != null && fHelperView.get(h) instanceof View vv ? vv : null;
                Runnable task = () -> {
                    try {
                        mSet.invoke(h, realAct);
                        if (fHelperBuilder != null && mBridgeGet != null && mBridgeRefresh != null) {
                            Object b = fHelperBuilder.get(h);
                            if (b != null) {
                                Object bridge = mBridgeGet.invoke(null);
                                if (bridge != null) mBridgeRefresh.invoke(bridge, b);
                            }
                        }
                        if (v != null) v.invalidate();
                    } catch (Throwable ignored) {
                    }
                };
                if (v != null) v.post(task);
                else main.post(task);
                n++;
            } catch (Throwable ignored) {
            }
        }
        return n;
    }

    private boolean isCcSliderProgress(View v) {
        if (v == null) return false;
        if ("ProgressView".equals(v.getTag()) || v instanceof ProgressBar) return true;
        boolean looksLikeFill = (sysClassFlags(v.getClass()) & SCF_SLIDER_FILL) != 0;
        if (!looksLikeFill) {
            try {
                int id = v.getId();
                if (id != View.NO_ID) {
                    String entry = v.getResources().getResourceEntryName(id).toLowerCase(Locale.US);
                    if (entry.contains("progress") || entry.contains("seek_fill")) looksLikeFill = true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (!looksLikeFill) return false;
        Object p = v.getParent();
        for (int i = 0; i < 4 && p instanceof View pv; i++) {
            if ((sysClassFlags(pv.getClass()) & SCF_SLIDER_TRACK) != 0) return true;
            p = pv.getParent();
        }
        return false;
    }

    private boolean isCcSliderTrack(View v) {
        if (v == null) return false;
        int fl = sysClassFlags(v.getClass());
        if ((fl & SCF_SLIDER_TRACK) == 0) return false;
        return v instanceof ViewGroup || v.getClass().getSimpleName().contains("SeekBar");
    }

    private static boolean isLightColor(int c) {
        return (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) >= 175000;
    }

    private boolean isActiveOpaqueStyleZero(View v, Object[] raw) {
        if (raw == null || raw.length < 10) return false;
        if (v != null && isCcSliderTrack(v)) return false;
        float blurVal = raw[0] instanceof Float f ? f : -1f;
        int col1 = raw[2] instanceof Integer c ? c : 0;
        float op1 = raw[3] instanceof Float f ? f : 0f;
        int fus1 = raw[4] instanceof Integer i ? i : 0;
        int col2 = raw[5] instanceof Integer c ? c : 0;
        float op2 = raw[6] instanceof Float f ? f : 0f;
        if (!isLightColor(col1) && !isLightColor(col2)) return false;
        if (fus1 == 6 && op1 >= 0.65f && op2 >= 0.52f) return true;
        return blurVal <= 0.01f && (op1 >= 0.68f || op2 >= 0.65f);
    }

    private int sysClassFlags(Class<?> c) {
        Integer cached = classFlagsCache.get(c);
        if (cached != null) return cached;
        String cn = c.getName().toLowerCase(Locale.US);
        int fl = 0;
        if (cn.contains("vivodynamicblur") || cn.contains("transitionblur")) fl |= SCF_FULLSCREEN;
        if (cn.contains("vivoeffectsimpleview") || cn.contains("progressview")) fl |= SCF_SLIDER_FILL;
        if (cn.contains("vivoqsseekbar") || cn.contains("seekbar")
                || cn.contains("brightnessslider") || cn.contains("volumeslider")) fl |= SCF_SLIDER_TRACK;
        if (cn.contains("popup") || cn.contains("menu") || cn.contains("dialog") || cn.contains("alert")) fl |= SCF_POPUP;
        if (cn.contains("vtip") || cn.contains("biometric") || cn.contains("authcontainer")
                || cn.contains("credential") || cn.contains("fingerprint") || cn.contains("faceui")) fl |= SCF_PROTECTED;
        if (cn.contains("qstile") || cn.contains("tileview") || cn.contains("footerbutton")
                || cn.contains("connectgroup")) fl |= SCF_QS_TILE;
        if (cn.contains("flashlight")) fl |= SCF_FLASHLIGHT;
        classFlagsCache.put(c, fl);
        return fl;
    }

    private boolean isFullScreenView(Object impl, View view) {
        if (view != null) {
            if (Boolean.TRUE.equals(backdropContainers.get(view))) return true;
            if ((sysClassFlags(view.getClass()) & SCF_FULLSCREEN) != 0) return true;
            try {
                int vw = view.getWidth(), vh = view.getHeight();
                if (vw > 0 && vh > 0) {
                    android.util.DisplayMetrics dm = view.getResources().getDisplayMetrics();
                    if (dm != null && vw >= dm.widthPixels * 0.90f && vh >= dm.heightPixels * 0.85f) return true;
                }
            } catch (Throwable ignored) {
            }
        }
        if (impl != null && fContentType != null) {
            try {
                int[] cts = (int[]) fContentType.get(impl);
                if (cts != null && cts.length > 0 && cts[0] == 3) return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    private boolean isProtectedFrosted(View v, Object geoObj) {
        if (OriginUiBlurBypass.isGradientBlurView(v)) return true;
        if (geoObj != null) {
            try {
                if (BlurQuality.isGradientGeometry(geoObj)) return true;
                if (BlurQuality.isDrawOnUnderlay(geoObj)) return true;
                if (fNeedGlass != null && fNeedGlass.getBoolean(geoObj)) return true;
            } catch (Throwable ignored) {
            }
        }
        if (v == null) return false;
        if (isCcSliderProgress(v) || (v instanceof ProgressBar)
                || VolumeGlass.isVolumeProgressView(v) || VolumeGlass.isExpandedVolumeGroove(v)) {
            return true;
        }
        if (isFullScreenView(null, v)) return true;
        return (sysClassFlags(v.getClass()) & SCF_PROTECTED) != 0;
    }

    private void upgradeFrostedGeometry(Object g, View curV, int style) {
        if (fNeedGlass == null) return;
        try {
            if (fNeedGlass.getBoolean(g)) return;
            boolean vol = IN_VOLUME_SCALE.get();
            float kBlur = vol ? VolumeGlass.blurFactor() : blur;
            float kTint = vol ? VolumeGlass.tintFactor() : tint;
            float kRefr = vol ? VolumeGlass.refrFactor() : refr;
            float kRefrR = vol ? VolumeGlass.refrFactor() : refrR;
            float kLight = vol ? VolumeGlass.lightFactor() : light;
            float kLightW = vol ? VolumeGlass.lightFactor() : lightW;

            fNeedGlass.setBoolean(g, true);
            if (geo[0] != null) geo[0].setFloat(g, clamp(Math.max(geo[0].getFloat(g), 0.06f) * kBlur, 0f, 1.0f));
            for (int idx = 2; idx <= 4; idx++) {
                if (geo[idx] != null) {
                    float origOp = geo[idx].getFloat(g);
                    if (origOp > 0.01f) {
                        // 将厚重不透明磨砂底压低为通透液态玻璃染色，保留文字可读性
                        float capped = origOp >= 0.72f ? Math.min(origOp * 0.62f, 0.56f) : origOp;
                        geo[idx].setFloat(g, clamp(capped * kTint, 0f, 0.85f));
                    }
                }
            }
            if (geo[6] != null) geo[6].setFloat(g, clamp(88f * kRefr, 0f, 200f));
            if (geo[7] != null) geo[7].setFloat(g, clamp(24f * kRefrR, 0f, 64f));
            if (fLightColor != null) fLightColor.setInt(g, -1);
            if (geo[8] != null) geo[8].setFloat(g, clamp(0.44f * kLight, 0f, 0.88f));
            if (geo[9] != null) geo[9].setFloat(g, clamp(2.2f * kLightW, 0.8f, 4.5f));
            if (fL1LenL != null) fL1LenL.setFloat(g, -1f);
            if (fL1LenR != null) fL1LenR.setFloat(g, -1f);
            applyOpticsFields(g, vol);
            if (adaptiveTint) guardDarkModePopupMask(g, curV);
        } catch (Throwable ignored) {
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /**
     * 材质所在窗口的分类，挂到窗口后缓存。还没挂到窗口时无法判断：返回 CAT_UNKNOWN（按普通处理），
     * 并在挂上窗口时重新判定，需要排除就用记录的原始参数重放一次，撤销已经套上的倍数。
     */
    private int category(Object impl) {
        synchronized (cats) {
            Integer c = cats.get(impl);
            if (c != null) return c;
        }
        try {
            Object vv = fView == null ? null : fView.get(impl);
            if (!(vv instanceof View)) return CAT_NORMAL;
            if (SbCapsule.owns(vv)) return CAT_CAPSULE; // 状态栏胶囊：参数完全独立，不套用倍数
            View v = (View) vv;
            // 音量面板/侧边音量条在 attach 之前就会初始化材质：先按类层级直接判定为 CAT_VOLUME，避免首帧被系统玻璃倍率压白
            if (VolumeGlass.isVolumeView(v)) {
                synchronized (cats) {
                    cats.put(impl, CAT_VOLUME);
                }
                return CAT_VOLUME;
            }
            if (!v.isAttachedToWindow()) {
                watchAttach(impl, v);
                return CAT_UNKNOWN;
            }
            ViewGroup.LayoutParams lp = v.getRootView().getLayoutParams();
            if (!(lp instanceof WindowManager.LayoutParams)) return CAT_UNKNOWN;
            WindowManager.LayoutParams w = (WindowManager.LayoutParams) lp;
            CharSequence titleCs = w.getTitle();
            String clsName = v.getClass().getName();
            boolean powerOrPill = w.type == TYPE_TOAST
                    || w.type == 2003 || w.type == 2008 || w.type == 2009 || w.type == 2010 || w.type == 2024
                    || containsIgnoreCase(titleCs, "globalactions") || containsIgnoreCase(titleCs, "power")
                    || containsIgnoreCase(titleCs, "shutdown") || containsIgnoreCase(titleCs, "toast")
                    || containsIgnoreCase(titleCs, "pill") || containsIgnoreCase(titleCs, "dialog")
                    || containsIgnoreCase(titleCs, "alert") || containsIgnoreCase(titleCs, "usb")
                    || containsIgnoreCase(titleCs, "bluetooth") || containsIgnoreCase(titleCs, "wifi")
                    || containsIgnoreCase(titleCs, "panel")
                    || containsIgnoreCase(clsName, "globalaction") || containsIgnoreCase(clsName, "shutdown")
                    || containsIgnoreCase(clsName, "power") || containsIgnoreCase(clsName, "dialog");
            int cat = w.type == TYPE_VOLUME_OVERLAY ? CAT_VOLUME
                    : (w.type == TYPE_NOTIFICATION_SHADE || w.type == TYPE_STATUS_BAR || powerOrPill)
                    ? CAT_NORMAL : CAT_OTHER;
            synchronized (cats) {
                cats.put(impl, cat);
            }
            if (cat == CAT_CAPSULE) {
                synchronized (recs) {
                    recs.remove(impl);
                }
            }
            if (cat != CAT_NORMAL) {
                String title = String.valueOf(titleCs);
                int taskIdx = title.indexOf(" of Task=");
                if (taskIdx > 0) title = title.substring(0, taskIdx);
                if (loggedExcl.add(cat + "|" + w.type + "|" + title))
                    Log.i(TAG, "system glass " + (cat == CAT_VOLUME ? "volume panel" : "other window")
                            + ": type=" + w.type + " title=" + title + " view=" + clsName);
            }
            return cat;
        } catch (Throwable t) {
            return CAT_NORMAL;
        }
    }

    private void watchAttach(Object impl, View v) {
        synchronized (attachWatch) {
            if (attachWatch.put(v, Boolean.TRUE) != null) return;
        }
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View x) {
                x.removeOnAttachStateChangeListener(this);
                synchronized (attachWatch) {
                    attachWatch.remove(x);
                }
                Rec snap;
                synchronized (recs) {
                    snap = copy(recs.get(impl)); // 先取快照
                }
                int newCat = category(impl);
                if (snap != null && (skip(newCat) || newCat == CAT_VOLUME)) x.post(() -> replay(impl, x, snap));
            }

            @Override
            public void onViewDetachedFromWindow(View x) {
            }
        });
    }

    /** 复制一份记录；没有任何可重放的调用时返回 null。调用方持有 recs 锁。 */
    private static Rec copy(Rec src) {
        if (src == null) return null;
        Rec cp = new Rec();
        boolean any = false;
        for (int p = 0; p < MAX_POS; p++) {
            cp.style[p] = src.style[p];
            cp.force[p] = src.force[p];
            cp.cm[p] = src.cm[p];
            cp.cargs[p] = src.cargs[p];
            any |= src.force[p] != null || src.cargs[p] != null;
        }
        return any ? cp : null;
    }

    private static Object skipping(io.github.libxposed.api.XposedInterface.Chain chain) throws Throwable {
        boolean prev = SKIP.get();
        SKIP.set(true);
        try {
            return chain.proceed();
        } finally {
            SKIP.set(prev);
        }
    }

    private int styleOf(Object impl, int pos) {
        try {
            int ct = -1;
            Object arr = fContentType == null ? null : fContentType.get(impl);
            if (arr instanceof int[] && pos >= 0 && pos < ((int[]) arr).length) ct = ((int[]) arr)[pos];
            Field f;
            if (ct == 0) f = fSfGeo;
            else f = pos >= 0 && pos < posGeo.length ? posGeo[pos] : null;
            Object g = f == null ? null : f.get(impl);
            return g == null || fStyle == null ? -1 : fStyle.getInt(g);
        } catch (Throwable t) {
            return -1;
        }
    }

    /** 按「原值 × 当前倍数」幂等写回（含光学参数与遮罩底色）：绝不叠乘，切回默认/自动可 100% 无损恢复原样。 */
    private void scale(Object g) {
        View curV = CURRENT_VIEW.get();
        boolean vol = IN_VOLUME_SCALE.get();
        if (hqBlur && (on || vol)) {
            boolean full = isFullScreenView(null, curV);
            BlurQuality.apply(g, full, !full, curV, true);
        }
        if (!vol && !on) {
            restore(g);
            return;
        }
        boolean activeQsTile = !vol && curV != null && Boolean.TRUE.equals(qsTileViewActive.get(curV));
        synchronized (geoStates) {
            GeoState st = geoStates.get(g);
            boolean fresh = st == null;
            if (fresh) st = new GeoState(geo.length, optGeo.length);
            for (int i = 0; i < geo.length; i++) {
                Field f = geo[i];
                if (f == null) continue;
                try {
                    float now = f.getFloat(g);
                    float orig = !fresh && Float.compare(now, st.out[i]) == 0 ? st.orig[i] : now;
                    float v = orig * (vol ? volumeFactor(i) : factor(i));
                    if (!vol && on) {
                        if ("clear".equals(surfaceTone)) {
                            if (i >= 2 && i <= 4) v = Math.min(0.14f, v * 0.25f);
                        } else if ("white".equals(surfaceTone)) {
                            if (i == 2) v = clamp(v + 0.34f * tileTintLevel, 0f, 0.90f);
                            else if (i == 3) v *= 0.35f;
                            else if (i == 4) v = 0f;
                        } else if ("dark".equals(surfaceTone)) {
                            if (i == 2) v = clamp(v + 0.38f * tileTintLevel, 0f, 0.90f);
                            else if (i == 3 || i == 4) v = 0f;
                        }
                        if (activeQsTile && i == 8) {
                            v = Math.min(1f, v * 1.15f);
                        }
                    }
                    if ((i >= 2 && i <= 5) || i == 8) v = Math.min(1f, v);
                    if (Float.compare(v, now) != 0) f.setFloat(g, v);
                    st.orig[i] = orig;
                    st.out[i] = v;
                } catch (Throwable ignored) {
                }
            }
            if (fMaskColor1 != null && fMaskFusion1 != null) {
                try {
                    int nowCol = fMaskColor1.getInt(g);
                    int nowFus = fMaskFusion1.getInt(g);
                    int origCol = !fresh && st.hasMask1 && nowCol == st.outMaskColor1 ? st.origMaskColor1 : nowCol;
                    int origFus = !fresh && st.hasMask1 && nowFus == st.outMaskFusion1 ? st.origMaskFusion1 : nowFus;
                    int outCol = origCol, outFus = origFus;
                    if (!vol && on) {
                        if ("clear".equals(surfaceTone)) {
                            if (outFus == 6) outFus = 0;
                        } else if ("white".equals(surfaceTone)) {
                            outCol = 0xFFFFFFFF;
                            outFus = 0;
                        } else if ("dark".equals(surfaceTone)) {
                            outCol = 0xFF0A0C12;
                            outFus = 0;
                        }
                    }
                    if (outCol != nowCol) fMaskColor1.setInt(g, outCol);
                    if (outFus != nowFus) fMaskFusion1.setInt(g, outFus);
                    st.origMaskColor1 = origCol;
                    st.outMaskColor1 = outCol;
                    st.origMaskFusion1 = origFus;
                    st.outMaskFusion1 = outFus;
                    st.hasMask1 = true;
                } catch (Throwable ignored) {
                }
            }
            for (int j = 0; j < optGeo.length; j++) {
                Field f = optGeo[j];
                if (f == null) continue;
                try {
                    float now = f.getFloat(g);
                    float orig = !fresh && Float.compare(now, st.optOut[j]) == 0 ? st.optOrig[j] : now;
                    float v = computeOpticValue(j, orig, vol);
                    if (Float.compare(v, now) != 0) f.setFloat(g, v);
                    st.optOrig[j] = orig;
                    st.optOut[j] = v;
                } catch (Throwable ignored) {
                }
            }
            if (fresh) geoStates.put(g, st);
        }
    }

    private float computeOpticValue(int j, float orig, boolean vol) {
        if (vol) {
            if (!VolumeGlass.isEnabled()) return orig;
            if (j == 0) {
                float vd = VolumeGlass.dispersionFactor();
                return vd != 1f ? clamp((orig > 0f ? orig : 0.16f) * vd, 0f, 1.5f) : orig;
            }
            if (j == 2) {
                float vl = VolumeGlass.lensFactor();
                return vl != 1f ? clamp((orig > 0f ? orig : 0.18f) * vl, 0f, 1.5f) : orig;
            }
            return orig;
        }
        if (!on) return orig;
        return switch (j) {
            case 0 -> dispersion != 1f ? clamp((orig > 0f ? orig : 0.18f) * dispersion, 0f, 1.5f) : orig;
            case 1 -> dispSat != 1f ? clamp((orig > 0f ? orig : 1.0f) * dispSat, 0f, 3.0f) : orig;
            case 2 -> lensRefr != 1f ? clamp((orig > 0f ? orig : 0.20f) * lensRefr, 0f, 1.5f) : orig;
            case 3 -> lightAngle != 0f ? lightAngle : orig;
            case 4 -> lightSat != 1f ? clamp((orig > 0f ? orig : 0.50f) * lightSat, 0f, 2.0f) : orig;
            case 5 -> darkenMul != 1f ? clamp((orig > 0f ? orig : 0.15f) * darkenMul, 0f, 0.95f) : orig;
            case 6 -> gainExposure != 1f ? clamp(gainExposure, 0.50f, 1.50f) : orig;
            case 7 -> gainContrast != 1f ? clamp(gainContrast, 0.50f, 1.50f) : orig;
            default -> orig;
        };
    }

    private void applyOpticsFields(Object g, boolean vol) {
        if (g == null) return;
        try {
            for (int j = 0; j < optGeo.length; j++) {
                Field f = optGeo[j];
                if (f == null) continue;
                float orig = f.getFloat(g);
                float v = computeOpticValue(j, orig, vol);
                if (Float.compare(v, orig) != 0) f.setFloat(g, v);
            }
            if (!vol && on) {
                if ("clear".equals(surfaceTone)) {
                    if (fMaskFusion1 != null && fMaskFusion1.getInt(g) == 6) fMaskFusion1.setInt(g, 0);
                    for (int idx = 2; idx <= 4; idx++) {
                        if (geo[idx] != null) geo[idx].setFloat(g, Math.min(0.14f, geo[idx].getFloat(g) * 0.25f));
                    }
                } else if ("white".equals(surfaceTone)) {
                    if (fMaskColor1 != null) fMaskColor1.setInt(g, 0xFFFFFFFF);
                    if (fMaskFusion1 != null) fMaskFusion1.setInt(g, 0);
                    if (geo[2] != null) geo[2].setFloat(g, clamp(geo[2].getFloat(g) + 0.34f * tileTintLevel, 0f, 0.90f));
                    if (geo[3] != null) geo[3].setFloat(g, geo[3].getFloat(g) * 0.35f);
                } else if ("dark".equals(surfaceTone)) {
                    if (fMaskColor1 != null) fMaskColor1.setInt(g, 0xFF0A0C12);
                    if (fMaskFusion1 != null) fMaskFusion1.setInt(g, 0);
                    if (geo[2] != null) geo[2].setFloat(g, clamp(geo[2].getFloat(g) + 0.38f * tileTintLevel, 0f, 0.90f));
                    if (geo[3] != null) geo[3].setFloat(g, 0f);
                    if (geo[4] != null) geo[4].setFloat(g, 0f);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void applyGlobalBlurFps() {
        if (mGlobalBlurFps == null || globalBlurFps <= 0) return;
        try {
            mGlobalBlurFps.invoke(null, globalBlurFps);
        } catch (Throwable ignored) {
        }
    }

    private void applyHqBlur(Object g) {
        BlurQuality.apply(g, false, true, CURRENT_VIEW.get());
    }

    private static float volumeFactor(int i) {
        if (!VolumeGlass.isEnabled()) return 1f;
        switch (i) {
            case 0: return VolumeGlass.blurFactor();
            case 2: case 3: case 4: return VolumeGlass.tintFactor();
            case 6: case 7: return VolumeGlass.refrFactor();
            case 8: case 9: return VolumeGlass.lightFactor();
            default: return 1f;
        }
    }

    /** 排除窗口重放时，若解析器未重写某些先前已被缩放过的字段，从记住的原值还原。 */
    private void restore(Object g) {
        synchronized (geoStates) {
            GeoState st = geoStates.remove(g);
            if (st == null) return;
            for (int i = 0; i < geo.length; i++) {
                Field f = geo[i];
                if (f == null) continue;
                try {
                    float now = f.getFloat(g);
                    if (Float.compare(now, st.out[i]) == 0 && Float.compare(st.orig[i], now) != 0) {
                        f.setFloat(g, st.orig[i]);
                    }
                } catch (Throwable ignored) {
                }
            }
            if (st.hasMask1 && fMaskColor1 != null && fMaskFusion1 != null) {
                try {
                    if (fMaskColor1.getInt(g) == st.outMaskColor1 && st.origMaskColor1 != st.outMaskColor1) {
                        fMaskColor1.setInt(g, st.origMaskColor1);
                    }
                    if (fMaskFusion1.getInt(g) == st.outMaskFusion1 && st.origMaskFusion1 != st.outMaskFusion1) {
                        fMaskFusion1.setInt(g, st.origMaskFusion1);
                    }
                } catch (Throwable ignored) {
                }
            }
            for (int j = 0; j < optGeo.length; j++) {
                Field f = optGeo[j];
                if (f == null) continue;
                try {
                    float now = f.getFloat(g);
                    if (Float.compare(now, st.optOut[j]) == 0 && Float.compare(st.optOrig[j], now) != 0) {
                        f.setFloat(g, st.optOrig[j]);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private float factor(int i) {
        if (!on) return 1f;
        switch (i) {
            case 0: return blur;
            case 1: return sat;
            case 2: case 3: case 4: return tint * tileTintLevel;
            case 5: return alpha;
            case 6: return refr;
            case 7: return refrR;
            case 8: return light;
            case 9: return lightW;
            default: return 1f;
        }
    }

    // ---------------- 记录与实时重放 ----------------

    private Rec rec(Object impl) {
        Rec r = recs.get(impl);
        if (r == null) recs.put(impl, r = new Rec());
        return r;
    }

    private void recordForce(Object impl, int pos, Object[] args, int style) {
        if (pos < 0 || pos >= MAX_POS) return;
        synchronized (recs) {
            Rec r = rec(impl);
            r.style[pos] = style;
            r.force[pos] = args;
            r.cm[pos] = null; // 新预设：之前的自定义参数作废
            r.cargs[pos] = null;
        }
    }

    private void recordCustom(Object impl, int pos, Method m, Object[] args) {
        if (pos < 0 || pos >= MAX_POS) return;
        synchronized (recs) {
            Rec r = rec(impl);
            r.cm[pos] = m;
            r.cargs[pos] = args;
        }
    }

    private void clearRec(Object impl, int pos) {
        if (pos < 0 || pos >= MAX_POS) return;
        synchronized (recs) {
            Rec r = recs.get(impl);
            if (r == null) return;
            r.style[pos] = -1;
            r.force[pos] = null;
            r.cm[pos] = null;
            r.cargs[pos] = null;
        }
    }

    private int lastStyle(Object impl, int pos) {
        if (pos < 0 || pos >= MAX_POS) return -1;
        synchronized (recs) {
            Rec r = recs.get(impl);
            return r == null ? -1 : r.style[pos];
        }
    }

    /** 对所有已记录的材质重走一遍原始调用：经过上面的 Hook 后自然套用新倍数。 */
    private void replayAll() {
        List<Object> impls = new ArrayList<>();
        List<Rec> snaps = new ArrayList<>();
        synchronized (recs) {
            for (Map.Entry<Object, Rec> e : recs.entrySet()) {
                Object key = e.getKey();
                Rec cp = copy(e.getValue());
                if (key != null && cp != null) {
                    impls.add(key);
                    snaps.add(cp);
                }
            }
        }
        int n = 0;
        for (int i = 0; i < impls.size(); i++) {
            Object impl = impls.get(i);
            Rec r = snaps.get(i);
            Object vv;
            try {
                vv = fView == null ? null : fView.get(impl);
            } catch (Throwable t) {
                vv = null;
            }
            if (!(vv instanceof View)) continue;
            View v = (View) vv;
            v.post(() -> replay(impl, v, r));
            n++;
        }
        int bgCount = replayBg();
        int tileCount = replayActiveTileHelpers();
        Log.i(TAG, "system glass live reapply x" + n + ", bg x" + bgCount + ", tiles x" + tileCount);
    }

    private void replay(Object impl, View v, Rec r) {
        for (int p = 0; p < MAX_POS; p++) {
            try {
                if (r.force[p] != null && mForce != null) mForce.invoke(impl, r.force[p]);
                if (r.cargs[p] != null && r.cm[p] != null) r.cm[p].invoke(impl, r.cargs[p]);
            } catch (Throwable t) {
                Log.w(TAG, "system glass reapply failed", t);
            }
        }
        v.invalidate();
    }

    private void load() {
        on = !"0".equals(Conf.get("persist.land.sysglass", "1").trim());
        hqBlur = !"0".equals(Conf.get(AppGlassEngine.PROP_HQ_BLUR, "1").trim());
        exclOther = "1".equals(Conf.get("persist.land.sysglass_excl_other", "0").trim());
        tint = num("sysglass_tint", 3f);
        blur = num("sysglass_blur", 3f);
        sat = num("sysglass_sat", 3f);
        alpha = num("sysglass_alpha", 1f);
        refr = num("sysglass_refr", 3f);
        refrR = num("sysglass_refr_r", 3f);
        light = num("sysglass_light", 3f);
        lightW = num("sysglass_light_w", 3f);
        zTint = num("sysglass_zero_tint", 3f);
        zBlur = num("sysglass_zero_blur", 3f);
        bgBlur = Math.max(BG_BLUR_MIN, num("sysglass_bg_blur", 5f)); // 0 会让 SystemUI 崩溃，旧配置里的 0 也一并兜底
        bgNoScale = !"0".equals(Conf.get(PROP_BG_NO_SCALE, "1").trim());
        dispersion = num("sysglass_dispersion", 3f);
        dispSat = numRange("sysglass_disp_sat", 1f, 0f, 2.5f);
        lensRefr = num("sysglass_lens", 3f);
        darkenMul = num("sysglass_darken", 2f);
        lightAngle = numRange("sysglass_light_angle", 0f, -180f, 180f);
        lightSat = numRange("sysglass_light_sat", 1f, 0f, 2.0f);
        gainExposure = numRange("sysglass_exposure", 1f, 0.50f, 1.50f);
        gainContrast = numRange("sysglass_contrast", 1f, 0.50f, 1.50f);
        String t = Conf.get(PROP_TONE, "auto").trim().toLowerCase(Locale.US);
        surfaceTone = ("clear".equals(t) || "white".equals(t) || "dark".equals(t)) ? t : "auto";
        tileTintLevel = numRange("sysglass_tile_tint", 100f, 0f, 200f) / 100f;
        globalBlurFps = Math.round(numRange("sysglass_global_fps", 0f, 0f, 144f));
        ccCustomStyle = "1".equals(Conf.get(PROP_CC_CUSTOM, "0").trim());
        adaptiveTint = "1".equals(Conf.get(PROP_ADAPTIVE_TINT, "0").trim());
        ccFillOpacity = numRange("cc_slider_fill_op", CC_FILL_ALPHA, 0.40f, 1.0f);
        ccTrackOpacity = numRange("cc_slider_track_op", CC_TRACK_ALPHA, 0.04f, 0.65f);
        ccAutoIcon = !"0".equals(Conf.get("persist.land.cc_slider_auto_icon", "1").trim());
        ccSliderRim = !"0".equals(Conf.get("persist.land.cc_slider_rim", "1").trim());
        upgradedGeos.clear();
    }

    private static float numRange(String key, float def, float lo, float hi) {
        try {
            float v = Float.parseFloat(Conf.get("persist.land." + key, String.valueOf(def)).trim());
            return !Float.isFinite(v) ? def : clamp(v, lo, hi);
        } catch (Throwable t) {
            return def;
        }
    }

    private static float num(String key, float max) {
        try {
            float v = Float.parseFloat(Conf.get("persist.land." + key, "1").trim());
            return !Float.isFinite(v) ? 1f : Math.max(0f, Math.min(max, v));
        } catch (Throwable t) {
            return 1f;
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

    private void hookMaterialRegion(Class<?> vi) {
        Method mReg = findMethod(vi, "setMaterialRegion", RectF.class, float.class);
        if (mReg == null) return;
        module.hook(mReg).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object r = chain.proceed();
            if (on && ccCustomStyle) {
                View v = viewOf(chain.getThisObject());
                if (v != null && isCcSliderProgress(v) && chain.getArg(0) instanceof RectF rect) {
                    syncCcSliderIconsFromProgress(v, rect);
                }
            }
            return r;
        });
    }

    private void forceProgressFillGeometry(Object g, View v) {
        try {
            int fillRgb = isDarkModeView(v) ? CC_FILL_DARK_RGB : CC_FILL_RGB;
            if (fNeedGlass != null) fNeedGlass.setBoolean(g, false);
            if (geo[0] != null) geo[0].setFloat(g, 0.03f);
            if (geo[1] != null) geo[1].setFloat(g, 0f);
            if (fMaskColor1 != null) fMaskColor1.setInt(g, fillRgb);
            if (fMaskFusion1 != null) fMaskFusion1.setInt(g, 0);
            if (geo[2] != null) geo[2].setFloat(g, ccFillOpacity);
            if (geo[3] != null) geo[3].setFloat(g, 0f);
            if (geo[4] != null) geo[4].setFloat(g, 0f);
            if (geo[5] != null) geo[5].setFloat(g, 1.0f);
            if (geo[6] != null) geo[6].setFloat(g, 0f);
            if (geo[7] != null) geo[7].setFloat(g, 0f);
            if (geo[8] != null) geo[8].setFloat(g, 0f);
            if (geo[9] != null) geo[9].setFloat(g, 0f);
            ensureCcSliderIconWatcher(v);
        } catch (Throwable ignored) {
        }
    }

    private void guardDarkModePopupMask(Object g, View curV) {
        if (curV == null || !isDarkModeView(curV) || !isPopupOrDialogView(curV)) return;
        try {
            if (fMaskColor1 != null && fMaskFusion1 != null && geo[2] != null) {
                int fus1 = fMaskFusion1.getInt(g);
                int col1 = fMaskColor1.getInt(g);
                if (fus1 == 6 && isLightColor(col1)) {
                    fMaskColor1.setInt(g, 0xFF141414);
                    fMaskFusion1.setInt(g, 0);
                    geo[2].setFloat(g, clamp(geo[2].getFloat(g), 0.65f, 0.76f));
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isDarkModeView(View v) {
        try {
            return (v.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                    == Configuration.UI_MODE_NIGHT_YES;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean isPopupOrDialogView(View v) {
        Object cur = v;
        for (int i = 0; i < 4 && cur instanceof View cv; i++) {
            if ((sysClassFlags(cv.getClass()) & SCF_POPUP) != 0) return true;
            cur = cv.getParent();
        }
        return false;
    }

    private View findCcSliderTrack(View v) {
        if (isCcSliderTrack(v)) return v;
        Object cur = v.getParent();
        for (int i = 0; i < 4 && cur instanceof View pv; i++) {
            if (isCcSliderTrack(pv)) return pv;
            cur = pv.getParent();
        }
        return v.getParent() instanceof View pv ? pv : null;
    }

    private void ensureCcSliderIconWatcher(View progressView) {
        if (progressView == null) return;
        View track = findCcSliderTrack(progressView);
        if (track == null) return;
        attachCcSliderLayoutWatcher(track);
        float ratio = tryReadNumericSliderRatio(track);
        if (ratio < 0f && track.getHeight() > 0 && progressView.getHeight() > 0 && progressView.getHeight() < track.getHeight()) {
            ratio = (float) progressView.getHeight() / (float) track.getHeight();
        }
        if (ratio >= 0f) updateCcSliderIcons(track, ratio);
    }

    private void attachCcSliderLayoutWatcher(View track) {
        if (track == null || Boolean.TRUE.equals(ccListenerAttached.get(track))) return;
        ccListenerAttached.put(track, Boolean.TRUE);
        track.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            float ratio = tryReadNumericSliderRatio(v);
            if (ratio < 0f && v instanceof ViewGroup vg && v.getHeight() > 0) {
                View pv = findProgressChild(vg);
                if (pv != null && pv.getHeight() > 0 && pv.getHeight() < v.getHeight()) {
                    ratio = (float) pv.getHeight() / (float) v.getHeight();
                }
            }
            if (ratio >= 0f) updateCcSliderIcons(v, ratio);
        });
    }

    private void syncCcSliderIconsFromProgress(View progressView, RectF rect) {
        View track = findCcSliderTrack(progressView);
        if (track == null) return;
        attachCcSliderLayoutWatcher(track);
        float ratio = tryReadNumericSliderRatio(track);
        if (ratio < 0f) {
            int trackH = track.getHeight() > 0 ? track.getHeight() : progressView.getHeight();
            int trackW = track.getWidth() > 0 ? track.getWidth() : progressView.getWidth();
            if (trackH >= trackW && trackH > 0) {
                ratio = rect.height() / (float) trackH;
            } else if (trackW > 0) {
                ratio = rect.width() / (float) trackW;
            }
        }
        if (ratio >= 0f) updateCcSliderIcons(track, ratio);
    }

    private View findProgressChild(ViewGroup vg) {
        for (int i = 0; i < vg.getChildCount(); i++) {
            View ch = vg.getChildAt(i);
            if (isCcSliderProgress(ch)) return ch;
            if (ch instanceof ViewGroup cg) {
                View inner = findProgressChild(cg);
                if (inner != null) return inner;
            }
        }
        return null;
    }

    private static float tryReadNumericSliderRatio(View track) {
        if (track == null) return -1f;
        try {
            if (track instanceof ProgressBar pb && pb.getMax() > 0) {
                return (float) pb.getProgress() / (float) pb.getMax();
            }
            Method mProg = findMethod(track.getClass(), "getProgress");
            Method mMax = findMethod(track.getClass(), "getMax");
            if (mProg != null && mMax != null) {
                Object p = mProg.invoke(track);
                Object mx = mMax.invoke(track);
                if (p instanceof Number pn && mx instanceof Number mn && mn.floatValue() > 0f) {
                    return pn.floatValue() / mn.floatValue();
                }
            }
        } catch (Throwable ignored) {
        }
        return -1f;
    }

    private void updateCcSliderIcons(View track, float ratio) {
        if (!ccAutoIcon || !(track instanceof ViewGroup vg) || ratio < 0f || Float.isNaN(ratio)) return;
        boolean dark = isDarkModeView(track);
        int iconColor = dark ? CC_ICON_LIGHT : CC_ICON_DARK;
        tintCcIconsRecursive(vg, iconColor, 0);
    }

    private void tintCcIconsRecursive(View v, int color, int depth) {
        if (v == null || depth > 2 || isCcSliderProgress(v)) return;
        if (v instanceof ImageView iv) {
            iv.clearColorFilter();
            iv.setImageTintMode(PorterDuff.Mode.SRC_IN);
            iv.setImageTintList(ColorStateList.valueOf(color));
            iv.setColorFilter(color, PorterDuff.Mode.SRC_IN);
            if (iv.getDrawable() != null) {
                iv.getDrawable().mutate().setColorFilter(color, PorterDuff.Mode.SRC_IN);
            }
            return;
        }
        if (v instanceof ViewGroup vg) {
            for (int i = 0; i < vg.getChildCount(); i++) {
                tintCcIconsRecursive(vg.getChildAt(i), color, depth + 1);
            }
        }
    }

    private static Method findMethod(Class<?> c, String name, Class<?>... params) {
        for (; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, params);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }
}
