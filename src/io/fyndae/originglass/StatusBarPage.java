package io.fyndae.originglass;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import io.fyndae.originglass.SettingsActivity.Card;
import io.fyndae.originglass.SettingsActivity.Prop;

/** 状态栏设置：移除电池圆环图标，提供独立隐藏原生电池图标、双卡信号堆叠、自定义读数与玻璃背景。 */
final class StatusBarPage extends LinearLayout {
    static final String KEY_PREFIX = "persist.land.sb_capsule";

    private final SettingsActivity ui;
    private final int titleColor, accent, surface;
    private final TextView signalStackSummary, typeFontValue;
    private final Card signalStackControls, signalTypeControls;
    private final LinearLayout controls;
    private Card centerControls, speedStyleControls, readoutSize, glassControls;

    StatusBarPage(SettingsActivity ui, int titleColor, int secondaryColor, int accent, int surface, boolean hasPack) {
        super(ui);
        this.ui = ui;
        this.titleColor = titleColor;
        this.accent = accent;
        this.surface = surface;
        setOrientation(VERTICAL);

        ui.heading(this, I18n.t("原生状态栏"), hasPack);
        Card nativeCard = ui.card(this);
        nativeCard.toggle(
                I18n.t("隐藏状态栏电池图标"),
                I18n.t("移除顶部与锁屏状态栏原生电池图标，保留信号与 Wi-Fi"),
                SbCapsule.PROP_HIDE_BATTERY,
                "1");
        signalStackSummary = nativeCard.toggle(
                I18n.t("双卡信号堆叠"),
                I18n.t("双卡信号上下合并为一个图标，单卡保持原样"),
                SbSignalStack.PROP_ON,
                "0");
        signalStackControls = nativeCard.group();
        signalStackControls.toggle(
                I18n.t("隐藏网络制式"),
                I18n.t("不显示右侧 5G/4G 标，仅保留堆叠信号格"),
                SbSignalStack.PROP_HIDE_TYPE,
                "0");
        signalTypeControls = signalStackControls.group();
        typeFontValue = ui.valueText();
        signalTypeControls.row(
                I18n.t("网络制式字体"),
                I18n.t("跟随锁屏时同步锁屏字体"),
                ui.withChevron(typeFontValue),
                v -> showTypeFontPicker());
        signalTypeControls.slider(
                I18n.t("网络制式大小"),
                I18n.t("调节右侧网络制式图标大小，缩放时保持居中平行"),
                SbSignalStack.PROP_TYPE_SCALE,
                "100", 80f, 120f, 5f, false, 0, "%");

        ui.heading(this, I18n.t("读数与玻璃胶囊"), true);
        Card master = ui.card(this);
        master.toggle(
                I18n.t("启用状态栏读数与玻璃"),
                I18n.t("在状态栏显示网速、电池温度、右侧时间及可选液态玻璃背景（无电池图标）"),
                KEY_PREFIX,
                "0");

        controls = new LinearLayout(ui);
        controls.setOrientation(VERTICAL);
        addView(controls, new LayoutParams(-1, -2));
        buildReadouts();
        buildAlignment();
        buildGlass();
        ui.footer(this, I18n.t("点按滑块右侧数值可恢复默认。修改即时生效，无需 root。"));
        refresh();
    }

    private void buildReadouts() {
        ui.heading(controls, I18n.t("时间与读数"), true);
        Card card = ui.card(controls);
        card.toggle(I18n.t("时间移至右侧"), I18n.t("隐藏左侧时钟，显示在状态栏右侧"), key("_clock_hide"), "0");
        card.toggle(I18n.t("网速"), I18n.t("上下行合计"), key("_speed"), "1");
        speedStyleControls = card.group();
        speedStyleControls.choice(
                I18n.t("网速样式"),
                I18n.t("使用系统原生网速或自定义单行样式"),
                SbCapsule.PROP_SPEED_STYLE,
                SbCapsule.SPEED_CUSTOM,
                new String[]{SbCapsule.SPEED_CUSTOM, SbCapsule.SPEED_NATIVE},
                new String[]{I18n.t("自定义"), I18n.t("系统原生")});
        card.toggle(I18n.t("电池温度"), null, key("_temp"), "1");
        readoutSize = card.group();
        readoutSize.slider(I18n.t("文字大小"), I18n.t("倍数"), key("_text"), "1", 0.6f, 1.4f, 0.05f, false, 2);
    }

    private void buildAlignment() {
        ui.heading(controls, I18n.t("显示与对齐"), true);
        Card align = ui.card(controls);
        align.toggle(I18n.t("锚定中轴"), I18n.t("与左右原生图标垂直居中对齐"), key("_center"), "0");
        centerControls = align.group();
        centerControls.slider(I18n.t("垂直微调"), I18n.t("dp，正数下移、负数上移"), key("_offset"), "0", -16f, 16f, 1f, false, 0);
    }

    private void buildGlass() {
        ui.heading(controls, I18n.t("液态玻璃背景"), true);
        Card card = ui.card(controls);
        card.toggle(I18n.t("显示玻璃背景"), I18n.t("在状态栏下方叠加玻璃胶囊"), key("_bg"), "0");
        glassControls = card.group();

        glassControls.subhead(I18n.t("尺寸与底色"));
        glassControls.slider(I18n.t("背景高度"), I18n.t("dp，不超过状态栏高度"), key("_h"), "32", 20f, 48f, 1f, false, 0);
        glassControls.segmented(I18n.t("底色"), null, key("_tone"), "auto",
                new String[]{"auto", "dark", "light"},
                new String[]{I18n.t("跟随"), I18n.t("深色"), I18n.t("浅色")});
        glassControls.slider(I18n.t("底色浓度"), null, key("_tint"), "0", 0f, 1f, 0.02f, false, 2);
        glassControls.slider(I18n.t("整体不透明度"), null, key("_alpha"), "1", 0f, 1f, 0.05f, false, 2);

        glassControls.subhead(I18n.t("模糊与饱和度"));
        glassControls.slider(I18n.t("模糊半径"), null, key("_blur"), "0", 0f, 0.3f, 0.005f, false, 3);
        glassControls.slider(I18n.t("饱和度"), null, key("_sat"), "20", 0f, 60f, 1f, false, 0);

        glassControls.subhead(I18n.t("折射"));
        glassControls.slider(I18n.t("强度"), I18n.t("0 为关闭"), key("_refr"), "300", 0f, 300f, 5f, false, 0);
        glassControls.slider(I18n.t("范围"), I18n.t("距边缘像素"), key("_refr_r"), "24", 0f, 120f, 1f, false, 0);

        glassControls.subhead(I18n.t("边缘高光"));
        glassControls.slider(I18n.t("强度"), I18n.t("0 为关闭"), key("_light"), "0.5", 0f, 1f, 0.05f, false, 2);
        glassControls.slider(I18n.t("宽度"), "px", key("_light_w"), "2", 0f, 8f, 1f, false, 0);
    }

    void refresh() {
        signalStackSummary.setText(I18n.t("双卡信号上下合并为一个图标，单卡保持原样"));
        boolean stackOn = ui.flag(SbSignalStack.PROP_ON, "0");
        boolean hideType = ui.flag(SbSignalStack.PROP_HIDE_TYPE, "0");
        signalStackControls.setVisibility(stackOn ? VISIBLE : GONE);
        signalTypeControls.setVisibility(stackOn && !hideType ? VISIBLE : GONE);
        typeFontValue.setText(fontLabel(Prop.get(SbSignalStack.PROP_TYPE_FONT, "sys")));

        boolean enabled = flag("", false);
        controls.setVisibility(enabled ? VISIBLE : GONE);
        if (!enabled) return;

        boolean clock = flag("_clock_hide", false);
        boolean speed = flag("_speed", true);
        boolean temp = flag("_temp", true);
        boolean customSpeed = speed && !SbCapsule.SPEED_NATIVE.equals(
                Prop.get(SbCapsule.PROP_SPEED_STYLE, SbCapsule.SPEED_CUSTOM).trim());
        centerControls.setVisibility(flag("_center", false) ? VISIBLE : GONE);
        speedStyleControls.setVisibility(speed ? VISIBLE : GONE);
        readoutSize.setVisibility(clock || customSpeed || temp ? VISIBLE : GONE);
        glassControls.setVisibility(flag("_bg", false) ? VISIBLE : GONE);
    }

    private static int fontIndex(String value) {
        if (value == null || value.isEmpty()) return 0;
        String bare = value.endsWith(".ttf") ? value.substring(0, value.length() - 4) : value;
        String[] vals = SettingsActivity.CLOCK_FONT_VALUES;
        for (int i = 0; i < vals.length; i++) {
            if (vals[i].equalsIgnoreCase(value) || vals[i].equalsIgnoreCase(bare)) return i;
        }
        return -1;
    }

    private static String fontLabel(String value) {
        String trimmed = value == null ? "" : value.trim();
        String[] labels = SettingsActivity.clockFontLabels();
        int idx = fontIndex(trimmed);
        if (idx >= 0) return labels[idx];
        if (trimmed.isEmpty()) return labels[0];
        return trimmed.endsWith(".ttf") ? trimmed.substring(0, trimmed.length() - 4) : trimmed;
    }

    private void showTypeFontPicker() {
        String[] vals = SettingsActivity.CLOCK_FONT_VALUES;
        String[] labels = SettingsActivity.clockFontLabels();
        int sel = fontIndex(Prop.get(SbSignalStack.PROP_TYPE_FONT, "sys").trim());

        LinearLayout list = new LinearLayout(ui);
        list.setOrientation(VERTICAL);
        final SettingsActivity.GlassDialog[] dialogRef = new SettingsActivity.GlassDialog[1];
        for (int i = 0; i < vals.length; i++) {
            final int which = i;
            boolean checked = i == sel;
            LinearLayout row = new LinearLayout(ui);
            row.setOrientation(HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(50));
            row.setPadding(dp(10), dp(6), dp(10), dp(6));

            StateListDrawable sl = new StateListDrawable();
            GradientDrawable pressed = rounded(ui.pressColor(), 14);
            sl.addState(new int[]{android.R.attr.state_pressed}, pressed);
            sl.addState(new int[0], new ColorDrawable(Color.TRANSPARENT));
            row.setBackground(sl);

            LinearLayout badge = new LinearLayout(ui);
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(rounded(checked ? (accent & 0xFFFFFF) | 0x1A000000 : surface, 8));
            SettingsActivity.GlyphPreview sample = ui.new GlyphPreview(
                    ui, "5G", SettingsActivity.previewFace(vals[i]), checked ? accent : titleColor, 17f);
            badge.addView(sample, new LayoutParams(-2, dp(24)));
            LayoutParams badgeLp = new LayoutParams(dp(50), dp(30));
            badgeLp.rightMargin = dp(12);
            row.addView(badge, badgeLp);

            TextView name = ui.text(labels[i], 16, checked ? accent : titleColor, false);
            name.setSingleLine(true);
            name.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(name, new LayoutParams(0, -2, 1f));

            TextView check = ui.text("✓", 17, accent, true);
            check.setVisibility(checked ? VISIBLE : INVISIBLE);
            LayoutParams checkLp = new LayoutParams(-2, -2);
            checkLp.leftMargin = dp(12);
            row.addView(check, checkLp);

            row.setOnClickListener(v -> {
                if (dialogRef[0] != null) dialogRef[0].dismiss();
                if (!ui.setSetting(SbSignalStack.PROP_TYPE_FONT, vals[which])) {
                    ui.toast(I18n.t(SettingsActivity.WRITE_FAIL));
                }
            });
            list.addView(row, new LayoutParams(-1, -2));
        }

        dialogRef[0] = ui.new DialogBuilder()
                .setTitle(I18n.t("网络制式字体"))
                .setView(list)
                .setNegativeButton(I18n.t("取消"), null)
                .show();
    }

    private int dp(float v) {
        return ui.dp(v);
    }

    private GradientDrawable rounded(int color, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private static String key(String suffix) {
        return KEY_PREFIX + suffix;
    }

    private static boolean flag(String suffix, boolean def) {
        return !"0".equals(Prop.get(key(suffix), def ? "1" : "0").trim());
    }
}
