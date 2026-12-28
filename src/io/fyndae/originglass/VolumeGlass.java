/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 */
package io.fyndae.originglass;

import android.content.Context;
import android.util.Log;
import android.view.View;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;

/**
 * 音量条与展开音量面板液态玻璃（SystemUI / SystemUIPlugin 主进程）：
 * - 100% 保持 OriginOS 原生默认音量条、默认填充条、默认图标与静音按钮，不叠加任何自定义描边、框线或手绘填充；
 * - 仅解除 .itz 全局主题限制并解锁原生 getGlassMaterialLevel() == 0 与 ExpandableDialog 液态玻璃模糊；
 * - 几何参数倍率由 SystemGlass 的 CAT_VOLUME 通道统一缩放（不改动音量填充条自身）。
 */
final class VolumeGlass {
    static final String PROP_ON = "persist.land.og_vol_on";
    static final String PROP_PRESET = "persist.land.og_vol_preset";
    static final String PROP_BLUR = "persist.land.og_vol_blur";
    static final String PROP_TINT = "persist.land.og_vol_tint";
    static final String PROP_REFR = "persist.land.og_vol_refr";
    static final String PROP_LIGHT = "persist.land.og_vol_light";
    static final String PROP_DISPERSION = "persist.land.og_vol_dispersion";
    static final String PROP_LENS = "persist.land.og_vol_lens";

    private static final String TAG = "OriginGlass";
    private static final Set<ClassLoader> PLUGIN_HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ClassLoader> SYSUI_HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<Integer> IN_VOL = ThreadLocal.withInitial(() -> 0);

    private static volatile boolean subscribed;
    private static volatile boolean on = true;
    private static volatile String preset = "default";
    private static volatile float blur = 1f, tint = 1f, refr = 1f, light = 1f, dispersion = 1f, lens = 1f;
    private static volatile Field fIsBriefSeekbar;
    private static final java.util.concurrent.ConcurrentHashMap<Class<?>, Integer> VOL_CLASS_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static final int VC_PROGRESS = 1, VC_SEEK_BG = 2, VC_VOLUME_ANY = 4;

    private VolumeGlass() {
    }

    static void init() {
        load();
        if (!subscribed) {
            synchronized (VolumeGlass.class) {
                if (!subscribed) {
                    subscribed = true;
                    Conf.subscribe(k -> {
                        if (k != null && k.startsWith("og_vol_")) load();
                    });
                }
            }
        }
    }

    static void load() {
        on = !"0".equals(Conf.get(PROP_ON, "1").trim());
        String p = Conf.get(PROP_PRESET, "default").trim();
        preset = ("realistic".equals(p) || "liquid".equals(p) || "frosted".equals(p)) ? p : "default";
        blur = num(PROP_BLUR, 1f, 0f, 3f);
        tint = num(PROP_TINT, 1f, 0f, 3f);
        refr = num(PROP_REFR, 1f, 0f, 3f);
        light = num(PROP_LIGHT, 1f, 0f, 3f);
        dispersion = num(PROP_DISPERSION, 1f, 0f, 3f);
        lens = num(PROP_LENS, 1f, 0f, 3f);
    }

    static boolean isEnabled() {
        return on;
    }

    static float blurFactor() {
        float base = switch (preset) {
            case "realistic" -> 0.55f;
            case "liquid" -> 0.32f;
            case "frosted" -> 1.45f;
            default -> 1.0f;
        };
        return base * blur;
    }

    static float tintFactor() {
        float base = switch (preset) {
            case "realistic" -> 0.52f;
            case "liquid" -> 0.35f;
            case "frosted" -> 1.35f;
            default -> 1.0f;
        };
        return base * tint;
    }

    static float refrFactor() {
        float base = switch (preset) {
            case "realistic" -> 1.15f;
            case "liquid" -> 1.45f;
            case "frosted" -> 0.25f;
            default -> 1.0f;
        };
        return base * refr;
    }

    static float lightFactor() {
        float base = switch (preset) {
            case "realistic" -> 1.18f;
            case "liquid" -> 1.35f;
            case "frosted" -> 0.50f;
            default -> 1.0f;
        };
        return base * light;
    }

    static float dispersionFactor() {
        return dispersion;
    }

    static float lensFactor() {
        return lens;
    }

    /** SystemUI 主进程：解锁 OriginOSAnimationController.getGlassMaterialLevel 供音量条使用原生满血液态玻璃。 */
    static void installSysui(XposedModule module, ClassLoader cl) {
        if (module == null || cl == null) return;
        init();
        synchronized (SYSUI_HOOKED) {
            if (!SYSUI_HOOKED.add(cl)) return;
        }
        try {
            Class<?> sysOacCls = cl.loadClass("com.vivo.systemui.animation.OriginOSAnimationController");
            Method mLvl = findMethod(sysOacCls, "getGlassMaterialLevel");
            if (mLvl != null) {
                module.hook(mLvl).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object r = chain.proceed();
                    if (IN_VOL.get() > 0 && on) return 0;
                    return r;
                });
            }
        } catch (Throwable ignored) {
        }
    }

    /** SystemUIPlugin ClassLoader：仅解除 .itz 主题限制与开启原生玻璃级别，保留 100% 原生默认音量条与填充条。 */
    static void installPlugin(XposedModule module, ClassLoader cl) {
        if (module == null || cl == null) return;
        init();
        synchronized (PLUGIN_HOOKED) {
            if (!PLUGIN_HOOKED.add(cl)) return;
        }
        int hits = 0;

        try {
            Class<?> fcCls = cl.loadClass("com.vivo.systemuiplugin.systemui.statusbar.utils.FunctionConfig");
            Method mWhole = findMethod(fcCls, "isWholeThemeStyle", Context.class);
            if (mWhole != null) {
                module.hook(mWhole).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> (IN_VOL.get() > 0 && on) ? Boolean.FALSE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> oacCls = cl.loadClass("com.vivo.systemuiplugin.systemui.animation.OriginOSAnimationController");
            Method mLvl = findMethod(oacCls, "getGlassMaterialLevel");
            if (mLvl != null) {
                module.hook(mLvl).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object r = chain.proceed();
                    if (IN_VOL.get() > 0 && on) return 0;
                    return r;
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> vuCls = cl.loadClass("com.vivo.systemuiplugin.systemui.volume.VivoVolumeUtils");
            final Field fNewWhole = findField(vuCls, "mIsNewWholeTheme");
            for (Constructor<?> ctor : vuCls.getDeclaredConstructors()) {
                ctor.setAccessible(true);
                module.hook(ctor).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    IN_VOL.set(IN_VOL.get() + 1);
                    try {
                        Object r = chain.proceed();
                        if (on && fNewWhole != null) fNewWhole.setBoolean(chain.getThisObject(), false);
                        return r;
                    } finally {
                        IN_VOL.set(IN_VOL.get() - 1);
                    }
                });
                hits++;
            }
            Method mSetWhole = findMethod(vuCls, "setNewWholeThemeAndColor");
            if (mSetWhole != null) {
                module.hook(mSetWhole).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    IN_VOL.set(IN_VOL.get() + 1);
                    try {
                        Object r = chain.proceed();
                        if (on && fNewWhole != null) fNewWhole.setBoolean(chain.getThisObject(), false);
                        return r;
                    } finally {
                        IN_VOL.set(IN_VOL.get() - 1);
                    }
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> ctrlCls = cl.loadClass("com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogController");
            for (String mn : new String[]{
                    "isEnableForGlassOrBlur", "isEnableForGlassOrBlurForRow",
                    "isEnableForGlassOrBlurAndIsNotWholeThemeStyle", "isSupportGlassOrBlur",
                    "isEnableForGlassOrBlurOrNativeBlur"
            }) {
                Method m = findMethod(ctrlCls, mn);
                if (m == null) continue;
                module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> on ? Boolean.TRUE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }

        // 在所有音量面板/侧边条/静音圆环与轮廓回调作用域内放行原生液态玻璃（level=0），严守原生 isNormal 日夜参数与默认 UI
        for (String clsName : new String[]{
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl",
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$BaseDialog",
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$BottomDialog",
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$BriefDialog",
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$ExpandableDialog",
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeSeekbarBackground",
                "com.vivo.systemuiplugin.systemui.volume.VivoVolumeScaleFrameForNew"
        }) {
            try {
                Class<?> c = cl.loadClass(clsName);
                for (Constructor<?> ctor : c.getDeclaredConstructors()) {
                    ctor.setAccessible(true);
                    module.hook(ctor).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        IN_VOL.set(IN_VOL.get() + 1);
                        try {
                            return chain.proceed();
                        } finally {
                            IN_VOL.set(IN_VOL.get() - 1);
                        }
                    });
                    hits++;
                }
                for (Method m : c.getDeclaredMethods()) {
                    if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
                    String mn = m.getName();
                    if (!"setGlassOrBlurForBg".equals(mn)
                            && !"initDialog".equals(mn) && !"showH".equals(mn) && !"resetAllView".equals(mn)
                            && !"changeVolumeBackground".equals(mn) && !"doExpandForBlur".equals(mn)
                            && !"setMaterialCustomizedForNativeBlur".equals(mn) && !"resetView".equals(mn)
                            && !"getHeadTextColor".equals(mn) && !"onUiModeChanged".equals(mn)
                            && !"reloadVolumeDialogRes".equals(mn) && !"updateVolumeRowH".equals(mn)
                            && !"updateRowsH".equals(mn) && !"updateWindowWidthH".equals(mn)
                            && !"initRow".equals(mn) && !"setBorder".equals(mn)
                            && !"enableBorderLightVibrancy".equals(mn) && !"setAlphaForBlur".equals(mn)
                            && !"setRingerIcon".equals(mn) && !"setRingerIconWd".equals(mn)) {
                        continue;
                    }
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        IN_VOL.set(IN_VOL.get() + 1);
                        try {
                            return chain.proceed();
                        } finally {
                            IN_VOL.set(IN_VOL.get() - 1);
                        }
                    });
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }

        // 同步包裹匿名 OutlineProvider / Handler 回调（否则 getOutline / handleMessage 读到旧 glassMaterialLevel 导致圆角/文字丢失或首开白屏）
        String[][] innerCallbacks = {
                {"com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$ExpandableDialog$7", "getOutline"},
                {"com.vivo.systemuiplugin.systemui.volume.VivoVolumeSeekbarBackground$1", "getOutline"},
                {"com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$BaseDialog$2", "onLayoutChange", "run", "onAnimationUpdate"},
                {"com.vivo.systemuiplugin.systemui.volume.VivoVolumeDialogImpl$H", "handleMessage"}
        };
        for (String[] spec : innerCallbacks) {
            try {
                Class<?> ic = cl.loadClass(spec[0]);
                for (Method m : ic.getDeclaredMethods()) {
                    if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers())) continue;
                    boolean match = false;
                    for (int i = 1; i < spec.length; i++) {
                        if (spec[i].equals(m.getName())) { match = true; break; }
                    }
                    if (!match) continue;
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        IN_VOL.set(IN_VOL.get() + 1);
                        try {
                            return chain.proceed();
                        } finally {
                            IN_VOL.set(IN_VOL.get() - 1);
                        }
                    });
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }

        if (hits > 0) Log.i(TAG, "VolumeGlass native-default glass hooks (" + hits + ") installed");
    }

    private static int volClassFlags(Class<?> c) {
        Integer fl = VOL_CLASS_CACHE.get(c);
        if (fl != null) return fl;
        String cn = c.getName();
        int v = 0;
        if (cn.contains(".systemui.volume.") || cn.contains("VivoVolume")) {
            v |= VC_VOLUME_ANY;
        }
        if ("com.vivo.systemuiplugin.systemui.volume.VivoVolumeSeekbarProgress".equals(cn)
                || cn.toLowerCase(java.util.Locale.US).contains("vivovolumeseekbarprogress")) {
            v |= VC_PROGRESS | VC_VOLUME_ANY;
        }
        if (cn.contains("VivoVolumeSeekbarBackground")) {
            v |= VC_SEEK_BG | VC_VOLUME_ANY;
        }
        VOL_CLASS_CACHE.put(c, v);
        return v;
    }

    static boolean isVolumeView(View v) {
        if (v == null) return false;
        Object cur = v;
        for (int i = 0; i < 5 && cur instanceof View cv; i++) {
            if ((volClassFlags(cv.getClass()) & VC_VOLUME_ANY) != 0) return true;
            cur = cv.getParent();
        }
        return false;
    }

    static boolean isVolumeProgressView(View v) {
        return v != null && (volClassFlags(v.getClass()) & VC_PROGRESS) != 0;
    }

    static boolean isExpandedVolumeGroove(View v) {
        if (v == null || (volClassFlags(v.getClass()) & VC_SEEK_BG) == 0) return false;
        try {
            Field f = fIsBriefSeekbar;
            if (f == null) {
                f = findField(v.getClass(), "mIsBriefSeekbar");
                if (f != null) fIsBriefSeekbar = f;
            }
            return f != null && !f.getBoolean(v);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float num(String key, float def, float lo, float hi) {
        try {
            float v = Float.parseFloat(Conf.get(key, String.valueOf(def)).trim());
            return Float.isFinite(v) ? clamp(v, lo, hi) : def;
        } catch (Throwable ignored) {
            return def;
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

    private static Method findMethod(Class<?> c, String name, Class<?>... types) {
        for (; c != null; c = c.getSuperclass()) {
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }
}
