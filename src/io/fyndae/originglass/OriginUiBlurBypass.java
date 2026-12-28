package io.fyndae.originglass;

import android.content.Context;
import android.util.Log;
import android.view.View;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;

/**
 * OriginUI 全域 .itz 主题模糊限制解除与渐进模糊（Gradient Blur）保护。
 *
 * 在 SystemUI、SystemUIPlugin、Launcher 及全部作用域 OriginOS 应用内生效：
 * 1. VGlobalThemeUtils / 混淆类 com.originui.core.utils.p：解除 .itz 全局主题对原装高斯模糊与液态玻璃的抑制；
 * 2. VBlurUtils / com.originui.core.utils.h：启用全局模糊并在 12 参入口放行模糊且保护渐进模糊视图；
 * 3. VBlurLinearLayout / VivoHeaderTopBlurViewController：登记渐进模糊视图，防止被材质缩放破坏；
 * 4. VivoNotificationBlurController：恢复控制中心/通知栏正常材质模糊支持。
 */
final class OriginUiBlurBypass {
    static final String PROP_ON = "persist.land.og_itz_bypass";
    static final String PROP_FORCE_ALL = "persist.land.og_force_blur";
    private static final String TAG = "OriginGlass";

    private static final Set<ClassLoader> HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ClassLoader> PLUGIN_GATE_HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Map<View, Boolean> GRADIENT_VIEWS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final java.util.concurrent.ConcurrentHashMap<Class<?>, Boolean> GRADIENT_CLASS_CACHE =
            new java.util.concurrent.ConcurrentHashMap<>();
    private static volatile boolean enabled = true;
    private static volatile boolean forceAll = true;
    private static volatile boolean subscribed;

    private OriginUiBlurBypass() {
    }

    static void init() {
        reload();
        if (!subscribed) {
            synchronized (OriginUiBlurBypass.class) {
                if (!subscribed) {
                    subscribed = true;
                    Conf.subscribe(k -> {
                        if ("og_itz_bypass".equals(k) || "og_force_blur".equals(k)) reload();
                    });
                }
            }
        }
    }

    private static void reload() {
        enabled = !"0".equals(Conf.get(PROP_ON, "1").trim());
        forceAll = !"0".equals(Conf.get(PROP_FORCE_ALL, "1").trim());
    }

    static boolean isEnabled() {
        return enabled;
    }

    static boolean isForceAllEnabled() {
        return enabled && forceAll;
    }

    static void markGradientBlurView(View v) {
        if (v != null) GRADIENT_VIEWS.put(v, Boolean.TRUE);
    }

    static boolean isGradientBlurView(View v) {
        if (v == null) return false;
        if (Boolean.TRUE.equals(GRADIENT_VIEWS.get(v))) return true;
        Class<?> cls = v.getClass();
        Boolean cached = GRADIENT_CLASS_CACHE.get(cls);
        if (cached != null) return cached;
        String cn = cls.getName();
        boolean isGrad = cn.contains("VBlurLinearLayout") || cn.contains("HeaderTopBlur") || cn.contains("GradientBlur");
        GRADIENT_CLASS_CACHE.put(cls, isGrad);
        return isGrad;
    }

    /** 在任意作用域应用 / SystemUI / 插件 / 桌面 ClassLoader 中安装 OriginUI .itz 模糊解除。 */
    static void install(XposedModule module, ClassLoader cl, String label) {
        if (module == null || cl == null) return;
        init();
        synchronized (HOOKED) {
            if (!HOOKED.add(cl)) return;
        }
        int hits = 0;

        boolean foundUnobfTheme = false;
        try {
            Class<?> gtCls = cl.loadClass("com.originui.core.utils.VGlobalThemeUtils");
            foundUnobfTheme = true;
            for (String mn : new String[]{
                    "isApplyGlobalTheme", "isApplyGlobalThemeDirect", "getApplyGlobalTheme",
                    "checkGlobalThemeEnabled", "isAdaptedGlobalTheme"
            }) {
                Method m = findMethod(gtCls, mn, Context.class);
                if (m == null) continue;
                m.setAccessible(true);
                module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> enabled ? Boolean.FALSE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }

        if (!foundUnobfTheme) {
            try {
                Class<?> pCls = cl.loadClass("com.originui.core.utils.p");
                boolean hasStaticMethod = false;
                boolean hasStaticWeakRef = false;
                for (Field f : pCls.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers())) continue;
                    if (f.getType() == Method.class) hasStaticMethod = true;
                    if (f.getType() == WeakReference.class) hasStaticWeakRef = true;
                }
                if (hasStaticMethod && hasStaticWeakRef) {
                    for (String mn : new String[]{"b", "g"}) {
                        Method m = findMethod(pCls, mn, Context.class);
                        if (m == null || m.getReturnType() != boolean.class) continue;
                        m.setAccessible(true);
                        module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                                .intercept(chain -> enabled ? Boolean.FALSE : chain.proceed());
                        hits++;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        for (String clsName : new String[]{"com.originui.core.utils.VBlurUtils", "com.originui.core.utils.h"}) {
            try {
                Class<?> vbCls = cl.loadClass(clsName);
                if (clsName.endsWith("VBlurUtils")) {
                    for (String mName : new String[]{
                            "getGlobalBlurEnabled", "getGlobalViewBlurEnabled",
                            "getGlobalWindowBlurEnabled", "isOriginUiSupportBlur", "isSystemSupportBlur"
                    }) {
                        for (Method m : new Method[]{
                                findMethod(vbCls, mName),
                                findMethod(vbCls, mName, Context.class),
                                findMethod(vbCls, mName, Context.class, int.class)
                        }) {
                            if (m == null || m.getReturnType() != boolean.class) continue;
                            m.setAccessible(true);
                            module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                                    .intercept(chain -> enabled ? Boolean.TRUE : chain.proceed());
                            hits++;
                        }
                    }
                } else {
                    for (String mName : new String[]{"b", "c", "d", "e", "f", "g"}) {
                        for (Method m : new Method[]{findMethod(vbCls, mName), findMethod(vbCls, mName, Context.class)}) {
                            if (m == null || m.getReturnType() != boolean.class) continue;
                            m.setAccessible(true);
                            module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                                    .intercept(chain -> isForceAllEnabled() ? Boolean.TRUE : chain.proceed());
                            hits++;
                        }
                    }
                }
                for (Method m : vbCls.getDeclaredMethods()) {
                    if (!Modifier.isStatic(m.getModifiers()) || m.getParameterCount() != 12) continue;
                    Class<?>[] pts = m.getParameterTypes();
                    if (pts[0] == Context.class && pts[1] == View.class && pts[2] == int.class
                            && pts[4] == boolean.class && pts[5] == boolean.class
                            && pts[6] == boolean.class && pts[7] == boolean.class
                            && pts[8] == int.class && pts[9] == int.class && pts[10] == int.class) {
                        m.setAccessible(true);
                        module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                                .intercept(chain -> {
                                    if (!enabled) return chain.proceed();
                                    Object[] args = new Object[12];
                                    for (int i = 0; i < 12; i++) args[i] = chain.getArg(i);
                                    args[5] = Boolean.TRUE;
                                    args[6] = Boolean.FALSE;
                                    if (args[1] instanceof View && isGradientBlurView((View) args[1])) {
                                        args[7] = Boolean.FALSE;
                                    }
                                    return chain.proceed(args);
                                });
                        hits++;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        try {
            Class<?> vblCls = cl.loadClass("com.originui.core.blur.VBlurLinearLayout");
            final Field fGlobalTheme = findField(vblCls, "mIsGlobalTheme");
            for (Constructor<?> ctor : vblCls.getDeclaredConstructors()) {
                ctor.setAccessible(true);
                module.hook(ctor).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> {
                            Object r = chain.proceed();
                            Object self = chain.getThisObject();
                            if (self instanceof View) GRADIENT_VIEWS.put((View) self, Boolean.TRUE);
                            if (fGlobalTheme != null && self != null && enabled) {
                                try {
                                    fGlobalTheme.setBoolean(self, false);
                                } catch (Throwable ignored) {
                                }
                            }
                            return r;
                        });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        hits += installOriginUiWidgetBlurGates(module, cl);

        if (hits > 0) {
            Log.i(TAG, "OriginUI .itz & widget blur bypass (" + hits + " hooks) installed in " + label);
        }
    }

    private static int installOriginUiWidgetBlurGates(XposedModule module, ClassLoader cl) {
        int hits = 0;
        for (String clsName : new String[]{
                "com.originui.widget.dialog.VDialogUtils",
                "com.originui.widget.edittext.VEditText",
                "com.originui.widget.toolbar.VToolbar"
        }) {
            try {
                Class<?> c = cl.loadClass(clsName);
                Method m = findMethod(c, "isApplyGlobalTheme", Context.class);
                if (m == null) m = findMethod(c, "isApplyGlobalTheme");
                if (m != null && m.getReturnType() == boolean.class) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                            .intercept(chain -> enabled ? Boolean.FALSE : chain.proceed());
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Class<?> trCls = cl.loadClass("com.originui.uidesign.transition.c");
            Method mTr = findMethod(trCls, "isBlurEnabled", Context.class);
            if (mTr != null && mTr.getReturnType() == boolean.class) {
                mTr.setAccessible(true);
                module.hook(mTr).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> isForceAllEnabled() ? Boolean.TRUE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }
        for (String[] gtSet : new String[][]{
                {"com.originui.widget.tabs.internal.VTabLayoutInternal", "setGlobalTheme"},
                {"com.originui.widget.vlinearmenu.VLinearMenuGroupContainer", "setApplyGlobalTheme"},
                {"com.originui.widget.vlinearmenu.VLinearMenuProcessContainer", "setApplyGlobalTheme"}
        }) {
            try {
                Class<?> c = cl.loadClass(gtSet[0]);
                Method m = findMethod(c, gtSet[1], boolean.class);
                if (m != null) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (enabled && Boolean.TRUE.equals(chain.getArg(0))) {
                            return chain.proceed(new Object[]{Boolean.FALSE});
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }
        for (String clsName : new String[]{
                "com.originui.core.blur.VBlurLinearLayout",
                "com.originui.core.blur.VBlurRelativeLayout",
                "com.originui.widget.toolbar.VToolbar",
                "com.originui.widget.sheet.VBottomSheet",
                "com.originui.widget.sheet.VBottomSheetDialog",
                "com.originui.widget.popup.VMenuPopupWindowDelegate",
                "com.originui.widget.popup.a",
                "com.originui.widget.popup.d",
                "com.originui.widget.search.VSearchView2",
                "com.originui.widget.search.VSearchView",
                "com.originui.widget.tabs.VTabLayout",
                "com.originui.widget.tabs.VTabLayoutWithIcon",
                "com.originui.widget.navigation.VBottomNavigationView",
                "com.originui.widget.sidenavigation.VNavigationView",
                "com.originui.widget.responsivemodal.VResponsiveModalContainer",
                "com.originui.widget.responsivemodal.VResponsiveModalFragment",
                "com.originui.widget.bannertip.VBannerTipBase",
                "com.originui.widget.about.VAboutView",
                "com.originui.widget.vlinearmenu.VLinearMenuView",
                "com.originui.widget.tipspopupwindow.VTipsContainer",
                "com.originui.widget.dialog.VCustomRoundRectLayout",
                "com.originui.widget.sheet.VCustomRoundRectLayout",
                "com.originui.widget.sheet.VSheetTitleBlurLayout",
                "com.originui.widget.spinner.VSpinner"
        }) {
            try {
                Class<?> c = cl.loadClass(clsName);
                for (String mn : new String[]{
                        "setBlurEnable", "setBlurEnabled", "setViewBlurEnabled",
                        "setSheetBlurEnable", "setGlassMaterialEnabled"
                }) {
                    Method m = findMethod(c, mn, boolean.class);
                    if (m == null) continue;
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (isForceAllEnabled() && Boolean.FALSE.equals(chain.getArg(0))) {
                            return chain.proceed(new Object[]{Boolean.TRUE});
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Class<?> swCls = cl.loadClass("com.originui.widget.components.switches.VMoveBoolButton");
            Method m = findMethod(swCls, "isSupportBlurMaterial");
            if (m != null && m.getReturnType() == boolean.class) {
                m.setAccessible(true);
                module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> isForceAllEnabled() ? Boolean.TRUE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }
        return hits;
    }

    /** SystemUIPlugin 全域模糊开关解锁：控制中心磁贴、媒体/IoT 卡片、电源菜单实时模糊与效用视图。 */
    static void installSysuiPluginBlurGates(XposedModule module, ClassLoader cl) {
        if (module == null || cl == null) return;
        init();
        synchronized (PLUGIN_GATE_HOOKED) {
            if (!PLUGIN_GATE_HOOKED.add(cl)) return;
        }
        int hits = 0;
        String[][] trueHooks = {
                {"com.vivo.systemuiplugin.systemui.qs.utils.effect.state.EffectSystemState", "getEnableBlur", "getEnableGlassMaterial"},
                {"com.vivo.systemuiplugin.android.systemui.qs.paneltile.VivoPanelTileViewImpl", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.qs.utils.VivoEffectHelper", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.vivoqscenter.view.VivoQSIOTContainer", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.vivoqscenter.view.VivoQsMixMusicContainer", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.vivoqscenter.view.VivoDetailCoverView", "supportBlur"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectConstraintLayout", "supportBlur"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectFrameLayout", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectImageView", "supportBlur"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectLinearLayout", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectRelativeLayout", "supportBlur"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectSimpleView", "supportBlur", "supportBlurIgnoreFlag"},
                {"com.vivo.systemuiplugin.systemui.qs.ui.VivoEffectTextView", "supportBlur"},
                {"com.vivo.systemuiplugin.systemui.statusbar.globalactions.ShutdownMaterialStrategy", "isRealtimeBlurEnable"}
        };
        for (String[] spec : trueHooks) {
            try {
                Class<?> c = cl.loadClass(spec[0]);
                for (int i = 1; i < spec.length; i++) {
                    Method m = findMethod(c, spec[i]);
                    if (m != null && m.getReturnType() == boolean.class) {
                        m.setAccessible(true);
                        module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                                .intercept(chain -> isForceAllEnabled() ? Boolean.TRUE : chain.proceed());
                        hits++;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Class<?> duCls = cl.loadClass("com.vivo.systemuiplugin.systemui.qs.datausage.DataUsageInfoView");
            Method m = findMethod(duCls, "setSupportBlur", boolean.class);
            if (m != null) {
                m.setAccessible(true);
                module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> (isForceAllEnabled() && Boolean.FALSE.equals(chain.getArg(0)))
                                ? chain.proceed(new Object[]{Boolean.TRUE}) : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }
        if (hits > 0) {
            Log.i(TAG, "SystemUIPlugin blur gates unlocked (" + hits + " hooks)");
        }
    }

    /** SystemUI 专用：保护顶部渐进模糊控制器并放行通知栏材质模糊检查。 */
    static void installSysuiControllers(XposedModule module, ClassLoader cl) {
        if (module == null || cl == null) return;
        init();
        try {
            Class<?> htCls = cl.loadClass("com.vivo.blur.VivoHeaderTopBlurViewController");
            final Field fBlurView = findField(htCls, "mBlurView");
            if (fBlurView != null) {
                for (Constructor<?> ctor : htCls.getDeclaredConstructors()) {
                    ctor.setAccessible(true);
                    module.hook(ctor).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object r = chain.proceed();
                        Object v = fBlurView.get(chain.getThisObject());
                        if (v instanceof View) GRADIENT_VIEWS.put((View) v, Boolean.TRUE);
                        return r;
                    });
                }
                for (Method m : htCls.getDeclaredMethods()) {
                    if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers())) continue;
                    String mn = m.getName();
                    if (!"invalidateBlur".equals(mn) && !mn.startsWith("init") && !mn.startsWith("set")) continue;
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        Object bv = fBlurView.get(chain.getThisObject());
                        if (bv instanceof View) GRADIENT_VIEWS.put((View) bv, Boolean.TRUE);
                        Object r = chain.proceed();
                        Object bv2 = fBlurView.get(chain.getThisObject());
                        if (bv2 instanceof View) GRADIENT_VIEWS.put((View) bv2, Boolean.TRUE);
                        return r;
                    });
                }
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> nbcCls = cl.loadClass("com.vivo.blur.VivoNotificationBlurController");
            final Field fHolder = findField(nbcCls, "mPanelViewHolder");
            for (String mName : new String[]{"supportNormalMaterialBlur", "supportBlurBackground"}) {
                Method m = findMethod(nbcCls, mName);
                if (m == null) continue;
                m.setAccessible(true);
                module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object r = chain.proceed();
                    if (Boolean.FALSE.equals(r) && enabled) {
                        if (fHolder == null) return Boolean.TRUE;
                        Object holder = fHolder.get(chain.getThisObject());
                        if (holder instanceof View && ((View) holder).getWindowVisibility() == View.VISIBLE) {
                            return Boolean.TRUE;
                        }
                    }
                    return r;
                });
            }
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
