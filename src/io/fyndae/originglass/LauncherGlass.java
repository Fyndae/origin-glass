package io.fyndae.originglass;

import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;

/**
 * OriginOS 桌面（Launcher2 / PrivacyLauncher）原生液态玻璃解锁与展开文件夹弹窗支持。
 *
 * 原则：完全保留 OriginOS 7 桌面原生的 PopupFusionLayout 液态玻璃材质、融合动画与日夜文字配色，
 * 绝不清空 PopupFusionLayout 材质或篡改子视图背景/文字颜色：
 * - 解除 .itz 全局主题对桌面材质模糊的限制（j9 -> false），并将材质等级解锁至满血液态玻璃（level 0）；
 * - 在长按菜单配置期（ArrowPopup.v0 / CustomDeepShortcutView.p）解除「展开文件夹内禁用材质」门限（T -> false, g2 -> true），
 *   并在展开文件夹状态下为 PopupFusionLayout 选用同窗口视图层模糊（contentType=1），使桌面与文件夹内长按菜单获得一致的原生液态玻璃；
 * - 材质的模糊 / 染色 / 折射 / 高光 / 色散 / 透镜参数交由 AppGlassEngine 统一按分类与全局滑块调节。
 */
final class LauncherGlass {
    static final String PROP_ON = "persist.land.og_cat_launcher_on";
    static final String PROP_DRAWER_BLUR = "persist.land.og_launcher_drawer_blur";
    static final String PROP_UNLOCK_BLUR = "persist.land.og_launcher_unlock_blur";

    private static final String TAG = "OriginGlass";
    private static final Set<ClassLoader> HOOKED = Collections.newSetFromMap(new WeakHashMap<>());
    private static final ThreadLocal<Integer> IN_POPUP_SCOPE = ThreadLocal.withInitial(() -> 0);
    private static final Map<Object, BlurRec> BLUR_VIEWS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable REPLAY_BLUR = LauncherGlass::replayBlurViews;

    private static final class BlurRec {
        final Method method;
        final float rawRadius;
        BlurRec(Method method, float rawRadius) {
            this.method = method;
            this.rawRadius = rawRadius;
        }
    }

    private static volatile boolean on = true;
    private static volatile boolean unlockBlur = true;
    private static volatile float drawerBlurMul = 1.15f;
    private static volatile float effBlurMul = 1.15f;
    private static volatile boolean subscribed;

    private LauncherGlass() {
    }

    static boolean wantsPackage(String pkg) {
        return "com.bbk.launcher2".equals(pkg) || "com.vivo.privacylauncher".equals(pkg);
    }

    private static void init() {
        reload();
        if (!subscribed) {
            synchronized (LauncherGlass.class) {
                if (!subscribed) {
                    subscribed = true;
                    Conf.subscribe(k -> {
                        if (k != null && (k.startsWith("og_cat_launcher_") || k.startsWith("og_launcher_") || "og_apps_on".equals(k))) {
                            reload();
                            MAIN.removeCallbacks(REPLAY_BLUR);
                            MAIN.postDelayed(REPLAY_BLUR, 32);
                        }
                    });
                }
            }
        }
    }

    private static void reload() {
        boolean master = !"0".equals(Conf.get(AppGlassEngine.PROP_MASTER, "1").trim());
        on = master && !"0".equals(Conf.get(PROP_ON, "1").trim());
        unlockBlur = !"0".equals(Conf.get(PROP_UNLOCK_BLUR, "1").trim());
        drawerBlurMul = num(PROP_DRAWER_BLUR, 1.15f, 0.0f, 2.50f);
        float catBlur = num("persist.land.og_cat_launcher_blur", 1.0f, 0.0f, 3.0f);
        String preset = Conf.get("persist.land.og_cat_launcher_preset", "default").trim();
        float pBlur = switch (preset) {
            case "realistic" -> 0.55f;
            case "liquid" -> 0.35f;
            case "frosted" -> 1.45f;
            default -> 1.0f;
        };
        effBlurMul = Math.max(0f, Math.min(3.5f, drawerBlurMul * catBlur * pBlur));
    }

    private static void replayBlurViews() {
        List<Object> targets = new ArrayList<>();
        List<BlurRec> recs = new ArrayList<>();
        synchronized (BLUR_VIEWS) {
            for (Map.Entry<Object, BlurRec> e : BLUR_VIEWS.entrySet()) {
                if (e.getKey() != null && e.getValue() != null) {
                    targets.add(e.getKey());
                    recs.add(e.getValue());
                }
            }
        }
        for (int i = 0; i < targets.size(); i++) {
            Object t = targets.get(i);
            BlurRec rec = recs.get(i);
            try {
                if (t instanceof View v) {
                    v.post(() -> {
                        try {
                            rec.method.invoke(v, rec.rawRadius);
                            v.invalidate();
                        } catch (Throwable ignored) {
                        }
                    });
                } else {
                    rec.method.invoke(t, rec.rawRadius);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static float num(String key, float def, float lo, float hi) {
        try {
            float v = Float.parseFloat(Conf.get(key, String.valueOf(def)).trim());
            return Float.isFinite(v) ? Math.max(lo, Math.min(hi, v)) : def;
        } catch (Throwable t) {
            return def;
        }
    }

    static void install(XposedModule module, ClassLoader cl) {
        if (module == null || cl == null) return;
        init();
        synchronized (HOOKED) {
            if (!HOOKED.add(cl)) return;
        }
        int hits = 0;
        Set<Method> hookedMethods = new HashSet<>();

        // 1. 解除 .itz 全局主题模糊屏蔽（j9），并在长按弹窗构建期放开展开文件夹内的液态玻璃门限（T / g2）
        try {
            Class<?> lemCls = cl.loadClass("com.bbk.launcher2.environment.LauncherEnvironmentManagerMain");
            Method mJ9 = findMethod(lemCls, "j9");
            if (mJ9 != null && mJ9.getReturnType() == boolean.class && hookedMethods.add(mJ9)) {
                module.hook(mJ9).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> on ? Boolean.FALSE : chain.proceed());
                hits++;
            }
            Method mT = findMethod(lemCls, "T");
            if (mT != null && mT.getReturnType() == boolean.class && hookedMethods.add(mT)) {
                module.hook(mT).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> (IN_POPUP_SCOPE.get() > 0 && on) ? Boolean.FALSE : chain.proceed());
                hits++;
            }
            Method mG2 = findMethod(lemCls, "g2");
            if (mG2 != null && mG2.getReturnType() == boolean.class && hookedMethods.add(mG2)) {
                module.hook(mG2).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> (IN_POPUP_SCOPE.get() > 0 && on) ? Boolean.TRUE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }

        // 2. 解锁桌面原生满血液态玻璃等级（0 = Strong Glass，绝不强行篡改 c9.d.r 玻璃图标模式）
        for (String lvlClsName : new String[]{
                "m4.k",
                "com.android.quickstep.recents.plugin.LauncherServer"
        }) {
            try {
                Class<?> mkCls = cl.loadClass(lvlClsName);
                Method mLvl = findMethod(mkCls, "getMaterialEffectLevel");
                if (mLvl != null && mLvl.getReturnType() == int.class && hookedMethods.add(mLvl)) {
                    module.hook(mLvl).setExceptionMode(ExceptionMode.PROTECTIVE)
                            .intercept(chain -> on ? 0 : chain.proceed());
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }

        try {
            Class<?> mjCls = cl.loadClass("m4.j");
            for (String mn : new String[]{"s", "t"}) {
                Method m = findMethod(mjCls, mn);
                if (m == null || m.getReturnType() != boolean.class || !hookedMethods.add(m)) continue;
                module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> on ? Boolean.TRUE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> cdCls = cl.loadClass("c9.d");
            Method ms = findMethod(cdCls, "s");
            if (ms != null && ms.getReturnType() == boolean.class && hookedMethods.add(ms)) {
                module.hook(ms).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> on ? Boolean.TRUE : chain.proceed());
                hits++;
            }
            Method mo = findMethod(cdCls, "o");
            if (mo != null && mo.getReturnType() == int.class && hookedMethods.add(mo)) {
                module.hook(mo).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> on ? 0 : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }

        // 3. 标记长按弹窗材质初始化作用域（不改任何 View 背景/文字/融合颜色，仅让展开文件夹与桌面一样走原生液态玻璃）
        try {
            Class<?> apCls = cl.loadClass("com.bbk.launcher2.launcherBasic.popup.ArrowPopup");
            Method mV0 = findDeclaredMethod(apCls, "v0", Rect.class);
            if (mV0 != null && hookedMethods.add(mV0)) {
                module.hook(mV0).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    IN_POPUP_SCOPE.set(IN_POPUP_SCOPE.get() + 1);
                    try {
                        return chain.proceed();
                    } finally {
                        IN_POPUP_SCOPE.set(IN_POPUP_SCOPE.get() - 1);
                    }
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        try {
            Class<?> cdsCls = cl.loadClass("com.bbk.launcher2.launcherBasic.shortcut.CustomDeepShortcutView");
            Method mP = findDeclaredMethod(cdsCls, "p");
            if (mP != null && hookedMethods.add(mP)) {
                module.hook(mP).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    IN_POPUP_SCOPE.set(IN_POPUP_SCOPE.get() + 1);
                    try {
                        return chain.proceed();
                    } finally {
                        IN_POPUP_SCOPE.set(IN_POPUP_SCOPE.get() - 1);
                    }
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        // 4. 展开文件夹内长按菜单使用 contentType=1（同窗口视图层模糊，与抽屉一致），确保正确模糊文件夹内容与背景
        try {
            Class<?> pflCls = cl.loadClass("com.bbk.launcher2.launcherBasic.popup.PopupFusionLayout");
            Method mY0 = findDeclaredMethodAny(pflCls, "Y0");
            if (mY0 != null && mY0.getReturnType() == int.class && mY0.getParameterCount() == 1 && hookedMethods.add(mY0)) {
                module.hook(mY0).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object res = chain.proceed();
                    if (!on) return res;
                    Object launcher = chain.getArg(0);
                    if (launcher != null && isFolderLauncherState(launcher)) {
                        return 1;
                    }
                    return res;
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        // 5. 展开文件夹布局不裁剪子视图阴影/光效
        try {
            final Class<?> ofcCls = cl.loadClass("com.bbk.launcher2.folder.OriginFolderCellLayout");
            Method mLay = findDeclaredMethod(ofcCls, "onLayout", boolean.class, int.class, int.class, int.class, int.class);
            if (mLay != null && hookedMethods.add(mLay)) {
                module.hook(mLay).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object r = chain.proceed();
                    if (on && chain.getThisObject() instanceof View v && ofcCls.isInstance(v)) unclipOpenFolder(v);
                    return r;
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }

        // 6. 解锁桌面抽屉、搜索栏、手势切出实时模糊限制与模糊半径调节
        String[][] launcherGates = {
                {"com.bbk.launcher2.ui.allapps.controller.CardStoreHostStateMain",
                        "isSupportBlurWorkSpaceDrawer", "isSupportDrawerBlur", "isSupportHalfDrawerBlur", "isSystemSupportDynamicBlur"},
                {"com.bbk.launcher2.ui.indicator.IndicatorSearchView$IndicatorSearchBg", "isSupportBlur"},
                {"com.android.quickstep.gesture.launcher.LauncherGestureProcessor",
                        "enterExitRealTimeBlurEnable", "onlyRealTimeBlurEnable"},
                {"com.android.quickstep.gesture.otheractivity.VivoOtherActivityGestureProcessor",
                        "enterExitRealTimeBlurEnable", "onlyRealTimeBlurEnable"},
                {"com.bbk.launcher2.settings.basepreference.BasePreferenceActivityMain", "isBlurEnable"}
        };
        for (String[] spec : launcherGates) {
            try {
                Class<?> c = cl.loadClass(spec[0]);
                for (int i = 1; i < spec.length; i++) {
                    Method m = findMethod(c, spec[i]);
                    if (m != null && m.getReturnType() == boolean.class && hookedMethods.add(m)) {
                        m.setAccessible(true);
                        module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE)
                                .intercept(chain -> (on && unlockBlur) ? Boolean.TRUE : chain.proceed());
                        hits++;
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            Class<?> trCls = cl.loadClass("com.originui.uidesign.transition.c");
            Method mTr = findMethod(trCls, "isBlurEnabled", android.content.Context.class);
            if (mTr != null && mTr.getReturnType() == boolean.class && hookedMethods.add(mTr)) {
                module.hook(mTr).setExceptionMode(ExceptionMode.PROTECTIVE)
                        .intercept(chain -> (on && unlockBlur) ? Boolean.TRUE : chain.proceed());
                hits++;
            }
        } catch (Throwable ignored) {
        }
        // PopupBgBlurView.setBlurRadius(f) 先将进度钳制到 [0,1] 再乘 getMaterialBlurRadius()，故必须直接缩放 getMaterialBlurRadius()！
        try {
            Class<?> pbbCls = cl.loadClass("com.bbk.launcher2.launcherBasic.popup.PopupBgBlurView");
            Method mGetR = findDeclaredMethod(pbbCls, "getMaterialBlurRadius");
            if (mGetR != null && mGetR.getReturnType() == float.class && hookedMethods.add(mGetR)) {
                module.hook(mGetR).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    Object res = chain.proceed();
                    if (on && res instanceof Float f && Float.isFinite(f) && effBlurMul != 1f) {
                        return Math.max(0f, Math.min(1.0f, f * effBlurMul));
                    }
                    return res;
                });
                hits++;
            }
            Method mSetR = findDeclaredMethod(pbbCls, "setBlurRadius", float.class);
            if (mSetR != null && hookedMethods.add(mSetR)) {
                module.hook(mSetR).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                    if (chain.getThisObject() != null && chain.getArg(0) instanceof Float r && Float.isFinite(r)) {
                        BLUR_VIEWS.put(chain.getThisObject(), new BlurRec(mSetR, r));
                    }
                    return chain.proceed();
                });
                hits++;
            }
        } catch (Throwable ignored) {
        }
        for (String[] blurCls : new String[][]{
                {"com.bbk.launcher2.ui.allapps.DrawerBlurView", "setRadius"},
                {"com.bbk.launcher2.ui.blur.NewBlurView", "setVivoBlurRadius"},
                {"com.bbk.launcher2.ui.blur.NewVivoDynamicNativeBlurView", "setBlurRadius", "setVivoBlurRadius"},
                {"com.bbk.launcher2.launcherCommon.ui.BasePopupBgBlurView", "setBlurRadius"},
                {"com.android.quickstep.QuickstepAnimationManager", "setBlurRadius"}
        }) {
            try {
                Class<?> c = cl.loadClass(blurCls[0]);
                for (int i = 1; i < blurCls.length; i++) {
                    final Method m = findMethod(c, blurCls[i], float.class);
                    if (m == null || !hookedMethods.add(m)) continue;
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        if (chain.getArg(0) instanceof Float r && Float.isFinite(r)) {
                            Object self = chain.getThisObject();
                            if (self != null) BLUR_VIEWS.put(self, new BlurRec(m, r));
                            if (on && effBlurMul != 1f && r > 0f) {
                                float scaled = r * effBlurMul;
                                if (r <= 1.0f) scaled = Math.min(1.0f, scaled);
                                return chain.proceed(new Object[]{Math.max(0f, scaled)});
                            }
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            } catch (Throwable ignored) {
            }
        }

        if (hits > 0) Log.i(TAG, "LauncherGlass native glass & folder-popup hooks (" + hits + ") installed");
    }

    private static boolean isFolderLauncherState(Object launcher) {
        try {
            Method mState = launcher.getClass().getMethod("getState");
            Object st = mState.invoke(launcher);
            return st != null && st.toString().toUpperCase(Locale.US).contains("FOLDER");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void unclipOpenFolder(View v) {
        if (!(v instanceof ViewGroup vg)) return;
        vg.setClipChildren(false);
        vg.setClipToPadding(false);
        Object p = vg.getParent();
        if (p instanceof ViewGroup pvg && p.getClass().getName().toLowerCase(Locale.US).contains("folder")) {
            pvg.setClipChildren(false);
            pvg.setClipToPadding(false);
        }
    }

    private static Method findMethod(Class<?> c, String name, Class<?>... types) {
        boolean allowAndroid = c != null && c.getName().startsWith("android.");
        for (; c != null; c = c.getSuperclass()) {
            if (!allowAndroid && (c.getName().startsWith("android.") || c.getName().startsWith("java."))) break;
            try {
                Method m = c.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException ignored) {
            }
        }
        return null;
    }

    private static Method findDeclaredMethod(Class<?> c, String name, Class<?>... types) {
        if (c == null) return null;
        try {
            Method m = c.getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException ignored) {
            return null;
        }
    }

    private static Method findDeclaredMethodAny(Class<?> c, String name) {
        if (c == null) return null;
        for (Method m : c.getDeclaredMethods()) {
            if (m.getName().equals(name) && !m.isSynthetic() && !m.isBridge()) {
                m.setAccessible(true);
                return m;
            }
        }
        return null;
    }
}
