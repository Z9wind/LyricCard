package com.dsh.lyriccard;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.RemoteViews;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class LyricService extends Service {
    private static final String CHANNEL = "lyriccard_fg";
    private static final int NOTIFY_ID = 0x4c47;
    private static final boolean DEBUG_PERF = false;
    private String lastNotifyTitle = null;
    private String lastNotifyText = null;
    private long lastOverflowLogAt = -60000L;

    private static final long TICK_MS = 250;
    private static final long WIDGET_MS = 200;

    private static final int[] WIDGET_LAYOUTS = {
            R.layout.widget_lyric_c0, R.layout.widget_lyric_c1, R.layout.widget_lyric_c2, R.layout.widget_lyric_c3, R.layout.widget_lyric_c4, R.layout.widget_lyric_c5, R.layout.widget_lyric_c6, R.layout.widget_lyric_c7, R.layout.widget_lyric_c8, R.layout.widget_lyric_c9, R.layout.widget_lyric_c10, R.layout.widget_lyric_c11, R.layout.widget_lyric_c12, R.layout.widget_lyric_c13, R.layout.widget_lyric_c14, R.layout.widget_lyric_c15, R.layout.widget_lyric_c16, R.layout.widget_lyric_c17, R.layout.widget_lyric_c18, R.layout.widget_lyric_c19, R.layout.widget_lyric_c20, R.layout.widget_lyric_c21, R.layout.widget_lyric_c22, R.layout.widget_lyric_c23, R.layout.widget_lyric_c24, R.layout.widget_lyric_c25, R.layout.widget_lyric_c26, R.layout.widget_lyric_c27, R.layout.widget_lyric_c28, R.layout.widget_lyric_c29, R.layout.widget_lyric_c30, R.layout.widget_lyric_c31, R.layout.widget_lyric_c32, R.layout.widget_lyric_c33, R.layout.widget_lyric_c34, R.layout.widget_lyric_c35, R.layout.widget_lyric_c36, R.layout.widget_lyric_c37, R.layout.widget_lyric_c38, R.layout.widget_lyric_c39, R.layout.widget_lyric_c40, R.layout.widget_lyric_c41, R.layout.widget_lyric_c42, R.layout.widget_lyric_c43, R.layout.widget_lyric_c44, R.layout.widget_lyric_c45, R.layout.widget_lyric_c46, R.layout.widget_lyric_c47, R.layout.widget_lyric_c48, R.layout.widget_lyric_c49, R.layout.widget_lyric_c50, R.layout.widget_lyric_c51, R.layout.widget_lyric_c52, R.layout.widget_lyric_c53, R.layout.widget_lyric_c54, R.layout.widget_lyric_c55, R.layout.widget_lyric_c56, R.layout.widget_lyric_c57, R.layout.widget_lyric_c58, R.layout.widget_lyric_c59, R.layout.widget_lyric_c60, R.layout.widget_lyric_c61, R.layout.widget_lyric_c62, R.layout.widget_lyric_c63, R.layout.widget_lyric_c64, R.layout.widget_lyric_c65, R.layout.widget_lyric_c66, R.layout.widget_lyric_c67, R.layout.widget_lyric_c68, R.layout.widget_lyric_c69, R.layout.widget_lyric_c70, R.layout.widget_lyric_c71, R.layout.widget_lyric_c72, R.layout.widget_lyric_c73, R.layout.widget_lyric_c74, R.layout.widget_lyric_c75, R.layout.widget_lyric_c76, R.layout.widget_lyric_c77, R.layout.widget_lyric_c78, R.layout.widget_lyric_c79, R.layout.widget_lyric_c80, R.layout.widget_lyric_c81, R.layout.widget_lyric_c82, R.layout.widget_lyric_c83, R.layout.widget_lyric_c84, R.layout.widget_lyric_c85, R.layout.widget_lyric_c86, R.layout.widget_lyric_c87, R.layout.widget_lyric_c88, R.layout.widget_lyric_c89, R.layout.widget_lyric_c90, R.layout.widget_lyric_c91, R.layout.widget_lyric_c92, R.layout.widget_lyric_c93, R.layout.widget_lyric_c94, R.layout.widget_lyric_c95, R.layout.widget_lyric_c96, R.layout.widget_lyric_c97, R.layout.widget_lyric_c98, R.layout.widget_lyric_c99, R.layout.widget_lyric_c100, R.layout.widget_lyric_c101, R.layout.widget_lyric_c102, R.layout.widget_lyric_c103, R.layout.widget_lyric_c104, R.layout.widget_lyric_c105, R.layout.widget_lyric_c106, R.layout.widget_lyric_c107, R.layout.widget_lyric_c108, R.layout.widget_lyric_c109, R.layout.widget_lyric_c110, R.layout.widget_lyric_c111, R.layout.widget_lyric_c112, R.layout.widget_lyric_c113, R.layout.widget_lyric_c114, R.layout.widget_lyric_c115, R.layout.widget_lyric_c116, R.layout.widget_lyric_c117, R.layout.widget_lyric_c118, R.layout.widget_lyric_c119, R.layout.widget_lyric_c120, R.layout.widget_lyric_c121, R.layout.widget_lyric_c122, R.layout.widget_lyric_c123, R.layout.widget_lyric_c124, R.layout.widget_lyric_c125, R.layout.widget_lyric_c126, R.layout.widget_lyric_c127
    };

    private static volatile int sizeW = 0, sizeH = 0;
    private volatile boolean isForeground = false;
    private String lastCur = "";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<MediaSession.Token, MediaController> controllers = new HashMap<>();
    private final ExecutorService io = Executors.newCachedThreadPool();
    private MediaSessionManager msm;
    private MediaSessionManager.OnActiveSessionsChangedListener sessionsListener;
    private MediaController active;

    private String title = "";
    private String artist = "";
    private Lyric lyric;
    private String lyricKey = "";
    /** 某些 Provider 不写 lyricInfo，而是把当前歌词行写进标题，这里缓存该行。 */
    private String providerLine = null;
    /** 当前 lyric 是否只是 providerLine 的单行占位（在线歌词到位后会替换）。 */
    private boolean lyricIsProviderLine = false;
    private final java.util.concurrent.ThreadPoolExecutor lyricIo =
            new java.util.concurrent.ThreadPoolExecutor(2, 2, 30L,
                    java.util.concurrent.TimeUnit.SECONDS,
                    new java.util.concurrent.ArrayBlockingQueue<Runnable>(1));
    private long fetchGeneration = 0L;
    private String fetchingKey = null;
    private java.util.concurrent.Future<?> fetchFuture;
    private LyricsFetcher.FetchToken fetchToken;
    private boolean lyricServiceDestroyed = false;

    private void cancelOnlineFetch() {
        fetchGeneration++;
        LyricsFetcher.FetchToken oldToken = fetchToken;
        if (oldToken != null) oldToken.cancel();
        if (fetchFuture != null) fetchFuture.cancel(true);
        lyricIo.purge();
        fetchToken = null;
        fetchFuture = null;
        fetchingKey = null;
    }

    private long lastPos = 0;
    private long lastWidgetAt = 0;
    private int lastIndex = -2;
    private int lastHueIndex = -1;
    private boolean showingA = true;
    private boolean flipInit = false;
    private int glowColor = 0xFFFFD68A;
    private int lastArtGen = Integer.MIN_VALUE;
    private int systemAccentColor = 0;
    private int lastPadKey = -1;
    private int lastCap = -1;

    private boolean running = false;
    /** 磁贴开启时的 root 保活：后台把本进程 oom_score_adj 调低，不占用通知栏。 */
    private volatile boolean rootKeepAlive = false;
    private volatile boolean keepAliveThreadStarted = false;
    private volatile boolean launcherVisible = true;
    private long lastVisibleCheck = 0;
    private String lastNotify = "";

    public static void start(Context c) {
        Intent i = new Intent(c, LyricService.class);
        try {
            c.startService(i);
        } catch (Exception e) {
            try { c.startService(i); } catch (Exception ignored) {}
        }
    }

    private final android.content.BroadcastReceiver refreshReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            lastPushKey = "";
            forceRefresh = true;
            main.removeCallbacks(tick);
            main.post(tick);
        }
    };

    private final android.content.BroadcastReceiver visibilityReceiver = new android.content.BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            launcherVisible = i.getBooleanExtra("visible", true);
            if (launcherVisible) {
                main.removeCallbacks(tick);
                main.post(tick);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        try {
            android.content.IntentFilter f = new android.content.IntentFilter("com.dsh.lyriccard.LAUNCHER");
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(visibilityReceiver, f, Context.RECEIVER_EXPORTED);
            else registerReceiver(visibilityReceiver, f);
        } catch (Throwable ignored) {}
        createChannel();
        lyricIo.allowCoreThreadTimeOut(true);
        registerSizeReceiver();
        // 设置变化（斜体、字号、对齐、配色等）需要让小组件重建。
        try {
            getSharedPreferences("settings", MODE_PRIVATE)
                    .registerOnSharedPreferenceChangeListener(new android.content.SharedPreferences.OnSharedPreferenceChangeListener() {
                        @Override public void onSharedPreferenceChanged(android.content.SharedPreferences sp, String key) {
                            lastPushKey = "";
                            lastCap = -1;
                            // 对齐方式要立刻跟着动，不能等下一个 250ms tick
                            if ("cover_color".equals(key)) {
                                requestAudioRefresh();
                            }
                            if (key != null && key.startsWith("audio_line_")) {
                                requestAudioRefresh();
                            }
                            if ("align".equals(key)) {
                                main.post(new Runnable() {
                                    @Override public void run() {
                                        try {
                                            lastPushKey = "";
                                            pushWidget(lastPos);
                                        } catch (Throwable ignored) {}
                                    }
                                });
                            }
                        }
                    });
        } catch (Throwable ignored) {}
        startLauncherWatcher();
        // 音频线动画放到独立后台线程，避免每 40ms 画图拖住主线程
        audioThread = new android.os.HandlerThread("lyric-audio-line");
        audioThread.start();
        audioHandler = new android.os.Handler(audioThread.getLooper());
        reconcileAudioLoop();
        try {
            android.content.IntentFilter rf = new android.content.IntentFilter("com.dsh.lyriccard.REFRESH");
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(refreshReceiver, rf, Context.RECEIVER_EXPORTED);
            else registerReceiver(refreshReceiver, rf);
        } catch (Throwable ignored) {}
        try { LyriconBridge.get(this).register(); } catch (Throwable ignored) {}
        running = true;
        try {
            if (getSharedPreferences("settings", MODE_PRIVATE).getBoolean("keep_alive", true)) {
                startRootKeepAlive();
            }
        } catch (Throwable ignored) {}
        main.post(tick);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // 快捷磁贴开启：root 下把进程调成前台优先级保活，不显示通知。
        if (intent != null && intent.getBooleanExtra("keep_alive", false)) {
            startRootKeepAlive();
        }
        if (intent != null && "com.dsh.lyriccard.TOGGLE".equals(intent.getAction())) {
            boolean en = !enabled();
            getSharedPreferences("settings", MODE_PRIVATE).edit().putBoolean("enabled", en).apply();
            lastNotify = "";
            notifyStatus(en ? "LyricCard" : "已暂停", en ? "歌词已开启" : "歌词已暂停");
        }
        ensureMediaListener();
        running = true;
        forceRefresh = true;
        main.removeCallbacks(tick);
        main.post(tick);
        return START_STICKY;
    }

    /** 用 root 周期性地把本进程 oom_score_adj 压到 -500（前台服务级别），避免被 FastClear 清掉。 */
    private void startRootKeepAlive() {
        rootKeepAlive = true;
        if (keepAliveThreadStarted) return;
        keepAliveThreadStarted = true;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                while (running && rootKeepAlive) {
                    try {
                        int pid = android.os.Process.myPid();
                        Process p = Runtime.getRuntime().exec(new String[]{"su", "-c",
                                "echo -500 > /proc/" + pid + "/oom_score_adj"});
                        p.waitFor();
                    } catch (Throwable ignored) {}
                    try { Thread.sleep(60000); } catch (InterruptedException e) { return; }
                }
                keepAliveThreadStarted = false;
            }
        }, "root-keepalive");
        t.setDaemon(true);
        t.start();
    }

    @Override
    public void onDestroy() {
        running = false;
        audioLoopDestroyed = true;
        try {
            android.os.Handler h = audioHandler;
            if (h != null) {
                h.removeCallbacks(audioTick);
                h.removeCallbacks(reconcileAudioTask);
                h.removeCallbacks(audioConfigRefresh);
                h.post(new Runnable() {
                    @Override public void run() {
                        AudioLineRenderer.clearThreadCache();
                    }
                });
            }
        } catch (Throwable ignored) {}
        try { if (isForeground) stopForeground(true); } catch (Throwable ignored) {}
        isForeground = false;
        try { LyriconBridge.get(this).unregister(); } catch (Throwable ignored) {}
        try { unregisterReceiver(visibilityReceiver); } catch (Throwable ignored) {}
        lyricServiceDestroyed = true;
        cancelOnlineFetch();
        lyricIo.shutdownNow();
        main.removeCallbacksAndMessages(null);
        io.shutdownNow();
        if (msm != null && sessionsListener != null) {
            try { msm.removeOnActiveSessionsChangedListener(sessionsListener); } catch (Exception ignored) {}
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) { return null; }

    private void createChannel() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "歌词卡片", NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
    }

    private Notification buildNotification(String t, String s) {
        int pi = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), pi);
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(this, CHANNEL);
        else b = new Notification.Builder(this);
        b.setSmallIcon(R.drawable.ic_stat_lyric)
                .setContentTitle(t)
                .setContentText(s)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setContentIntent(open);
        return b.build();
    }

    private boolean enabled() {
        return getSharedPreferences("settings", MODE_PRIVATE).getBoolean("enabled", true);
    }

    private void notifyStatus(String t, String s) {
        // 通知已移除
    }

    private boolean hasNotificationAccess() {
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return flat != null && flat.contains(getPackageName() + "/" + MediaListener.class.getName());
    }

    private void ensureMediaListener() {
        if (msm != null) return;
        if (!hasNotificationAccess()) {
            notifyStatus("需要通知使用权", "打开 LyricCard 完成授权");
            return;
        }
        msm = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        if (msm == null) return;
        final ComponentName cn = new ComponentName(this, MediaListener.class);
        sessionsListener = new MediaSessionManager.OnActiveSessionsChangedListener() {
            @Override public void onActiveSessionsChanged(List<MediaController> list) { syncSessions(list); }
        };
        try {
            msm.addOnActiveSessionsChangedListener(sessionsListener, cn, main);
            syncSessions(msm.getActiveSessions(cn));
        } catch (SecurityException e) {
            notifyStatus("通知使用权未生效", "请在系统设置中重新授权");
        } catch (Exception ignored) {}
    }

    /** 视频类应用的播放不计入歌词（B 站及其第三方客户端、主流视频平台、本机播放器）。 */
    private static final String[] IGNORED_PKGS = {
            "tv.danmaku.bili",
            "com.example.piliplus",
            "com.google.android.youtube",
            "com.tencent.qqlive",
            "com.qiyi.video",
            "com.youku.phone",
            "com.hunantv.imgo.activity",
            "com.coloros.video",
            "video.player.videoplayer"
    };

    private static boolean isIgnoredSession(MediaController c) {
        try {
            String pkg = c.getPackageName();
            for (String p : IGNORED_PKGS) if (p.equals(pkg)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private void syncSessions(List<MediaController> list) {
        controllers.clear();
        if (list != null) {
            for (MediaController c : list) {
                if (isIgnoredSession(c)) continue;
                controllers.put(c.getSessionToken(), c);
            }
        }
        if (active != null && !controllers.containsValue(active)) active = null;
        if (active == null) updateActive();
    }

    private void updateActive() {
        MediaController playing = null;
        long playingAt = -1;
        MediaController any = null;
        for (MediaController c : controllers.values()) {
            if (any == null) any = c;
            PlaybackState ps = c.getPlaybackState();
            if (ps != null && ps.getState() == PlaybackState.STATE_PLAYING) {
                // 多个播放器同时处于 PLAYING 时，选最近开始播放的那个
                long at = ps.getLastPositionUpdateTime();
                if (playing == null || at > playingAt) {
                    playing = c;
                    playingAt = at;
                }
            }
        }
        if (playing != null) active = playing;
        else if (active == null || !controllers.containsValue(active)) active = any;
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;

            // 离开桌面就暂停读取和刷新，回桌面由可见性广播立即恢复，省电。

            android.content.SharedPreferences ps = getSharedPreferences("settings", MODE_PRIVATE);
            boolean pauseRoot = ps.getBoolean("pause_root", false);
            boolean pauseUsage = ps.getBoolean("pause_usage", false);
            boolean visible = true;
            if (pauseRoot) {
                // LSP 事件在 15 秒内有效就用它（即时）；否则用后台 root 检测结果，
                // 避免 LSP 模块更新/桌面未重启后事件失联导致永久暂停。
                long nowV = SystemClock.elapsedRealtime();
                if (VisibilityService.lastEventAt > 0 && nowV - VisibilityService.lastEventAt < 15000) {
                    visible = VisibilityService.lspVisible;
                } else {
                    visible = launcherFg;
                }
            } else if (pauseUsage) {
                visible = launcherFg;
            }
            if (!visible && !forceRefresh) {
                main.postDelayed(this, 250);
                return;
            }
            forceRefresh = false;
            long now = SystemClock.elapsedRealtime();
            long gap = lastTickAt == 0 ? 0 : now - lastTickAt;
            lastTickAt = now;
            if (gap > 1500) dbg("tickGap " + gap);
            try { refresh(); } catch (Exception ignored) {}
            main.postDelayed(this, TICK_MS);
        }
    };

    /** 日志已关闭，避免占用存储和内存。 */
    private void dbg(String msg) {
        if (DEBUG_PERF) android.util.Log.i("LyricDebug", msg);
    }

    private void registerSizeReceiver() {
        try {
            android.content.BroadcastReceiver r = new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context c, Intent i) {
                    sizeW = i.getIntExtra("w", 0);
                    sizeH = i.getIntExtra("h", 0);
                    contentRootWidthPx = i.getIntExtra("cw", 0);
                    contentRootHeightPx = i.getIntExtra("ch", 0);
                    // 卡片尺寸变了要按新宽度重排音频线条数，避免整体被拉伸
                    if (audioHandler != null) {
                        requestAudioRefresh();
                    }
                    android.util.Log.i("LyricCardSize", "recv=" + sizeW + "x" + sizeH);
                }
            };
            android.content.IntentFilter f = new android.content.IntentFilter("com.dsh.lyriccard.SIZE");
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, f, Context.RECEIVER_EXPORTED);
            else registerReceiver(r, f);
        } catch (Throwable ignored) {}
    }

    /** 省电开关开启时，后台线程判断桌面是否在前台：有 root 用 root，否则用使用记录。 */
    private void startLauncherWatcher() {
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                while (running) {
                    try {
                        android.content.SharedPreferences ps = getSharedPreferences("settings", MODE_PRIVATE);
                        // root 下每 60 秒检查一次无障碍是否被系统关掉，静默补回
                        if (ps.getBoolean("auto_a11y_root", true)) {
                            long nowA = SystemClock.elapsedRealtime();
                            if (nowA - lastA11yCheck > 60000) {
                                lastA11yCheck = nowA;
                                if (rootState == -1) rootState = checkRoot();
                                if (rootState == 1) A11yHelper.ensureEnabled();
                            }
                        }
                        boolean useRoot = ps.getBoolean("pause_root", false);
                        boolean useUsage = ps.getBoolean("pause_usage", false);
                        if (useRoot) {
                            // LSP 事件新鲜（15 秒内）时优先；失联时用 su / 使用记录兜底，
                            // 否则模块更新后桌面没重启会一直沿用旧的“不可见”。
                            long nowV2 = SystemClock.elapsedRealtime();
                            boolean lspFresh = VisibilityService.lastEventAt > 0
                                    && nowV2 - VisibilityService.lastEventAt < 15000;
                            if (lspFresh) {
                                launcherFg = VisibilityService.lspVisible;
                            } else {
                                long nowMs = SystemClock.elapsedRealtime();
                                if (rootState == -1 || (rootState == 0 && nowMs - lastRootCheck > 30000)) {
                                    lastRootCheck = nowMs;
                                    rootState = checkRoot();
                                }
                                launcherFg = rootState == 1 ? isLauncherTopByRoot() : isLauncherForeground();
                            }
                        } else if (useUsage) {
                            launcherFg = isLauncherForeground();
                        } else {
                            launcherFg = true;
                        }
                    } catch (Throwable ignored) {}
                    try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
                }
            }
        }, "launcher-watch");
        t.setDaemon(true);
        t.start();
    }

    private int checkRoot() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            r.close();
            p.waitFor();
            if (line != null && line.contains("uid=0")) return 1;
        } catch (Throwable ignored) {}
        return 0;
    }

    private boolean isLauncherTopByRoot() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c",
                    "dumpsys activity activities | grep -m1 ResumedActivity"});
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            r.close();
            p.waitFor();
            return line != null && line.contains("com.android.launcher");
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean isLauncherForeground() {
        try {
            android.app.usage.UsageStatsManager usm = (android.app.usage.UsageStatsManager)
                    getSystemService(USAGE_STATS_SERVICE);
            if (usm == null) return true;
            long now = System.currentTimeMillis();
            android.app.usage.UsageEvents ev = usm.queryEvents(now - 15000, now);
            if (ev == null) return true;
            android.app.usage.UsageEvents.Event e = new android.app.usage.UsageEvents.Event();
            String last = null;
            while (ev.hasNextEvent()) {
                ev.getNextEvent(e);
                if (e.getEventType() == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED) {
                    last = e.getPackageName();
                }
            }
            // 最近 15 秒内没有前台事件时不要贸然暂停。
            if (last == null) return true;
            return "com.android.launcher".equals(last);
        } catch (Throwable t) {
            return true;
        }
    }

    private boolean monetEnabled() {
        return getSharedPreferences("settings", MODE_PRIVATE).getBoolean("monet", false);
    }

    private int monetColor() {
        return getSharedPreferences("settings", MODE_PRIVATE).getInt("monet_color", 0xFFFFD68A);
    }

    private int systemAccent() {
        if (systemAccentColor == 0) {
            try {
                // 200 是 Monet 的浅色调，饱和度太低会被当成灰白；用 500 更有颜色。
                systemAccentColor = getColor(android.R.color.system_accent1_500);
                if (systemAccentColor == 0) systemAccentColor = getColor(android.R.color.system_accent1_200);
            } catch (Throwable ignored) {}
            if (systemAccentColor == 0) systemAccentColor = 0xFFFFD68A;
        }
        return systemAccentColor;
    }

    private long lastTickAt = 0;
    private long lastDbgAt = 0;
    private long lastFetchTry = 0;

    private volatile boolean reading = false;
    private volatile boolean forceRefresh = false;
    private volatile boolean launcherFg = true;
    private volatile int rootState = -1; // -1 未检测, 0 无, 1 有
    private long lastRootCheck = 0;
    private String lastBgKey = "";
    private int lastItalicMode = -1;
    private boolean lastNeutral = false;
    private int lastLayoutId = 0;
    private static int contentRootWidthPx = 0;
    private static int contentRootHeightPx = 0;
    private int audioConfigVersion = 0;

    private final Runnable audioConfigRefresh = new Runnable() {
        @Override public void run() {
            try { updateAudioLine(true); } catch (Throwable ignored) {}
        }
    };

    private void requestAudioRefresh() {
        audioConfigVersion++;
        android.os.Handler h = audioHandler;
        if (h == null) return;
        h.removeCallbacks(audioConfigRefresh);
        h.postDelayed(audioConfigRefresh, 60L);
        lastPushKey = "";
        lastCap = -1;
    }
    private long lastAudioStaticAt = 0;
    private volatile int lastPlayState = android.media.session.PlaybackState.STATE_NONE;
    private float[] audioAmps;
    private float[] audioTargets;
    private android.graphics.Bitmap bgBitmap;
    private String lastBgSetKey = "";
    private long lastA11yCheck = 0;
    private volatile long readingAt = 0;

    private static final class Snapshot {
        String t = "", a = "";
        long pos = 0;
        int st = PlaybackState.STATE_NONE;
        String lyricInfo = null;
        String providerLine = null;
        android.graphics.Bitmap art = null;
        long durationMs = 0L;
        String playbackPkg = "";
    }

    /** MediaController 的 Binder 调用在播放器卡顿时会阻塞，绝不能放主线程。 */
    private void readState(Snapshot s) {
        updateActive();
        MediaController act = active;
        if (act != null) {
            MediaMetadata md = act.getMetadata();
            PlaybackState ps = act.getPlaybackState();
            if (md != null) {
                String rawTitle = nz(md.getString(MediaMetadata.METADATA_KEY_TITLE));
                String rawArtist = nz(md.getString(MediaMetadata.METADATA_KEY_ARTIST));
                if (rawArtist.isEmpty()) rawArtist = nz(md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST));
                String dispTitle = nz(md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE));
                s.lyricInfo = md.getString("lyricInfo");
                s.t = rawTitle;
                s.a = rawArtist;
                if (s.lyricInfo == null || s.lyricInfo.isEmpty()) {
                    if (!dispTitle.isEmpty() && !dispTitle.equals(rawTitle)) {
                        s.t = dispTitle;
                        s.providerLine = rawTitle;
                    } else {
                        int sep = rawArtist.lastIndexOf(" - ");
                        if (sep > 0) {
                            String songName = rawArtist.substring(0, sep).trim();
                            String singer = rawArtist.substring(sep + 3).trim();
                            if (!songName.isEmpty() && !singer.isEmpty() && !songName.equals(rawTitle)) {
                                s.t = songName;
                                s.a = singer;
                                s.providerLine = rawTitle;
                            }
                        }
                    }
                }
                s.durationMs = Math.max(0L, md.getLong(MediaMetadata.METADATA_KEY_DURATION));
                s.art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
                if (s.art == null) s.art = md.getBitmap(MediaMetadata.METADATA_KEY_ART);
            }
            try { s.playbackPkg = act.getPackageName(); } catch (Throwable ignored) {}
            if (ps != null) {
                s.st = ps.getState();
                s.pos = ps.getPosition();
                float speed = ps.getPlaybackSpeed() > 0 ? ps.getPlaybackSpeed() : 1f;
                if (s.st == PlaybackState.STATE_PLAYING) {
                    s.pos += (long) ((SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime()) * speed);
                }
            }
        }
    }

    private void refresh() {
        if (!enabled()) return;
        if (reading) {
            // 后台 Binder 卡住时不能让刷新永久停摆，超过 3 秒强制复位。
            if (SystemClock.elapsedRealtime() - readingAt < 3000) return;
            reading = false;
        }
        reading = true;
        readingAt = SystemClock.elapsedRealtime();
        ensureMediaListener();
        io.execute(new Runnable() {
            @Override public void run() {
                final Snapshot snap = new Snapshot();
                try { readState(snap); } catch (Throwable ignored) {}
                main.post(new Runnable() {
                    @Override public void run() {
                        reading = false;
                        try { applySnapshot(snap); } catch (Throwable ignored) {}
                    }
                });
            }
        });
    }

    private void applySnapshot(Snapshot snap) {
        String t = snap.t, a = snap.a;
        long pos = snap.pos;
        int st = snap.st;
        lastPlayState = st;
        String lyricInfo = snap.lyricInfo;
        providerLine = snap.providerLine;
        android.graphics.Bitmap art = snap.art;
        LyriconBridge bridge = LyriconBridge.get(this);
        Lyric bridgeLyric = bridge.getLyric();
        // 播放器已经停止/退出（没有活动会话）时，不再使用桥里残留的旧歌词，
        // 否则会一直停在上一次的最后一句，而不是显示默认文本。
        if (active == null || st == PlaybackState.STATE_NONE || st == PlaybackState.STATE_STOPPED) {
            bridgeLyric = null;
            t = "";
            a = "";
            lyricInfo = null;
            providerLine = null;
        }
        if (bridgeLyric != null && !bridgeLyric.isEmpty()) {
            String bt = bridge.getTitle();
            if (bt != null && !bt.isEmpty()) {
                t = bt;
                a = bridge.getArtist();
            }
        }
        title = t;
        artist = a;

        int colorMode = getSharedPreferences("settings", MODE_PRIVATE).getInt("color_mode", 1);
        if (t.isEmpty() || colorMode == 0) {
            glowColor = systemAccent();
        } else if (art != null) {
            int gen = art.getGenerationId();
            if (gen != lastArtGen) {
                lastArtGen = gen;
                int color = Lyric.dominantColor(art);
                if (color != 0) {
                    glowColor = color;
                    getSharedPreferences("settings", MODE_PRIVATE).edit()
                            .putInt("cover_color", color).apply();
                    try {
                        Intent ci = new Intent("com.dsh.lyriccard.COLOR");
                        ci.setPackage("com.android.launcher");
                        ci.putExtra("color", color);
                        sendBroadcast(ci);
                    } catch (Throwable ignored) {}
                }
            }
        }

        long dbgNow = SystemClock.elapsedRealtime();
        if (dbgNow - lastDbgAt > 5000) {
            lastDbgAt = dbgNow;
            dbg("colorMode=" + colorMode + " glow=" + Integer.toHexString(glowColor)
                    + " t=" + t + " infoLen=" + (lyricInfo == null ? -1 : lyricInfo.length())
                    + " bridge=" + (bridgeLyric == null ? 0 : bridgeLyric.lines.size()) + "/" + (bridge.isConnected() ? 1 : 0));
        }
        String key = t + "\u0001" + a + "\u0001" + (lyricInfo == null ? "" : lyricInfo.hashCode());
        // 桥接歌词可能滞后（还停在上一次订阅的歌），先核对它属于哪首歌
        boolean bridgeMatches = false;
        String bridgeTitle = bridge.getTitle();
        if (bridgeLyric != null && !bridgeLyric.isEmpty()) {
            bridgeMatches = bridgeTitle == null || bridgeTitle.isEmpty()
                    || bridgeTitle.equals(t)
                    || t.contains(bridgeTitle) || bridgeTitle.contains(t);
        }
        if (bridgeMatches) {
            // 桥的歌词优先：直接覆盖，避免在线匹配把 Provider 的歌词换掉。
            lyric = bridgeLyric;
            lyricIsProviderLine = false;
            lyricKey = key;
        } else if (!key.equals(lyricKey)) {
            dbg("keychange t=" + t + " a=" + a + " infoLen=" + (lyricInfo == null ? -1 : lyricInfo.length()) + " online=" + onlineEnabled());
            lyricKey = key;
            lastIndex = -2;
            flipInit = false;
            showingA = true;
            lyric = null;
            lyricIsProviderLine = false;
            boolean compat = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("compat", false);
            if (!compat && lyricInfo != null && !lyricInfo.isEmpty()) {
                try {
                    Lyric parsed = Lyric.parseLyricInfo(lyricInfo);
                    if (!parsed.isEmpty()) lyric = parsed;
                } catch (Exception ignored) {}
                if (lyric == null) {
                    try {
                        String raw = lyricInfo.trim();
                        if (raw.startsWith("[")) {
                            Lyric parsed = Lyric.parseLrc(raw, true);
                            if (!parsed.isEmpty()) lyric = parsed;
                        }
                    } catch (Throwable ignored) {}
                }
            }
            // Provider 只给当前行时先单行占位，在线歌词到位后会被替换。
            if (lyric == null && providerLine != null) {
                lyric = providerSingleLine(providerLine);
                lyricIsProviderLine = true;
            }
            if ((lyric == null || lyricIsProviderLine) && !t.isEmpty() && onlineEnabled()) {
                fetchOnline(t, a, snap.durationMs, key, lyricInfo, snap.playbackPkg);
            }
        } else if (providerLine != null && (lyric == null || lyricIsProviderLine)) {
            // 同一首歌内逐句更新单行占位，不重置已有歌词。
            if (lyric == null || lyric.lines.isEmpty() || !providerLine.equals(lyric.lines.get(0).text)) {
                lyric = providerSingleLine(providerLine);
                lyricIsProviderLine = true;
            }
        }

        if ((lyric == null || lyricIsProviderLine) && !t.isEmpty() && onlineEnabled()
                && SystemClock.elapsedRealtime() - lastFetchTry > 15000) {
            lastFetchTry = SystemClock.elapsedRealtime();
            fetchOnline(t, a, snap.durationMs, key, lyricInfo, snap.playbackPkg);
        }

        long displayPos;
        if (st == PlaybackState.STATE_PLAYING) { lastPos = pos; displayPos = pos; }
        else displayPos = lastPos;

        long now = SystemClock.elapsedRealtime();
        if (now - lastWidgetAt >= WIDGET_MS) {
            lastWidgetAt = now;
            pushWidget(displayPos);
        }
        updateForeground(st, t, a.isEmpty() ? "正在播放" : a);
    }

    private void updateForeground(int st, String t, String a) {
        try {
            boolean fg = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("foreground", true);
            boolean want = st == PlaybackState.STATE_PLAYING && fg;
            String nt = t.isEmpty() ? "LyricCard" : t;
            String na = a;
            if (want && !isForeground) {
                startForeground(NOTIFY_ID, buildNotification(nt, na));
                isForeground = true;
                lastNotifyTitle = nt;
                lastNotifyText = na;
            } else if (want && isForeground) {
                if (!android.text.TextUtils.equals(nt, lastNotifyTitle)
                        || !android.text.TextUtils.equals(na, lastNotifyText)) {
                    NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                    if (nm != null) {
                        nm.notify(NOTIFY_ID, buildNotification(nt, na));
                        lastNotifyTitle = nt;
                        lastNotifyText = na;
                    }
                }
            } else if (!want && isForeground) {
                stopForeground(true);
                isForeground = false;
                lastNotifyTitle = null;
                lastNotifyText = null;
            }
        } catch (Throwable ignored) {}
    }

    private static String nz(String s) { return s == null ? "" : s; }

    /** 把 Provider 挤进标题的单行歌词包装成 Lyric，供现有显示逻辑复用。 */
    private static Lyric providerSingleLine(String text) {
        Lyric l = new Lyric();
        l.lines.add(new Lyric.Line(0, text));
        l.synced = false;
        return l;
    }

    private boolean onlineEnabled() {
        android.content.SharedPreferences sp = getSharedPreferences("settings", MODE_PRIVATE);
        return sp.getBoolean("online", false) || sp.getBoolean("compat", false);
    }

    private void fetchOnline(final String t, final String a, final long dur,
                             final String key, final String info, final String pkg) {
        if (lyricServiceDestroyed || !onlineEnabled()) return;
        final String requestKey = nz(pkg) + "\u0001" + t + "\u0001" + a + "\u0001"
                + Math.max(0L, dur);
        if (requestKey.equals(fetchingKey) && fetchFuture != null && !fetchFuture.isDone()) {
            return;
        }
        cancelOnlineFetch();
        final long generation = fetchGeneration;
        final LyricsFetcher.FetchToken token = new LyricsFetcher.FetchToken();
        fetchToken = token;
        fetchingKey = requestKey;
        lastFetchTry = SystemClock.elapsedRealtime();
        try {
            fetchFuture = lyricIo.submit(new Runnable() {
                @Override public void run() {
                    final Lyric l = LyricsFetcher.fetch(t, a, dur, pkg, token);
                    main.post(new Runnable() {
                        @Override public void run() {
                            if (lyricServiceDestroyed || token.cancelled) return;
                            if (generation != fetchGeneration) return;
                            fetchingKey = null;
                            fetchFuture = null;
                            fetchToken = null;
                            if (!onlineEnabled()) return;
                            if (!key.equals(lyricKey)) return;
                            if (l != null && !l.isEmpty()) {
                                lyric = l;
                                lyricIsProviderLine = false;
                            } else if (info != null && !info.isEmpty()) {
                                try {
                                    Lyric fallback = Lyric.parseLyricInfo(info);
                                    if (fallback != null && !fallback.isEmpty()) lyric = fallback;
                                } catch (Throwable ignored) {}
                            } else {
                                return;
                            }
                            lastIndex = -2;
                            flipInit = false;
                            lastPushKey = "";
                            pushWidget(lastPos);
                        }
                    });
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            if (generation == fetchGeneration) {
                fetchingKey = null;
                fetchFuture = null;
                fetchToken = null;
            }
        }
    }

    private float textHeight(float sizeDp) {
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTextSize(sizeDp);
        android.graphics.Paint.FontMetrics fm = p.getFontMetrics();
        return Math.max(1f, fm.bottom - fm.top);
    }

    private int titleLines(String t, int wDp, float scale) {
        if (t == null || t.isEmpty()) return 1;
        android.graphics.Paint p = new android.graphics.Paint();
        p.setTextSize(13 * scale);
        return p.measureText(t) > wDp * 0.92f ? 2 : 1;
    }

    private int lineCount(android.graphics.Paint p, String text, float availW) {
        if (text == null || text.isEmpty()) return 0;
        float wd = p.measureText(text);
        if (availW <= 0) return 1;
        return Math.max(1, (int) Math.ceil(wd / availW));
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }

    private static final int[][] LYRIC_TEXT_COLORS = {
            {R.id.title, 0xE6FFFFFF},
            {R.id.artist, 0xB3FFFFFF},
            {R.id.line_prev16, 0x1FFFFFFF},
            {R.id.line_prev15, 0x1FFFFFFF},
            {R.id.line_prev14, 0x1FFFFFFF},
            {R.id.line_prev13, 0x1FFFFFFF},
            {R.id.line_prev12, 0x1FFFFFFF},
            {R.id.line_prev11, 0x1FFFFFFF},
            {R.id.line_prev10, 0x1FFFFFFF},
            {R.id.line_prev9, 0x1FFFFFFF},
            {R.id.line_prev8, 0x26FFFFFF},
            {R.id.line_prev7, 0x26FFFFFF},
            {R.id.line_prev6, 0x26FFFFFF},
            {R.id.line_prev5, 0x26FFFFFF},
            {R.id.line_prev4, 0x33FFFFFF},
            {R.id.line_prev3, 0x59FFFFFF},
            {R.id.line_prev2, 0x73FFFFFF},
            {R.id.line_prev, 0xB3FFFFFF},
            {R.id.glow_a, 0x32FFFFFF},
            {R.id.text_a, 0xFFFFFFFF},
            {R.id.glow_b, 0x32FFFFFF},
            {R.id.text_b, 0xFFFFFFFF},
            {R.id.line_trans, 0xFFFFFFFF},
            {R.id.line_trans_plain, 0xFFFFFFFF},
            {R.id.line_next, 0xB3FFFFFF},
            {R.id.line_next2, 0x73FFFFFF},
            {R.id.line_next3, 0x59FFFFFF},
            {R.id.line_next4, 0x33FFFFFF},
            {R.id.line_next5, 0x26FFFFFF},
            {R.id.line_next6, 0x26FFFFFF},
            {R.id.line_next7, 0x26FFFFFF},
            {R.id.line_next8, 0x26FFFFFF},
            {R.id.line_next9, 0x1FFFFFFF},
            {R.id.line_next10, 0x1FFFFFFF},
            {R.id.line_next11, 0x1FFFFFFF},
            {R.id.line_next12, 0x1FFFFFFF},
            {R.id.line_next13, 0x1FFFFFFF},
            {R.id.line_next14, 0x1FFFFFFF},
            {R.id.line_next15, 0x1FFFFFFF},
            {R.id.line_next16, 0x1FFFFFFF},
    };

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

    private android.os.HandlerThread audioThread;
    private android.os.Handler audioHandler;
    private boolean shouldScheduleAudio() {
        if (audioLoopDestroyed) return false;
        android.content.SharedPreferences sp = getSharedPreferences("settings", MODE_PRIVATE);
        if (!sp.getBoolean("audio_line_on", false)) return false;
        return !sp.getBoolean("compact", false);
    }

    private final Runnable audioTick = new Runnable() {
        @Override public void run() {
            audioLoopScheduled = false;
            if (!shouldScheduleAudio()) return;
            try { updateAudioLine(); } catch (Throwable ignored) {}
            if (shouldScheduleAudio()) {
                audioLoopScheduled = true;
                audioHandler.postDelayed(this, 40L);
            }
        }
    };

    private final Runnable reconcileAudioTask = new Runnable() {
        @Override public void run() {
            if (!shouldScheduleAudio()) {
                audioHandler.removeCallbacks(audioTick);
                audioLoopScheduled = false;
                return;
            }
            if (!audioLoopScheduled) {
                audioLoopScheduled = true;
                audioHandler.post(audioTick);
            }
        }
    };

    private void reconcileAudioLoop() {
        android.os.Handler h = audioHandler;
        if (h == null || audioLoopDestroyed) return;
        h.removeCallbacks(reconcileAudioTask);
        h.post(reconcileAudioTask);
    }

    private static final long AUDIO_IDS_TTL_MS = 250L;
    private static final long AUDIO_CONFIG_TTL_MS = 250L;

    private int[] audioWidgetIds = new int[0];
    private long audioWidgetIdsAt = -250L;
    private boolean audioLoopDestroyed = false;
    private boolean audioLoopScheduled = false;
    private AudioRenderConfig cachedAudioConfig;
    private long cachedAudioConfigAt = 0L;
    private int cachedAudioConfigVersion = -1;
    private boolean cachedAudioConfigNoSong = false;
    private int cachedAudioConfigSizeW = -1;

    private static final class AudioRenderConfig {
        final int version;
        final int bitmapW;
        final int tierPx;
        final int tierId;
        final int lenPct;
        final int cornerPct;
        final int audioAlign;
        final int color;
        final int bars;
        final float thickPx2;
        final float gapPx;
        final float maxAmp;

        AudioRenderConfig(int version, int bitmapW, int tierPx, int tierId,
                          int lenPct, int cornerPct, int audioAlign, int color,
                          int bars, float thickPx2, float gapPx, float maxAmp) {
            this.version = version;
            this.bitmapW = bitmapW;
            this.tierPx = tierPx;
            this.tierId = tierId;
            this.lenPct = lenPct;
            this.cornerPct = cornerPct;
            this.audioAlign = audioAlign;
            this.color = color;
            this.bars = bars;
            this.thickPx2 = thickPx2;
            this.gapPx = gapPx;
            this.maxAmp = maxAmp;
        }
    }

    private int[] getAudioWidgetIds(AppWidgetManager mgr, boolean force) {
        long now = SystemClock.elapsedRealtime();
        if (force || now - audioWidgetIdsAt >= AUDIO_IDS_TTL_MS) {
            int[] ids = mgr.getAppWidgetIds(new ComponentName(this, LyricWidgetProvider.class));
            audioWidgetIds = ids == null ? new int[0] : ids;
            audioWidgetIdsAt = now;
        }
        return audioWidgetIds;
    }

    private AudioRenderConfig buildAudioConfig(android.content.SharedPreferences sp, int version) {
        float density = getResources().getDisplayMetrics().density;
        int lenPct = Math.max(10, Math.min(100, sp.getInt("audio_line_length", 100)));
        int thickDp = Math.max(1, Math.min(8, sp.getInt("audio_line_thickness", 3)));
        int cornerPct = Math.max(0, Math.min(100, sp.getInt("audio_line_corner", 100)));
        int gapPct = Math.max(25, Math.min(200, sp.getInt("audio_line_gap_ratio", 75)));
        float wDp = sizeW > 0 ? Math.max(sizeW / density, 300f) : 300f;
        int aw = Math.max(60, Math.round(wDp * density)
                - padPx("pad_left") - padPx("pad_right"));
        int bitmapW = Math.max(80, aw / 2);
        float thickPx2 = Math.max(1.2f, thickDp * density / 2f * 1.15f);
        float visibleW = bitmapW * lenPct / 100f;
        float gapPx = thickPx2 * gapPct / 100f;
        float pitch = thickPx2 + gapPx;
        int bars = Math.max(0, (int) Math.floor((visibleW + gapPx) / pitch));
        int audioAlign = Math.max(0, Math.min(2, sp.getInt("align", 1)));
        int maxHeightDp = getAudioHeightDp(sp);
        int tier = getAudioTierDp(sp);
        int tierId = getAudioTierId(tier);
        int tierPx = Math.round(tier * density);
        float maxAmp = maxHeightDp * density;

        boolean noSongState = title == null || title.isEmpty();
        int baseColor;
        boolean deep;
        if (noSongState) {
            int style = Math.max(0, Math.min(3, sp.getInt("audio_line_empty_style", 0)));
            baseColor = style <= 1 ? readSystemAccent() : sp.getInt("cover_color", 0xFFFFD68A);
            deep = (style == 1 || style == 3);
        } else {
            int style = Math.max(0, Math.min(3, sp.getInt("audio_line_style", 0)));
            baseColor = style <= 1 ? readSystemAccent() : sp.getInt("cover_color", 0xFFFFD68A);
            deep = (style == 1 || style == 3);
        }
        if (deep) {
            float[] hsv = new float[3];
            android.graphics.Color.colorToHSV(baseColor | 0xFF000000, hsv);
            baseColor = android.graphics.Color.HSVToColor(new float[]{
                    hsv[0], Math.min(1f, hsv[1] + 0.1f), 0.45f});
        }
        int color = baseColor | 0xFF000000;
        if (!deep) {
            boolean darkBg = (sp.getBoolean("bg", true) && !sp.getBoolean("bg_tinted", false))
                    || (sp.getBoolean("bg_tinted", false) && sp.getBoolean("bg_tint_dark", false));
            float[] ch = new float[3];
            android.graphics.Color.colorToHSV(color, ch);
            ch[2] = Math.max(ch[2], darkBg ? 0.85f : 0.75f);
            if (ch[1] > 0.15f) ch[1] = Math.max(0.35f, Math.min(1f, ch[1]));
            color = android.graphics.Color.HSVToColor(ch);
        }
        return new AudioRenderConfig(version, bitmapW, tierPx, tierId, lenPct,
                cornerPct, audioAlign, color, bars, thickPx2, gapPx, maxAmp);
    }

    private AudioRenderConfig getAudioConfig(android.content.SharedPreferences sp, boolean force) {
        long now = SystemClock.elapsedRealtime();
        boolean noSong = title == null || title.isEmpty();
        boolean stale = cachedAudioConfig == null
                || force
                || cachedAudioConfigVersion != audioConfigVersion
                || cachedAudioConfigNoSong != noSong
                || cachedAudioConfigSizeW != sizeW
                || now - cachedAudioConfigAt >= AUDIO_CONFIG_TTL_MS;
        if (stale) {
            AudioRenderConfig cfg = buildAudioConfig(sp, audioConfigVersion);
            cachedAudioConfig = cfg;
            cachedAudioConfigAt = now;
            cachedAudioConfigVersion = audioConfigVersion;
            cachedAudioConfigNoSong = noSong;
            cachedAudioConfigSizeW = sizeW;
            return cfg;
        }
        return cachedAudioConfig;
    }

    private void updateAudioLine() { updateAudioLine(false); }

    private void updateAudioLine(boolean force) {
        android.content.SharedPreferences sp = getSharedPreferences("settings", MODE_PRIVATE);
        if (!sp.getBoolean("audio_line_on", false)) return;
        if (sp.getBoolean("compact", false)) return; // 紧凑模式不显示音频线
        // 与歌词刷新用同一套可见性判断，避免只依赖广播导致切屏后永久停住
        boolean pauseRoot2 = sp.getBoolean("pause_root", false);
        boolean pauseUsage2 = sp.getBoolean("pause_usage", false);
        boolean visible2 = true;
        if (pauseRoot2) {
            long nowV2 = SystemClock.elapsedRealtime();
            visible2 = (VisibilityService.lastEventAt > 0
                    && nowV2 - VisibilityService.lastEventAt < 15000)
                    ? VisibilityService.lspVisible : launcherFg;
        } else if (pauseUsage2) {
            visible2 = launcherFg;
        }
        if (!force && !visible2) return;
        int pst2 = lastPlayState;
        boolean playing2 = pst2 == android.media.session.PlaybackState.STATE_PLAYING
                || pst2 == android.media.session.PlaybackState.STATE_BUFFERING
                || pst2 == android.media.session.PlaybackState.STATE_CONNECTING;
        if (!force && !playing2 && !sp.getBoolean("audio_line_always", false)) return;
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        int[] ids = getAudioWidgetIds(mgr, force);
        if (ids == null || ids.length == 0) return;
        AudioRenderConfig cfg = getAudioConfig(sp, force);
        int bars = cfg.bars;
        if (audioAmps == null || audioAmps.length != bars
                || audioTargets == null || audioTargets.length != bars) {
            float[] oldAmps = audioAmps;
            float[] oldTargets = audioTargets;
            audioAmps = new float[bars];
            audioTargets = new float[bars];
            for (int i = 0; i < bars; i++) {
                audioAmps[i] = oldAmps != null && i < oldAmps.length
                        ? oldAmps[i] : (float) Math.random();
                audioTargets[i] = oldTargets != null && i < oldTargets.length
                        ? oldTargets[i] : audioAmps[i];
            }
        }
        for (int i = 0; i < bars; i++) {
            if (Math.random() < 0.12) audioTargets[i] = (float) Math.random();
            audioAmps[i] += (audioTargets[i] - audioAmps[i]) * 0.28f;
        }
        final int cfgVersion = audioConfigVersion;
        if (cfg.version != cfgVersion) return;
        android.graphics.Bitmap b = AudioLineRenderer.render(
                cfg.bitmapW, cfg.tierPx, cfg.thickPx2, cfg.color, audioAmps,
                cfg.lenPct, cfg.audioAlign, cfg.maxAmp, cfg.gapPx, cfg.cornerPct);
        if (b == null) return;
        try {
            RemoteViews rv = new RemoteViews(getPackageName(),
                    lastLayoutId != 0 ? lastLayoutId : R.layout.widget_lyric);
            rv.setImageViewBitmap(cfg.tierId, b);
            if (cfgVersion != audioConfigVersion) return; // 配置已变，丢弃过期帧
            mgr.partiallyUpdateAppWidget(ids, rv);
        } catch (Throwable ignored) {}
    }

    private CharSequence italic(CharSequence text, boolean on) {
        if (!on || text == null || text.length() == 0) return text;
        try {
            android.text.SpannableString ss = new android.text.SpannableString(text);
            ss.setSpan(new android.text.style.StyleSpan(android.graphics.Typeface.ITALIC),
                    0, ss.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            return ss;
        } catch (Throwable t) {
            return text;
        }
    }

    private int padPx(String key) {
        int def = "pad_bottom".equals(key) ? 4 : 14;
        return Math.round(getSharedPreferences("settings", MODE_PRIVATE).getInt(key, def)
                * getResources().getDisplayMetrics().density);
    }

    private String lastPushKey = "";

    private void pushWidget(long pos) {
        // 把外观设置也纳入缓存键：任何一项变化都必须重新推送，否则会出现「拖了滑块没反应」
        android.content.SharedPreferences csp = getSharedPreferences("settings", MODE_PRIVATE);
        String cacheKey = pos / 1000 + "|" + title + "|" + artist + "|" + glowColor
                + "|" + (lyric == null ? -1 : lyric.indexAt(pos)) + "|" + lyricKey
                + "|" + csp.getInt("pad_top", 14) + "," + csp.getInt("pad_bottom", 4)
                + "," + csp.getInt("pad_left", 14) + "," + csp.getInt("pad_right", 14)
                + "|" + csp.getInt("corner_radius", 20) + "|" + csp.getInt("bg_alpha", 35)
                + "|" + csp.getInt("border_width", 1)
                + "|" + csp.getInt("border_alpha", 63) + "|" + csp.getInt("row_offset_cn", 5)
                + "|" + csp.getInt("row_offset_foreign", 5)
                + "|" + csp.getInt("artist_gap", 8)
                + "|" + csp.getInt("font_scale", 100)
                + "|" + csp.getInt("title_font_scale", 100)
                + "|" + csp.getInt("artist_font_scale", 100)
                + "|" + csp.getInt("lyric_font_scale", 100)
                + "|" + csp.getInt("lyric_prev_scale", 100)
                + "|" + csp.getInt("lyric_cur_scale", 100)
                + "|" + csp.getInt("lyric_trans_scale", 100)
                + "|" + csp.getInt("lyric_next_scale", 100)
                + "|" + csp.getInt("empty_title_scale", 100)
                + "|" + csp.getInt("empty_content_scale", 100)
                + "|" + csp.getInt("line_spacing", 100)
                + "|" + csp.getBoolean("compact", false)
                + "|" + csp.getInt("title_alpha", 100) + "|" + csp.getInt("artist_alpha", 100)
                + "|" + csp.getInt("empty_title_alpha", 100) + "|" + csp.getInt("empty_content_alpha", 100)
                + "|" + csp.getInt("line_spacing", 100)
                + "|" + csp.getInt("empty_title_scale", 100) + "|" + csp.getInt("empty_content_scale", 100)
                + "|" + csp.getInt("title_font_scale", 100) + "|" + csp.getInt("artist_font_scale", 100)
                + "|" + csp.getInt("lyric_font_scale", 100)
                + "|" + csp.getInt("lyric_prev_scale", 100) + "|" + csp.getInt("lyric_cur_scale", 100)
                + "|" + csp.getInt("lyric_trans_scale", 100) + "|" + csp.getInt("lyric_next_scale", 100)
                + "|" + csp.getInt("audio_line_empty_style", 0) + "|" + csp.getInt("content_glow_mode", 0)
                + "|" + csp.getBoolean("lyric_base_dark", false)
                + "|" + csp.getInt("lyric_color_style", 0)

                + "|" + csp.getBoolean("bg", true) + "|" + csp.getBoolean("bg_tinted", false)
                + "|" + csp.getBoolean("bg_tint_dark", false) + "|" + csp.getBoolean("bg_tint_light", false);
        if (cacheKey.equals(lastPushKey)) return;
        lastPushKey = cacheKey;
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(this, LyricWidgetProvider.class));
        if (ids == null || ids.length == 0) return;

        int w = 300, h = 110;
        if (sizeW > 0 && sizeH > 0) {
            float density = getResources().getDisplayMetrics().density;
            w = Math.round(sizeW / density);
            h = Math.round(sizeH / density);
            android.util.Log.i("LyricCardSize", "use=" + w + "x" + h);
        }
        try {
            Bundle o = mgr.getAppWidgetOptions(ids[0]);
            w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300);
            h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110);
            // 用当前实际尺寸（minWidth/minHeight），不用最大尺寸
        } catch (Exception ignored) {}

        String prev = "", cur = "", next = "", trans = "", prev2 = "", next2 = "";
        int idx = -1;
        if (lyric != null && !lyric.isEmpty()) {
            idx = lyric.indexAt(pos);
            if (idx >= 0) cur = lyric.lines.get(idx).text;
            if (idx > 0) prev = lyric.lines.get(idx - 1).text;
            if (idx + 1 < lyric.lines.size()) next = lyric.lines.get(idx + 1).text;
            if (idx >= 0) trans = transFor(lyric, lyric.lines.get(idx).time);
            if (idx > 1) prev2 = lyric.lines.get(idx - 2).text;
            if (idx + 2 < lyric.lines.size()) next2 = lyric.lines.get(idx + 2).text;
        }
        String emptyTitle = getSharedPreferences("settings", MODE_PRIVATE).getString("empty_title", "LyricCard");
        String emptyText = getSharedPreferences("settings", MODE_PRIVATE).getString("empty_text", "暂无播放");
        if (cur.isEmpty()) {
            if (!title.isEmpty()) cur = "\u266a " + title;
            else cur = emptyText;
        }

        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(glowColor | 0xFF000000, hsv);
        // 封面色接近灰白（低饱和）时用中性发光布局，避免被映射到红色等色相。
        boolean neutralColor = hsv[1] < 0.08f;
        int hueIndex = neutralColor ? -1 : Math.max(0, Math.min(127, (int) (hsv[0] * 128f / 360f)));
        int padKey = (padPx("pad_left") * 31 + padPx("pad_top")) * 31 + padPx("pad_right");
        padKey = padKey * 31 + padPx("pad_bottom");
        int italicFlags = getSharedPreferences("settings", MODE_PRIVATE).getInt("italic_flags",
                getSharedPreferences("settings", MODE_PRIVATE).getInt("italic_mode", 0));
        boolean itTitle = (italicFlags & 1) != 0;
        boolean itArtist = (italicFlags & 2) != 0;
        boolean itContent = (italicFlags & 8) != 0;
        boolean itCurrent = (italicFlags & 16) != 0;
        boolean itTrans = (italicFlags & 32) != 0;
        boolean itEmptyTitle = (italicFlags & 4) != 0;
        boolean itPrev = (italicFlags & 64) != 0;
        boolean itNext = (italicFlags & 128) != 0;
        boolean layoutChanged = hueIndex != lastHueIndex || padKey != lastPadKey
                || neutralColor != lastNeutral;
        lastNeutral = neutralColor;
        if (layoutChanged) {
            lastPadKey = padKey;
            lastHueIndex = hueIndex;
            flipInit = false;
            showingA = true;
            lastIndex = -2;
        }

        int[] layouts = WIDGET_LAYOUTS;
        int layoutId;
        if (neutralColor) {
            layoutId = R.layout.widget_lyric_n;
        } else {
            layoutId = layouts[hueIndex];
        }
        RemoteViews rv = new RemoteViews(getPackageName(), layoutId);

        rv.setTextViewText(R.id.title, italic(title.isEmpty() ? emptyTitle : title,
                title.isEmpty() ? itEmptyTitle : itTitle));
        rv.setTextViewText(R.id.artist, italic(artist, itArtist));
        float sw = w / 300f, sh = h / 110f;
        float scale = Math.max(0.72f, Math.min(1.6f, (float) Math.sqrt(sw * sh)));
        SharedPreferences fsp = getSharedPreferences("settings", MODE_PRIVATE);
        int fontScale = fsp.getInt("font_scale", 100);
        int titleScale = fsp.getInt("title_font_scale", 100);
        int artistScale = fsp.getInt("artist_font_scale", 100);
        int lyricScale = fsp.getInt("lyric_font_scale", 100);
        int emptyTitleScale = fsp.getInt("empty_title_scale", 100);
        int emptyContentScale = fsp.getInt("empty_content_scale", 100);
        scale *= fontFactor(fontScale);
        boolean noSong = title == null || title.isEmpty();
        float titleFactor = fontFactor(noSong ? emptyTitleScale : titleScale);
        float artistFactor = fontFactor(artistScale);
        float lyricFactor = fontFactor(noSong ? emptyContentScale : lyricScale);
        float rowScale = scale;
        float lineH = textHeight(17f);
        float titleH = textHeight(13 * rowScale) * titleLines(title, w, rowScale);
        float artistH = textHeight(10 * rowScale);
        float transH = trans.isEmpty() ? 0 : textHeight(11 * rowScale);
        float head = titleH + artistH + 10;
        android.content.SharedPreferences rsp = getSharedPreferences("settings", MODE_PRIVATE);
        boolean tight = rsp.getBoolean("compact", false);
        boolean songHasTrans = lyric != null && lyric.trans != null && !lyric.trans.isEmpty();

        float dens = getResources().getDisplayMetrics().density;
        int widgetWpx = sizeW > 0 ? sizeW : Math.round(w * dens);
        int widgetHpx = sizeH > 0 ? sizeH : Math.round(h * dens);
        int contentWpx;
        int contentHpx;
        String sizeSource;
        if (contentRootWidthPx > 0 && contentRootHeightPx > 0) {
            contentWpx = Math.max(1,
                    contentRootWidthPx - padPx("pad_left") - padPx("pad_right"));
            contentHpx = Math.max(0,
                    contentRootHeightPx - padPx("pad_top") - padPx("pad_bottom"));
            sizeSource = "content";
        } else {
            contentWpx = Math.max(1, widgetWpx - padPx("pad_left") - padPx("pad_right"));
            contentHpx = Math.max(0, widgetHpx - padPx("pad_top") - padPx("pad_bottom"));
            sizeSource = "host";
        }

        int rows;
        if (tight) {
            rows = (int) ((h - head - 10 - transH) / lineH);
            rows = Math.max(1, Math.min(24, rows));
        } else {
            rows = detectSafeRows(cur, trans, title, artist, lyric, idx, w, contentWpx,
                    contentHpx, scale, titleFactor, artistFactor, lyricFactor, rsp, songHasTrans,
                    itTitle, itArtist, itPrev, itNext, itTrans, itCurrent,
                    audioVisibleNow(rsp));
        }
        if (rsp.getBoolean("row_offset_half", false)) {
            int old = rsp.getInt("row_offset", 10);
            rsp.edit().putInt("row_offset", Math.round(old / 2f))
                    .putBoolean("row_offset_half", false).apply();
        }
        String rowKey = songHasTrans ? "row_offset_foreign" : "row_offset_cn";
        int rowOff = Math.max(0, Math.min(10, rsp.getInt(rowKey, 5))) - 5;
        rows = Math.max(tight ? 1 : 0, Math.min(24, rows + rowOff));
        if (!songHasTrans && !tight && rows > 0) rows = Math.min(24, rows + 2);
        if (!tight) {
            rows = clampRowsToFit(rows, cur, trans, title, artist, lyric, idx, w,
                    contentWpx, contentHpx, scale, titleFactor, artistFactor, lyricFactor,
                    rsp, songHasTrans, itTitle, itArtist, itPrev, itNext, itTrans, itCurrent,
                    audioVisibleNow(rsp));
        }
        if (!tight) {
            int limitPx2 = Math.max(0, contentHpx - Math.round(1f * dens));
            int reqPx = simulateHeight(rows, cur, trans, title, artist, lyric, idx, w,
                    contentWpx, scale, titleFactor, artistFactor, lyricFactor,
                    rsp, songHasTrans, itTitle, itArtist, itPrev, itNext, itTrans,
                    itCurrent, audioVisibleNow(rsp));
            if (DEBUG_PERF) {
                android.util.Log.i("LyricCardAutoFit", "final rows=" + rows + " cap=" + (rows + 1)
                        + " required=" + reqPx + " available=" + limitPx2
                        + " overflow=" + Math.max(0, reqPx - limitPx2)
                        + " sizeSource=" + sizeSource + " compact=" + tight);
            }
            if (rows == 0 && reqPx > limitPx2) {
                long nowLog = SystemClock.elapsedRealtime();
                if (nowLog - lastOverflowLogAt >= 60000L) {
                    lastOverflowLogAt = nowLog;
                    android.util.Log.w("LyricCardAutoFit",
                            "mandatoryOverflowPx=" + (reqPx - limitPx2)
                                    + " required=" + reqPx + " available=" + limitPx2);
                }
            }
        }
        int cap = Math.max(1, rows + 1);        int n = (lyric == null) ? 0 : lyric.lines.size();
        android.graphics.Paint mp2 = new android.graphics.Paint();
        mp2.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11 * rowScale,
                getResources().getDisplayMetrics()));
        float availW = dpToPx(w) - dpToPx(28);
        int[] rowIds = {R.id.line_prev16, R.id.line_prev15, R.id.line_prev14, R.id.line_prev13, R.id.line_prev12, R.id.line_prev11, R.id.line_prev10, R.id.line_prev9, R.id.line_prev8, R.id.line_prev7, R.id.line_prev6, R.id.line_prev5, R.id.line_prev4, R.id.line_prev3, R.id.line_prev2, R.id.line_prev, R.id.text_a, R.id.line_next, R.id.line_next2, R.id.line_next3, R.id.line_next4, R.id.line_next5, R.id.line_next6, R.id.line_next7, R.id.line_next8, R.id.line_next9, R.id.line_next10, R.id.line_next11, R.id.line_next12, R.id.line_next13, R.id.line_next14, R.id.line_next15, R.id.line_next16};
        for (int k = 0; k < 33; k++) {
            if (k == 16) continue;
            rv.setViewVisibility(rowIds[k], View.GONE);
        }
        // 普通模式最终排版：统一上下文句数 + 真实测量高度
        int limitPx2 = Math.max(0, contentHpx - Math.round(1f * dens));
        if (!tight) {
            while (rows > 0 && simulateHeight(rows, cur, trans, title, artist, lyric, idx, w,
                    contentWpx, scale, titleFactor, artistFactor, lyricFactor, rsp,
                    songHasTrans, itTitle, itArtist, itPrev, itNext, itTrans, itCurrent,
                    audioVisibleNow(rsp)) > limitPx2) {
                rows--;
            }
        }
        if (idx >= 0 && n > 0) {
            int curShow = tight ? 2 : 8;
            rv.setInt(R.id.text_a, "setMaxLines", curShow);
            rv.setInt(R.id.text_b, "setMaxLines", curShow);
            if (tight) {
                for (int k = 0; k < 33; k++) {
                    if (k == 16) continue;
                    rv.setViewVisibility(rowIds[k], View.GONE);
                }
            } else {
                int[] counts = getContextCounts(rows, idx, n);
                int upCount = counts[0];
                int downCount = counts[1];
                for (int k = 0; k < 33; k++) {
                    if (k == 16) continue;
                    rv.setViewVisibility(rowIds[k], View.GONE);
                }
                for (int j = 0; j < upCount; j++) {
                    int viewId = rowIds[15 - j];
                    String t = lyric.lines.get(idx - 1 - j).text;
                    rv.setTextViewText(viewId, italic(t, itPrev));
                    rv.setInt(viewId, "setMaxLines", 8);
                    rv.setViewVisibility(viewId, View.VISIBLE);
                }
                for (int j = 0; j < downCount; j++) {
                    int viewId = rowIds[17 + j];
                    String t = lyric.lines.get(idx + 1 + j).text;
                    rv.setTextViewText(viewId, italic(t, itNext));
                    rv.setInt(viewId, "setMaxLines", 8);
                    rv.setViewVisibility(viewId, View.VISIBLE);
                }

                // 空白补偿：仅中段、无翻译时执行
                int lsPctB = Math.max(100, Math.min(200, rsp.getInt("line_spacing", 100)));
                int rowPadB = Math.round((lsPctB - 100) / 100f * 8f * dens) / 2;
                int marginB = Math.round(2f * dens);
                boolean middle = idx >= rows / 2 && n - idx - 1 >= (rows + 1) / 2;
                if (!songHasTrans && rows > 0 && idx > 0 && idx < n - 1 && middle) {
                    int requiredPx = simulateHeight(rows, cur, trans, title, artist, lyric, idx, w,
                            contentWpx, scale, titleFactor, artistFactor, lyricFactor, rsp,
                            songHasTrans, itTitle, itArtist, itPrev, itNext, itTrans,
                            itCurrent, audioVisibleNow(rsp));
                    int sparePx = Math.max(0, limitPx2 - requiredPx);
                    float prevSpB = 11f * scale * lyricFactor
                            * fontFactor(rsp.getInt("lyric_prev_scale", 100));
                    float nextSpB = 11f * scale * lyricFactor
                            * fontFactor(rsp.getInt("lyric_next_scale", 100));
                    int blankPrevPx = measureText(" ", prevSpB, contentWpx, 1, false, rowPadB).heightPx;
                    int blankNextPx = measureText(" ", nextSpB, contentWpx, 1, false, rowPadB).heightPx;
                    int upHeightPx = 0, downHeightPx = 0;
                    for (int j = 0; j < upCount; j++) {
                        String t = lyric.lines.get(idx - 1 - j).text;
                        upHeightPx += measureText(italic(t, itPrev), prevSpB, contentWpx, 8,
                                false, rowPadB).heightPx;
                        if (j == 0) upHeightPx += marginB;
                    }
                    for (int j = 0; j < downCount; j++) {
                        String t = lyric.lines.get(idx + 1 + j).text;
                        downHeightPx += measureText(italic(t, itNext), nextSpB, contentWpx, 8,
                                false, rowPadB).heightPx;
                        if (j <= 1) downHeightPx += marginB;
                    }
                    int fillUp = 0, fillDown = 0;
                    while (sparePx > 0) {
                        int diff = downHeightPx - upHeightPx;
                        if (diff > 0 && upCount + fillUp < 16) {
                            int slot = upCount + fillUp;
                            int cost = blankPrevPx + (slot == 0 ? marginB : 0);
                            if (cost <= 0 || cost > sparePx || Math.abs(diff - cost) >= Math.abs(diff)) break;
                            fillUp++;
                            upHeightPx += cost;
                            sparePx -= cost;
                        } else if (diff < 0 && downCount + fillDown < 16) {
                            int slot = downCount + fillDown;
                            int cost = blankNextPx + (slot <= 1 ? marginB : 0);
                            if (cost <= 0 || cost > sparePx || Math.abs(diff + cost) >= Math.abs(diff)) break;
                            fillDown++;
                            downHeightPx += cost;
                            sparePx -= cost;
                        } else {
                            break;
                        }
                    }
                    for (int f = 0; f < fillUp; f++) {
                        int id = rowIds[15 - upCount - f];
                        rv.setTextViewText(id, " ");
                        rv.setInt(id, "setMaxLines", 1);
                        rv.setViewVisibility(id, View.VISIBLE);
                    }
                    for (int f = 0; f < fillDown; f++) {
                        int id = rowIds[17 + downCount + f];
                        rv.setTextViewText(id, " ");
                        rv.setInt(id, "setMaxLines", 1);
                        rv.setViewVisibility(id, View.VISIBLE);
                    }
                }
            }
        }

        boolean glowOn = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("glow", true);
        if (!tight) {
            int lsPctC = Math.max(100, Math.min(200, rsp.getInt("line_spacing", 100)));
            int rowPadC = Math.round((lsPctC - 100) / 100f * 8f * dens) / 2;
            int[] currentIds = {R.id.text_a, R.id.text_b, R.id.glow_a, R.id.glow_b};
            for (int id : currentIds) {
                rv.setInt(id, "setMaxLines", 8);
                rv.setViewPadding(id, 0, rowPadC, 0, rowPadC);
            }
            int[] transIds = {R.id.line_trans, R.id.line_trans_plain};
            for (int id : transIds) {
                rv.setInt(id, "setMaxLines", 3);
                rv.setViewPadding(id, 0, rowPadC, 0, rowPadC);
            }
        }
        rv.setTextViewText(R.id.line_trans, italic(trans, itTrans));
        rv.setTextViewText(R.id.line_trans_plain, italic(trans, itTrans));
        rv.setViewVisibility(R.id.line_trans, (!trans.isEmpty() && glowOn) ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.line_trans_plain, (!trans.isEmpty() && !glowOn) ? View.VISIBLE : View.GONE);

        SharedPreferences sp = getSharedPreferences("settings", MODE_PRIVATE);
        int align = sp.getInt("align", 1);
        boolean glow = sp.getBoolean("glow", true);
        boolean bg = sp.getBoolean("bg", true);
        int gravity = align == 0 ? (Gravity.LEFT | Gravity.CENTER_VERTICAL)
                : align == 2 ? (Gravity.RIGHT | Gravity.CENTER_VERTICAL)
                : (Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        rv.setInt(R.id.title, "setGravity", gravity);
        rv.setInt(R.id.artist, "setGravity", gravity);
        rv.setInt(R.id.content, "setGravity", gravity);
        for (int rid : rowIds) rv.setInt(rid, "setGravity", gravity);
        rv.setInt(R.id.line_trans, "setGravity", gravity);
        rv.setInt(R.id.line_trans_plain, "setGravity", gravity);
        rv.setInt(R.id.text_a, "setGravity", gravity);
        rv.setInt(R.id.text_b, "setGravity", gravity);
        rv.setInt(R.id.glow_a, "setGravity", gravity);
        rv.setInt(R.id.glow_b, "setGravity", gravity);

        boolean bgTinted = sp.getBoolean("bg_tinted", false);
        boolean fullUp = layoutChanged || cap != lastCap;
        rv.setViewVisibility(R.id.bg_dark, bg ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.bg_light, bg ? View.GONE : View.VISIBLE);
        // 背景颜色/透明度/圆角全部烘进位图，避免 View alpha 丢圆角、或 drawable 圆角无法运行时改
        try {
            int alphaPct = Math.max(0, Math.min(100, sp.getInt("bg_alpha", 35)));
            int cornerDp = Math.max(0, Math.min(60, sp.getInt("corner_radius", 20)));
            int borderStyle = Math.max(-1, Math.min(3, sp.getInt("border_style", 0)));
            float borderDp = borderStyle < 0 ? 0f
                    : Math.max(0, Math.min(4, sp.getInt("border_width", 1)));
            int borderAlpha = Math.max(0, Math.min(100, sp.getInt("border_alpha", 63)));
            boolean tintDarkKey = sp.getBoolean("bg_tint_dark", false)
                    || (!sp.getBoolean("bg_tint_light", false) && bg);
            String key = (bgTinted ? "1" : "0") + "|" + (tintDarkKey ? "D" : "L") + "|" + (bg ? "d" : "l") + "|"
                    + hueIndex + "|" + (neutralColor ? "n" : "c") + "|" + cornerDp + "|" + alphaPct
                    + "|" + borderStyle + "|" + borderDp + "|" + borderAlpha + "|" + w + "x" + h;
            // 每次更新都带上背景位图：桌面重新 inflate 卡片时，partial 更新不带图会导致背景丢失
            if (!key.equals(lastBgKey) || bgBitmap == null) {
                lastBgKey = key;
                float hue = hueIndex < 0 ? 0f : hueIndex * 360f / 128f;
                float sat, val;
                if (bgTinted) {
                    boolean tintDark = sp.getBoolean("bg_tint_dark", false)
                            || (!sp.getBoolean("bg_tint_light", false) && bg);
                    sat = neutralColor ? 0.02f : (tintDark ? 0.20f : 0.22f);
                    val = tintDark ? 0.24f : 0.92f;
                } else {
                    sat = 0f;
                    val = bg ? 0f : 1f;
                }
                float density = getResources().getDisplayMetrics().density;
                int pw = Math.max(100, Math.round(w * density));
                int ph = Math.max(50, Math.round(h * density));
                bgBitmap = BgRenderer.render(this, pw, ph, hue, sat, val, alphaPct, cornerDp, borderDp, borderAlpha, borderStyle);
            }
            if (bgBitmap != null && (fullUp || !key.equals(lastBgSetKey))) {
                lastBgSetKey = key;
                int target = bg ? R.id.bg_dark : R.id.bg_light;
                rv.setImageViewBitmap(target, bgBitmap);
            }
        } catch (Throwable ignored) {}
        rv.setViewVisibility(R.id.glow_a, glow ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.glow_b, glow ? View.VISIBLE : View.GONE);
        // 音频线：可见性在这里控制，逐帧动画由 audioTick 高频刷新
        try {
            boolean audioAlways = sp.getBoolean("audio_line_always", false);
            int pst = lastPlayState;
            boolean playingNow = pst == android.media.session.PlaybackState.STATE_PLAYING
                    || pst == android.media.session.PlaybackState.STATE_BUFFERING
                    || pst == android.media.session.PlaybackState.STATE_CONNECTING;
            boolean audioOn = sp.getBoolean("audio_line_on", false) && (audioAlways || playingNow)
                    && !sp.getBoolean("compact", false);
            int[] allTiers = {R.id.audio_line_h4, R.id.audio_line_h8, R.id.audio_line_h12, R.id.audio_line_h14, R.id.audio_line_h20};
            int visId = getAudioTierId(getAudioTierDp(sp));

            for (int tid : allTiers) {
                rv.setViewVisibility(tid, audioOn && tid == visId ? View.VISIBLE : View.GONE);
            }
        } catch (Throwable ignored) {}
        rv.setViewPadding(R.id.content, padPx("pad_left"), padPx("pad_top"),
                padPx("pad_right"), padPx("pad_bottom"));
        int artistGap = Math.max(0, Math.min(30, sp.getInt("artist_gap", 8)));
        int gapPx = Math.round(artistGap * getResources().getDisplayMetrics().density);
        // 把这段间距上下平分，音频线（位于 artist 与 body 之间）正好居中
        rv.setViewPadding(R.id.body, 0, gapPx / 2, 0, 0);
        rv.setViewPadding(R.id.artist, 0, 0, 0, gapPx - gapPx / 2);

        // 歌名/歌手名的透明度与阴影度（自定义 ShadowTextView 暴露 setShadowLevel）
        try {
            int ta = Math.max(0, Math.min(100, sp.getInt(noSong ? "empty_title_alpha" : "title_alpha", 100)));
            int aa = Math.max(0, Math.min(100, sp.getInt("artist_alpha", 100)));
            rv.setFloat(R.id.title, "setAlpha", ta / 100f);
            rv.setFloat(R.id.artist, "setAlpha", aa / 100f);
            float bodyAlpha = noSong
                    ? Math.max(0, Math.min(100, sp.getInt("empty_content_alpha", 100))) / 100f : 1f;
            rv.setFloat(R.id.body, "setAlpha", bodyAlpha);
        } catch (Throwable ignored) {}


        rv.setTextViewTextSize(R.id.title, TypedValue.COMPLEX_UNIT_SP, 13 * scale * titleFactor);
        rv.setTextViewTextSize(R.id.artist, TypedValue.COMPLEX_UNIT_SP, 10 * scale * artistFactor);
        // 歌词基础颜色：白/黑，或取色（莫奈色/封面色）的浅色与深色；alpha 保持原样
        int lyricStyle = Math.max(0, Math.min(5, sp.getInt("lyric_color_style", 0)));
        int lyricRgb;
        if (lyricStyle < 2) {
            lyricRgb = lyricStyle == 0 ? 0xFFFFFF : 0x000000;
        } else {
            boolean system = lyricStyle <= 3;
            boolean deep = lyricStyle == 3 || lyricStyle == 5;
            float lh;
            if (system) {
                float[] shsv = new float[3];
                android.graphics.Color.colorToHSV(readSystemAccent(), shsv);
                lh = shsv[0];
            } else {
                lh = hueIndex < 0 ? 30f : hueIndex * 360f / 128f;
            }
            float ls = system ? (deep ? 0.45f : 0.22f) : (deep ? 0.65f : 0.55f);
            float lv = system ? (deep ? 0.38f : 0.92f) : (deep ? 0.32f : 0.95f);
            lyricRgb = android.graphics.Color.HSVToColor(new float[]{lh, ls, lv}) & 0xFFFFFF;
        }
        try {
            for (int[] e : LYRIC_TEXT_COLORS) {
                int a = e[1] & 0xFF000000;
                rv.setTextColor(e[0], a | lyricRgb);
            }

        } catch (Throwable ignored) {}
        float prevF = fontFactor(sp.getInt("lyric_prev_scale", 100));
        float curF = fontFactor(sp.getInt("lyric_cur_scale", 100));
        float transF = fontFactor(sp.getInt("lyric_trans_scale", 100));
        float nextF = fontFactor(sp.getInt("lyric_next_scale", 100));
        rv.setTextViewTextSize(R.id.line_prev, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev2, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev3, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev9, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev10, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev11, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev12, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev13, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev14, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev15, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev16, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_next9, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next10, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next11, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next12, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next13, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next14, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next15, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next16, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_prev5, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev6, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev7, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_prev8, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_next5, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next6, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next7, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next8, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_prev4, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * prevF);
        rv.setTextViewTextSize(R.id.line_next, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next2, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next3, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_next4, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * nextF);
        rv.setTextViewTextSize(R.id.line_trans, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * transF);
        rv.setTextViewTextSize(R.id.line_trans_plain, TypedValue.COMPLEX_UNIT_SP, 11 * scale * lyricFactor * transF);
        rv.setTextViewTextSize(R.id.text_a, TypedValue.COMPLEX_UNIT_SP, 17 * scale * lyricFactor * curF);
        rv.setTextViewTextSize(R.id.text_b, TypedValue.COMPLEX_UNIT_SP, 17 * scale * lyricFactor * curF);
        // 行距：以 100 为默认，向上增大；歌名与歌手、歌词行之间一起变
        try {
            int lsPct = Math.max(100, Math.min(200, sp.getInt("line_spacing", 100)));
            int extra = Math.round((lsPct - 100) / 100f * 8 * getResources().getDisplayMetrics().density);
            if (extra > 0) {
                for (int id : rowIds) rv.setViewPadding(id, 0, extra / 2, 0, extra / 2);
                rv.setViewPadding(R.id.title, 0, 0, 0, extra);
                rv.setViewPadding(R.id.line_trans, 0, extra / 2, 0, extra / 2);
                rv.setViewPadding(R.id.line_trans_plain, 0, extra / 2, 0, extra / 2);
            } else {
                for (int id : rowIds) rv.setViewPadding(id, 0, 0, 0, 0);
                rv.setViewPadding(R.id.title, 0, 0, 0, 0);
                rv.setViewPadding(R.id.line_trans, 0, 0, 0, 0);
                rv.setViewPadding(R.id.line_trans_plain, 0, 0, 0, 0);
            }
        } catch (Throwable ignored) {}
        rv.setTextViewTextSize(R.id.glow_a, TypedValue.COMPLEX_UNIT_SP, 17 * scale * lyricFactor * curF);
        rv.setTextViewTextSize(R.id.glow_b, TypedValue.COMPLEX_UNIT_SP, 17 * scale * lyricFactor * curF);

        if (!flipInit) {
            rv.setTextViewText(R.id.text_a, italic(cur, itCurrent));
            rv.setTextViewText(R.id.glow_a, italic(cur, itCurrent));
            rv.setViewVisibility(R.id.layer_a, View.VISIBLE);
            rv.setViewVisibility(R.id.layer_b, View.GONE);
            flipInit = true;
            showingA = true;
        } else if (idx != lastIndex) {
            int layer = showingA ? R.id.layer_b : R.id.layer_a;
            int textId = showingA ? R.id.text_b : R.id.text_a;
            int glowId = showingA ? R.id.glow_b : R.id.glow_a;
            rv.setTextViewText(textId, italic(cur, itCurrent));
            rv.setTextViewText(glowId, italic(cur, itCurrent));
            rv.setViewVisibility(layer, View.VISIBLE);
            rv.setViewVisibility(showingA ? R.id.layer_a : R.id.layer_b, View.GONE);
            showingA = !showingA;
        } else {
            rv.setTextViewText(showingA ? R.id.text_a : R.id.text_b, italic(cur, itCurrent));
            rv.setTextViewText(showingA ? R.id.glow_a : R.id.glow_b, italic(cur, itCurrent));
        }
        lastIndex = idx;

        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        rv.setOnClickPendingIntent(R.id.root,
                PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), flags));
        boolean fullUpdate = fullUp;
        lastCap = cap;
        lastLayoutId = layoutId;

        for (int id : ids) {
            try {
                if (fullUpdate) mgr.updateAppWidget(id, rv);
                else mgr.partiallyUpdateAppWidget(id, rv);
            } catch (Throwable ignored) {}
        }
    }

    // ===== 3.3.8 防裁切容量检测（仅普通模式） =====
    private boolean audioVisibleNow(android.content.SharedPreferences rsp) {
        if (!rsp.getBoolean("audio_line_on", false)) return false;
        if (rsp.getBoolean("compact", false)) return false;
        int ps = lastPlayState;
        boolean playing = ps == android.media.session.PlaybackState.STATE_PLAYING
                || ps == android.media.session.PlaybackState.STATE_BUFFERING
                || ps == android.media.session.PlaybackState.STATE_CONNECTING;
        return rsp.getBoolean("audio_line_always", false) || playing;
    }

    private static float fontFactor(int percent) {
        return Math.max(0.3f, Math.min(2.5f, percent / 100f));
    }

    private static int getAudioHeightDp(android.content.SharedPreferences sp) {
        return Math.max(4, Math.min(20, sp.getInt("audio_line_height", 14)));
    }

    private static int getAudioTierDp(android.content.SharedPreferences sp) {
        int h = getAudioHeightDp(sp);
        return h <= 4 ? 4 : h <= 8 ? 8 : h <= 12 ? 12 : h <= 14 ? 14 : 20;
    }

    private static int getAudioTierId(int tier) {
        switch (tier) {
            case 4: return R.id.audio_line_h4;
            case 8: return R.id.audio_line_h8;
            case 12: return R.id.audio_line_h12;
            case 14: return R.id.audio_line_h14;
            default: return R.id.audio_line_h20;
        }
    }

    private static final class TextMeasure {
        final int heightPx;

        TextMeasure(int heightPx) { this.heightPx = heightPx; }
    }

    private final java.util.LinkedHashMap<String, TextMeasure> fitCache =
            new java.util.LinkedHashMap<String, TextMeasure>(64, 0.75f, true) {
                @Override protected boolean removeEldestEntry(
                        java.util.Map.Entry<String, TextMeasure> e) {
                    return size() > 256;
                }
            };

    private TextMeasure measureText(CharSequence text, float sp, int widthPx, int maxLines,
                                    boolean bold, int extraPx) {
        StringBuilder spanKey = new StringBuilder();
        if (text instanceof android.text.Spanned) {
            android.text.Spanned sp2 = (android.text.Spanned) text;
            for (Object o : sp2.getSpans(0, sp2.length(), Object.class)) {
                spanKey.append(o.getClass().getSimpleName()).append(':')
                        .append(sp2.getSpanStart(o)).append(':')
                        .append(sp2.getSpanEnd(o)).append(':')
                        .append(sp2.getSpanFlags(o)).append(';');
            }
        }
        String key = (text == null ? "" : text.toString()) + "|" + spanKey + "|" + sp + "|" + widthPx + "|"
                + maxLines + "|" + bold + "|" + extraPx + "|"
                + getResources().getConfiguration().fontScale + "|"
                + getResources().getDisplayMetrics().densityDpi;
        TextMeasure hit = fitCache.get(key);
        if (hit != null) return hit;
        TextMeasure r;
        try {
            android.widget.TextView tv = new android.widget.TextView(this);
            tv.setText(text == null ? "" : text);
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
            tv.setTypeface(android.graphics.Typeface.DEFAULT,
                    bold ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            tv.setIncludeFontPadding(true);
            tv.setSingleLine(false);
            tv.setMaxLines(Math.max(1, maxLines));
            tv.setEllipsize(null);
            tv.setLineSpacing(0f, 1f);
            tv.setPadding(0, extraPx, 0, extraPx);
            tv.measure(android.view.View.MeasureSpec.makeMeasureSpec(
                            Math.max(1, widthPx), android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(
                            0, android.view.View.MeasureSpec.UNSPECIFIED));
            r = new TextMeasure(tv.getMeasuredHeight());
        } catch (Throwable t) {
            r = new TextMeasure(Math.round(sp
                    * getResources().getDisplayMetrics().scaledDensity
                    * 1.25f * Math.max(1, maxLines)));
        }
        fitCache.put(key, r);
        return r;
    }

    /** 按 3.3.3 的分配规则模拟候选容量，返回真实总高度（px）。 */
    /** 中段均分，两端自动补足可用歌词。 */
    private static int[] getContextCounts(int rows, int idx, int n) {
        if (idx < 0 || idx >= n || rows <= 0) return new int[]{0, 0};
        int rem = Math.max(0, Math.min(24, rows));
        int upAvail = Math.min(16, idx);
        int downAvail = Math.min(16, n - idx - 1);
        int up = Math.min(rem / 2, upAvail);
        int down = Math.min(rem - up, downAvail);
        up = Math.min(rem - down, upAvail);
        return new int[]{up, down};
    }

    private int simulateHeight(int rows, String cur, String trans, String title, String artist,
                               Lyric lyric, int idx, int w, int contentWidthPx, float scale,
                               float titleFactor, float artistFactor, float lyricFactor,
                               android.content.SharedPreferences rsp, boolean songHasTrans,
                               boolean itTitle, boolean itArtist, boolean itPrev,
                               boolean itNext, boolean itTrans, boolean itCurrent,
                               boolean audioVisible) {
        float density = getResources().getDisplayMetrics().density;
        int widthPx = Math.max(1, contentWidthPx);
        float prevF = fontFactor(rsp.getInt("lyric_prev_scale", 100));
        float curF = fontFactor(rsp.getInt("lyric_cur_scale", 100));
        float transF = fontFactor(rsp.getInt("lyric_trans_scale", 100));
        float nextF = fontFactor(rsp.getInt("lyric_next_scale", 100));
        int lsPct = Math.max(100, Math.min(200, rsp.getInt("line_spacing", 100)));
        int extraPx = Math.round((lsPct - 100) / 100f * 8f * density);
        int rowPad = extraPx / 2;
        float titleSp = 13f * scale * titleFactor;
        float artistSp = 10f * scale * artistFactor;
        float curSp = 17f * scale * lyricFactor * curF;
        float prevSp = 11f * scale * lyricFactor * prevF;
        float nextSp = 11f * scale * lyricFactor * nextF;
        float transSp = 11f * scale * lyricFactor * transF;
        int margin1 = Math.round(2f * density);

        android.graphics.Paint mp = new android.graphics.Paint();
        mp.setTextSize(android.util.TypedValue.applyDimension(
                android.util.TypedValue.COMPLEX_UNIT_SP, 11 * scale,
                getResources().getDisplayMetrics()));
        float availW = dpToPx(w) - dpToPx(28);

        int total = 0;
        total += measureText(italic(title.isEmpty() ? "" : title, itTitle), titleSp,
                widthPx, 3, false, 0).heightPx;
        total += extraPx; // 实际渲染 title 的底部行距 padding
        total += measureText(italic(artist, itArtist), artistSp, widthPx, 3, false, 0).heightPx;
        int artistGap = Math.max(0, Math.min(30, rsp.getInt("artist_gap", 8)));
        int gapPx = Math.round(artistGap * density);
        total += gapPx;
        if (audioVisible) total += Math.round(getAudioTierDp(rsp) * density);

        int curNeed = lineCount(mp, cur, availW);
        // 普通模式下实际渲染 text_a/b 的 maxLines 固定为 8
        total += measureText(italic(cur, itCurrent), curSp, widthPx, 8, true, rowPad).heightPx
                + margin1;
        if (trans != null && !trans.isEmpty()) {
            total += measureText(italic(trans, itTrans), transSp, widthPx, 3, false, rowPad).heightPx
                    + margin1;
        } else {
            total += margin1; // 无翻译时翻译容器本身仍占 2dp margin
        }

        if (rows == 0) return total;
        int n = lyric == null ? 0 : lyric.lines.size();
        if (idx >= 0 && n > 0) {
            int[] counts = getContextCounts(rows, idx, n);
            int upCount = counts[0];
            int downCount = counts[1];
            for (int j = 0; j < upCount; j++) {
                String t = lyric.lines.get(idx - 1 - j).text;
                total += measureText(italic(t, itPrev), prevSp, widthPx, 8,
                        false, rowPad).heightPx;
                if (j == 0) total += margin1;
            }
            for (int j = 0; j < downCount; j++) {
                String t = lyric.lines.get(idx + 1 + j).text;
                total += measureText(italic(t, itNext), nextSp, widthPx, 8,
                        false, rowPad).heightPx;
                if (j <= 1) total += margin1;
            }
        }
        return total;
    }

    private int detectSafeRows(String cur, String trans, String title, String artist,
                               Lyric lyric, int idx, int w, int contentWidthPx,
                               int contentHeightPx, float scale,
                               float titleFactor, float artistFactor, float lyricFactor,
                               android.content.SharedPreferences rsp, boolean songHasTrans,
                               boolean itTitle, boolean itArtist, boolean itPrev,
                               boolean itNext, boolean itTrans, boolean itCurrent,
                               boolean audioVisible) {
        float density = getResources().getDisplayMetrics().density;
        int limitPx = Math.max(0, contentHeightPx - Math.round(1f * density));
        for (int cand = 24; cand >= 0; cand--) {
            int total = simulateHeight(cand, cur, trans, title, artist, lyric, idx, w,
                    contentWidthPx, scale, titleFactor, artistFactor, lyricFactor,
                    rsp, songHasTrans, itTitle, itArtist, itPrev, itNext, itTrans,
                    itCurrent, audioVisible);
            if (DEBUG_PERF) {
                android.util.Log.i("LyricCardAutoFit", "cand=" + cand + " cap=" + (cand + 1)
                        + " required=" + total + " available=" + limitPx
                        + " overflow=" + Math.max(0, total - limitPx));
            }
            if (total <= limitPx) return cand;
        }
        return 0;
    }

    private int clampRowsToFit(int rows, String cur, String trans, String title, String artist,
                               Lyric lyric, int idx, int w, int contentWidthPx,
                               int contentHeightPx, float scale,
                               float titleFactor, float artistFactor, float lyricFactor,
                               android.content.SharedPreferences rsp, boolean songHasTrans,
                               boolean itTitle, boolean itArtist, boolean itPrev,
                               boolean itNext, boolean itTrans, boolean itCurrent,
                               boolean audioVisible) {
        float density = getResources().getDisplayMetrics().density;
        int limitPx = Math.max(0, contentHeightPx - Math.round(1f * density));
        int r = Math.max(0, Math.min(24, rows));
        while (r > 0 && simulateHeight(r, cur, trans, title, artist, lyric, idx, w,
                contentWidthPx, scale, titleFactor, artistFactor, lyricFactor,
                rsp, songHasTrans, itTitle, itArtist, itPrev, itNext, itTrans,
                itCurrent, audioVisible) > limitPx) {
            r--;
        }
        return r;
    }

    /** 按卡片高度估算可放下的歌词行数（标题之外）。 */
    private int estimateRows(int hDp, float scale, boolean hasTrans) {
        float head = 13 * scale * 1.25f + 10 * scale * 1.2f + 8;
        float lineH = 17 * scale * 1.25f;
        float body = hDp - head - 16;
        int rows = (int) (body / lineH);
        if (rows >= 4) return 5;
        if (rows >= 2) return 3;
        return 1;
    }

    private static boolean hasCjk(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= 0x4E00 && c <= 0x9FFF) return true;
        }
        return false;
    }

    private String transFor(Lyric l, long time) {
        if (l.trans == null || l.trans.isEmpty()) return "";
        Lyric.Line best = null;
        long bestDelta = Long.MAX_VALUE;
        for (Lyric.Line t : l.trans) {
            long d = Math.abs(t.time - time);
            if (d < bestDelta) { bestDelta = d; best = t; }
        }
        if (best == null || bestDelta > 600) return "";
        return best.text;
    }
}
