package io.fyndae.originglass;

import java.util.Map;

/** 主设置页（SettingsActivity）英文译文表（zh -> en）。 */
final class I18nMain {
    private I18nMain() {
    }

    static void register(Map<String, String> m) {
        // 通用与导航
        m.put("返回", "Back");
        m.put("取消", "Cancel");
        m.put("保存", "Save");
        m.put("重试", "Retry");
        m.put("知道了", "OK");
        m.put("重启", "Restart");
        m.put("下一步", "Next");
        m.put("清除", "Clear");
        m.put("删除", "Delete");
        m.put("默认", "Default");
        m.put("自动", "Auto");
        m.put("倍数", "Multiplier");
        m.put("空", "Empty");
        m.put("保存失败：未连接 LSPosed 服务", "Save failed: LSPosed service disconnected");
        m.put("点按恢复默认值", "Tap to reset to default");

        // 语言切换
        m.put("语言", "Language");
        m.put("跟随系统", "Follow system");
        m.put("简体中文", "简体中文");

        // 首页
        m.put("核心引擎", "Core Engines");
        m.put("灵动原子岛", "Atomic Island");
        m.put("流体液态玻璃、通知上岛与实况白名单", "Fluid liquid glass, notifications & Live Updates");
        m.put("系统液态光学", "System Liquid Optics");
        m.put("控制中心、通知面板、锁屏与全局模糊品质", "Control Center, notifications, lock screen & blur quality");
        m.put("壁纸背景、大号时钟、文字玻璃与横屏分栏", "Wallpaper, large clock, text glass & landscape split");
        m.put("隐藏电池图标、双卡信号堆叠、读数与玻璃胶囊", "Hide battery icon, dual-SIM stack, readouts & glass");
        m.put("展开文件夹、长按快捷菜单、音量条与滑块玻璃", "Open folders, shortcut popups & volume liquid glass");
        m.put("全域应用与安装器", "Apps & Installer Glass");
        m.put("相册、设置、文件管理、安装器与 135+ 系统界面", "Gallery, Settings, Files, Installer & 135+ system surfaces");
        m.put("配置工坊", "Preset Studio");
        m.put("分享码导入导出与本地快照备份", "Share codes & local snapshot backups");
        m.put("关于与版权", "About & Credits");

        // 实时预览
        m.put("液态玻璃实时预览", "Liquid Glass Live Preview");
        m.put("原子岛实时预览", "Atomic Island Live Preview");
        m.put("拖动下方透镜 — 实时镜像当前液态玻璃滑块", "Drag the lens below — mirrors your active Glass sliders");
        m.put("拖动测试折射，轻点切换小胶囊 / 大卡", "Drag to test refraction · Tap to toggle Pill / Card");

        // 高清模糊与新增光学控制
        m.put("包含系统弹窗与对话框", "Include System Popups & Dialogs");
        m.put("为系统弹窗、安装器与提示框启用液态玻璃（关闭则排除）",
                "Apply Liquid Glass to system popups, dialogs & prompts (off = exclude)");
        m.put("模糊品质", "Blur Quality");
        m.put("消除低分辨率 NPU 马赛克，按档位控制 GPU Dual-Kawase 清晰度",
                "Bypass low-res NPU mosaic and set Dual-Kawase GPU blur quality");
        m.put("低", "Low");
        m.put("中", "Medium");
        m.put("高", "High");
        m.put("极高", "Ultra");
        m.put("磁贴与卡片通透色调", "Surface Glass Tone");
        m.put("自由切换通透清晰、跟随原样、偏白磨砂或深色玻璃（控制中心磁贴、滑块与弹窗全域生效）",
                "Switch between ultra-clear, native auto, brighter white, or darker smoked glass everywhere");
        m.put("清透", "Clear");
        m.put("偏白", "White");
        m.put("偏暗", "Dark");
        m.put("磁贴与卡片底色浓度", "Tile & Card Tint Level");
        m.put("0% 极净透明 · 100% 标准 · 200% 浓重（实时调节白/暗/清透程度）",
                "0% ultra clear · 100% stock · 200% heavier white/dark tint (live)");
        m.put("应用卡片通透色调", "App Surface Glass Tone");
        m.put("自由切换清透、默认、偏白或偏暗液态玻璃，作用于全部作用域应用与弹窗",
                "Control clear, native, white, or dark glass tint across all scoped apps & popups");
        m.put("应用底色浓度", "App Surface Tint Level");
        m.put("0% 极净透明 · 100% 标准 · 200% 浓重", "0% ultra clear · 100% stock · 200% heavier tint");
        m.put("额外选项：明暗底色与滑块覆盖（默认关闭）", "Extra: Light/Dark Fill & Slider Tint (Off by Default)");
        m.put("启用控制中心明暗填充覆盖", "Custom Light/Dark Slider & Tile Fill");
        m.put("默认关闭以保持纯净透明 iOS 液态玻璃；开启后可自定义浅色白底/深色灰底滑块与激活磁贴",
                "Off by default for pure clear iOS Liquid Glass; enable for custom light/dark opaque fill");
        m.put("深色模式弹窗压暗保护", "Dark Mode Popup Tint Guard");
        m.put("默认关闭保持通透；开启后在深色模式压低过白弹窗底色",
                "Off by default for clear glass; enable to darken overly bright dark-mode popups");
        m.put("默认关闭保持纯净透明；开启后在深色模式为过白弹窗压暗护眼",
                "Off by default for pure clear glass; enable to darken bright dark-mode popups");
        m.put("色散色彩饱和度", "Dispersion Saturation");
        m.put("RGB 棱镜折射色彩浓艳度", "Chromatic dispersion color richness");
        m.put("高光色彩饱和度", "Highlight Saturation");
        m.put("边缘描光透出背景色彩饱和度", "Specular rim light color saturation");
        m.put("光学曝光增益", "Optical Exposure Gain");
        m.put("玻璃透光亮度增益，默认 1.00", "Glass optical exposure gain (default 1.00)");
        m.put("光学对比增益", "Optical Contrast Gain");
        m.put("玻璃背景反差增益，默认 1.00", "Glass optical contrast gain (default 1.00)");
        m.put("系统弹窗与安装器", "Dialogs & Package Installer");
        m.put("APK 安装器、安全校验弹窗、互传分享、打开方式、框架与权限弹窗",
                "APK Installer, AppFilter, Share Sheet, Resolver & Permissions");
        m.put("应用安装器与安全弹窗", "Package Installer & Security");

        // 首页
        m.put("功能", "Features");
        m.put("原子岛", "Island");
        m.put("液态玻璃、通知上岛与实况白名单", "Liquid glass, notifications & Live Updates");
        m.put("系统液态玻璃", "System Liquid Glass");
        m.put("通知、控制中心与锁屏材质", "Notifications, Control Center & Lock Screen");
        m.put("通知中心", "Notification Center");
        m.put("背景、大号时钟、文字玻璃与横屏", "Background, large clock, text glass & landscape");
        m.put("状态栏", "Status Bar");
        m.put("隐藏电池图标、双卡信号堆叠、读数与玻璃背景", "Hide battery icon, dual-SIM stack, readouts & glass");
        m.put("桌面与音量条", "Launcher & Volume Bar");
        m.put("展开文件夹、长按菜单、音量条与滑块液态玻璃", "Open folders, shortcut popups & volume liquid glass");
        m.put("OriginOS 应用与界面", "OriginOS Apps & Surfaces");
        m.put("相册、设置、文件管理、小窗与 130+ 系统界面", "Gallery, Settings, File Manager & 130+ system surfaces");
        m.put("抄作业", "Presets");
        m.put("分享码导入导出与本地备份", "Share codes & local backups");

        m.put("系统", "System");
        m.put("禁止检查更新", "Block System Updates");
        m.put("拦截系统更新检测与红点，升级前请先关闭", "Blocks update checks & badges; turn off before updating");
        m.put("设置首页入口", "Settings Home Entry");
        m.put("在系统设置顶部显示入口", "Show OriginGlass at the top of System Settings");
        m.put("重启系统界面", "Restart SystemUI");
        m.put("模块更新后需重启一次生效（需要 root）", "Required once after module update (root)");
        m.put("参数修改即时生效，无需 root（重启系统界面除外）。",
                "Changes take effect immediately without root (except Restart SystemUI).");
        m.put("状态栏与通知中心将短暂重载，不影响正在运行的通话和应用。",
                "Status bar and Notification Center will reload briefly. Active calls and apps are unaffected.");
        m.put("未找到系统界面进程", "SystemUI process not found");
        m.put("需要 root 权限", "Root Access Required");
        m.put("请在 root 管理器中为 OriginGlass 授予超级用户权限后重试。",
                "Grant superuser permission to OriginGlass in your root manager and try again.");

        // 原子岛
        m.put("总开关", "Master Switch");
        m.put("启用液态玻璃", "Enable Liquid Glass");
        m.put("原生黑底半透液态玻璃，即时生效", "Native dark translucent liquid glass; applies immediately");
        m.put("底色透明度", "Background Transparency");
        m.put("越大越通透，0% 为纯黑", "Higher is clearer; 0% is solid black");
        m.put("过透可能影响浅色背景可读性，可在精细调节中开启自动反相",
                "High transparency may reduce readability on light backgrounds; enable Auto Invert in Fine Tuning");
        m.put("胶囊与大卡分层", "Pill & Card Layering");
        m.put("小胶囊深黑沉稳，大卡上黑下透配底部凝光", "Deep black pills; dark-to-clear cards with bottom glow");
        m.put("莫奈取色光晕", "Monet Color Glow");
        m.put("随专辑封面与应用图标叠加氛围光晕与彩边", "Tint glow and edges from album art and app icons");
        m.put("精细调节", "Fine Tuning");
        m.put("折射、高光、刷新率与自动反相", "Refraction, highlight, refresh rate & auto invert");
        m.put("材质刷新率", "Material Refresh Rate");
        m.put("动画撕裂时可固定为屏幕刷新率", "Lock to screen refresh rate if animations tear");
        m.put("模糊半径", "Blur Radius");
        m.put("0 为关闭", "0 to disable");
        m.put("折射强度", "Refraction Strength");
        m.put("折射范围", "Refraction Range");
        m.put("亮背景自动反相", "Auto Invert on Light Backgrounds");
        m.put("高透明度下白底页面自动反色文字", "Invert text over light pages at high transparency");
        m.put("胶囊布局", "Capsule Layout");
        m.put("胶囊向左伸展", "Shift Capsule Left");
        m.put("避免与状态栏右侧内容挤压", "Avoid crowding right-side status bar items");
        m.put("跟随右侧时间", "Follow Clock");
        m.put("始终左伸", "Always");
        m.put("关闭", "Off");
        m.put("排障", "Troubleshooting");
        m.put("诊断日志", "Diagnostic Logs");
        m.put("输出调试日志，排障时开启", "Output debug logs for troubleshooting");
        m.put("点按滑块右侧数值可恢复默认，修改即时生效。",
                "Tap the value pill on a slider to reset. Changes apply immediately.");

        // 通用材质词条（系统液态玻璃等共用）
        m.put("材质强度", "Material Intensity");
        m.put("高级参数", "Advanced");

        // 原子岛实况通知白名单
        m.put("实况通知白名单", "Live Updates Whitelist");
        m.put("开放实况通知白名单", "Enable Live Updates Whitelist");
        m.put("放行 Android 16 实况通知上岛，需在 LSPosed 勾选「系统框架」并重启",
                "Allow Android 16 Live Updates on Island; enable System Framework in LSPosed and reboot");
        m.put("放行范围", "Scope");
        m.put("全部应用", "All Apps");
        m.put("指定应用", "Selected Apps");
        m.put("应用列表", "App List");
        m.put("查看已适配应用并前往授权", "View supported apps & grant access");
        m.put("已选 %d 个应用", "%d apps selected");
        m.put("需在对应应用的「应用通知管理」开启「显示实时活动」才会真正上岛；仅支持适配了 Android 16 实况通知的应用。",
                "Enable \"Show live activities\" in each app's notification settings to show on Island. Only apps supporting Android 16 Live Updates work.");
        m.put("已添加系统框架作用域，重启手机后生效", "System Framework scope added; reboot to apply");
        m.put("请在 LSPosed 中勾选系统框架（%s）后重启手机", "Enable System Framework (%s) in LSPosed and reboot");
        m.put("搜索应用名或包名", "Search by app name or package");
        m.put("清除搜索", "Clear search");
        m.put("正在扫描已安装应用…", "Scanning installed apps…");
        m.put("未找到匹配的应用", "No matching apps found");
        m.put("已适配实况通知（%d）", "Live Updates Supported (%d)");
        m.put("未检测到声明实况通知权限的应用", "No apps declaring Live Updates permission found");
        m.put("其他应用（%d）", "Other Apps (%d)");
        m.put("展开其他应用", "Show Other Apps");
        m.put("收起其他应用", "Hide Other Apps");
        m.put("展开", "Expand");
        m.put("收起", "Collapse");
        m.put("已选 %d 个 · 点击折叠", "%d selected · Tap to collapse");
        m.put("已选 %d 个 · 点击展开", "%d selected · Tap to expand");
        m.put("点击折叠列表", "Tap to collapse list");
        m.put("未声明实况通知权限，点击展开", "Without Live Updates permission; tap to expand");
        m.put("通知设置", "Settings");
        m.put("无法打开应用通知设置", "Unable to open app notification settings");
        m.put("当前为「全部应用」模式，点按应用或「通知设置」即可前往系统开启「显示实时活动」。",
                "All Apps mode active. Tap an app or \"Settings\" to enable \"Show live activities\".");
        m.put("开启开关后即时生效；需在对应应用的「通知设置」中开启「显示实时活动」才会真正上岛。",
                "Changes apply immediately. Enable \"Show live activities\" in each app's Settings to show on Island.");

        // 原子岛普通通知上岛
        m.put("普通通知上岛", "Notifications on Island");
        m.put("将普通消息通知以胶囊送上原子岛", "Show regular notifications as Island pills");
        m.put("生效应用", "Active Apps");
        m.put("选择应用", "Select Apps");
        m.put("未选择应用", "No apps selected");
        m.put("自动收回", "Auto Collapse");
        m.put("超时后自动收起胶囊，关闭则常驻直到通知清除",
                "Collapse pill after timeout; stays until dismissed when off");
        m.put("停留时长", "Display Duration");
        m.put("通知优先级", "Notification Priority");
        m.put("高于实况", "Above Live");
        m.put("与实况同级", "Same as Live");
        m.put("低于实况", "Below Live");
        m.put("最低", "Lowest");
        m.put("普通通知占主胶囊，实况退居副胶囊",
                "Notifications take primary pill; Live Updates move to secondary");
        m.put("与实况同级，按最新到达抢占主胶囊",
                "Equal to Live Updates; newest arrival takes primary pill");
        m.put("实况稳居主胶囊，普通通知居副胶囊",
                "Live Updates stay primary; notifications use secondary");
        m.put("低于实况与音乐，不抢占媒体播放",
                "Below Live Updates and media playback");
        m.put("点击展开大卡", "Expand Card on Tap");
        m.put("点击胶囊展开通知详情，关闭则直接打开应用",
                "Tap pill to expand details; opens app directly when off");
        m.put("替代悬浮通知", "Replace Floating Notifications");
        m.put("上岛时隐藏系统悬浮通知，避免重复弹窗",
                "Hide system floating notifications to avoid duplicate popups");
        m.put("锁屏显示", "Show on Lock Screen");
        m.put("允许普通通知在锁屏状态上岛", "Allow regular notifications on Island when locked");
        m.put("自动排除常驻与实况通知，默认不抢占导航、通话或外卖等实况活动；实时生效无需重启。",
                "Automatically excludes ongoing and live notifications; does not interrupt navigation, calls, or deliveries by default. Takes effect immediately.");
        m.put("应用列表（%d）", "Apps (%d)");
        m.put("未找到可用的应用", "No available apps found");
        m.put("勾选后即时生效；仅在「指定应用」模式下生效，自动排除常驻与实况通知。",
                "Changes apply immediately. Used in Selected Apps mode only; ongoing and live notifications are automatically excluded.");

        // 系统液态玻璃
        m.put("调节系统液态玻璃", "Enable System Glass");
        m.put("按倍数调节系统玻璃与背景模糊，不含原子岛", "Scale glass and backdrop blur (excludes Island)");
        m.put("排除其他系统弹窗", "Exclude Other System Popups");
        m.put("指纹弹窗、小窗与分屏菜单等保持原样", "Keep biometric, floating window & split-screen popups stock");
        m.put("深色玻璃", "Dark Glass");
        m.put("通知中心深色玻璃", "Notification Center Dark Glass");
        m.put("控制中心深色玻璃", "Control Center Dark Glass");
        m.put("深色深浅（%）", "Dark Tint Depth (%)");
        m.put("共用于已开启的面板", "Shared across enabled panels");
        m.put("液态玻璃材质", "Liquid Glass Material");
        m.put("染色浓度，越小越通透", "Tint opacity multiplier; lower is clearer");
        m.put("饱和度", "Saturation");
        m.put("整体不透明度", "Overall Opacity");
        m.put("倍数，1.00 为原值", "Multiplier (1.00 = stock)");
        m.put("样式 0（控制中心等）", "Style 0 (Control Center, etc.)");
        m.put("染色浓度倍数", "Tint opacity multiplier");
        m.put("边缘高光强度", "Edge Highlight Intensity");
        m.put("边缘高光宽度", "Edge Highlight Width");
        m.put("下拉背景", "Panel Backdrop");
        m.put("背景模糊刷新率", "Backdrop Blur FPS");
        m.put("下次完全展开面板时生效", "Takes effect on next full panel expansion");
        m.put("系统默认", "System Default");
        m.put("跟随背景", "Follow Backdrop");
        m.put("跟随屏幕", "Follow Display");
        m.put("关闭背景缩放", "Disable Background Scaling");
        m.put("下拉面板时背景保持 1:1，消除四周镜像收缩",
                "Keep 1:1 panel background without mirrored edge shrink");
        m.put("背景模糊", "Backdrop Blur");
        m.put("全屏模糊倍数（最低 0.05，为 0 会导致系统界面崩溃）",
                "Fullscreen blur multiplier (min 0.05; 0 crashes SystemUI)");
        m.put("倍数 1.00 为系统原值；点按滑块右侧数值可恢复默认。原子岛不受本页影响。",
                "1.00 = stock value. Tap any value pill to reset. Does not affect Island.");

        // 通知中心
        m.put("背景", "Background");
        m.put("桌面壁纸", "Home Wallpaper");
        m.put("自选图片", "Custom Image");
        m.put("背景来源", "Background Source");
        m.put("横屏仍使用系统默认", "Landscape always uses system default");
        m.put("同步到控制中心", "Sync to Control Center");
        m.put("竖屏沿用相同背景", "Use the same background in portrait");
        m.put("动态壁纸取最近一次桌面画面，返回桌面后自动刷新。",
                "Live wallpapers use the latest home frame and refresh when you return home.");
        m.put("更换图片", "Change Image");
        m.put("居中裁切铺满", "Center-cropped to fill");
        m.put("清除自选图片", "Clear Custom Image");
        m.put("恢复系统默认", "Restore system default");
        m.put("找不到系统图片选择器", "System image picker not found");
        m.put("无法保存图片，请重试", "Failed to save image, please retry");

        m.put("时间与日期", "Clock & Date");
        m.put("大号居中", "Large Centered Clock");
        m.put("日期在上、大号时间在下居中显示", "Date on top, large clock centered below");
        m.put("日期单行", "Single-Line Date");
        m.put("日期与星期合并为一行", "Show date and weekday on one line");
        m.put("显示农历", "Show Lunar Date");
        m.put("在公历日期后附加农历", "Append lunar date after Gregorian date");
        m.put("时间字号", "Clock Size");
        m.put("倍数，超宽时自动缩小", "Multiplier; auto-shrinks if too wide");
        m.put("下移距离", "Top Offset");
        m.put("竖屏整体下移，单位 dp", "Vertical shift in portrait (dp)");
        m.put("时钟与通知间距", "Clock-to-Notification Gap");
        m.put("竖屏大号居中生效，单位 dp，0 为默认", "Portrait large clock only (dp, 0 = default)");

        m.put("上滑顶部模糊", "Scroll Top Blur");
        m.put("延长顶部模糊", "Extend Top Blur");
        m.put("上滑通知时模糊延伸至时间下方，避免重叠", "Extends blur below clock when scrolling notifications");
        m.put("模糊延伸", "Blur Extension");
        m.put("时间下方额外延伸距离，单位 dp", "Extra distance below clock (dp)");
        m.put("模糊渐入", "Blur Fade-In");
        m.put("上滑渐现距离，单位 dp，0 为立即显示", "Scroll fade distance (dp, 0 = instant)");

        m.put("字体", "Font");
        m.put("时间字体", "Clock Font");
        m.put("跟随锁屏时同步锁屏字体", "Syncs with lock screen font when following lock screen");
        m.put("跟随锁屏", "Follow Lock");
        m.put("时钟 常规", "Clock Regular");
        m.put("时钟 粗体", "Clock Bold");
        m.put("时钟 细体", "Clock Light");
        m.put("HA 衬线", "HA Serif");
        m.put("HA 方形", "HA Square");
        m.put("圆体", "Rounded");
        m.put("衬线", "Serif");
        m.put("粗衬线", "Slab");
        m.put("镂空", "Stencil");
        m.put("内线", "Inline");
        m.put("丝线", "Silk");
        m.put("窄体", "Condensed");
        m.put("紧凑", "Compressed");
        m.put("字重", "Font Weight");
        m.put("仅自选字体生效", "Applies to custom fonts only");

        m.put("文字玻璃材质", "Text Glass Material");
        m.put("启用文字玻璃", "Enable Text Glass");
        m.put("在时间与日期笔画内渲染玻璃，时钟改为原位淡入淡出", "Renders glass inside glyphs; clock fades in place");
        m.put("基础", "Basic");
        m.put("染色强度", "Tint Strength");
        m.put("折射", "Refraction");
        m.put("边缘高光", "Edge Highlight");

        m.put("横屏", "Landscape");
        m.put("横屏分栏", "Split Columns");
        m.put("时间日期与通知左右分栏", "Place clock/date and notifications side by side");
        m.put("时间日期位置", "Clock & Date Side");
        m.put("通知显示在另一侧", "Notifications appear on the opposite side");
        m.put("左半屏", "Left");
        m.put("右半屏", "Right");
        m.put("点按滑块右侧数值可恢复默认。", "Tap the value pill on a slider to reset to default.");

        // 作用域与未激活引导
        m.put("已添加系统升级作用域，重启手机后生效", "System Updater scope added; reboot to apply");
        m.put("请在 LSPosed 中勾选系统升级（%s）后重启手机", "Enable System Updater (%s) in LSPosed and reboot");
        m.put("模块未激活", "Module Inactive");
        m.put("未连接 LSPosed 服务", "LSPosed Service Disconnected");
        m.put("配置通过 LSPosed 模块通道同步，请按以下步骤激活",
                "Settings sync via LSPosed. Follow the steps below to activate.");
        m.put("1. 启用模块", "1. Enable Module");
        m.put("在 LSPosed 管理器中启用 OriginGlass", "Enable OriginGlass in LSPosed Manager");
        m.put("2. 勾选作用域", "2. Select Scope");
        m.put("系统界面 com.android.systemui、com.vivo.systemuiplugin、设置 com.android.settings；使用「禁止检查更新」时再勾选系统升级 com.bbk.updater",
                "Select com.android.systemui, com.vivo.systemuiplugin, com.android.settings; also select com.bbk.updater for Block System Updates");
        m.put("3. 软重启生效", "3. Soft Reboot");
        m.put("在 LSPosed 右上角执行软重启（或重启手机）后重新打开本页",
                "Run Soft Reboot in LSPosed (or reboot device) and reopen this page");
        m.put("已激活仍提示未连接：请确认 LSPosed 支持 libxposed API 101+ 且已重启生效。",
                "Still inactive? Ensure LSPosed supports libxposed API 101+ and rebooted.");

        // 抄作业 / 参数包 / 备份
        m.put("正在使用参数包", "Preset Pack Active");
        m.put("本页修改将存入参数包（总开关除外），点击管理",
                "Changes here save to the active pack (except master switch). Tap to manage.");
        m.put("分享", "Share");
        m.put("导出参数包", "Export Preset");
        m.put("复制当前全部参数的分享码", "Copy share code for all current settings");
        m.put("导入参数包", "Import Preset");
        m.put("自动读取剪贴板，也可手动粘贴", "Reads clipboard automatically or paste manually");
        m.put("当前参数包", "Active Preset");
        m.put("未导入", "None");
        m.put("已导入", "Imported");
        m.put("参数包状态", "Pack Status");
        m.put("尚未导入，可导入分享码或加载备份", "Import a share code or load a local backup");
        m.put("%d 项参数", "%d items");
        m.put("当前包不含此分组", "Not included in this pack");
        m.put("清除参数包", "Clear Preset Pack");
        m.put("移除参数包并关闭以上开关", "Remove pack and turn off switches above");
        m.put("本地备份", "Local Backups");
        m.put("备份当前参数", "Backup Current Settings");
        m.put("保存当前生效参数到本地", "Save active settings locally");
        m.put("未设置", "Not Set");
        m.put("默认参数包", "Default Preset");
        m.put("关闭参数包时自动恢复为该备份", "Restored automatically when disabling a preset");
        m.put("已损坏", "Corrupted");
        m.put("开启参数包时，功能页修改仅存入参数包，不影响个人设置。关闭或清除后恢复为默认参数包（若已设置）或个人设置。备份仅存本机。",
                "While a preset is active, edits save to the preset without changing your personal settings. Disabling or clearing restores the default preset (if set) or your personal settings. Backups are stored locally.");
        m.put("剪贴板不可用", "Clipboard unavailable");
        m.put("OriginGlass 参数包", "OriginGlass Preset");
        m.put("已复制分享码（全为默认参数）", "Share code copied (all defaults)");
        m.put("已复制分享码", "Share code copied");
        m.put("导出失败：%s", "Export failed: %s");
        m.put("粘贴「%s」开头的分享码", "Paste share code starting with \"%s\"");
        m.put("未在剪贴板检测到分享码，请手动粘贴", "No share code found in clipboard. Paste it below.");
        m.put("未找到以「%s」开头的分享码", "No share code starting with \"%s\" found");
        m.put("无效的分享码：%s", "Invalid share code: %s");
        m.put("全部为默认参数", "All values are default");
        m.put("含 %d 项自定义改动，其余为默认", "Contains %d custom changes; rest are default");
        m.put("已忽略 %d 项不兼容参数", "Ignored %d unrecognized items");
        m.put("「导入并使用」会替换当前参数包，「存为备份」仅保存不生效。",
                "\"Import & Apply\" replaces the active pack. \"Save as Backup\" saves without applying.");
        m.put("存为备份", "Save as Backup");
        m.put("导入并使用", "Import & Apply");
        m.put("导入的参数包", "Imported Preset");
        m.put("已启用「%s」", "Enabled \"%s\"");
        m.put("已恢复默认参数包「%s」", "Restored default preset \"%s\"");
        m.put("清除后将恢复为默认参数包「%s」（会覆盖个人设置），本地备份不受影响。",
                "Clearing restores default preset \"%s\" (overwriting personal settings). Backups are unaffected.");
        m.put("清除后将恢复为个人设置，本地备份不受影响。",
                "Clearing restores your personal settings. Backups are unaffected.");
        m.put("已清除参数包", "Preset pack cleared");
        m.put("备份失败", "Backup failed");
        m.put("已备份「%s」", "Saved backup \"%s\"");
        m.put("留空则用当前时间命名", "Leave blank to use current timestamp");
        m.put("加载并使用", "Load & Apply");
        m.put("复制分享码", "Copy Share Code");
        m.put("取消默认参数包", "Unset as Default");
        m.put("设为默认参数包", "Set as Default");
        m.put("重命名", "Rename");
        m.put("备份已损坏", "Backup is corrupted");
        m.put("已复制「%s」的分享码", "Copied share code for \"%s\"");
        m.put("已取消默认参数包", "Default preset cleared");
        m.put("已设为默认参数包", "Set as default preset");
        m.put("重命名失败", "Rename failed");
        m.put("删除备份", "Delete Backup");
        m.put("删除「%s」？删除后将不再有默认参数包。", "Delete \"%s\"? This will also clear your default preset.");
        m.put("删除「%s」？", "Delete \"%s\"?");
        m.put("已删除", "Deleted");
        m.put("还没有备份", "No backups yet");
        m.put("不设置", "None");

        // 关于与 OriginGlass 扩展页
        m.put("关于", "About");
        m.put("作者", "Author");
        m.put("OriginGlass 维护与定制", "OriginGlass author & maintainer");
        m.put("版本", "Version");
        m.put("上游开源项目", "Upstream Source");
        m.put("基于 FucSuperX by LuZe0y（GPL-3.0）", "Based on FucSuperX by LuZe0y (GPL-3.0)");
        m.put("所选作用域已全部勾选", "All selected packages are already in LSPosed scope");
        m.put("已添加 %d 个作用域包，重启对应应用生效", "Added %d packages to scope; relaunch apps to apply");
        m.put("请在 LSPosed 管理器中手动勾选所需应用作用域", "Please enable the desired apps in LSPosed Manager scope");

        // 桌面与音量条 + 全域应用页
        m.put("真实玻璃", "Realistic");
        m.put("液态水光", "Liquid");
        m.put("柔光磨砂", "Frosted");
        m.put("跟随全局", "Follow Global");
        m.put("强制开启", "Force On");
        m.put("已关闭", "Off");
        m.put("玻璃风格预设", "Glass Preset");
        m.put("磨砂升级为液态玻璃", "Upgrade Frosted to Liquid Glass");
        m.put("音量条与展开面板", "Volume Bar & Expanded Panel");
        m.put("音量条液态玻璃", "Volume Bar Liquid Glass");
        m.put("解锁 .itz 主题限制，支持侧边与展开音量面板、滑块填充与静音按钮玻璃",
                "Bypass .itz limits; glass for side & expanded volume panel, slider fill & ringer button");
        m.put("滑块填充条", "Slider Fill Bar");
        m.put("填充不透明度", "Fill Opacity");
        m.put("0.45 通透 ～ 1.00 实色", "0.45 translucent to 1.00 solid");
        m.put("填充亮度", "Fill Brightness");
        m.put("0.00 深炭灰 ～ 1.00 纯白", "0.00 dark charcoal to 1.00 pure white");
        m.put("夜间深色填充", "Dark Fill in Night Mode");
        m.put("深色模式下自动切换为护眼烟灰填充", "Automatically use smoked dark fill in dark mode");
        m.put("桌面与文件夹", "Launcher & Folders");
        m.put("桌面展开文件夹与菜单玻璃", "Open Folders & Shortcut Popups Glass");
        m.put("仅增强展开文件夹与图标长按快捷菜单，不影响闭合文件夹与 Dock 栏",
                "Enhances open folders & long-press popups only; closed folders & dock untouched");
        m.put("同步桌面到 LSPosed 作用域", "Sync Launcher to LSPosed Scope");
        m.put("勾选 com.bbk.launcher2 后重启桌面即可生效", "Adds com.bbk.launcher2 to scope; restart Launcher to apply");
        m.put("点按滑块右侧数值可恢复默认。音量条修改即时生效，桌面首次勾选作用域后需重载桌面。",
                "Tap slider values to reset. Volume applies live; restart Launcher after first scope sync.");

        m.put("全域应用引擎", "System-Wide App Engine");
        m.put("启用应用液态玻璃", "Enable App Liquid Glass");
        m.put("为相册、设置、文件管理等 OriginOS 系统应用与界面提供液态玻璃",
                "Liquid glass for Gallery, Settings, File Manager & OriginOS system apps");
        m.put("解除 .itz 主题模糊限制", "Bypass .itz Theme Blur Limit");
        m.put("使用第三方 .itz 全局主题时保持原装模糊与液态玻璃效果",
                "Preserve native blur & liquid glass when using third-party .itz themes");
        m.put("高清抗锯齿模糊", "High-Res Anti-Aliased Blur");
        m.put("提升高斯模糊采样质量并保护渐进模糊与文字清晰度",
                "Boost Kawase blur quality while protecting gradient blur & text sharpness");
        m.put("一键同步 LSPosed 作用域", "Sync Enabled Apps to LSPosed Scope");
        m.put("自动勾选当前已启用的所有 OriginOS 系统应用包",
                "Request LSPosed scope for all currently enabled OriginOS packages");
        m.put("全局应用材质", "Global App Material");
        m.put("磨砂卡片升级为液态玻璃", "Upgrade Frosted Sheets to Liquid Glass");
        m.put("将应用内传统高斯磨砂底板升级为带折射与高光的液态玻璃",
                "Upgrade frosted blur sheets inside apps to liquid glass with refraction & rim light");
        m.put("常用系统应用", "Quick App Toggles");
        m.put("按分类精细调节", "Per-Category Fine Tuning");
        m.put("启用本分类液态玻璃", "Enable Liquid Glass for Category");
        m.put("风格与参数", "Style & Parameters");
        m.put("包含应用", "Included Apps");
        m.put("作用域", "LSPosed Scope");
        m.put("同步本分类包名到 LSPosed", "Sync Category Packages to LSPosed");
        m.put("包含 %d 个系统包", "Includes %d system packages");
        m.put("提示：首次开启新应用后，请点按上方「一键同步 LSPosed 作用域」并重新打开对应应用生效。",
                "Tip: Tap 'Sync Enabled Apps to LSPosed Scope' above and relaunch target apps after enabling.");
        m.put("点按滑块右侧数值可恢复默认。参数与全局应用材质相乘后即时热重载。",
                "Tap slider values to reset. Multiplies with Global App Material and hot-reloads live.");

        // 分类与应用名
        m.put("桌面展开文件夹与图标长按快捷菜单", "Open folders & icon long-press shortcut popups");
        m.put("相册与影音", "Gallery & Media");
        m.put("相册、相机、音乐、视频播放器、录音机、音效", "Gallery, Camera, Music, Video Player, Recorder & AudioFX");
        m.put("设置与系统管理", "Settings & System");
        m.put("系统设置、i管家、i主题、互传互联、vivo 账号、系统升级", "Settings, iManager, iTheme, Connect Center & Account");
        m.put("文件管理与效率工具", "File Manager & Tools");
        m.put("文件管理、原子笔记、时钟、计算器、天气、日历、指南针、浏览器", "Files, Notes, Clock, Calculator, Weather, Calendar & Browser");
        m.put("多任务、组件与搜索", "Recents, Widgets & Search");
        m.put("最近任务、负一屏、全局搜索、原子组件与卡片", "Recents, HiBoard, Global Search & Atomic Widgets");
        m.put("侧边栏与多窗小窗", "Sidebar & Multi-Window");
        m.put("智能侧边栏、自由小窗、悬浮球、全局拖放、超级截屏、视频浮窗", "Smart Sidebar, Freeform, Floating Ball & SmartShot");
        m.put("系统弹窗与分享菜单", "Dialogs, Share & Biometrics");
        m.put("互传分享、打开方式、框架弹窗、安装器、权限与凭证、应用分身", "Share Sheet, Intent Resolver, Installer & Permissions");
        m.put("锁屏、指纹与上滑", "Lockscreen & Upslide");
        m.put("快捷上滑、指纹/人脸识别界面、息屏显示、锁屏画报", "Upslide, Fingerprint/Face UI, AOD & Lockscreen");
        m.put("电话、信息与商店", "Phone, Messages & Store");
        m.put("联系人、信息、通话界面、应用商店", "Contacts, Messages, InCallUI & App Store");
        m.put("输入法、耳机与蓝心 AI", "Keyboard, TWS & AI");
        m.put("Jovi/蓝心输入法、vivo 耳机弹窗、蓝心小V 与 AI 助手", "System IME, vivo TWS Popups & AI Assistants");

        m.put("相册", "Gallery");
        m.put("系统设置", "Settings");
        m.put("文件管理", "File Manager");
        m.put("原子笔记", "Notes");
        m.put("时钟", "Clock");
        m.put("计算器", "Calculator");
        m.put("天气", "Weather");
        m.put("日历", "Calendar");
        m.put("指南针", "Compass");
        m.put("vivo 浏览器", "Browser");
        m.put("相机", "Camera");
        m.put("i音乐", "Music");
        m.put("视频播放器", "Video Player");
        m.put("录音机与音效", "Recorder & AudioFX");
        m.put("i管家", "iManager");
        m.put("i主题", "iTheme");
        m.put("互传与设备互联", "Connect Center");
        m.put("电话与联系人", "Phone & Contacts");
        m.put("信息", "Messages");
        m.put("应用商店", "App Store");
        m.put("系统输入法", "System Keyboard");
        m.put("vivo 耳机弹窗", "vivo TWS Popups");
        m.put("蓝心小V 与 AI", "BlueLM AI Assistant");
        m.put("酷安 · coolapk.com/u/%s", "CoolApk · coolapk.com/u/%s");
        m.put("GitHub 仓库", "GitHub Repository");
        m.put("检查中…", "Checking…");
        m.put("检查更新", "Check for Updates");
        m.put("检查新版本并镜像下载", "Check latest release & download via mirror");
        m.put("自动检查更新", "Auto Check Updates");
        m.put("进入主页时静默检查，每 6 小时最多一次", "Checks silently on home open, at most every 6h");
        m.put("没有可用的浏览器", "No browser available");
        m.put("返回内容无效", "Invalid response");
        m.put("连接超时", "Connection timed out");
        m.put("检查更新失败：%s", "Update check failed: %s");
        m.put("已是最新版本 %s", "Already up to date (%s)");
        m.put("发现新版本 %s", "New Version %s");
        m.put("当前版本 %s", "Current version: %s");
        m.put("浏览器打开", "Open in Browser");
        m.put("下载并安装", "Download & Install");
        m.put("下载 %s", "Downloading %s");
        m.put("连接中…", "Connecting…");
        m.put("没有可用节点", "No mirror available");
        m.put("%s：%s", "%s: %s");
        m.put("下载失败，%s", "Download failed: %s");
        m.put("已取消", "Cancelled");
        m.put("节点 %s", "Mirror: %s");
        m.put("文件不完整", "Incomplete file");
        m.put("安装包无效", "Invalid APK package");
        m.put("安装失败：%s", "Install failed: %s");
        m.put("无法打开系统安装确认页", "Unable to open system installer");
        m.put("更新完成", "Update complete");
        m.put("安装失败：签名与当前版本不一致，需先卸载",
                "Install failed: signature mismatch, uninstall existing app first");

        // 桌面 / 音量 / 滑块 / 全局模糊门限与光学高级调节
        m.put("重载 SystemUI 与系统插件使新勾生效（需要 root）", "Reload SystemUI & Plugin to apply updated hooks (requires root)");
        m.put("状态栏、通知中心与系统插件将短暂重载，不影响正在运行的通话和应用。",
                "Status bar, notification shade, and SystemUIPlugin will briefly reload without interrupting active calls or apps.");
        m.put("重启桌面", "Restart Launcher");
        m.put("重载 OriginOS 桌面使弹窗与文件夹改动生效（需要 root）", "Reload com.bbk.launcher2 so popup & folder hooks take effect (root)");
        m.put("OriginOS 桌面进程（com.bbk.launcher2）将重载一次以立即应用长按菜单与文件夹玻璃改动。",
                "Restart com.bbk.launcher2 once so long-press popup & folder glass changes apply immediately.");
        m.put("未找到桌面进程", "Launcher process not found");
        m.put("强制解锁系统模糊门限", "Unlock System & Plugin Blur Gates");
        m.put("解锁控制中心磁贴、媒体/IoT 卡片与电源菜单实时模糊", "Unlock real-time blur on QS tiles, media/IoT cards & power menu");
        m.put("控制中心滑块（音量 / 亮度）", "Control Center Sliders (Volume / Brightness)");
        m.put("滑块填充不透明度", "Active Fill Opacity");
        m.put("凝光白填充浓度，默认 0.90（#E6FFFFFF）", "Frosted-white active fill alpha, default 0.90 (#E6FFFFFF)");
        m.put("滑块轨道暗度", "Slider Track Darkness");
        m.put("深色半透明凹槽浓度，默认 0.15（#26000000）", "Dark translucent track alpha, default 0.15 (#26000000)");
        m.put("滑块自适应图标对比度", "Adaptive Slider Icon Contrast");
        m.put("填充覆盖底部图标时转深色 #111111，空轨道保持纯白", "Dark #111111 when covered by white fill, #FFFFFF when below");
        m.put("滑块外框玻璃高光", "Slider Track Rim Highlight");
        m.put("为音量/亮度外轨道添加边缘高光描边", "Render glass specular rim around volume & brightness tracks");
        m.put("色散棱镜强度", "Chromatic Dispersion");
        m.put("RGB 光学色散边缘效应倍数", "RGB chromatic edge dispersion multiplier");
        m.put("透镜曲面折射", "Lens Curvature Refraction");
        m.put("边缘透镜弯曲形变倍数", "Curved lens edge refraction multiplier");
        m.put("边缘高光角度", "Specular Light Angle");
        m.put("度（-180° ~ 180°）", "Degrees (-180° to 180°)");
        m.put("玻璃暗化深度", "Darken Tint Depth");
        m.put("暗色基底压低倍数", "Glass darkening intensity multiplier");
        m.put("全局模糊刷新率上限", "Global Blur Frame Rate Cap");
        m.put("调高系统插件视图模糊采样帧率", "Override VivoBlurRenderController global blur FPS");
        m.put("音量滑块填充不透明度", "Volume Fill Opacity");
        m.put("音量轨道暗度", "Volume Track Darkness");
        m.put("深色半透明凹槽浓度，默认 0.16", "Dark translucent groove alpha, default 0.16");
        m.put("展开面板烟熏底色", "Expanded Panel Smoked Backdrop");
        m.put("增强多列音量面板外框暗色磨砂对比度", "Add dark smoked frosted backdrop behind expanded volume columns");
        m.put("自适应滑块图标对比度", "Adaptive Seekbar Icon Contrast");
        m.put("白色填充覆盖时转深色 #111111，空轨道时保持纯白", "Dark #111111 over white fill, pure #FFFFFF on empty track");
        m.put("静音圆形按钮玻璃描边", "Ringer Button Glass Rim");
        m.put("为底部铃声模式按钮套用深色玻璃与白边高光", "Style bottom ringer pill with dark glass & white rim");
        m.put("弹窗深色玻璃浓度", "Popup Liquid Glass Tint");
        m.put("控制长按菜单与图标样式卡片液态玻璃浓度（默认 0.22）", "Translucent liquid glass tint strength for shortcut & folder popups (default 0.22)");
        m.put("游戏魔盒与游戏空间", "Game Mode & Game Space");
        m.put("心情魔方与视频剪辑", "Mood Cube & Video Editor");
        m.put("侧边栏、多窗与游戏魔盒", "Sidebar, Multi-Window & Game Mode");
        m.put("桌面展开文件夹、长按快捷菜单、桌面组件与贴纸", "Open folders, long-press popups, desktop widgets & stickers");
        m.put("相册、相机、音乐、视频播放器与剪辑、录音机、音效", "Gallery, Camera, Music, Video Player/Editor, Recorder & AudioFX");
        m.put("系统设置、i管家、i主题、省电、互联、账号、系统升级与无障碍", "Settings, iManager, iTheme, Power, Connect, Account, Updater & Accessibility");
        m.put("文件管理、原子笔记、时钟、计算器、天气、日历、浏览器、办公与魔方", "Files, Notes, Clock, Calculator, Weather, Calendar, Browser, Office & Mood Cube");
        m.put("最近任务、负一屏、全局/纯净搜索、原子组件与桌面时钟天气卡片", "Recents, HiBoard, Global/Pure Search, Atomic Widgets & Clock/Weather Cards");
        m.put("智能侧边栏、游戏魔盒、自由小窗、悬浮球、全局拖放、超级截屏", "Smart Sidebar, Game Mode, Freeform Windows, Floating Ball & Super Screenshot");
        m.put("互传分享、打开方式、框架弹窗、安装器、权限与网络弹窗、应用分身", "Share, Chooser, Framework Dialogs, Installer, Permissions, Wi-Fi & Clone");
        m.put("快捷上滑、指纹/人脸与智能解锁界面、息屏显示、锁屏画报", "Upslide, Fingerprint/Face/Smart Unlock, AOD & Lock Screen Magazine");
        m.put("Jovi/蓝心输入法、vivo 耳机弹窗、智慧按键与蓝心小V", "Jovi/BlueLM IME, vivo TWS Popups, SmartKey & BlueLM AI");
        m.put("弹窗高光描边强度", "Popup Border Rim Alpha");
        m.put("1dp 外边框白色高光透明度，默认 0.20", "1dp specular border alpha, default 0.20 (#33FFFFFF)");
        m.put("弹窗窗口后景模糊", "Popup Behind-Window Blur");
        m.put("长按及文件夹弹出窗口背景模糊半径（px）", "Blur-behind radius (px) for shortcut & folder popups");
        m.put("抽屉与文件夹模糊倍数", "Drawer & Folder Blur Scale");
        m.put("抽屉与桌面过渡模糊强度，默认 1.15", "Multiplier for app drawer, folders & blur views (default 1.15)");
        m.put("强制弹窗白字与亮图标", "Force White Popup Text & Icons");
        m.put("保留红色卸载提示，其余文字与图标转为 #FFFFFF 高对比度", "Keep red Uninstall accent; force non-red text/icons to #FFFFFF");
        m.put("解锁桌面抽屉与搜索模糊", "Unlock Drawer, Search & Gesture Blur");
        m.put("放开抽屉、手势返回与搜索栏实时模糊门限", "Unlock real-time blur gates across app drawer, search & gestures");
        m.put("强制解锁全局应用模糊门限", "Force Unlock OriginUI App Blur");
        m.put("放行 OriginUI 顶栏、底部弹窗、菜单与对话框的实时模糊", "Unlock real-time blur on OriginUI toolbars, bottom sheets, menus & dialogs");
        m.put("保护滑块填充与深色弹窗对比度", "Protect Slider Fill & Dark Popup Contrast");
        m.put("防止液态玻璃覆盖进度条前景填充或导致深色弹窗泛白", "Keep progress fills visible and prevent night-mode white mask washout");
    }
}
