package com.dsh.lyriccard;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;

import org.json.JSONObject;

public class MainActivity extends Activity {
    private TextView status;
    private Button keepAliveBtn;
    private SharedPreferences sp;
    private int accent = 0xFF3D6BFF;

    private static final int ON_SURFACE = 0xFFE6E1E5;
    private static final int ON_VARIANT = 0xFF938F99;
    private int surface = 0xFF141218;
    private int container = 0xFF211F26;
    private final java.util.Map<String, android.widget.SeekBar> sliders = new java.util.HashMap<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        sp = getSharedPreferences("settings", MODE_PRIVATE);
        migrateFontScales();
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        applyRecents();
        updateStatus();
        updateKeepAliveLabel();
        autoCheckUpdate();
        LyricService.start(this);
        sendItalic();
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 7);
        }
    }

    private void migrateFontScales() {
        try {
            if (sp.contains("title_font_scale")) return;
            int fs = sp.getInt("font_scale", 100);
            sp.edit().putInt("title_font_scale", fs)
                    .putInt("artist_font_scale", fs)
                    .putInt("lyric_font_scale", fs)
                    .putInt("empty_title_scale", fs)
                    .putInt("empty_content_scale", fs)
                    .putInt("font_scale", 100).apply();
        } catch (Throwable ignored) {}
    }

    private int dp(float v) { return (int) (v * getResources().getDisplayMetrics().density + 0.5f); }

    private int onPrimary() {
        double lum = 0.2126 * Color.red(accent) + 0.7152 * Color.green(accent) + 0.0722 * Color.blue(accent);
        return lum > 140 ? 0xFF141218 : 0xFFFFFFFF;
    }

    private int neutral(int res, int fallback) {
        try {
            int c = getColor(res);
            return (c >>> 24) != 0 ? c : fallback;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private void buildUi() {
        accent = readSystemAccent();
        surface = neutral(android.R.color.system_neutral1_900, 0xFF141218);
        container = neutral(android.R.color.system_neutral2_800, 0xFF211F26);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(surface);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(36));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("LyricCard");
        title.setTextColor(ON_SURFACE);
        title.setTextSize(30);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView sub = new TextView(this);
        sub.setText("桌面歌词卡片");
        sub.setTextColor(accent);
        sub.setTextSize(14);
        sub.setPadding(0, dp(4), 0, dp(10));
        root.addView(sub);

        status = new TextView(this);
        status.setTextColor(ON_VARIANT);
        status.setTextSize(13);
        LinearLayout statusCard = card(root);
        statusCard.addView(status);

        LinearLayout quick = card(root);
        keepAliveBtn = addButton(quick, "无感保活", new View.OnClickListener() {
            @Override public void onClick(View v) { showKeepAliveDialog(); }
        });
        updateKeepAliveLabel();
        addButton(quick, "授予通知使用权", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); }
                catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            }
        });
        addButton(quick, "添加桌面卡片", new View.OnClickListener() {
            @Override public void onClick(View v) { requestPin(); }
        });
        addButton(quick, "授予使用情况访问", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Throwable ignored) {}
            }
        });
        addButton(quick, "忽略电池优化", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            }
        });

        groupTitle(root, "歌词外观");
        LinearLayout colors = card(root);
        addSwitch(colors, "当前行发光", "glow", true);

        addColorSwatch(colors, "系统默认色", readSystemAccent());
        addColorSwatch(colors, "当前封面取色", sp.getInt("cover_color", 0xFFFFD68A));

        addCheckGroup(colors, "发光行", new String[]{"系统默认色", "跟随封面取色"},
                sp.getInt("color_mode", 1) == 0 ? 0 : 1, false,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        sp.edit().putInt("color_mode", idx).apply();
                        LyricService.start(MainActivity.this);
                    }
                });

        addCheckGroup(colors, "歌词颜色", new String[]{"默认浅色", "默认深色",
                        "系统浅色", "系统深色", "封面浅色", "封面深色"},
                Math.max(0, Math.min(5, sp.getInt("lyric_color_style", 0))), false,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        sp.edit().putInt("lyric_color_style", idx).apply();
                        LyricService.start(MainActivity.this);
                    }
                });

        addSlider(colors, "中文歌曲显示行数偏移", "row_offset_cn", 10, 5);
        addSlider(colors, "外文歌曲（带翻译）显示行数偏移", "row_offset_foreign", 10, 5);

        groupTitle(root, "外观");
        LinearLayout look = card(root);
        addCheckGroup(look, "背景", new String[]{"默认背景（深色）", "默认背景（浅色）",
                        "歌词取色背景（深色）", "歌词取色背景（浅色）"},
                !sp.getBoolean("bg_tinted", false) ? (sp.getBoolean("bg", true) ? 0 : 1)
                        : sp.getBoolean("bg_tint_dark", false) ? 2 : 3, false,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        boolean tinted = idx >= 2;
                        sp.edit().putBoolean("bg", idx == 0)
                                .putBoolean("bg_tinted", tinted)
                                .putBoolean("bg_tint_dark", idx == 2)
                                .putBoolean("bg_tint_light", idx == 3).apply();
                        LyricService.start(MainActivity.this);
                    }
                });
        addCheckGroup(look, "背景边框", new String[]{"浅色描边", "深色描边",
                        "封面取色（浅色）", "封面取色（深色）"},
                sp.getInt("border_style", 0), true,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        sp.edit().putInt("border_style", idx).apply();
                        LyricService.start(MainActivity.this);
                    }
                });
        addSlider(look, "背景不透明度", "bg_alpha", 100, 35);
        addSlider(look, "边框透明度", "border_alpha", 100, 63);
        addSlider(look, "背景边框粗细", "border_width", 0, 4, 1);
        addSlider(look, "卡片圆角大小", "corner_radius", 0, 40, 20);
        addSwitch(look, "音频线", "audio_line_on", false);
        addCheckGroup(look, "音频线帧率",
                new String[]{"默认", "30 FPS", "60 FPS"},
                fpsIndex(sp.getInt("audio_line_fps", 0)), false,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        int fps = idx == 1 ? 30 : idx == 2 ? 60 : 0;
                        sp.edit().putInt("audio_line_fps", fps).apply();
                        LyricService.start(MainActivity.this);
                    }
                });
        addSlider(look, "音频线粗细", "audio_line_thickness", 1, 8, 3);
        addSlider(look, "音频线高度", "audio_line_height", 20, 14);
        addSlider(look, "音频线长度", "audio_line_length", 100, 100);
        addSlider(look, "音频线圆角", "audio_line_corner", 0, 100, 100);
        addSlider(look, "音频线间距", "audio_line_gap_ratio", 200, 75);
        addCheckGroup(look, "音频线取色（播放中）", new String[]{"系统色（浅色）", "系统色（深色）",
                        "封面取色（浅色）", "封面取色（深色）"},
                Math.max(0, Math.min(3, sp.getInt("audio_line_style", 0))), false,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        sp.edit().putInt("audio_line_style", idx).apply();
                        LyricService.start(MainActivity.this);
                    }
                });
        groupTitle(root, "杂项设置");
        LinearLayout behavior = card(root);
        addSwitch(behavior, "无歌词时在线匹配", "online", false);
        addSwitch2(behavior, "未root无provider兼容模式", "（在线匹配歌词，可能存在轻微延迟）", "compat", false);
        addSwitch2(behavior, "后台持续更新（前台服务）", "会在通知栏添加一条静默通知，防止系统冻结歌词服务", "foreground", true);
        addSwitch(behavior, "离开桌面暂停刷新（Root）", "pause_root", false);
        addSwitch(behavior, "离开桌面暂停刷新（未root）", "pause_usage", false);
        addSwitch(behavior, "紧凑模式（4×1 等矮卡片）", "compact", false);
        addSwitch(behavior, "隐藏最近任务卡片", "hide_recents", true);

        groupTitle(root, "文本样式");
        LinearLayout fonts = card(root);
        addSlider(fonts, "行距", "line_spacing", 100, 200, 100);
        addSlider(fonts, "歌名文本大小", "title_font_scale", 30, 250, 100);
        addSlider(fonts, "歌名透明度", "title_alpha", 100, 100);
        addSlider(fonts, "歌手名文本大小", "artist_font_scale", 30, 250, 100);
        addSlider(fonts, "歌手名透明度", "artist_alpha", 100, 100);
        addSlider(fonts, "歌词文本大小（总开关）", "lyric_font_scale", 30, 250, 100);
        addSlider(fonts, "历史歌词文本大小", "lyric_prev_scale", 30, 250, 100);
        addSlider(fonts, "当前歌词文本大小", "lyric_cur_scale", 30, 250, 100);
        addSlider(fonts, "翻译文本大小", "lyric_trans_scale", 30, 250, 100);
        addSlider(fonts, "即将播放歌词文本大小", "lyric_next_scale", 30, 250, 100);
        addSlider(fonts, "自定义标题栏文本大小", "empty_title_scale", 30, 250, 100);
        addSlider(fonts, "自定义标题栏文本透明度", "empty_title_alpha", 100, 100);
        addSlider(fonts, "自定义内容栏文本大小", "empty_content_scale", 30, 250, 100);
        addSlider(fonts, "自定义内容栏文本透明度", "empty_content_alpha", 100, 100);
        addItalicMode(fonts);


        groupTitle(root, "卡片外观与边距");
        LinearLayout pads = card(root);
        addSlider(pads, "左边距", "pad_left", 40, 14);
        addSlider(pads, "上边距", "pad_top", 40, 14);
        addSlider(pads, "右边距", "pad_right", 40, 14);
        addSlider(pads, "下边距", "pad_bottom", 40, 14);
        addSlider(pads, "歌词顶部间距", "artist_gap", 0, 30, 8);

        groupTitle(root, "自定义文本");
        LinearLayout texts = card(root);
        addEdit(texts, "无歌曲时标题", "empty_title", "LyricCard");
        addEdit(texts, "暂无播放提示", "empty_text", "暂无播放");
        addCheckGroup(texts, "音频线", new String[]{"系统默认浅色", "系统默认深色",
                        "最近歌曲封面浅色", "最近歌曲封面深色"},
                Math.max(0, Math.min(3, sp.getInt("audio_line_empty_style", 0))), false,
                new java.util.function.IntConsumer() {
                    @Override public void accept(int idx) {
                        sp.edit().putInt("audio_line_empty_style", idx).apply();
                        LyricService.start(MainActivity.this);
                    }
                });
        android.widget.CheckBox audioAlwaysCb = new android.widget.CheckBox(this);
        audioAlwaysCb.setText("停止播放时仍显示音频线");
        audioAlwaysCb.setTextColor(ON_SURFACE);
        audioAlwaysCb.setTextSize(13);
        audioAlwaysCb.setButtonTintList(ColorStateList.valueOf(accent));
        audioAlwaysCb.setChecked(sp.getBoolean("audio_line_always", false));
        audioAlwaysCb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                sp.edit().putBoolean("audio_line_always", v).apply();
                LyricService.start(MainActivity.this);
            }
        });
        texts.addView(audioAlwaysCb);



        LinearLayout configCard = card(root);
        addButton(configCard, "导出配置", new View.OnClickListener() {
            @Override public void onClick(View v) { exportConfig(); }
        });
        addButton(configCard, "导入配置", new View.OnClickListener() {
            @Override public void onClick(View v) { importConfig(); }
        });

        LinearLayout restartCard = card(root);
        addButton(restartCard, "重启桌面（需 root）", new View.OnClickListener() {
            @Override public void onClick(View v) { restartLauncher(); }
        });

        homePage = scroll;
        settingsPage = buildAppPage();
        contentBox = new android.widget.FrameLayout(this);
        contentBox.addView(homePage);
        contentBox.addView(settingsPage);
        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(surface);
        shell.addView(contentBox, new LinearLayout.LayoutParams(-1, 0, 1));
        shell.addView(buildBottomBar(), new LinearLayout.LayoutParams(-1, dp(54)));
        setContentView(shell);
        showTab(0);
        applySystemBars();
    }

    private View homePage, settingsPage;
    private android.widget.FrameLayout contentBox;
    private TextView tabHome, tabSettings;

    private ScrollView buildAppPage() {
        ScrollView sc = new ScrollView(this);
        sc.setBackgroundColor(surface);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        sc.addView(root);

        TextView title = new TextView(this);
        title.setText("LyricCard");
        title.setTextColor(ON_SURFACE);
        title.setTextSize(26);
        title.setTypeface(null, Typeface.BOLD);
        root.addView(title);

        TextView ver = new TextView(this);
        ver.setText("版本 " + versionName());
        ver.setTextColor(ON_VARIANT);
        ver.setTextSize(13);
        ver.setPadding(0, dp(4), 0, dp(8));
        root.addView(ver);

        root.addView(linkText("https://github.com/Z9wind/LyricCard", UpdateChecker.repoUrl()));

        LinearLayout credit = card(root);
        TextView creditTitle = new TextView(this);
        creditTitle.setText("来源与致谢");
        creditTitle.setTextColor(ON_SURFACE);
        creditTitle.setTextSize(15);
        creditTitle.setTypeface(null, Typeface.BOLD);
        credit.addView(creditTitle);
        addCreditEntry(credit, "ColorOS-Live-Lyrics-Bridge",
                "https://github.com/Andrea-lyz/ColorOS-Live-Lyrics-Bridge");
        addCreditEntry(credit, "QPlayer", "https://github.com/TIMER-err/qplayer");
        addCreditEntry(credit, "lyricon", "https://github.com/Kifranei/lyricon");
        addCreditEntry(credit, "GKD", "https://github.com/gkd-kit/gkd");
        addCreditEntry(credit, "LyricProvider", "https://github.com/tomakino/LyricProvider");
        addCreditEntry(credit, "Material Design 3", "https://m3.material.io/");

        LinearLayout actions = card(root);
        addButton(actions, "检查更新", new View.OnClickListener() {
            @Override public void onClick(View view) { checkUpdate(true); }
        });

        LinearLayout dev = card(root);
        TextView devTitle = new TextView(this);
        devTitle.setText("开发者模式");
        devTitle.setTextColor(ON_SURFACE);
        devTitle.setTextSize(15);
        devTitle.setTypeface(null, Typeface.BOLD);
        dev.addView(devTitle);

        TextView devDesc = new TextView(this);
        devDesc.setText("开启诊断日志，用于排查歌词识别及刷新异常。");
        devDesc.setTextColor(ON_VARIANT);
        devDesc.setTextSize(12);
        devDesc.setPadding(0, dp(4), 0, dp(8));
        dev.addView(devDesc);

        final android.widget.CheckBox devMode = new android.widget.CheckBox(this);
        devMode.setText("开发者模式");
        devMode.setTextSize(14);
        devMode.setTextColor(ON_SURFACE);
        devMode.setButtonTintList(ColorStateList.valueOf(accent));
        devMode.setChecked(sp.getBoolean("developer_mode", false));
        dev.addView(devMode);

        final TextView exportBtn = actionText("导出诊断报告");
        final TextView clearBtn = actionText("清空诊断记录");
        dev.addView(exportBtn);
        dev.addView(clearBtn);

        final Runnable syncDev = new Runnable() {
            @Override public void run() {
                int v = devMode.isChecked() ? View.VISIBLE : View.GONE;
                exportBtn.setVisibility(v);
                clearBtn.setVisibility(v);
            }
        };
        syncDev.run();

        devMode.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean checked) {
                sp.edit().putBoolean("developer_mode", checked).apply();
                if (!checked) DiagnosticLog.clear();
                syncDev.run();
            }
        });
        exportBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { exportDiagnosticReport(); }
        });
        clearBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                DiagnosticLog.clear();
                android.widget.Toast.makeText(MainActivity.this,
                        "诊断记录已清空", android.widget.Toast.LENGTH_SHORT).show();
            }
        });

        return sc;
    }

    /** 可点击的超链接文本，颜色跟随系统取色（accent）。 */
    private TextView linkText(String text, final String url) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextColor(accent);
        t.setTextSize(13);
        t.setPaintFlags(t.getPaintFlags() | android.graphics.Paint.UNDERLINE_TEXT_FLAG);
        t.setPadding(0, dp(2), 0, dp(2));
        t.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
                } catch (Throwable ignored) {}
            }
        });
        return t;
    }

    private void addCreditEntry(LinearLayout parent, String name, String url) {
        TextView n = new TextView(this);
        n.setText(name);
        n.setTextColor(ON_SURFACE);
        n.setTextSize(14);
        n.setPadding(0, dp(12), 0, 0);
        parent.addView(n);
        parent.addView(linkText(url, url));
    }

    private LinearLayout buildBottomBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(container);
        tabHome = tabItem("主页");
        tabSettings = tabItem("关于");
        bar.addView(tabHome, new LinearLayout.LayoutParams(0, -1, 1));
        bar.addView(tabSettings, new LinearLayout.LayoutParams(0, -1, 1));
        tabHome.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab(0); }
        });
        tabSettings.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { showTab(1); }
        });
        return bar;
    }

    private TextView tabItem(String text) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(15);
        t.setGravity(android.view.Gravity.CENTER);
        t.setTextColor(ON_VARIANT);
        return t;
    }

    private void showTab(int i) {
        if (homePage == null) return;
        homePage.setVisibility(i == 0 ? View.VISIBLE : View.GONE);
        settingsPage.setVisibility(i == 1 ? View.VISIBLE : View.GONE);
        tabHome.setTextColor(i == 0 ? accent : ON_VARIANT);
        tabSettings.setTextColor(i == 1 ? accent : ON_VARIANT);
    }

    /** 自动检查更新：默认开启，最多 24 小时一次。 */
    private void autoCheckUpdate() {
        try {
            if (!sp.getBoolean("auto_update", true)) return;
            long last = sp.getLong("last_update_check", 0);
            if (System.currentTimeMillis() - last < 24L * 3600L * 1000L) return;
            checkUpdate(false);
        } catch (Throwable ignored) {}
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }

    private void checkUpdate(final boolean manual) {
        if (manual) android.widget.Toast.makeText(this, "正在检查更新…", android.widget.Toast.LENGTH_SHORT).show();
        UpdateChecker.check(this, new UpdateChecker.Callback() {
            @Override public void onResult(boolean ok, String version, final String url, String notes, String error) {
                // 成功才记录时间，失败时下次打开还能再试
                if (ok) sp.edit().putLong("last_update_check", System.currentTimeMillis()).apply();
                if (!ok) {
                    if (manual) android.widget.Toast.makeText(MainActivity.this,
                            "检查失败：" + error, android.widget.Toast.LENGTH_LONG).show();
                    return;
                }
                int cmp = compareVersions(version, versionName());
                if (cmp <= 0) {
                    if (manual) android.widget.Toast.makeText(MainActivity.this,
                            "已是最新版本 " + versionName(), android.widget.Toast.LENGTH_SHORT).show();
                    return;
                }
                showUpdateDialog(version, url, notes);
            }
        });
    }

    private static int[] parseVersion(String v) {
        if (v == null) return new int[]{0};
        v = v.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        String[] parts = v.split("\\.");
        int[] r = new int[Math.max(1, parts.length)];
        for (int i = 0; i < parts.length && i < r.length; i++) {
            try {
                r[i] = Integer.parseInt(parts[i].replaceAll("[^0-9].*$", ""));
            } catch (Throwable ignored) {}
        }
        return r;
    }

    /** a > b 返回正数，相等返回 0。 */
    private static int compareVersions(String a, String b) {
        int[] x = parseVersion(a), y = parseVersion(b);
        int n = Math.max(x.length, y.length);
        for (int i = 0; i < n; i++) {
            int xi = i < x.length ? x[i] : 0;
            int yi = i < y.length ? y[i] : 0;
            if (xi != yi) return xi - yi;
        }
        return 0;
    }

    private void showUpdateDialog(String version, final String url, String notes) {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(20), dp(22), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(container);
        bg.setCornerRadius(dp(24));
        box.setBackground(bg);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("检查更新");
        title.setTextColor(ON_SURFACE);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView closeX = new TextView(this);
        closeX.setText("\u00D7");
        closeX.setTextColor(ON_VARIANT);
        closeX.setTextSize(22);
        closeX.setPadding(dp(10), 0, dp(2), dp(2));
        closeX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        titleRow.addView(closeX);
        box.addView(titleRow);

        TextView sub = new TextView(this);
        sub.setText("发现新版本 " + version + "\n当前版本 " + versionName()
                + (notes == null || notes.isEmpty() ? "" : "\n\n" + notes));
        sub.setTextColor(ON_VARIANT);
        sub.setTextSize(13);
        sub.setLineSpacing(dp(3), 1f);
        sub.setPadding(0, dp(8), 0, dp(4));
        box.addView(sub);

        addButton(box, "去下载", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)));
                } catch (Throwable ignored) {}
                dlg.dismiss();
            }
        });
        addButton(box, "本地下载", new View.OnClickListener() {
            @Override public void onClick(View v) {
                dlg.dismiss();
                downloadApk(version, url);
            }
        });

        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            int w = Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(400));
            dlg.getWindow().setLayout(w, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();
    }

    /** 用 GitHub 直连下载 APK，失败时走镜像，保存到 Download 目录。 */
    private android.net.Uri lastDownloadUri;

    private void downloadApk(final String version, final String pageUrl) {
        android.widget.Toast.makeText(this, "开始下载 " + version, android.widget.Toast.LENGTH_SHORT).show();
        new Thread(new Runnable() {
            @Override public void run() {
                String asset = pageUrl.replace("/tag/", "/download/") + "/LyricCard.apk";
                String[] urls = {asset, "https://ghfast.top/" + asset, "https://gh-proxy.com/" + asset};
                byte[] data = null;
                for (String u : urls) {
                    data = httpGet(u);
                    if (data != null && data.length > 100000) break;
                    data = null;
                }
                final boolean ok = data != null;
                final String name = "LyricCard-" + version + ".apk";
                if (ok) {
                    try {
                        if (Build.VERSION.SDK_INT >= 29) {
                            android.content.ContentValues cv = new android.content.ContentValues();
                            cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name);
                            cv.put(android.provider.MediaStore.Downloads.MIME_TYPE,
                                    "application/vnd.android.package-archive");
                            cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH,
                                    android.os.Environment.DIRECTORY_DOWNLOADS);
                            android.net.Uri uri = getContentResolver().insert(
                                    android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                            if (uri == null) throw new java.io.IOException("无法创建文件");
                            lastDownloadUri = uri;
                            java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                            os.write(data);
                            os.close();
                        } else {
                            java.io.File dir = android.os.Environment
                                    .getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS);
                            if (!dir.exists()) dir.mkdirs();
                            java.io.FileOutputStream fos =
                                    new java.io.FileOutputStream(new java.io.File(dir, name));
                            fos.write(data);
                            fos.close();
                        }
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                android.widget.Toast.makeText(MainActivity.this,
                                        "已下载到 Download/" + name, android.widget.Toast.LENGTH_SHORT).show();
                            }
                        });
                        // 下载完成直接拉起系统安装器
                        if (Build.VERSION.SDK_INT >= 29) {
                            try {
                                android.net.Uri apkUri = null;
                                // 重新查询刚才写入的 uri（在保存分支里已拿到，这里通过重新插入获取不可行，改用变量）
                                apkUri = lastDownloadUri;
                                if (apkUri != null) {
                                    final android.net.Uri u = apkUri;
                                    runOnUiThread(new Runnable() {
                                        @Override public void run() {
                                            try {
                                                Intent i = new Intent(Intent.ACTION_VIEW);
                                                i.setDataAndType(u,
                                                        "application/vnd.android.package-archive");
                                                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                                                startActivity(i);
                                            } catch (Throwable t) {
                                                android.widget.Toast.makeText(MainActivity.this,
                                                        "无法调起安装器，请到 Download 手动安装",
                                                        android.widget.Toast.LENGTH_LONG).show();
                                            }
                                        }
                                    });
                                }
                            } catch (Throwable ignored) {}
                        }
                    } catch (Throwable t) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                android.widget.Toast.makeText(MainActivity.this,
                                        "保存失败：" + t, android.widget.Toast.LENGTH_LONG).show();
                            }
                        });
                    }
                } else {
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            android.widget.Toast.makeText(MainActivity.this,
                                    "下载失败，请检查网络", android.widget.Toast.LENGTH_LONG).show();
                        }
                    });
                }
            }
        }, "apk-download").start();
    }

    private byte[] httpGet(String url) {
        try {
            java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
            c.setConnectTimeout(15000);
            c.setReadTimeout(60000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            if (c.getResponseCode() != 200) return null;
            java.io.InputStream is = c.getInputStream();
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            return bos.toByteArray();
        } catch (Throwable t) {
            return null;
        }
    }

    private static int fpsIndex(int fps) {
        return fps == 30 ? 1 : fps == 60 ? 2 : 0;
    }

    private void showAbout() {
        String msg = "版本 " + versionName() + "\n\n"
                + "开源仓库：\n" + UpdateChecker.repoUrl() + "\n\n"
                + "致谢（思路与样式参考）：\n"
                + "· ColorOS-Live-Lyrics-Bridge\n  https://github.com/Andrea-lyz/ColorOS-Live-Lyrics-Bridge\n"
                + "· lyricon\n  https://github.com/Kifranei/lyricon\n"
                + "· GKD\n  https://github.com/gkd-kit/gkd\n"
                + "· LyricProvider\n  https://github.com/tomakino/LyricProvider";
        new android.app.AlertDialog.Builder(this)
                .setTitle("来源")
                .setMessage(msg)
                .setPositiveButton("打开仓库", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        try {
                            startActivity(new Intent(Intent.ACTION_VIEW,
                                    android.net.Uri.parse(UpdateChecker.repoUrl())));
                        } catch (Throwable ignored) {}
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private TextView actionText(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextSize(14);
        tv.setTextColor(accent);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(12), 0, dp(12));
        return tv;
    }

    private void exportDiagnosticReport() {
        final java.util.List<String> lines = DiagnosticLog.snapshot();
        if (lines.isEmpty()) {
            android.widget.Toast.makeText(this, "暂无诊断记录",
                    android.widget.Toast.LENGTH_SHORT).show();
            return;
        }
        final String header = buildDiagHeader(lines.size());
        new Thread(new Runnable() {
            @Override public void run() {
                boolean ok = saveDiagnosticReport(header, lines);
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        android.widget.Toast.makeText(MainActivity.this,
                                ok ? "诊断报告已保存至Download/LyricCard/"
                                        : "诊断报告导出失败",
                                android.widget.Toast.LENGTH_LONG).show();
                    }
                });
            }
        }, "diag-export").start();
    }

    private String buildDiagHeader(int count) {
        StringBuilder sb = new StringBuilder();
        sb.append("应用：LyricCard\n");
        sb.append("versionName：").append(versionName()).append('\n');
        int code = 0;
        try { code = getPackageManager().getPackageInfo(getPackageName(), 0).versionCode; }
        catch (Throwable ignored) {}
        sb.append("versionCode：").append(code).append('\n');
        sb.append("生成时间：").append(new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",
                java.util.Locale.US).format(new java.util.Date())).append('\n');
        sb.append("品牌：").append(android.os.Build.BRAND).append('\n');
        sb.append("型号：").append(android.os.Build.MODEL).append('\n');
        sb.append("Android：").append(android.os.Build.VERSION.RELEASE).append('\n');
        sb.append("SDK：").append(android.os.Build.VERSION.SDK_INT).append('\n');
        sb.append("记录条数：").append(count).append('\n');
        sb.append("淘汰条数：").append(DiagnosticLog.droppedCount()).append('\n');
        sb.append("----------\n");
        return sb.toString();
    }

    private boolean saveDiagnosticReport(String header, java.util.List<String> lines) {
        StringBuilder sb = new StringBuilder(header);
        for (String line : lines) sb.append(line).append('\n');
        byte[] data;
        try { data = sb.toString().getBytes("UTF-8"); }
        catch (Throwable t) { return false; }
        String stamp = new java.text.SimpleDateFormat("yyyyMMdd-HHmmss",
                java.util.Locale.US).format(new java.util.Date());
        if (Build.VERSION.SDK_INT >= 29) {
            android.net.Uri uri = null;
            try {
                android.content.ContentValues cv = new android.content.ContentValues();
                String name = "LyricCard-Diag-" + stamp + ".txt";
                int suffix = 1;
                while (nameExists("LyricCard-Diag-" + stamp, suffix)) {
                    name = "LyricCard-Diag-" + stamp + "-" + suffix + ".txt";
                    suffix++;
                }
                cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "text/plain");
                cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_DOWNLOADS + "/LyricCard/");
                cv.put(android.provider.MediaStore.Downloads.IS_PENDING, 1);
                uri = getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) return false;
                java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(data);
                os.close();
                android.content.ContentValues done = new android.content.ContentValues();
                done.put(android.provider.MediaStore.Downloads.IS_PENDING, 0);
                getContentResolver().update(uri, done, null, null);
                return true;
            } catch (Throwable t) {
                if (uri != null) {
                    try { getContentResolver().delete(uri, null, null); } catch (Throwable ignored) {}
                }
                return false;
            }
        }
        try {
            java.io.File dir = new java.io.File(android.os.Environment
                    .getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS),
                    "LyricCard");
            if (!dir.exists()) dir.mkdirs();
            java.io.File f = new java.io.File(dir, "LyricCard-Diag-" + stamp + ".txt");
            int suffix = 1;
            while (f.exists()) {
                f = new java.io.File(dir, "LyricCard-Diag-" + stamp + "-" + suffix + ".txt");
                suffix++;
            }
            java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
            fos.write(data);
            fos.close();
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean nameExists(String base, int suffix) {
        try {
            android.net.Uri uri = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI;
            String[] proj = {android.provider.MediaStore.Downloads._ID};
            String sel = android.provider.MediaStore.Downloads.DISPLAY_NAME + "=?";
            String name = suffix <= 0 ? base + ".txt" : base + "-" + suffix + ".txt";
            android.database.Cursor c = getContentResolver().query(uri, proj, sel,
                    new String[]{name}, null);
            boolean exists = c != null && c.getCount() > 0;
            if (c != null) c.close();
            return exists;
        } catch (Throwable t) {
            return false;
        }
    }

    /** 让状态栏/导航栏颜色跟随页面底色，并按明暗自动切换图标颜色。 */
    private void applySystemBars() {
        try {
            android.view.Window w = getWindow();
            w.setStatusBarColor(surface);
            w.setNavigationBarColor(surface);
            double lum = 0.2126 * Color.red(surface) + 0.7152 * Color.green(surface) + 0.0722 * Color.blue(surface);
            boolean darkBg = lum < 128;
            if (Build.VERSION.SDK_INT >= 30) {
                android.view.WindowInsetsController c = w.getInsetsController();
                if (c != null) {
                    int mask = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(darkBg ? 0 : mask, mask);
                }
            } else {
                android.view.View decor = w.getDecorView();
                int flags = decor.getSystemUiVisibility();
                if (darkBg) flags &= ~android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                else flags |= android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                decor.setSystemUiVisibility(flags);
            }
        } catch (Throwable ignored) {}
    }

    private LinearLayout card(LinearLayout root) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(container);
        bg.setCornerRadius(dp(24));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(12);
        root.addView(card, lp);
        return card;
    }

    private void groupTitle(LinearLayout root, String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(accent);
        tv.setTextSize(13);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(6), dp(20), 0, dp(2));
        root.addView(tv);
    }

    /** 依据无障碍开关和磁贴开关更新顶部按钮文案。 */
    private void updateKeepAliveLabel() {
        if (keepAliveBtn == null) return;
        boolean a11y = isA11yEnabled();
        boolean tile = sp.getBoolean("keep_alive", true);
        if (a11y && tile) {
            keepAliveBtn.setText("无感保活（已开启）");
        } else {
            String missing = !a11y && !tile ? "无障碍、磁贴" : (!a11y ? "无障碍" : "磁贴");
            keepAliveBtn.setText("无感保活（未开启：缺" + missing + "）");
        }
    }

    /** 无障碍服务是否已在系统设置里启用。 */
    private boolean isA11yEnabled() {
        try {
            String enabled = Settings.Secure.getString(getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            return enabled != null && enabled.contains(getPackageName() + "/");
        } catch (Throwable t) {
            return false;
        }
    }

    /** 无感保活引导：无障碍 + 快捷磁贴两步，都不产生常驻通知。 */
    private void showKeepAliveDialog() {
        final android.app.Dialog dlg = new android.app.Dialog(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(22), dp(20), dp(22), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(container);
        bg.setCornerRadius(dp(24));
        box.setBackground(bg);

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText("无感保活");
        title.setTextColor(ON_SURFACE);
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        TextView closeX = new TextView(this);
        closeX.setText("\u00D7");
        closeX.setTextColor(ON_VARIANT);
        closeX.setTextSize(22);
        closeX.setPadding(dp(10), 0, dp(2), dp(2));
        closeX.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { dlg.dismiss(); }
        });
        titleRow.addView(closeX);
        box.addView(titleRow);

        final TextView rootState = new TextView(this);
        rootState.setTextColor(ON_VARIANT);
        rootState.setTextSize(12);
        rootState.setPadding(0, dp(6), 0, dp(6));
        rootState.setVisibility(View.GONE);
        box.addView(rootState);

        addButton(box, "未root用户开启无障碍", new View.OnClickListener() {
            @Override public void onClick(View v) {
                try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
                catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
                dlg.dismiss();
            }
        });
        addButton(box, "已root用户开启无障碍", new View.OnClickListener() {
            @Override public void onClick(View v) {
                rootState.setText("正在用 root 开启…");
                new Thread(new Runnable() {
                    @Override public void run() {
                        final boolean ok = A11yHelper.ensureEnabled();
                        runOnUiThread(new Runnable() {
                            @Override public void run() {
                                rootState.setText(ok ? "已通过 root 开启无障碍" : "root 开启失败（可能未授权 su）");
                                if (ok) {
                                    updateKeepAliveLabel();
                                    LyricService.start(MainActivity.this);
                                }
                                dlg.dismiss();
                            }
                        });
                    }
                }, "a11y-root").start();
            }
        });
        dlg.setContentView(box);
        if (dlg.getWindow() != null) {
            dlg.getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0));
            int w = Math.min(getResources().getDisplayMetrics().widthPixels - dp(48), dp(400));
            dlg.getWindow().setLayout(w, android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dlg.show();

        new Thread(new Runnable() {
            @Override public void run() {
                final boolean root = A11yHelper.isRooted();
                runOnUiThread(new Runnable() {
                    @Override public void run() {
                        if (root) {
                            rootState.setVisibility(View.VISIBLE);
                            rootState.setText("已检测到 Root，可直接用 Root 开启。");
                        } else {
                            rootState.setVisibility(View.GONE);
                        }
                    }
                });
            }
        }, "a11y-root-check").start();
    }

    private void addColorSwatch(LinearLayout root, String text, int color) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextColor(ON_VARIANT);
        label.setTextSize(12);
        label.setPadding(0, dp(10), 0, 0);
        root.addView(label);
        View sw = new View(this);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color | 0xFF000000);
        g.setCornerRadius(dp(12));
        sw.setBackground(g);
        root.addView(sw, new LinearLayout.LayoutParams(-1, dp(30)));
    }


    private Button addButton(LinearLayout root, String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(14);
        b.setTextColor(onPrimary());
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(accent);
        bg.setCornerRadius(dp(22));
        b.setBackground(bg);
        b.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(48));
        lp.topMargin = dp(10);
        root.addView(b, lp);
        b.setOnClickListener(l);
        return b;
    }

    private void applyRecents() {
        try {
            android.app.ActivityManager am = (android.app.ActivityManager) getSystemService(ACTIVITY_SERVICE);
            if (am == null) return;
            boolean hide = sp.getBoolean("hide_recents", true);
            for (android.app.ActivityManager.AppTask t : am.getAppTasks()) {
                t.setExcludeFromRecents(hide);
            }
        } catch (Throwable ignored) {}
    }

    private Switch addSwitch(LinearLayout root, String text, final String key, boolean def) {
        Switch sw = new Switch(this);
        sw.setText(text);
        sw.setTextColor(ON_SURFACE);
        sw.setTextSize(14);
        sw.setChecked(sp.getBoolean(key, def));
        tintSwitch(sw);
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                sp.edit().putBoolean(key, v).apply();
                if ("hide_recents".equals(key)) applyRecents();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        root.addView(sw, lp);
        return sw;
    }

    private void tintSwitch(Switch sw) {
        sw.setThumbTintList(ColorStateList.valueOf(accent));
        sw.setTrackTintList(ColorStateList.valueOf(
                (0x55 << 24) | (accent & 0xFFFFFF)));
    }

    private void addSwitch2(LinearLayout root, String main, String sub, final String key, boolean def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        TextView t1 = new TextView(this);
        t1.setText(main);
        t1.setTextColor(ON_SURFACE);
        t1.setTextSize(14);
        TextView t2 = new TextView(this);
        t2.setText(sub);
        t2.setTextColor(ON_VARIANT);
        t2.setTextSize(11);
        t2.setPadding(0, dp(2), 0, 0);
        col.addView(t1);
        col.addView(t2);
        row.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        final Switch sw = new Switch(this);
        sw.setChecked(sp.getBoolean(key, def));
        tintSwitch(sw);
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                sp.edit().putBoolean(key, v).apply();
            }
        });
        row.addView(sw);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        root.addView(row, lp);
    }

    private void addEdit(LinearLayout root, String label, final String key, String def) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(ON_VARIANT);
        tv.setTextSize(12);
        tv.setPadding(0, dp(10), 0, dp(4));
        root.addView(tv);
        android.widget.EditText et = new android.widget.EditText(this);
        et.setText(sp.getString(key, def));
        et.setTextColor(ON_SURFACE);
        et.setTextSize(14);
        et.setSingleLine(false);
        et.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        et.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        et.setMinLines(2);
        et.setMaxLines(4);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(surface);
        bg.setCornerRadius(dp(14));
        et.setBackground(bg);
        et.setPadding(dp(14), dp(8), dp(14), dp(8));
        et.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                sp.edit().putString(key, s.toString()).apply();
                try {
                    android.content.Intent ri = new android.content.Intent("com.dsh.lyriccard.REFRESH");
                    ri.setPackage("com.dsh.lyriccard");
                    sendBroadcast(ri);
                    LyricService.start(MainActivity.this);
                } catch (Throwable ignored) {}
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(4);
        root.addView(et, lp);
    }


    private void addCheckGroup(LinearLayout root, String title, String[] labels, int checked,
                               boolean allowNone, java.util.function.IntConsumer onPick) {
        TextView tv = new TextView(this);
        tv.setText(title);
        tv.setTextColor(ON_SURFACE);
        tv.setTextSize(13);
        tv.setPadding(0, dp(12), 0, dp(2));
        root.addView(tv);
        int cols = labels.length > 4 ? 2 : labels.length > 2 ? 2 : 1;
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout[] columns = new LinearLayout[cols];
        for (int c = 0; c < cols; c++) {
            columns[c] = new LinearLayout(this);
            columns[c].setOrientation(LinearLayout.VERTICAL);
            row.addView(columns[c], new LinearLayout.LayoutParams(0, -2, 1));
        }
        final android.widget.CheckBox[] boxes = new android.widget.CheckBox[labels.length];
        final boolean[] sync = {false};
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(labels[i]);
            cb.setTextColor(ON_SURFACE);
            cb.setTextSize(13);
            cb.setButtonTintList(ColorStateList.valueOf(accent));
            cb.setPadding(0, dp(3), 0, 0);
            cb.setChecked(i == checked);
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                    if (sync[0]) return;
                    if (v) {
                        sync[0] = true;
                        for (int j = 0; j < boxes.length; j++) {
                            if (j != idx && boxes[j] != null) boxes[j].setChecked(false);
                        }
                        sync[0] = false;
                        onPick.accept(idx);
                    } else if (allowNone) {
                        onPick.accept(-1);
                    } else {
                        sync[0] = true;
                        boxes[idx].setChecked(true);
                        sync[0] = false;
                    }
                }
            });
            boxes[i] = cb;
            columns[i % cols].addView(cb);
        }
        root.addView(row);
    }

    private void addItalicMode(LinearLayout root) {
        TextView tv = new TextView(this);
        android.text.SpannableString italicTitle = new android.text.SpannableString("斜体模式（部分设备可能不生效）");
        int noteIdx = italicTitle.toString().indexOf('（');
        if (noteIdx >= 0) {
            italicTitle.setSpan(new android.text.style.ForegroundColorSpan(ON_VARIANT),
                    noteIdx, italicTitle.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        tv.setText(italicTitle);
        tv.setTextColor(ON_SURFACE);
        tv.setTextSize(12);
        tv.setPadding(0, dp(10), 0, 0);
        root.addView(tv);

        // 位标志：1=歌名 2=歌手名 4=自定义标题 8=自定义内容；0 表示关闭
        int stored = sp.getInt("italic_flags", -1);
        if (stored < 0) {
            int oldMode = sp.getInt("italic_mode", 0);
            stored = oldMode == 0 ? 0 : oldMode == 1 ? 3 : oldMode == 2 ? 1 : 2;
            sp.edit().putInt("italic_flags", stored).apply();
        }
        final int[] flags = {stored};
        final String[] names = {"歌名", "歌手名", "当前播放歌词", "当前播放歌词翻译",
                "历史歌词", "即将播放歌词", "自定义标题", "自定义内容"};
        final int[] bits = {1, 2, 16, 32, 64, 128, 4, 8};
        final android.widget.CheckBox[] boxes = new android.widget.CheckBox[names.length];
        LinearLayout italicCols = new LinearLayout(this);
        italicCols.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout italicCol1 = new LinearLayout(this);
        italicCol1.setOrientation(LinearLayout.VERTICAL);
        LinearLayout italicCol2 = new LinearLayout(this);
        italicCol2.setOrientation(LinearLayout.VERTICAL);
        italicCols.addView(italicCol1, new LinearLayout.LayoutParams(0, -2, 1));
        italicCols.addView(italicCol2, new LinearLayout.LayoutParams(0, -2, 1));
        final boolean[] sync = {false};
        for (int i = 0; i < names.length; i++) {
            final int idx = i;
            android.widget.CheckBox cb = new android.widget.CheckBox(this);
            cb.setText(names[i]);
            cb.setTextColor(ON_SURFACE);
            cb.setTextSize(13);
            cb.setButtonTintList(ColorStateList.valueOf(accent));
            cb.setPadding(0, dp(4), 0, 0);
            cb.setChecked((flags[0] & bits[i]) != 0);
            cb.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
                @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean v) {
                    if (v) flags[0] |= bits[idx];
                    else flags[0] &= ~bits[idx];
                    sp.edit().putInt("italic_flags", flags[0]).apply();
                    LyricService.start(MainActivity.this);
                }
            });
            boxes[i] = cb;
            (i < 4 ? italicCol1 : italicCol2).addView(cb);
        }
        root.addView(italicCols);
    }

    private void sendItalic() {
        try {
            Intent i = new Intent("com.dsh.lyriccard.ITALIC");
            i.setPackage("com.android.launcher");
            i.putExtra("cur", sp.getBoolean("it_cur", false));
            i.putExtra("other", sp.getBoolean("it_other", false));
            i.putExtra("title", sp.getBoolean("it_title", false));
            i.putExtra("artist", sp.getBoolean("it_artist", false));
            sendBroadcast(i);
        } catch (Throwable ignored) {}
    }

    private void addFontSlider(LinearLayout root) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, 0);
        TextView tv = new TextView(this);
        tv.setText("字体大小");
        tv.setTextColor(ON_VARIANT);
        tv.setTextSize(12);
        row.addView(tv);
        TextView resetFont = new TextView(this);
        resetFont.setText("\u21BA");
        resetFont.setTextColor(ON_VARIANT);
        resetFont.setTextSize(16);
        resetFont.setPadding(dp(6), 0, dp(6), 0);
        row.addView(resetFont);
        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        final TextView value = new TextView(this);
        value.setText(sp.getInt("font_scale", 100) + "%");
        value.setTextColor(accent);
        value.setTextSize(12);
        row.addView(value);
        root.addView(row);
        final android.widget.SeekBar bar = new android.widget.SeekBar(this);
        if (Build.VERSION.SDK_INT >= 26) bar.setMin(70);
        bar.setMax(160);
        bar.setProgress(sp.getInt("font_scale", 100));
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setThumbTintList(ColorStateList.valueOf(accent));
        resetFont.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putInt("font_scale", 100).apply();
                bar.setProgress(100);
            }
        });
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int v, boolean fromUser) {
                sp.edit().putInt("font_scale", v).apply();
                value.setText(v + "%");
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) {}
        });
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    private void addSlider(LinearLayout root, String label, final String key, int max, int def) {
        addSlider(root, label, key, 0, max, def);
    }

    private void addSlider(LinearLayout root, String label, final String key, int min, int max, int def) {
        final String unit = key.startsWith("pad_") ? "dp" : "";
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setPadding(0, dp(10), 0, 0);
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(ON_VARIANT);
        tv.setTextSize(12);
        row.addView(tv);
        TextView reset = new TextView(this);
        reset.setText("\u21BA");
        reset.setTextColor(ON_VARIANT);
        reset.setTextSize(16);
        reset.setPadding(dp(6), 0, dp(6), 0);
        row.addView(reset);
        View spacer = new View(this);
        row.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1));
        final TextView value = new TextView(this);
        value.setText(sp.getInt(key, def) + unit);
        value.setTextColor(accent);
        value.setTextSize(12);
        row.addView(value);
        root.addView(row);
        final android.widget.SeekBar bar = new android.widget.SeekBar(this);
        if (Build.VERSION.SDK_INT >= 26) bar.setMin(min);
        bar.setMax(max);
        bar.setProgress(Math.max(min, sp.getInt(key, def)));
        bar.setProgressTintList(ColorStateList.valueOf(accent));
        bar.setThumbTintList(ColorStateList.valueOf(accent));
        reset.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                sp.edit().putInt(key, def).apply();
                bar.setProgress(def);
            }
        });
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(android.widget.SeekBar b, int v, boolean fromUser) {
                sp.edit().putInt(key, v).apply();
                value.setText(v + unit);
            }
            @Override public void onStartTrackingTouch(android.widget.SeekBar b) {}
            @Override public void onStopTrackingTouch(android.widget.SeekBar b) {}
        });
        sliders.put(key, bar);
        root.addView(bar, new LinearLayout.LayoutParams(-1, -2));
    }

    private void exportConfig() {
        try {
            JSONObject obj = new JSONObject();
            for (String key : sp.getAll().keySet()) {
                Object val = sp.getAll().get(key);
                if (val instanceof Boolean) obj.put(key, (Boolean) val);
                else if (val instanceof Integer) obj.put(key, (Integer) val);
                else if (val instanceof Long) obj.put(key, (Long) val);
                else if (val instanceof Float) obj.put(key, ((Float) val).doubleValue());
                else if (val instanceof String) obj.put(key, (String) val);
            }
            String json = obj.toString(2);
            String name = "LyricCard-config-"
                    + new java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US)
                    .format(new java.util.Date()) + ".json";
            if (Build.VERSION.SDK_INT >= 29) {
                android.content.ContentValues cv = new android.content.ContentValues();
                cv.put(android.provider.MediaStore.Downloads.DISPLAY_NAME, name);
                cv.put(android.provider.MediaStore.Downloads.MIME_TYPE, "application/json");
                cv.put(android.provider.MediaStore.Downloads.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_DOWNLOADS);
                android.net.Uri uri = getContentResolver().insert(
                        android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI, cv);
                if (uri == null) throw new java.io.IOException("无法创建文件");
                java.io.OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                os.close();
                android.widget.Toast.makeText(this, "已导出到 Download/" + name,
                        android.widget.Toast.LENGTH_LONG).show();
            } else {
                java.io.File dir = new java.io.File(
                        android.os.Environment.getExternalStoragePublicDirectory(
                                android.os.Environment.DIRECTORY_DOWNLOADS), "DSH-Go");
                if (!dir.exists()) dir.mkdirs();
                java.io.File f = new java.io.File(dir, name);
                java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
                fos.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                fos.close();
                android.widget.Toast.makeText(this, "已导出到 " + f.getAbsolutePath(),
                        android.widget.Toast.LENGTH_LONG).show();
            }
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "导出失败：" + t, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void importConfig() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            startActivityForResult(i, 4242);
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "无法打开文件选择器", android.widget.Toast.LENGTH_SHORT).show();
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 4242 || resultCode != RESULT_OK || data == null) return;
        try {
            android.net.Uri uri = data.getData();
            if (uri == null) return;
            java.io.InputStream is = getContentResolver().openInputStream(uri);
            java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            is.close();
            JSONObject obj = new JSONObject(new String(bos.toByteArray(),
                    java.nio.charset.StandardCharsets.UTF_8));
            android.content.SharedPreferences.Editor ed = sp.edit();
            java.util.Iterator<String> it = obj.keys();
            int count = 0;
            while (it.hasNext()) {
                String key = it.next();
                Object val = obj.get(key);
                if (val instanceof Boolean) ed.putBoolean(key, (Boolean) val);
                else if (val instanceof Integer) ed.putInt(key, (Integer) val);
                else if (val instanceof Long) ed.putLong(key, (Long) val);
                else if (val instanceof Double) ed.putInt(key, ((Double) val).intValue());
                else if (val instanceof String) ed.putString(key, (String) val);
                count++;
            }
            ed.apply();
            android.widget.Toast.makeText(this, "已导入 " + count + " 项，重启页面后生效",
                    android.widget.Toast.LENGTH_LONG).show();
            LyricService.start(this);
            recreate();
        } catch (Throwable t) {
            android.widget.Toast.makeText(this, "导入失败：" + t, android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void restartLauncher() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "am force-stop com.android.launcher"});
            int code = p.waitFor();
            if (code != 0) throw new RuntimeException("su denied: " + code);
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(home);
            android.widget.Toast.makeText(this, "已重启桌面", android.widget.Toast.LENGTH_SHORT).show();
        } catch (Throwable t) {
            try {
                Intent info = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:com.android.launcher"));
                startActivity(info);
            } catch (Throwable ignored) {}
            android.widget.Toast.makeText(this, "无 root 权限，请在应用信息页强行停止",
                    android.widget.Toast.LENGTH_LONG).show();
        }
    }

    private void requestPin() {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(this);
            if (Build.VERSION.SDK_INT >= 26 && mgr.isRequestPinAppWidgetSupported()) {
                mgr.requestPinAppWidget(new ComponentName(this, LyricWidgetProvider.class), null, null);
                return;
            }
        } catch (Exception ignored) {}
        android.widget.Toast.makeText(this, "请长按桌面 → 小组件 → LyricCard",
                android.widget.Toast.LENGTH_LONG).show();
    }

    private int readSystemAccent() {
        int[] ids = {
                android.R.color.system_accent1_200,
                android.R.color.system_accent1_400,
                android.R.color.system_accent1_100,
                android.R.color.system_accent1_500
        };
        for (int id : ids) {
            try {
                int c = getColor(id);
                if ((c >>> 24) != 0) return c;
            } catch (Throwable ignored) {}
        }
        return 0xFFFFD68A;
    }

    private boolean hasNotificationAccess() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName() + "/" + MediaListener.class.getName());
    }

    private void updateStatus() {
        boolean ok = hasNotificationAccess();
        status.setText(ok ? "已授权，正在监听媒体会话" : "未授权：请点“授予通知使用权”");
        status.setTextColor(ok ? accent : 0xFFFFC46B);
    }
}
