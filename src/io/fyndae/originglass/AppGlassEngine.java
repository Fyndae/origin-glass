/*
 * OriginGlass — Liquid Optics Engine for OriginOS 7
 * Author: Rakibul Islam Rifat / Black Rose (Fyndae)
 * Copyright (c) 2026 Rakibul Islam Rifat (Black Rose / Fyndae). All rights reserved.
 * Upstream base: FucSuperX by LuZe0y (GPL-3.0)
 */
package io.fyndae.originglass;

import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ProgressBar;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

import io.github.libxposed.api.XposedInterface.ExceptionMode;
import io.github.libxposed.api.XposedModule;

/**
 * OriginOS 7 全域应用与系统界面液态玻璃引擎（运行于所有非 SystemUI / 非 :island / 非 system_server 的作用域进程）。
 *
 * 特性：
 * - 完整覆盖 69 个 OriginOS 7 系统应用与界面（相册、设置、文件管理、原子笔记、时钟、计算器、相机、音乐、
 *   天气、日历、浏览器、通讯录、短信、应用商店、桌面、最近任务/小组件/全局搜索、侧边栏/小窗、弹窗/分享、锁屏、输入法/耳机/AI）。
 * - 支持「全局总开关 + 分类开关 + 单应用独立开关」三级控制，以及每分类独立的预设（默认 / 真实玻璃 / 液态水光 / 柔光磨砂）与
 *   模糊 / 底色 / 折射 / 高光 / 磨砂升液态玻璃调节。
 * - 自动保护渐进模糊（GradientBlur）与生物识别/密码/权限敏感弹窗，避免文字发糊或闪烁。
 * - O(1) 几何字段缓存 + 配置实时热重载（无需重启应用）。
 */
final class AppGlassEngine {
    static final String PROP_MASTER = "persist.land.og_apps_on";
    static final String PROP_HQ_BLUR = "persist.land.og_hq_blur";
    static final String PROP_GLOBAL_FROSTED = "persist.land.og_apps_frosted";
    static final String PROP_GLOBAL_BLUR = "persist.land.og_apps_blur";
    static final String PROP_GLOBAL_TINT = "persist.land.og_apps_tint";
    static final String PROP_GLOBAL_SAT = "persist.land.og_apps_sat";
    static final String PROP_GLOBAL_REFR = "persist.land.og_apps_refr";
    static final String PROP_GLOBAL_REFR_R = "persist.land.og_apps_refr_r";
    static final String PROP_GLOBAL_LIGHT = "persist.land.og_apps_light";
    static final String PROP_GLOBAL_LIGHT_W = "persist.land.og_apps_light_w";
    static final String PROP_GLOBAL_DISPERSION = "persist.land.og_apps_dispersion";
    static final String PROP_GLOBAL_DISP_SAT = "persist.land.og_apps_disp_sat";
    static final String PROP_GLOBAL_LENS = "persist.land.og_apps_lens";
    static final String PROP_GLOBAL_LIGHT_ANGLE = "persist.land.og_apps_light_angle";
    static final String PROP_GLOBAL_DARKEN = "persist.land.og_apps_darken";
    static final String PROP_GLOBAL_TONE = "persist.land.og_apps_tone";
    static final String PROP_GLOBAL_TILE_TINT = "persist.land.og_apps_tile_tint";
    static final String PROP_PROTECT_CONTRAST = "persist.land.og_apps_protect_contrast";

    static final class Category {
        final String id;
        final String titleZh;
        final String descZh;
        final String[] packages;

        Category(String id, String titleZh, String descZh, String... packages) {
            this.id = id;
            this.titleZh = titleZh;
            this.descZh = descZh;
            this.packages = packages;
        }

        String propOn() { return "persist.land.og_cat_" + id + "_on"; }
        String propPreset() { return "persist.land.og_cat_" + id + "_preset"; }
        String propBlur() { return "persist.land.og_cat_" + id + "_blur"; }
        String propTint() { return "persist.land.og_cat_" + id + "_tint"; }
        String propRefr() { return "persist.land.og_cat_" + id + "_refr"; }
        String propLight() { return "persist.land.og_cat_" + id + "_light"; }
        String propFrosted() { return "persist.land.og_cat_" + id + "_frosted"; }
    }

    static final class AppItem {
        final String key;
        final String catId;
        final String titleZh;
        final String descZh;
        final String[] packages;

        AppItem(String key, String catId, String titleZh, String descZh, String... packages) {
            this.key = key;
            this.catId = catId;
            this.titleZh = titleZh;
            this.descZh = descZh;
            this.packages = packages;
        }

        String propOn() { return "persist.land.og_app_" + key; }
    }

    static final Category[] CATEGORIES = {
            new Category("launcher", "桌面与文件夹", "桌面展开文件夹、长按快捷菜单、桌面组件与贴纸",
                    "com.bbk.launcher2", "com.vivo.privacylauncher",
                    "com.vivo.desktop.systemui", "com.vivo.desktopstickers",
                    "com.vivo.launchercopilot", "com.vivo.carlauncher"),
            new Category("gallery", "相册与影音", "相册、相机、音乐、视频播放器与剪辑、录音机、音效",
                    "com.vivo.gallery", "com.vivo.base.gallery", "com.android.camera",
                    "com.vivo.alphacamera", "com.android.bbkmusic", "com.vivo.base.player",
                    "com.vivo.defaultPlayer", "com.vivo.videoeditor", "com.android.bbksoundrecorder",
                    "com.vivo.audiofx", "com.android.photopicker", "com.android.soundpicker"),
            new Category("settings", "设置与系统管理", "系统设置、i管家、i主题、省电、互联、账号、系统升级与无障碍",
                    "com.android.settings", "com.vivo.safecenter", "com.iqoo.secure",
                    "com.iqoo.powersaving", "com.bbk.SuperPowerSave", "com.bbk.theme",
                    "com.bbk.lite.theme", "com.bbk.scene.launcher.theme",
                    "com.vivo.connbase.connectcenter", "com.vivo.connbase.sysui",
                    "com.bbk.account", "com.bbk.cloud", "com.bbk.updater",
                    "com.vivo.devicepower", "com.vivo.findphone", "com.vivo.backuprestore",
                    "com.vivo.accessibility", "com.vivo.accessibilityenhance",
                    "com.vivo.xspace", "com.vivo.familycare.local", "com.android.storagemanager"),
            new Category("files", "文件管理与效率工具", "文件管理、原子笔记、时钟、计算器、天气、日历、浏览器、办公与魔方",
                    "com.android.filemanager", "com.android.documentsui", "com.android.notes",
                    "com.android.BBKClock", "com.android.bbkcalculator", "com.vivo.weather",
                    "com.bbk.calendar", "com.vivo.compass", "com.android.browser", "com.vivo.browser",
                    "com.vivo.smartoffice", "com.vivo.smartLife", "com.vivo.favorite",
                    "com.vivo.moodcube", "com.vivo.translator.base", "com.vivo.pay", "com.vivo.quickpay"),
            new Category("recents", "多任务、组件与搜索", "最近任务、负一屏、全局/纯净搜索、原子组件与桌面时钟天气卡片",
                    "com.vivo.recents", "com.vivo.hiboard", "com.vivo.globalsearch", "com.vivo.puresearch",
                    "com.vivo.card", "com.vivo.cardstore", "com.vivo.musicwidgetmix",
                    "com.vivo.musicmixcard", "com.bbk.photoframewidget",
                    "com.vivo.quickfunction", "com.vivo.ai.widget.component",
                    "com.vivo.ai.copilot.shortcut.component", "com.vivo.ai.widget.generate",
                    "com.vivo.widget.calendar", "com.vivo.widget.cleanspeed", "com.vivo.widget.gallery",
                    "com.vivo.widget.healthcare", "com.vivo.widget.iot", "com.vivo.widget.timemanager",
                    "com.vivo.widget.vhome", "com.vivo.widgetweather", "com.vivo.countdownwidget",
                    "com.vivo.timerwidget", "com.vivo.healthwidget", "com.vivo.video.widget",
                    "com.vivo.ese.widget", "com.vivo.familycare.widget", "com.vivo.sosappwidget",
                    "com.vivo.dream.clock", "com.vivo.dream.weather", "com.vivo.doubletimezoneclock"),
            new Category("sidebar", "侧边栏、多窗与游戏魔盒", "智能侧边栏、游戏魔盒、自由小窗、悬浮球、全局拖放、超级截屏",
                    "com.vivo.smartmultiwindow", "com.vivo.multifreeform", "com.vivo.floatingball",
                    "com.vivo.globaldragdrop", "com.vivo.smartshot", "com.vivo.minscreen",
                    "com.vivo.hover", "com.vivo.video.floating", "com.vivo.gamecube", "com.vivo.gamespace"),
            new Category("dialogs", "系统弹窗与安装器", "APK 安装器、安全校验弹窗、互传分享、打开方式、框架与权限弹窗",
                    "com.vivo.share", "com.android.intentresolver", "com.vivo.frameworkui",
                    "com.android.packageinstaller", "com.vivo.appfilter",
                    "com.android.certinstaller", "com.android.simappdialog",
                    "com.vivo.permissionmanager",
                    "com.android.permissioncontroller", "com.vivo.credentialmanager",
                    "com.android.credentialmanager", "com.vivo.doubleinstance",
                    "com.android.wifi.dialog", "com.android.wifi.dialogex", "com.android.vpndialogs"),
            new Category("lockscreen", "锁屏、指纹与上滑", "快捷上滑、指纹/人脸与智能解锁界面、息屏显示、锁屏画报",
                    "com.vivo.upslide", "com.vivo.fingerprintui", "com.vivo.faceui",
                    "com.vivo.faceunlock", "com.vivo.smartunlock",
                    "com.vivo.nightpearl", "com.vivo.magazine"),
            new Category("comms", "电话、信息与商店", "联系人、信息、通话界面、应用商店",
                    "com.android.contacts", "com.android.contactspicker", "com.android.mms",
                    "com.android.incallui", "com.android.server.telecomui", "com.bbk.appstore"),
            new Category("extras", "输入法、耳机与蓝心 AI", "Jovi/蓝心输入法、vivo 耳机弹窗、智慧按键与蓝心小V",
                    "com.vivo.ai.ime.nex", "com.android.vivo.tws.vivotws", "com.vivo.SmartKey",
                    "com.vivo.assistant", "com.vivo.agent", "com.vivo.ai.base.copilot", "com.vivo.ai.gptagent"),
    };

    /** 独立单应用开关列表（覆盖常用 OriginOS 应用，便于精细开关）。 */
    static final AppItem[] APPS = {
            new AppItem("gallery", "gallery", "相册", "com.vivo.gallery / base.gallery",
                    "com.vivo.gallery", "com.vivo.base.gallery"),
            new AppItem("settings", "settings", "系统设置", "com.android.settings",
                    "com.android.settings"),
            new AppItem("filemanager", "files", "文件管理", "com.android.filemanager / documentsui",
                    "com.android.filemanager", "com.android.documentsui"),
            new AppItem("notes", "files", "原子笔记", "com.android.notes", "com.android.notes"),
            new AppItem("clock", "files", "时钟", "com.android.BBKClock", "com.android.BBKClock"),
            new AppItem("calculator", "files", "计算器", "com.android.bbkcalculator", "com.android.bbkcalculator"),
            new AppItem("weather", "files", "天气", "com.vivo.weather", "com.vivo.weather"),
            new AppItem("calendar", "files", "日历", "com.bbk.calendar", "com.bbk.calendar"),
            new AppItem("compass", "files", "指南针", "com.vivo.compass", "com.vivo.compass"),
            new AppItem("browser", "files", "vivo 浏览器", "com.android.browser / com.vivo.browser",
                    "com.android.browser", "com.vivo.browser"),
            new AppItem("moodcube", "files", "心情魔方与视频剪辑", "moodcube / videoeditor",
                    "com.vivo.moodcube", "com.vivo.videoeditor"),
            new AppItem("camera", "gallery", "相机", "com.android.camera / alphacamera",
                    "com.android.camera", "com.vivo.alphacamera"),
            new AppItem("music", "gallery", "i音乐", "com.android.bbkmusic", "com.android.bbkmusic"),
            new AppItem("player", "gallery", "视频播放器", "com.vivo.base.player / defaultPlayer",
                    "com.vivo.base.player", "com.vivo.defaultPlayer"),
            new AppItem("recorder", "gallery", "录音机与音效", "bbksoundrecorder / audiofx",
                    "com.android.bbksoundrecorder", "com.vivo.audiofx"),
            new AppItem("safecenter", "settings", "i管家", "safecenter / iqoo.secure / powersaving",
                    "com.vivo.safecenter", "com.iqoo.secure", "com.iqoo.powersaving"),
            new AppItem("itheme", "settings", "i主题", "com.bbk.theme / lite.theme",
                    "com.bbk.theme", "com.bbk.lite.theme"),
            new AppItem("connect", "settings", "互传与设备互联", "connectcenter / connbase.sysui",
                    "com.vivo.connbase.connectcenter", "com.vivo.connbase.sysui"),
            new AppItem("gamecube", "sidebar", "游戏魔盒与游戏空间", "gamecube / gamespace",
                    "com.vivo.gamecube", "com.vivo.gamespace"),
            new AppItem("installer", "dialogs", "应用安装器与安全弹窗", "packageinstaller / appfilter / certinstaller",
                    "com.android.packageinstaller", "com.vivo.appfilter",
                    "com.android.certinstaller", "com.android.simappdialog"),
            new AppItem("contacts", "comms", "电话与联系人", "contacts / incallui / telecomui",
                    "com.android.contacts", "com.android.incallui", "com.android.server.telecomui"),
            new AppItem("mms", "comms", "信息", "com.android.mms", "com.android.mms"),
            new AppItem("appstore", "comms", "应用商店", "com.bbk.appstore", "com.bbk.appstore"),
            new AppItem("keyboard", "extras", "系统输入法", "com.vivo.ai.ime.nex", "com.vivo.ai.ime.nex"),
            new AppItem("tws", "extras", "vivo 耳机弹窗", "com.android.vivo.tws.vivotws", "com.android.vivo.tws.vivotws"),
            new AppItem("ai", "extras", "蓝心小V 与 AI", "assistant / agent / copilot",
                    "com.vivo.assistant", "com.vivo.agent", "com.vivo.ai.base.copilot", "com.vivo.ai.gptagent"),
    };

    private static final Map<String, Category> PKG_TO_CAT = new HashMap<>();
    private static final Map<String, AppItem> PKG_TO_APP = new HashMap<>();

    static {
        for (Category c : CATEGORIES) {
            for (String p : c.packages) PKG_TO_CAT.put(p, c);
        }
        for (AppItem a : APPS) {
            for (String p : a.packages) PKG_TO_APP.put(p, a);
        }
    }

    /** 汇总当前所有已启用分类和单应用对应的全部包名（含核心系统作用域），用于一键同步 LSPosed 作用域。 */
    static List<String> collectEnabledScopePackages(java.util.function.BiFunction<String, String, String> getter) {
        Set<String> out = new LinkedHashSet<>();
        out.add("system");
        out.add("com.android.systemui");
        out.add("com.vivo.systemuiplugin");
        out.add("com.android.settings");
        out.add("com.bbk.updater");
        boolean master = !"0".equals(getter.apply(PROP_MASTER, "1").trim());
        if (!master) return new ArrayList<>(out);
        for (Category c : CATEGORIES) {
            if ("0".equals(getter.apply(c.propOn(), "1").trim())) continue;
            for (String pkg : c.packages) {
                AppItem item = PKG_TO_APP.get(pkg);
                if (item != null && "0".equals(getter.apply(item.propOn(), "1").trim())) continue;
                out.add(pkg);
            }
        }
        return new ArrayList<>(out);
    }

    /** 是否应该在本进程安装 AppGlassEngine（排除 system_server、SystemUI、Plugin、:island 与模块自身）。 */
    static boolean wants(String processName) {
        if (processName == null || processName.isEmpty()) return false;
        if ("system".equals(processName) || "android".equals(processName) || "system_server".equals(processName)) return false;
        if (processName.endsWith(":island")) return false;
        if (processName.startsWith("com.android.systemui") || processName.startsWith("com.vivo.systemuiplugin")) return false;
        if (processName.startsWith("io.fyndae.originglass")) return false;
        return true;
    }

    private static final String TAG = "OriginGlass";
    private static final int GLASS_MIN = 401, GLASS_MAX = 434;
    private static final int MAX_POS = 8;
    private static final String[] GEO = {"mBlurRadius", "mSaturation", "mMaskOpacity_1", "mMaskOpacity_2",
            "mMaskOpacity_3", "mFinalOpacity", "mRefractionIntensity", "mRefractionRange", "mLight1Intensity",
            "mLight1StrokeWidth"};
    private static final String[] OPT_FLOATS = {"mDispersionIntensity", "mDispersionSaturation",
            "mLensRefractionScale", "mLight1Rotation", "mDarkenPercent"};
    private static final String[] POS_GEO = {"mBlurGeometry", "mForegroundBlurGeometry", "mBackgroundBlurGeometry",
            "mAfterBackgroundBlurGeometry", "mAfterForegroundBlurGeometry"};

    private static final ThreadLocal<Boolean> IN_PARAMS = ThreadLocal.withInitial(() -> false);
    private static final ThreadLocal<Integer> C_DEPTH = ThreadLocal.withInitial(() -> 0);
    private static final ThreadLocal<View> CURRENT_VIEW = new ThreadLocal<>();

    private static final class Rec {
        final int[] style = new int[MAX_POS];
        final Object[][] force = new Object[MAX_POS][];
        final Method[] cm = new Method[MAX_POS];
        final Object[][] cargs = new Object[MAX_POS][];

        Rec() {
            Arrays.fill(style, -1);
        }
    }

    private static final class GeoState {
        final float[] orig, out;
        final float[] optOrig, optOut;
        int origMaskColor1, outMaskColor1;
        int origMaskFusion1, outMaskFusion1;
        boolean hasMask1;

        GeoState(int n, int on) {
            orig = new float[n];
            out = new float[n];
            optOrig = new float[on];
            optOut = new float[on];
        }
    }

    private final XposedModule module;
    private final String basePkg;
    private final Category cat;
    private final AppItem appItem;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable replayAll = this::replayAll;

    private volatile boolean active = true;
    private volatile boolean hqBlur = true;
    private volatile boolean upgradeFrosted = true;
    private volatile boolean protectContrast = true;
    private volatile float effBlur = 1f, effTint = 1f, effSat = 1f, effRefr = 1f, effRefrR = 1f, effLight = 1f, effLightW = 1f;
    private volatile float effDispersion = 1f, effDispSat = 1f, effLens = 1f, effLightAngle = 0f, effDarken = 1f;
    private volatile String surfaceTone = "auto";
    private volatile float tileTintLevel = 1f;

    private Field[] geo;
    private final Field[] optGeo = new Field[OPT_FLOATS.length];
    private Field fStyle, fSfGeo, fContentType, fView;
    private Field fNeedGlass;
    private Field fLightColor, fL1LenL, fL1LenR;
    private Field fMaskColor1, fMaskFusion1, fMaskColor2, fMaskFusion2;
    private Field fLiquidFusionColor, fLiquidFusionAbsorbColor, fLiquidFusionAlpha;
    private final Field[] posGeo = new Field[POS_GEO.length];
    private Method mForce, mGlassCustom, mInnerLight;

    private final Map<Object, Rec> recs = new WeakHashMap<>();
    private final Map<Object, GeoState> geoStates = new WeakHashMap<>();
    private final Map<Object, Boolean> upgradedGeos = Collections.synchronizedMap(new WeakHashMap<>());
    private final Map<Object, Boolean> customScaledGeos = Collections.synchronizedMap(new WeakHashMap<>());
    private final ConcurrentHashMap<Class<?>, Integer> classFlagsCache = new ConcurrentHashMap<>();
    private final boolean inLauncher;

    private static final int CF_BACKDROP = 1;
    private static final int CF_CLOSED_FOLDER = 2;
    private static final int CF_LAUNCHER_POPUP = 4;
    private static final int CF_SENSITIVE = 8;
    private static final int CF_PROGRESS = 16;
    private static final int CF_POPUP_DIALOG = 32;

    AppGlassEngine(XposedModule module, String processName) {
        this.module = module;
        int colon = processName.indexOf(':');
        this.basePkg = colon > 0 ? processName.substring(0, colon) : processName;
        this.inLauncher = "com.bbk.launcher2".equals(basePkg) || "com.vivo.privacylauncher".equals(basePkg);
        this.cat = PKG_TO_CAT.get(basePkg);
        this.appItem = PKG_TO_APP.get(basePkg);
    }

    void install() throws Throwable {
        load();
        Conf.subscribe(k -> {
            if (k != null && (k.startsWith("og_apps_") || k.startsWith("og_cat_") || k.startsWith("og_app_")
                    || k.startsWith("og_launcher_") || "og_hq_blur".equals(k)
                    || "og_blur_quality".equals(k) || "og_bg_blur_scale".equals(k))) {
                load();
                BlurQuality.reload();
                main.removeCallbacks(replayAll);
                main.postDelayed(replayAll, 32);
            }
        });

        Class<?> bm = Class.forName("android.view.blur.BlurMaterial");
        Method resolveGlass = null, resolveBlur = null, params = null;
        for (Method x : bm.getDeclaredMethods()) {
            if (!Modifier.isStatic(x.getModifiers())) continue;
            String n = x.getName();
            if ("resolveGlassEffectBlurGeometryByStyle".equals(n) && x.getParameterCount() == 2) resolveGlass = x;
            else if ("resolveBlurGeometryByStyle".equals(n) && x.getParameterCount() == 2) resolveBlur = x;
            else if ("getGlassEffectParamsByStyle".equals(n) && x.getParameterCount() == 1) params = x;
        }
        if (resolveGlass == null) throw new NoSuchMethodException("resolveGlassEffectBlurGeometryByStyle");

        Class<?> gc = resolveGlass.getParameterTypes()[0];
        initGeoFields(gc);

        module.hook(resolveGlass).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object g = chain.getArg(0);
            Object s = chain.getArg(1);
            if (IN_PARAMS.get() || g == null || !(s instanceof Integer style)) return chain.proceed();
            if (style < GLASS_MIN || style > GLASS_MAX) return chain.proceed();
            Object r = chain.proceed();
            View curV = CURRENT_VIEW.get();
            if (!active || isProtectedView(curV, g) || isFullScreenBackdrop(null, curV) || isClosedFolderIcon(curV)) {
                restore(g);
                return r;
            }
            scaleGlass(g, curV, false);
            guardLauncherPopupContrast(g, curV);
            guardDarkModePopupMask(g, curV);
            return r;
        });

        if (resolveBlur != null) {
            module.hook(resolveBlur).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                Object g = chain.getArg(0);
                Object s = chain.getArg(1);
                Object r = chain.proceed();
                if (IN_PARAMS.get() || g == null || !(s instanceof Integer style)) return r;
                if (!active || style < 0 || (style >= GLASS_MIN && style <= GLASS_MAX)) return r;
                View curV = CURRENT_VIEW.get();
                if (isProtectedView(curV, g) || isFullScreenBackdrop(null, curV) || isClosedFolderIcon(curV)) return r;
                if (hqBlur) applyHqBlur(g, curV);
                if (style >= 0 && upgradeFrosted) upgradeFrosted(g, curV);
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
        int n = hookCustomized(vi);
        hookForce(vi);
        int rn = hookBlurRenderNode(vi);
        Log.i(TAG, "AppGlassEngine installed in " + basePkg + " (cat=" + (cat != null ? cat.id : "generic")
                + ", active=" + active + ", custom x" + n + ", renderNode x" + rn + ")");
    }

    private void hookWindowAndBackdropBlur(Class<?> vi) {
        Method mWinBlur = findMethod(vi, "setWindowBlurEffect", int.class, boolean.class);
        if (mWinBlur != null) {
            module.hook(mWinBlur).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                View prevV = CURRENT_VIEW.get();
                CURRENT_VIEW.set(viewOf(chain.getThisObject()));
                try {
                    return chain.proceed();
                } finally {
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
                CURRENT_VIEW.set(viewOf(chain.getThisObject()));
                try {
                    return chain.proceed();
                } finally {
                    CURRENT_VIEW.set(prevV);
                }
            });
        }
    }

    /** 全域 RenderNode 兜底拦截：捕获 setBlurCustomized / setBackdropBlurEffect / 窗口模糊等所有绕过预设表的模糊表面。 */
    private int hookBlurRenderNode(Class<?> vi) {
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
                            maybePromoteRenderNodeGeometry(v, chain.getArg(1));
                        }
                        return chain.proceed();
                    });
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            for (Method m : vi.getDeclaredMethods()) {
                if (!"setBlurGeometryToRenderNode".equals(m.getName())) continue;
                if (m.isSynthetic() || m.isBridge() || Modifier.isAbstract(m.getModifiers()) || Modifier.isNative(m.getModifiers())) continue;
                if (m.getParameterCount() == 2) {
                    m.setAccessible(true);
                    module.hook(m).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                        View v = viewOf(chain.getThisObject());
                        maybePromoteRenderNodeGeometry(v, chain.getArg(1));
                        return chain.proceed();
                    });
                    hits++;
                }
            }
        } catch (Throwable ignored) {
        }
        return hits;
    }

    private void maybePromoteRenderNodeGeometry(View v, Object g) {
        if (v == null || g == null) return;
        boolean backdrop = isFullScreenBackdrop(null, v);
        if (hqBlur) {
            boolean fullResAllowed = !backdrop && (!inLauncher || isLauncherPopupView(v));
            BlurQuality.apply(g, backdrop, fullResAllowed, v, false);
        }
        if (!active) {
            if (!Boolean.TRUE.equals(upgradedGeos.get(g))) {
                restore(g);
                upgradedGeos.put(g, Boolean.TRUE);
            }
            return;
        }
        // O(1) 热路径缓存：滑动页面/120Hz 渲染期间已判定过的几何对象直接跳过，零反射/零字符串分配
        if (Boolean.TRUE.equals(upgradedGeos.get(g))) return;
        try {
            float br = geo[0] != null ? geo[0].getFloat(g) : 0f;
            boolean hasGlass = fNeedGlass != null && fNeedGlass.getBoolean(g);
            if (br <= 0.005f && !hasGlass) return;
            if (backdrop || isProtectedView(v, g) || isSensitiveView(v) || isClosedFolderIcon(v)) {
                upgradedGeos.put(g, Boolean.TRUE);
                return;
            }
            if (!hasGlass) {
                if (upgradeFrosted) {
                    upgradeFrosted(g, v);
                } else {
                    upgradedGeos.put(g, Boolean.TRUE);
                }
            } else {
                boolean skipBlurAndTint = Boolean.TRUE.equals(customScaledGeos.get(g));
                scaleGlass(g, v, skipBlurAndTint);
                guardLauncherPopupContrast(g, v);
                guardDarkModePopupMask(g, v);
                upgradedGeos.put(g, Boolean.TRUE);
            }
        } catch (Throwable ignored) {
        }
    }

    private void initGeoFields(Class<?> gc) {
        geo = new Field[GEO.length];
        for (int i = 0; i < GEO.length; i++) {
            Field f = findField(gc, GEO[i]);
            if (f != null && f.getType() == float.class) geo[i] = f;
        }
        BlurQuality.ensureFields(gc);
        fStyle = findField(gc, "mStyle");
        fNeedGlass = findField(gc, "mNeedGlassEffect");
        if (fNeedGlass == null) fNeedGlass = findField(gc, "mNeedGlass");
        fLightColor = findField(gc, "mLight1Color");
        fL1LenL = findField(gc, StrVault.s(StrVault.FLD_L1_LEN_L));
        fL1LenR = findField(gc, StrVault.s(StrVault.FLD_L1_LEN_R));
        fMaskColor1 = findField(gc, "mMaskColor_1");
        fMaskFusion1 = findField(gc, "mMaskFusion_1");
        fMaskColor2 = findField(gc, "mMaskColor_2");
        fMaskFusion2 = findField(gc, "mMaskFusion_2");
        for (int i = 0; i < OPT_FLOATS.length; i++) {
            Field f = findField(gc, OPT_FLOATS[i]);
            optGeo[i] = (f != null && f.getType() == float.class) ? f : null;
        }
        fLiquidFusionColor = findField(gc, "mLiquidFusionColor");
        fLiquidFusionAbsorbColor = findField(gc, "mLiquidFusionAbsorbColor");
        fLiquidFusionAlpha = findField(gc, "mLiquidFusionAlpha");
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
            boolean ok = true;
            for (int idx : ops) if (ps[idx] != float.class) { ok = false; break; }
            if (!ok) continue;
            final Method mx = x;
            final boolean isDirectBlur = !"setMaterialCustomized".equals(mn);
            mx.setAccessible(true);
            module.hook(x).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
                int depth = C_DEPTH.get();
                if (depth > 0) return chain.proceed();
                C_DEPTH.set(1);
                Object self = chain.getThisObject();
                View v = viewOf(self);
                View prevV = CURRENT_VIEW.get();
                CURRENT_VIEW.set(v);
                try {
                    int pos = (n == 14 && chain.getArg(13) instanceof Integer p) ? p : 0;
                    int style = styleOf(self, pos);
                    if (style < 0) style = lastStyle(self, pos);
                    boolean glass = style >= GLASS_MIN && style <= GLASS_MAX;
                    boolean frosted = style > 0 && style < GLASS_MIN;
                    if (!glass && !frosted && style != 0 && !isDirectBlur) return chain.proceed();
                    if (!isDirectBlur) recordCustom(self, pos, mx, chain.getArgs().toArray());
                    if (!active || OriginUiBlurBypass.isGradientBlurView(v) || isSensitiveView(v)
                            || isProgressLikeView(v) || isFullScreenBackdrop(self, v) || isClosedFolderIcon(v)) {
                        return chain.proceed();
                    }
                    Object r;
                    boolean scaledCustom = false;
                    boolean customTone = !"auto".equals(surfaceTone);
                    if (!customTone && effBlur == 1f && effTint == 1f && tileTintLevel == 1f && !frosted && !isDirectBlur) {
                        r = chain.proceed();
                    } else {
                        Object[] a = chain.getArgs().toArray();
                        float origBlur = (Float) a[0];
                        if (origBlur <= 0.005f) return chain.proceed();
                        a[0] = ((frosted || isDirectBlur) && origBlur < 0.03f)
                                ? clamp(0.08f * effBlur, 0.03f, 0.42f) : origBlur * effBlur;
                        float kt = effTint * tileTintLevel;
                        if ("clear".equals(surfaceTone)) {
                            for (int i : ops) a[i] = Math.min(0.16f, (Float) a[i] * kt * 0.25f);
                            if (a.length > 4 && a[4] instanceof Integer f1 && f1 == 6) a[4] = 0;
                        } else if ("white".equals(surfaceTone)) {
                            a[2] = 0xFFFFFFFF;
                            a[4] = 0;
                            a[3] = clamp(((Float) a[3]) * kt + 0.36f * tileTintLevel, 0f, 0.92f);
                            for (int i : ops) if (i != 3) a[i] = Math.min(1f, (Float) a[i] * kt * 0.35f);
                        } else if ("dark".equals(surfaceTone)) {
                            a[2] = 0xFF0A0C12;
                            a[4] = 0;
                            a[3] = clamp(((Float) a[3]) * kt + 0.40f * tileTintLevel, 0f, 0.92f);
                            for (int i : ops) if (i != 3) a[i] = 0f;
                        } else {
                            for (int i : ops) a[i] = Math.min(1f, (Float) a[i] * kt);
                        }
                        // 保护桌面长按快捷菜单在浅色模式下的底色可读性与模糊扩散，避免黑字沉底或下方图标透出锐利荧光色块
                        if (inLauncher && isLauncherPopupView(v) && "auto".equals(surfaceTone)) {
                            if (effBlur > 0.05f && (Float) a[0] < 0.10f) a[0] = 0.10f;
                            if (!isNightMode(v) && a[2] instanceof Integer col1 && isLightColor(col1)) {
                                if ((Float) a[3] < 0.48f) a[3] = 0.48f;
                            }
                        }
                        scaledCustom = true;
                        r = chain.proceed(a);
                    }
                    if (scaledCustom) {
                        Object g = geometryOf(self, pos);
                        if (g != null) customScaledGeos.put(g, Boolean.TRUE);
                    }
                    if (!glass && upgradeFrosted && v != null
                            && !isFullScreenBackdrop(self, v) && !isLauncherPopupView(v)) {
                        applyPromotedGlassToView(self, v, pos);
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

    private void hookForce(Class<?> vi) throws Throwable {
        Method force = vi.getDeclaredMethod("setMaterialForce", int.class, int.class, int.class);
        force.setAccessible(true);
        mForce = force;
        module.hook(force).setExceptionMode(ExceptionMode.PROTECTIVE).intercept(chain -> {
            Object self = chain.getThisObject();
            View v = viewOf(self);
            View prevV = CURRENT_VIEW.get();
            CURRENT_VIEW.set(v);
            try {
                Object[] args = chain.getArgs().toArray();
                Object r = chain.proceed();
                if (args[0] instanceof Integer style && args[2] instanceof Integer pos) {
                    if (Boolean.TRUE.equals(r) && style >= 0) recordForce(self, pos, args, style);
                    else clearRec(self, pos);
                }
                return r;
            } finally {
                CURRENT_VIEW.set(prevV);
            }
        });
    }

    private void scaleGlass(Object g, View curV, boolean skipBlurAndTint) {
        if (hqBlur) applyHqBlur(g, curV);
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
                    float k = (skipBlurAndTint && (i == 0 || (i >= 2 && i <= 4))) ? 1f : factor(i);
                    float v = orig * k;
                    if (!skipBlurAndTint) {
                        if ("clear".equals(surfaceTone)) {
                            if (i >= 2 && i <= 4) v = Math.min(0.16f, v * 0.25f);
                        } else if ("white".equals(surfaceTone)) {
                            if (i == 2) v = clamp(v + 0.36f * tileTintLevel, 0f, 0.92f);
                            else if (i == 3) v *= 0.35f;
                            else if (i == 4) v = 0f;
                        } else if ("dark".equals(surfaceTone)) {
                            if (i == 2) v = clamp(v + 0.40f * tileTintLevel, 0f, 0.92f);
                            else if (i == 3 || i == 4) v = 0f;
                        }
                    }
                    if ((i >= 2 && i <= 5) || i == 8) v = Math.min(1f, v);
                    if (Float.compare(v, now) != 0) f.setFloat(g, v);
                    st.orig[i] = orig;
                    st.out[i] = v;
                } catch (Throwable ignored) {
                }
            }
            if (!skipBlurAndTint && fMaskColor1 != null && fMaskFusion1 != null) {
                try {
                    int nowCol = fMaskColor1.getInt(g);
                    int nowFus = fMaskFusion1.getInt(g);
                    int origCol = !fresh && st.hasMask1 && nowCol == st.outMaskColor1 ? st.origMaskColor1 : nowCol;
                    int origFus = !fresh && st.hasMask1 && nowFus == st.outMaskFusion1 ? st.origMaskFusion1 : nowFus;
                    int outCol = origCol, outFus = origFus;
                    if ("clear".equals(surfaceTone)) {
                        if (outFus == 6) outFus = 0;
                    } else if ("white".equals(surfaceTone)) {
                        outCol = 0xFFFFFFFF;
                        outFus = 0;
                    } else if ("dark".equals(surfaceTone)) {
                        outCol = 0xFF0A0C12;
                        outFus = 0;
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
                    float v = computeOpticValue(j, orig);
                    if (Float.compare(v, now) != 0) f.setFloat(g, v);
                    st.optOrig[j] = orig;
                    st.optOut[j] = v;
                } catch (Throwable ignored) {
                }
            }
            if (fresh) geoStates.put(g, st);
        }
    }

    private float computeOpticValue(int j, float orig) {
        return switch (j) {
            case 0 -> effDispersion != 1f ? clamp((orig > 0f ? orig : 0.16f) * effDispersion, 0f, 1.5f) : orig;
            case 1 -> effDispSat != 1f ? clamp((orig > 0f ? orig : 1.0f) * effDispSat, 0f, 3.0f) : orig;
            case 2 -> effLens != 1f ? clamp((orig > 0f ? orig : 0.18f) * effLens, 0f, 1.5f) : orig;
            case 3 -> effLightAngle != 0f ? effLightAngle : orig;
            case 4 -> effDarken != 1f ? clamp((orig > 0f ? orig : 0.14f) * effDarken, 0f, 0.92f) : orig;
            default -> orig;
        };
    }

    private void applyOptics(Object g) {
        if (g == null) return;
        try {
            for (int j = 0; j < optGeo.length; j++) {
                Field f = optGeo[j];
                if (f == null) continue;
                float orig = f.getFloat(g);
                float v = computeOpticValue(j, orig);
                if (Float.compare(v, orig) != 0) f.setFloat(g, v);
            }
            if ("clear".equals(surfaceTone)) {
                if (fMaskFusion1 != null && fMaskFusion1.getInt(g) == 6) fMaskFusion1.setInt(g, 0);
                for (int idx = 2; idx <= 4; idx++) {
                    if (geo[idx] != null) geo[idx].setFloat(g, Math.min(0.16f, geo[idx].getFloat(g) * 0.25f));
                }
            } else if ("white".equals(surfaceTone)) {
                if (fMaskColor1 != null) fMaskColor1.setInt(g, 0xFFFFFFFF);
                if (fMaskFusion1 != null) fMaskFusion1.setInt(g, 0);
                if (geo[2] != null) geo[2].setFloat(g, clamp(geo[2].getFloat(g) + 0.36f * tileTintLevel, 0f, 0.92f));
                if (geo[3] != null) geo[3].setFloat(g, geo[3].getFloat(g) * 0.35f);
            } else if ("dark".equals(surfaceTone)) {
                if (fMaskColor1 != null) fMaskColor1.setInt(g, 0xFF0A0C12);
                if (fMaskFusion1 != null) fMaskFusion1.setInt(g, 0);
                if (geo[2] != null) geo[2].setFloat(g, clamp(geo[2].getFloat(g) + 0.40f * tileTintLevel, 0f, 0.92f));
                if (geo[3] != null) geo[3].setFloat(g, 0f);
                if (geo[4] != null) geo[4].setFloat(g, 0f);
            }
        } catch (Throwable ignored) {
        }
    }

    private void upgradeFrosted(Object g, View curV) {
        if (fNeedGlass == null) return;
        try {
            if (fNeedGlass.getBoolean(g)) return;
            boolean dialogPkg = cat != null && "dialogs".equals(cat.id);
            boolean sensitive = isSensitiveView(curV);
            fNeedGlass.setBoolean(g, true);
            if (geo[0] != null) geo[0].setFloat(g, clamp(Math.max(geo[0].getFloat(g), 0.06f) * effBlur, 0f, 1.0f));
            for (int idx = 2; idx <= 4; idx++) {
                if (geo[idx] != null) {
                    float origOp = geo[idx].getFloat(g);
                    if (origOp > 0.01f) {
                        float capped = origOp >= 0.72f ? Math.min(origOp * 0.60f, 0.54f) : origOp;
                        geo[idx].setFloat(g, clamp(capped * effTint, 0f, 0.86f));
                    }
                }
            }
            float baseRefr = sensitive ? 42f : (dialogPkg ? 70f : 86f);
            float baseRange = sensitive ? 12f : (dialogPkg ? 20f : 24f);
            if (geo[6] != null) geo[6].setFloat(g, clamp(baseRefr * effRefr, 0f, sensitive ? 54f : 165f));
            if (geo[7] != null) geo[7].setFloat(g, clamp(baseRange * effRefr * effRefrR, 0f, sensitive ? 16f : 48f));
            if (fLightColor != null) fLightColor.setInt(g, -1);
            if (geo[8] != null) geo[8].setFloat(g, clamp((sensitive ? 0.30f : 0.44f) * effLight, 0f, 0.82f));
            if (geo[9] != null) geo[9].setFloat(g, clamp((sensitive ? 1.8f : 2.2f) * Math.max(0.5f, effLight * effLightW), 0f, 4.2f));
            if (fL1LenL != null) fL1LenL.setFloat(g, -1f);
            if (fL1LenR != null) fL1LenR.setFloat(g, -1f);
            applyOptics(g);
            guardLauncherPopupContrast(g, curV);
            guardDarkModePopupMask(g, curV);
            upgradedGeos.put(g, Boolean.TRUE);
        } catch (Throwable ignored) {
        }
    }

    private void applyHqBlur(Object g, View curV) {
        if (g == null) return;
        boolean backdrop = isFullScreenBackdrop(null, curV);
        boolean fullResAllowed = !backdrop && (!inLauncher || isLauncherPopupView(curV));
        BlurQuality.apply(g, backdrop, fullResAllowed, curV, true);
    }

    /** 保护桌面长按快捷菜单（PopupFusionLayout / ArrowPopup）：确保模糊充分扩散、饱和与折射不过曝，浅色黑字永不丢失可读性。 */
    private void guardLauncherPopupContrast(Object g, View curV) {
        if (!inLauncher || g == null || curV == null || !isLauncherPopupView(curV) || !"auto".equals(surfaceTone)) return;
        try {
            if (geo[0] != null && effBlur > 0.05f) {
                float br = geo[0].getFloat(g);
                if (br > 0.001f && br < 0.10f) geo[0].setFloat(g, 0.10f);
            }
            if (geo[1] != null) {
                float sat = geo[1].getFloat(g);
                if (sat > 28f) geo[1].setFloat(g, 28f);
            }
            if (geo[6] != null) {
                float rf = geo[6].getFloat(g);
                if (rf > 110f) geo[6].setFloat(g, 110f);
            }
            if (!isNightMode(curV) && fMaskColor1 != null && geo[2] != null) {
                int col1 = fMaskColor1.getInt(g);
                if (isLightColor(col1)) {
                    float op1 = geo[2].getFloat(g);
                    if (op1 < 0.48f) geo[2].setFloat(g, 0.48f);
                }
            }
        } catch (Throwable ignored) {
        }
    }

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

    private boolean isProtectedView(View v, Object g) {
        if (OriginUiBlurBypass.isGradientBlurView(v) || isGradientGeometry(g)) return true;
        return protectContrast && isProgressLikeView(v);
    }

    private int classFlags(Class<?> c) {
        Integer cached = classFlagsCache.get(c);
        if (cached != null) return cached;
        String cn = c.getName().toLowerCase(Locale.US);
        int flags = 0;
        if (cn.contains("dynamicblur") || cn.contains("transitionblur")
                || cn.contains("popupbgblurview") || cn.contains("drawerblurview")
                || cn.contains("newblurview") || cn.contains("folderbgblur")) {
            flags |= CF_BACKDROP;
        }
        if (inLauncher && (cn.contains("originfoldericonblurview") || cn.contains("foldericonblur")
                || cn.contains("foldericon"))) {
            flags |= CF_CLOSED_FOLDER;
        }
        if (cn.contains("popupfusionlayout") || cn.contains("arrowpopup")
                || cn.contains("popupcontainerwitharrow") || cn.contains("popupcontainerfunctionview")
                || cn.contains("popupcontainerbubbleview") || cn.contains("customdeepshortcutview")
                || cn.contains("popupfunctionitemview") || cn.contains("abstractfloatingview")
                || cn.contains("menurootcontainer") || cn.contains("applocatepopupwindow")
                || cn.contains("vmenupopup")
                || (inLauncher && (cn.contains("vliquidfusionlayout") || cn.contains("vpopupdesignframelayout")
                || cn.contains("vlistpopupwindow")))) {
            flags |= CF_LAUNCHER_POPUP;
        }
        if (cn.contains("biometric") || cn.contains("fingerprint") || cn.contains("password") || cn.contains("keyguard")) {
            flags |= CF_SENSITIVE;
        }
        if (cn.contains("seekbarprogress") || cn.contains("progressview")) {
            flags |= CF_PROGRESS;
        }
        if (cn.contains("popup") || cn.contains("menu") || cn.contains("dialog") || cn.contains("alert")) {
            flags |= CF_POPUP_DIALOG;
        }
        classFlagsCache.put(c, flags);
        return flags;
    }

    private boolean isProgressLikeView(View v) {
        if (v == null) return false;
        if (v instanceof ProgressBar || "ProgressView".equals(v.getTag())) return true;
        if ((classFlags(v.getClass()) & CF_PROGRESS) != 0) return true;
        if (inLauncher) return false;
        try {
            int id = v.getId();
            if (id != View.NO_ID) {
                String name = v.getResources().getResourceEntryName(id).toLowerCase(Locale.US);
                return name.contains("progress") && (name.contains("seek") || name.contains("volume") || name.contains("bright"));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private boolean isClosedFolderIcon(View v) {
        if (!inLauncher || v == null) return false;
        Object cur = v;
        for (int i = 0; i < 4 && cur instanceof View cv; i++) {
            int fl = classFlags(cv.getClass());
            if ((fl & CF_LAUNCHER_POPUP) != 0) return false;
            if ((fl & CF_CLOSED_FOLDER) != 0) return true;
            cur = cv.getParent();
        }
        return false;
    }

    private void guardDarkModePopupMask(Object g, View curV) {
        if (!protectContrast || curV == null || !isNightMode(curV) || !isPopupOrDialogView(curV)) return;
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

    private static boolean isNightMode(View v) {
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
            if ((classFlags(cv.getClass()) & CF_POPUP_DIALOG) != 0) return true;
            cur = cv.getParent();
        }
        return false;
    }

    private static boolean isLightColor(int c) {
        return (Color.red(c) * 299 + Color.green(c) * 587 + Color.blue(c) * 114) >= 175000;
    }

    private boolean isGradientGeometry(Object g) {
        return BlurQuality.isGradientGeometry(g);
    }

    private boolean isSensitiveView(View v) {
        return v != null && (classFlags(v.getClass()) & CF_SENSITIVE) != 0;
    }

    private float factor(int i) {
        switch (i) {
            case 0: return effBlur;
            case 1: return effSat;
            case 2: case 3: case 4: return effTint * tileTintLevel;
            case 6: return effRefr;
            case 7: return effRefr * effRefrR;
            case 8: return effLight;
            case 9: return effLight * effLightW;
            default: return 1f;
        }
    }

    private void load() {
        boolean master = !"0".equals(Conf.get(PROP_MASTER, "1").trim());
        hqBlur = !"0".equals(Conf.get(PROP_HQ_BLUR, "1").trim());
        boolean catOn = cat == null || !"0".equals(Conf.get(cat.propOn(), "1").trim());
        boolean appOn = appItem == null || !"0".equals(Conf.get(appItem.propOn(), "1").trim());
        active = master && catOn && appOn;

        float gBlur = num(PROP_GLOBAL_BLUR, 1f, 0f, 3f);
        float gTint = num(PROP_GLOBAL_TINT, 1f, 0f, 3f);
        float gRefr = num(PROP_GLOBAL_REFR, 1f, 0f, 3f);
        float gLight = num(PROP_GLOBAL_LIGHT, 1f, 0f, 3f);
        boolean gFrosted = !"0".equals(Conf.get(PROP_GLOBAL_FROSTED, "1").trim());

        String preset = cat != null ? Conf.get(cat.propPreset(), "default").trim() : "default";
        float cBlur = cat != null ? num(cat.propBlur(), 1f, 0f, 3f) : 1f;
        float cTint = cat != null ? num(cat.propTint(), 1f, 0f, 3f) : 1f;
        float cRefr = cat != null ? num(cat.propRefr(), 1f, 0f, 3f) : 1f;
        float cLight = cat != null ? num(cat.propLight(), 1f, 0f, 3f) : 1f;

        String cf = cat != null ? Conf.get(cat.propFrosted(), "global").trim() : "global";
        upgradeFrosted = "on".equals(cf) || (!"off".equals(cf) && gFrosted);

        float pBlur = switch (preset) { case "realistic" -> 0.55f; case "liquid" -> 0.35f; case "frosted" -> 1.45f; default -> 1f; };
        float pTint = switch (preset) { case "realistic" -> 0.52f; case "liquid" -> 0.38f; case "frosted" -> 1.35f; default -> 1f; };
        float pRefr = switch (preset) { case "realistic" -> 1.15f; case "liquid" -> 1.45f; case "frosted" -> 0.25f; default -> 1f; };
        float pLight = switch (preset) { case "realistic" -> 1.18f; case "liquid" -> 1.35f; case "frosted" -> 0.50f; default -> 1f; };

        // 桌面拥有独立的「桌面与音量条」专属滑块，不再被「系统应用与界面」全局滑块重复叠乘削弱！
        if (inLauncher) {
            effBlur = clamp(cBlur * pBlur, 0f, 4f);
            effTint = clamp(cTint * pTint, 0f, 4f);
            effRefr = clamp(cRefr * pRefr, 0f, 4f);
            effLight = clamp(cLight * pLight, 0f, 4f);
        } else {
            effBlur = clamp(gBlur * cBlur * pBlur, 0f, 4f);
            effTint = clamp(gTint * cTint * pTint, 0f, 4f);
            effRefr = clamp(gRefr * cRefr * pRefr, 0f, 4f);
            effLight = clamp(gLight * cLight * pLight, 0f, 4f);
        }
        effSat = num(PROP_GLOBAL_SAT, 1f, 0f, 3f);
        effRefrR = num(PROP_GLOBAL_REFR_R, 1f, 0f, 3f);
        effLightW = num(PROP_GLOBAL_LIGHT_W, 1f, 0f, 3f);
        effDispersion = num(PROP_GLOBAL_DISPERSION, 1f, 0f, 3f);
        effDispSat = num(PROP_GLOBAL_DISP_SAT, 1f, 0f, 2.5f);
        effLens = num(PROP_GLOBAL_LENS, 1f, 0f, 3f);
        effLightAngle = num(PROP_GLOBAL_LIGHT_ANGLE, 0f, -180f, 180f);
        effDarken = num(PROP_GLOBAL_DARKEN, 1f, 0f, 2f);
        String t = Conf.get(PROP_GLOBAL_TONE, "auto").trim().toLowerCase(Locale.US);
        surfaceTone = ("clear".equals(t) || "white".equals(t) || "dark".equals(t)) ? t : "auto";
        tileTintLevel = num(PROP_GLOBAL_TILE_TINT, 100f, 0f, 200f) / 100f;
        protectContrast = "1".equals(Conf.get(PROP_PROTECT_CONTRAST, "0").trim());
        upgradedGeos.clear();
        customScaledGeos.clear();
    }

    private View viewOf(Object impl) {
        try {
            Object vv = fView == null ? null : fView.get(impl);
            return vv instanceof View v ? v : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private Object geometryOf(Object impl, int pos) {
        try {
            int ct = -1;
            Object arr = fContentType == null ? null : fContentType.get(impl);
            if (arr instanceof int[] a && pos >= 0 && pos < a.length) ct = a[pos];
            Field f = ct == 0 ? fSfGeo : (pos >= 0 && pos < posGeo.length ? posGeo[pos] : null);
            return f == null ? null : f.get(impl);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private int styleOf(Object impl, int pos) {
        try {
            Object g = geometryOf(impl, pos);
            return g == null || fStyle == null ? -1 : fStyle.getInt(g);
        } catch (Throwable ignored) {
            return -1;
        }
    }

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
            r.cm[pos] = null;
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
        for (int i = 0; i < impls.size(); i++) {
            Object impl = impls.get(i);
            Rec r = snaps.get(i);
            View v = viewOf(impl);
            if (v == null) continue;
            v.post(() -> {
                for (int p = 0; p < MAX_POS; p++) {
                    try {
                        if (r.force[p] != null && mForce != null) mForce.invoke(impl, r.force[p]);
                        if (r.cargs[p] != null && r.cm[p] != null) r.cm[p].invoke(impl, r.cargs[p]);
                    } catch (Throwable ignored) {
                    }
                }
                v.invalidate();
            });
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

    private void applyPromotedGlassToView(Object impl, View v, int pos) {
        try {
            Field f = (pos >= 0 && pos < posGeo.length) ? posGeo[pos] : null;
            Object g = f == null ? null : f.get(impl);
            if (g != null && fNeedGlass != null) fNeedGlass.setBoolean(g, true);
            boolean dialogPkg = (cat != null && "dialogs".equals(cat.id));
            if (mGlassCustom != null) {
                mGlassCustom.invoke(v,
                        clamp((dialogPkg ? 70f : 86f) * effRefr, 0f, 165f),
                        clamp((dialogPkg ? 20f : 24f) * effRefr * effRefrR, 0f, 48f));
            }
            if (mInnerLight != null) {
                mInnerLight.invoke(v, -1, clamp((dialogPkg ? 0.40f : 0.44f) * effLight, 0f, 0.82f),
                        effLightAngle, -1f, -1f, Math.max(1, Math.min(6, Math.round(2.1f * Math.max(0.5f, effLight * effLightW)))), 0.42f);
            }
        } catch (Throwable ignored) {
        }
    }

    private boolean isFullScreenBackdrop(Object impl, View v) {
        if (v != null) {
            if (isLauncherPopupView(v)) return false;
            if ((classFlags(v.getClass()) & CF_BACKDROP) != 0) return true;
            try {
                int vw = v.getWidth(), vh = v.getHeight();
                if (vw > 0 && vh > 0) {
                    android.util.DisplayMetrics dm = v.getResources().getDisplayMetrics();
                    if (dm != null && vw >= dm.widthPixels * 0.90f && vh >= dm.heightPixels * 0.85f) return true;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            if (impl != null && fContentType != null) {
                int[] cts = (int[]) fContentType.get(impl);
                if (cts != null && cts.length > 0 && cts[0] == 3) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private boolean isLauncherPopupView(View v) {
        Object cur = v;
        for (int i = 0; i < 6 && cur instanceof View cv; i++) {
            if ((classFlags(cv.getClass()) & CF_LAUNCHER_POPUP) != 0) return true;
            cur = cv.getParent();
        }
        return false;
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
