package io.fyndae.originglass;

import android.content.Intent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.fyndae.originglass.SettingsActivity.Card;
import io.fyndae.originglass.SettingsActivity.Prop;

/** OriginOS 7 全域系统应用与界面液态玻璃设置页（支持相册、设置、文件管理等 69 个系统包与单应用精细开关）。 */
final class AppsGlassPage extends LinearLayout {
    private static final String[] PRESET_VALS = {"default", "realistic", "liquid", "frosted"};
    private static final String[] FROSTED_VALS = {"global", "on", "off"};

    private final SettingsActivity ui;
    private final String categoryId;
    private TextView scopeStatusValue;

    /** 主列表页（categoryId == null）或单个分类精细调节页（categoryId != null）。 */
    AppsGlassPage(SettingsActivity ui, String categoryId) {
        super(ui);
        this.ui = ui;
        this.categoryId = categoryId;
        setOrientation(VERTICAL);
        if (categoryId == null) buildOverview();
        else buildCategory(categoryId);
    }

    private void buildOverview() {
        // ---- 总开关与作用域同步 ----
        ui.heading(this, I18n.t("全域应用引擎"), false);
        Card master = ui.card(this);
        final LinearLayout body = new LinearLayout(ui);
        body.setOrientation(VERTICAL);
        boolean masterOn = ui.flag(AppGlassEngine.PROP_MASTER, "1");
        master.toggle(
                I18n.t("启用应用液态玻璃"),
                I18n.t("为相册、设置、文件管理等 OriginOS 系统应用与界面提供液态玻璃"),
                AppGlassEngine.PROP_MASTER, "1",
                enabled -> body.setVisibility(enabled ? View.VISIBLE : View.GONE));
        master.toggle(
                I18n.t("解除 .itz 主题模糊限制"),
                I18n.t("使用第三方 .itz 全局主题时保持原装模糊与液态玻璃效果"),
                OriginUiBlurBypass.PROP_ON, "1");
        master.toggle(
                I18n.t("高清抗锯齿模糊"),
                I18n.t("提升高斯模糊采样质量并保护渐进模糊与文字清晰度"),
                AppGlassEngine.PROP_HQ_BLUR, "1");
        master.toggle(
                I18n.t("强制解锁全局应用模糊门限"),
                I18n.t("放行 OriginUI 顶栏、底部弹窗、菜单与对话框的实时模糊"),
                OriginUiBlurBypass.PROP_FORCE_ALL, "1");
        master.toggle(
                I18n.t("保护滑块填充与深色弹窗对比度"),
                I18n.t("默认关闭保持纯净透明；开启后在深色模式为过白弹窗压暗护眼"),
                AppGlassEngine.PROP_PROTECT_CONTRAST, "0");

        scopeStatusValue = ui.valueText();
        updateScopeStatus();
        master.row(
                I18n.t("一键同步 LSPosed 作用域"),
                I18n.t("自动勾选当前已启用的所有 OriginOS 系统应用包"),
                ui.withChevron(scopeStatusValue),
                v -> syncEnabledScope());

        body.setVisibility(masterOn ? View.VISIBLE : View.GONE);
        addView(body, new LayoutParams(-1, -2));

        // ---- 全局应用材质参数 ----
        ui.heading(body, I18n.t("全局应用材质"), true);
        Card global = ui.card(body);
        global.toggle(
                I18n.t("磨砂卡片升级为液态玻璃"),
                I18n.t("将应用内传统高斯磨砂底板升级为带折射与高光的液态玻璃"),
                AppGlassEngine.PROP_GLOBAL_FROSTED, "1");
        global.segmented(I18n.t("应用卡片通透色调"), I18n.t("自由切换清透、默认、偏白或偏暗液态玻璃，作用于全部作用域应用与弹窗"),
                AppGlassEngine.PROP_GLOBAL_TONE, "auto",
                new String[]{"clear", "auto", "white", "dark"},
                new String[]{I18n.t("清透"), I18n.t("默认"), I18n.t("偏白"), I18n.t("偏暗")});
        global.slider(I18n.t("应用底色浓度"), I18n.t("0% 极净透明 · 100% 标准 · 200% 浓重"),
                AppGlassEngine.PROP_GLOBAL_TILE_TINT, "100", 0f, 200f, 5f, false, 0, "%");
        global.slider(I18n.t("模糊半径"), I18n.t("倍数"), AppGlassEngine.PROP_GLOBAL_BLUR, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("材质强度"), I18n.t("染色浓度，越小越通透"), AppGlassEngine.PROP_GLOBAL_TINT, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("饱和度"), I18n.t("倍数"), AppGlassEngine.PROP_GLOBAL_SAT, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("折射强度"), I18n.t("倍数"), AppGlassEngine.PROP_GLOBAL_REFR, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("折射范围"), I18n.t("倍数"), AppGlassEngine.PROP_GLOBAL_REFR_R, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("边缘高光强度"), I18n.t("倍数"), AppGlassEngine.PROP_GLOBAL_LIGHT, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("边缘高光宽度"), I18n.t("倍数"), AppGlassEngine.PROP_GLOBAL_LIGHT_W, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("色散棱镜强度"), I18n.t("RGB 光学色散边缘效应倍数"), AppGlassEngine.PROP_GLOBAL_DISPERSION, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("色散色彩饱和度"), I18n.t("RGB 棱镜折射色彩浓艳度"), AppGlassEngine.PROP_GLOBAL_DISP_SAT, "1", 0f, 2.5f, 0.05f, false, 2);
        global.slider(I18n.t("透镜曲面折射"), I18n.t("边缘透镜弯曲形变倍数"), AppGlassEngine.PROP_GLOBAL_LENS, "1", 0f, 3f, 0.05f, false, 2);
        global.slider(I18n.t("边缘高光角度"), I18n.t("度（-180° ~ 180°）"), AppGlassEngine.PROP_GLOBAL_LIGHT_ANGLE, "0", -180f, 180f, 5f, false, 0);
        global.slider(I18n.t("玻璃暗化深度"), I18n.t("暗色基底压低倍数"), AppGlassEngine.PROP_GLOBAL_DARKEN, "1", 0f, 2f, 0.05f, false, 2);

        // ---- 常用应用快捷开关 ----
        ui.heading(body, I18n.t("常用系统应用"), true);
        Card quick = ui.card(body);
        String[] quickKeys = {"gallery", "settings", "filemanager", "notes", "clock", "calculator",
                "camera", "music", "weather", "calendar", "browser", "moodcube", "gamecube",
                "installer", "safecenter", "itheme", "contacts", "mms", "appstore"};
        Set<String> quickSet = new HashSet<>(Arrays.asList(quickKeys));
        for (AppGlassEngine.AppItem item : AppGlassEngine.APPS) {
            if (!quickSet.contains(item.key)) continue;
            quick.toggle(I18n.t(item.titleZh), item.descZh, item.propOn(), "1");
        }

        // ---- 分类精细调节 ----
        ui.heading(body, I18n.t("按分类精细调节"), true);
        Card cats = ui.card(body);
        for (AppGlassEngine.Category c : AppGlassEngine.CATEGORIES) {
            if ("launcher".equals(c.id)) continue; // 桌面在「桌面与音量条」专属页调节
            TextView val = ui.valueText();
            boolean on = ui.flag(c.propOn(), "1");
            String preset = presetLabel(Prop.get(c.propPreset(), "default"));
            val.setText(on ? preset : I18n.t("已关闭"));
            cats.row(I18n.t(c.titleZh), I18n.t(c.descZh), ui.withChevron(val), v ->
                    ui.startActivity(new Intent(ui, SettingsActivity.class)
                            .putExtra(SettingsActivity.EXTRA_PAGE, SettingsActivity.PAGE_CAT)
                            .putExtra(SettingsActivity.EXTRA_CAT, c.id)));
        }

        ui.footer(this, I18n.t("提示：首次开启新应用后，请点按上方「一键同步 LSPosed 作用域」并重新打开对应应用生效。"));
    }

    private void buildCategory(String catId) {
        AppGlassEngine.Category cat = findCategory(catId);
        if (cat == null) return;

        String[] presetLabels = {
                I18n.t("默认"), I18n.t("真实玻璃"), I18n.t("液态水光"), I18n.t("柔光磨砂")
        };
        String[] frostedLabels = {
                I18n.t("跟随全局"), I18n.t("强制开启"), I18n.t("关闭")
        };

        ui.heading(this, I18n.t(cat.titleZh), false);
        Card mainCard = ui.card(this);
        final LinearLayout details = new LinearLayout(ui);
        details.setOrientation(VERTICAL);
        boolean catOn = ui.flag(cat.propOn(), "1");
        mainCard.toggle(
                I18n.t("启用本分类液态玻璃"),
                I18n.t(cat.descZh),
                cat.propOn(), "1",
                enabled -> details.setVisibility(enabled ? View.VISIBLE : View.GONE));

        details.setVisibility(catOn ? View.VISIBLE : View.GONE);
        addView(details, new LayoutParams(-1, -2));

        ui.heading(details, I18n.t("风格与参数"), true);
        Card tune = ui.card(details);
        tune.segmented(I18n.t("玻璃风格预设"), null, cat.propPreset(), "default", PRESET_VALS, presetLabels);
        tune.slider(I18n.t("模糊半径"), I18n.t("倍数"), cat.propBlur(), "1", 0f, 3f, 0.05f, false, 2);
        tune.slider(I18n.t("材质强度"), I18n.t("染色浓度，越小越通透"), cat.propTint(), "1", 0f, 3f, 0.05f, false, 2);
        tune.slider(I18n.t("折射强度"), I18n.t("倍数"), cat.propRefr(), "1", 0f, 3f, 0.05f, false, 2);
        tune.slider(I18n.t("边缘高光强度"), I18n.t("倍数"), cat.propLight(), "1", 0f, 3f, 0.05f, false, 2);
        tune.segmented(I18n.t("磨砂升级为液态玻璃"), null, cat.propFrosted(), "global", FROSTED_VALS, frostedLabels);

        List<AppGlassEngine.AppItem> catApps = new ArrayList<>();
        for (AppGlassEngine.AppItem a : AppGlassEngine.APPS) {
            if (cat.id.equals(a.catId)) catApps.add(a);
        }
        if (!catApps.isEmpty()) {
            ui.heading(details, I18n.t("包含应用"), true);
            Card appCard = ui.card(details);
            for (AppGlassEngine.AppItem a : catApps) {
                appCard.toggle(I18n.t(a.titleZh), a.descZh, a.propOn(), "1");
            }
        }

        ui.heading(details, I18n.t("作用域"), true);
        Card scopeCard = ui.card(details);
        scopeCard.link(
                I18n.t("同步本分类包名到 LSPosed"),
                I18n.f("包含 %d 个系统包", cat.packages.length),
                () -> ui.requestScopePackages(Arrays.asList(cat.packages), null));

        ui.footer(this, I18n.t("点按滑块右侧数值可恢复默认。参数与全局应用材质相乘后即时热重载。"));
    }

    private void updateScopeStatus() {
        if (scopeStatusValue == null) return;
        List<String> allWant = AppGlassEngine.collectEnabledScopePackages(Prop::get);
        List<String> want = new ArrayList<>();
        for (String p : allWant) if (ui.isPackageInstalled(p)) want.add(p);
        io.github.libxposed.service.XposedService s = Prop.service();
        if (s == null) {
            scopeStatusValue.setText(String.valueOf(want.size()));
            return;
        }
        try {
            Set<String> cur = new HashSet<>(s.getScope());
            int matched = 0;
            for (String p : want) if (cur.contains(p)) matched++;
            scopeStatusValue.setText(matched + "/" + want.size());
        } catch (Throwable ignored) {
            scopeStatusValue.setText(String.valueOf(want.size()));
        }
    }

    private void syncEnabledScope() {
        List<String> want = AppGlassEngine.collectEnabledScopePackages(Prop::get);
        ui.requestScopePackages(want, this::updateScopeStatus);
    }

    static AppGlassEngine.Category findCategory(String id) {
        if (id == null) return null;
        for (AppGlassEngine.Category c : AppGlassEngine.CATEGORIES) {
            if (c.id.equals(id)) return c;
        }
        return null;
    }

    private static String presetLabel(String p) {
        return switch (p == null ? "default" : p.trim()) {
            case "realistic" -> I18n.t("真实玻璃");
            case "liquid" -> I18n.t("液态水光");
            case "frosted" -> I18n.t("柔光磨砂");
            default -> I18n.t("默认");
        };
    }
}
