package io.fyndae.originglass;

import android.view.View;
import android.widget.LinearLayout;

import java.util.Arrays;

import io.fyndae.originglass.SettingsActivity.Card;

/** 桌面与音量条液态玻璃设置页。 */
final class LauncherVolumePage extends LinearLayout {
    private static final String[] PRESET_VALS = {"default", "realistic", "liquid", "frosted"};
    private static final String[] FROSTED_VALS = {"global", "on", "off"};

    LauncherVolumePage(SettingsActivity ui) {
        super(ui);
        setOrientation(VERTICAL);

        String[] presetLabels = {
                I18n.t("默认"), I18n.t("真实玻璃"), I18n.t("液态水光"), I18n.t("柔光磨砂")
        };
        String[] frostedLabels = {
                I18n.t("跟随全局"), I18n.t("强制开启"), I18n.t("关闭")
        };

        // ---- 音量条与展开面板 ----
        ui.heading(this, I18n.t("音量条与展开面板"), false);
        Card volCard = ui.card(this);
        final Card[] volGroupRef = new Card[1];
        boolean volOn = ui.flag(VolumeGlass.PROP_ON, "1");
        volCard.toggle(
                I18n.t("音量条液态玻璃"),
                I18n.t("解锁 .itz 主题限制，支持侧边与展开音量面板、滑块填充与静音按钮玻璃"),
                VolumeGlass.PROP_ON, "1",
                enabled -> {
                    if (volGroupRef[0] != null) volGroupRef[0].setVisibility(enabled ? View.VISIBLE : View.GONE);
                });
        Card volGroup = volCard.group();
        volGroupRef[0] = volGroup;
        volGroup.segmented(I18n.t("玻璃风格预设"), null, VolumeGlass.PROP_PRESET, "default", PRESET_VALS, presetLabels);
        volGroup.slider(I18n.t("模糊半径"), I18n.t("倍数"), VolumeGlass.PROP_BLUR, "1", 0f, 3f, 0.05f, false, 2);
        volGroup.slider(I18n.t("材质强度"), I18n.t("染色浓度，越小越通透"), VolumeGlass.PROP_TINT, "1", 0f, 3f, 0.05f, false, 2);
        volGroup.slider(I18n.t("折射强度"), I18n.t("倍数"), VolumeGlass.PROP_REFR, "1", 0f, 3f, 0.05f, false, 2);
        volGroup.slider(I18n.t("边缘高光强度"), I18n.t("倍数"), VolumeGlass.PROP_LIGHT, "1", 0f, 3f, 0.05f, false, 2);
        volGroup.slider(I18n.t("色散棱镜强度"), I18n.t("RGB 光学色散边缘效应倍数"), VolumeGlass.PROP_DISPERSION, "1", 0f, 3f, 0.05f, false, 2);
        volGroup.slider(I18n.t("透镜曲面折射"), I18n.t("边缘透镜弯曲形变倍数"), VolumeGlass.PROP_LENS, "1", 0f, 3f, 0.05f, false, 2);
        volGroup.setVisibility(volOn ? View.VISIBLE : View.GONE);

        // ---- 桌面展开文件夹与快捷菜单 ----
        ui.heading(this, I18n.t("桌面与文件夹"), true);
        Card lnCard = ui.card(this);
        final Card[] lnGroupRef = new Card[1];
        boolean lnOn = ui.flag(LauncherGlass.PROP_ON, "1");
        lnCard.toggle(
                I18n.t("桌面展开文件夹与菜单玻璃"),
                I18n.t("仅增强展开文件夹与图标长按快捷菜单，不影响闭合文件夹与 Dock 栏"),
                LauncherGlass.PROP_ON, "1",
                enabled -> {
                    if (lnGroupRef[0] != null) lnGroupRef[0].setVisibility(enabled ? View.VISIBLE : View.GONE);
                });
        Card lnGroup = lnCard.group();
        lnGroupRef[0] = lnGroup;
        lnGroup.segmented(I18n.t("玻璃风格预设"), null, "persist.land.og_cat_launcher_preset", "default", PRESET_VALS, presetLabels);
        lnGroup.slider(I18n.t("模糊半径"), I18n.t("倍数"), "persist.land.og_cat_launcher_blur", "1", 0f, 3f, 0.05f, false, 2);
        lnGroup.slider(I18n.t("材质强度"), I18n.t("染色浓度，越小越通透"), "persist.land.og_cat_launcher_tint", "1", 0f, 3f, 0.05f, false, 2);
        lnGroup.slider(I18n.t("折射强度"), I18n.t("倍数"), "persist.land.og_cat_launcher_refr", "1", 0f, 3f, 0.05f, false, 2);
        lnGroup.slider(I18n.t("边缘高光强度"), I18n.t("倍数"), "persist.land.og_cat_launcher_light", "1", 0f, 3f, 0.05f, false, 2);
        lnGroup.segmented(I18n.t("磨砂升级为液态玻璃"), null, "persist.land.og_cat_launcher_frosted", "global", FROSTED_VALS, frostedLabels);
        lnGroup.slider(I18n.t("抽屉与文件夹模糊倍数"), I18n.t("抽屉与桌面过渡模糊强度，默认 1.15"), LauncherGlass.PROP_DRAWER_BLUR, "1.15", 0f, 2.50f, 0.05f, false, 2);
        lnGroup.toggle(I18n.t("解锁桌面抽屉与搜索模糊"), I18n.t("放开抽屉、手势返回与搜索栏实时模糊门限"), LauncherGlass.PROP_UNLOCK_BLUR, "1");
        lnGroup.link(I18n.t("同步桌面到 LSPosed 作用域"), I18n.t("勾选 com.bbk.launcher2 后重启桌面即可生效"),
                () -> ui.requestScopePackages(Arrays.asList("com.bbk.launcher2", "com.vivo.privacylauncher"), null));
        lnGroup.setVisibility(lnOn ? View.VISIBLE : View.GONE);

        ui.footer(this, I18n.t("点按滑块右侧数值可恢复默认。音量条修改即时生效，桌面首次勾选作用域后需重载桌面。"));
    }
}
