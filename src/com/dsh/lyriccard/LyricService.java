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
    private static final String DIAG_TAG = "LyricCardDiag";
    private static volatile boolean diagEnabled = false;
    private long lastDiagPollAt = 0L;
    private long lastSkipDiagAt = 0L;
    private long lastPollDiagAt = 0L;
    private long lastSessionDiagAt = 0L;
    private int lastDiagSelectedIndex = -1;

    private void diagPoll() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastDiagPollAt < 1000L) return;
        lastDiagPollAt = now;
        boolean on;
        try {
            on = getSharedPreferences("settings", MODE_PRIVATE)
                    .getBoolean("developer_mode", false);
        } catch (Throwable t) {
            on = false;
        }
        if (!on && diagEnabled) {
            try { DiagnosticLog.clear(); } catch (Throwable ignored) {}
        }
        diagEnabled = on;
    }

    private void diag(String event, String detail) {
        if (!diagEnabled) return;
        try {
            String line = "event=" + event
                    + " t=" + SystemClock.elapsedRealtime()
                    + " th=" + Thread.currentThread().getName()
                    + (detail == null || detail.isEmpty() ? "" : " " + detail);
            DiagnosticLog.append(line);
            android.util.Log.d(DIAG_TAG, line);
        } catch (Throwable ignored) {}
    }

    private void diagRateLimited(String event, String detail, long windowMs) {
        if (!diagEnabled) return;
        long now = SystemClock.elapsedRealtime();
        if (now - lastPollDiagAt < windowMs) return;
        lastPollDiagAt = now;
        diag(event, detail);
    }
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
    private volatile java.util.List<MediaController> controllers =
            java.util.Collections.emptyList();
    private final ExecutorService io = Executors.newCachedThreadPool();
    private MediaSessionManager msm;
    private MediaSessionManager.OnActiveSessionsChangedListener sessionsListener;
    private volatile MediaSession.Token selectedSessionToken;
    private volatile long sessionsGeneration = 0L;
    private long readGeneration = 0L;
    private MediaSession.Token currentSessionToken;
    private String currentPlaybackPkg = "";
    private String currentSongIdentity = "";
    private boolean lyricFromBridge = false;
    private long appliedBridgeRevision = -1L;
    private long blockedBridgeRevision = -1L;
    private long playbackGeneration = 0L;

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
                            resetWidgetRetryCycle();
                            // 对齐方式要立刻跟着动，不能等下一个 250ms tick
                            if ("cover_color".equals(key)) {
                                requestAudioRefresh();
                            }
                            if (key != null && key.startsWith("audio_line_")) {
                                if ("audio_line_fps".equals(key) && diagEnabled) {
                                    int fps = getSharedPreferences("settings", MODE_PRIVATE)
                                            .getInt("audio_line_fps", 0);
                                    diag("AUDIO_FPS_CHANGED", "fps=" + fps);
                                }
                                requestAudioRefresh();
                                reconcileAudioLoop();
                            }
                            if ("compact".equals(key)) {
                                reconcileAudioLoop();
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
        resolveHomePackage();
        startLauncherWatcher();
        VisibilityService.onDesktopVisible = desktopResumeCallback;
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
        if (VisibilityService.onDesktopVisible == desktopResumeCallback) {
            VisibilityService.onDesktopVisible = null;
        }
        lyricServiceDestroyed = true;
        readGeneration++;
        reloadSessionsOnResume = false;
        playbackGeneration++;
        selectedSessionToken = null;
        currentSessionToken = null;
        currentPlaybackPkg = "";
        currentSongIdentity = "";
        controllers = java.util.Collections.emptyList();
        playerLyricCache.clear();
        currentSongDurationMs = 0L;
        lyricFromPlayerCache = false;
        appliedBridgePkg = "";
        blockedBridgePkg = "";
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
        if (msm != null && sessionsListener != null) return;
        if (!hasNotificationAccess()) {
            notifyStatus("需要通知使用权", "打开 LyricCard 完成授权");
            return;
        }
        MediaSessionManager manager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
        if (manager == null) return;
        final ComponentName cn = new ComponentName(this, MediaListener.class);
        MediaSessionManager.OnActiveSessionsChangedListener listener =
                new MediaSessionManager.OnActiveSessionsChangedListener() {
                    @Override public void onActiveSessionsChanged(List<MediaController> list) {
                        if (!lyricServiceDestroyed && sessionsListener == this) {
                            syncSessions(list);
                        }
                    }
                };
        try {
            manager.addOnActiveSessionsChangedListener(listener, cn, main);
            msm = manager;
            sessionsListener = listener;
            reloadSessionsOnResume = true;
        } catch (SecurityException e) {
            msm = null;
            sessionsListener = null;
            notifyStatus("通知使用权未生效", "请在系统设置中重新授权");
        } catch (Exception ignored) {
            msm = null;
            sessionsListener = null;
        }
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
        java.util.ArrayList<MediaController> next = new java.util.ArrayList<>();
        java.util.HashSet<MediaSession.Token> seen = new java.util.HashSet<>();
        if (list != null) {
            for (MediaController c : list) {
                if (c == null || isIgnoredSession(c)) continue;
                MediaSession.Token token = c.getSessionToken();
                if (seen.add(token)) next.add(c);
            }
        }
        controllers = java.util.Collections.unmodifiableList(next);
        sessionsGeneration++;
        if (diagEnabled) {
            StringBuilder sb = new StringBuilder("count=").append(next.size())
                    .append(" gen=").append(sessionsGeneration);
            for (MediaController c : next) {
                try {
                    sb.append(" pkg=").append(c.getPackageName());
                } catch (Throwable ignored) {}
            }
            diag("SESSION_LIST", sb.toString());
        }
    }

    private static int playbackRank(int state) {
        switch (state) {
            case android.media.session.PlaybackState.STATE_PLAYING:
                return 4;
            case android.media.session.PlaybackState.STATE_BUFFERING:
            case android.media.session.PlaybackState.STATE_CONNECTING:
                return 3;
            case android.media.session.PlaybackState.STATE_PAUSED:
            case android.media.session.PlaybackState.STATE_FAST_FORWARDING:
            case android.media.session.PlaybackState.STATE_REWINDING:
                return 2;
            default:
                return 0;
        }
    }

    private static final class SelectedSession {
        final MediaController controller;
        final android.media.session.PlaybackState state;

        SelectedSession(MediaController controller,
                        android.media.session.PlaybackState state) {
            this.controller = controller;
            this.state = state;
        }
    }

    private SelectedSession selectSession(java.util.List<MediaController> list,
                                          MediaSession.Token previousToken) {
        MediaController best = null;
        android.media.session.PlaybackState bestState = null;
        int bestRank = 0;
        long bestAt = -1L;
        for (MediaController c : list) {
            try {
                android.media.session.PlaybackState ps = c.getPlaybackState();
                if (ps == null) continue;
                int rank = playbackRank(ps.getState());
                if (rank == 0) continue;
                long at = ps.getLastPositionUpdateTime();
                boolean same = previousToken != null
                        && previousToken.equals(c.getSessionToken());
                boolean bestSame = best != null && previousToken != null
                        && previousToken.equals(best.getSessionToken());
                boolean better = best == null || rank > bestRank;
                if (!better && rank == bestRank) {
                    if (rank >= 3) {
                        better = at > bestAt || (at == bestAt && same && !bestSame);
                    } else {
                        better = same && !bestSame;
                    }
                }
                if (better) {
                    best = c;
                    bestState = ps;
                    bestRank = rank;
                    bestAt = at;
                }
            } catch (Throwable ignored) {}
        }
        if (diagEnabled) {
            if (best == null) {
                diag("SESSION_EMPTY", "gen=" + sessionsGeneration);
            } else {
                try {
                    int index = list.indexOf(best);
                    boolean switched = index != lastDiagSelectedIndex;
                    diag("SESSION_SELECTED", "pkg=" + best.getPackageName()
                            + " state=" + (bestState == null ? -1 : bestState.getState())
                            + " index=" + index + " gen=" + sessionsGeneration
                            + " switched=" + switched);
                    if (switched && lastDiagSelectedIndex >= 0) {
                        diag("SESSION_SWITCH", "from=" + lastDiagSelectedIndex
                                + " to=" + index + " pkg=" + best.getPackageName());
                    }
                    lastDiagSelectedIndex = index;
                } catch (Throwable ignored) {}
            }
        }
        return best == null ? null : new SelectedSession(best, bestState);
    }

    private volatile long launcherCheckedAt = 0L;
    private boolean desktopSuspended = false;
    private boolean reloadSessionsOnResume = false;

    private boolean desktopVisible(android.content.SharedPreferences ps) {
        boolean pauseRoot = ps.getBoolean("pause_root", false);
        boolean pauseUsage = ps.getBoolean("pause_usage", false);
        if (!pauseRoot && !pauseUsage) return true;
        if (!pauseRoot) return launcherFg;
        long now = SystemClock.elapsedRealtime();
        long eventAt = VisibilityService.lastEventAt;
        boolean fresh = eventAt > 0L && now - eventAt < 15000L;
        if (!fresh) return launcherFg;
        if (VisibilityService.lspVisible) return true;
        return launcherCheckedAt > eventAt && launcherFg;
    }

    private void resumeDesktopRefresh() {
        if (!running || lyricServiceDestroyed) return;
        diag("RESUME_REQUEST", "suspended=" + desktopSuspended);
        resetWidgetRetryCycle();
        desktopSuspended = false;
        reconcileAudioLoop();
        reloadSessionsOnResume = true;
        readGeneration++;
        reading = false;
        lastPushKey = "";
        lastWidgetAt = 0L;
        lastIndex = -2;
        forceRefresh = true;
        main.removeCallbacks(tick);
        main.post(tick);
        requestAudioRefresh();
    }

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            diagPoll();
            android.content.SharedPreferences ps = getSharedPreferences("settings", MODE_PRIVATE);
            boolean visible = desktopVisible(ps);
            if (diagEnabled) {
                diagRateLimited("MEDIA_POLL", "visible=" + visible
                        + " force=" + forceRefresh
                        + " suspended=" + desktopSuspended, 1000L);
            }
            if (!visible && !forceRefresh) {
                if (!desktopSuspended) {
                    desktopSuspended = true;
                    reconcileAudioLoop();
                    diag("PAUSE_ENTER", "pauseRoot=" + ps.getBoolean("pause_root", false)
                            + " pauseUsage=" + ps.getBoolean("pause_usage", false)
                            + " launcherFg=" + launcherFg);
                    reloadSessionsOnResume = false;
                    readGeneration++;
                    reading = false;
                }
                main.postDelayed(this, 250L);
                return;
            }
            if (visible && desktopSuspended) {
                desktopSuspended = false;
                resetWidgetRetryCycle();
                reconcileAudioLoop();
                diag("PAUSE_EXIT", "visible=true");
                reloadSessionsOnResume = true;
                readGeneration++;
                reading = false;
                lastPushKey = "";
                lastWidgetAt = 0L;
                lastIndex = -2;
                requestAudioRefresh();
            }
            forceRefresh = false;
            long now = SystemClock.elapsedRealtime();
            long gap = lastTickAt == 0 ? 0 : now - lastTickAt;
            lastTickAt = now;
            if (gap > 1500L) dbg("tickGap " + gap);
            try { refresh(); } catch (Exception ignored) {}
            main.postDelayed(this, TICK_MS);
        }
    };

    private final Runnable desktopResumeCallback = new Runnable() {
        @Override public void run() {
            if (!running || lyricServiceDestroyed) return;
            android.content.SharedPreferences ps = getSharedPreferences("settings", MODE_PRIVATE);
            boolean pauseEnabled = ps.getBoolean("pause_root", false)
                    || ps.getBoolean("pause_usage", false);
            if (pauseEnabled && desktopSuspended && desktopVisible(ps)) {
                resumeDesktopRefresh();
            }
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
                    int newW = i.getIntExtra("w", 0);
                    int newH = i.getIntExtra("h", 0);
                    int newCW = i.getIntExtra("cw", 0);
                    int newCH = i.getIntExtra("ch", 0);
                    boolean changed = sizeW != newW || sizeH != newH
                            || contentRootWidthPx != newCW
                            || contentRootHeightPx != newCH;
                    sizeW = newW;
                    sizeH = newH;
                    contentRootWidthPx = newCW;
                    contentRootHeightPx = newCH;
                    if (changed) {
                        fitCache.clear();
                        lastPushKey = "";
                        lastWidgetAt = 0L;
                        resetWidgetRetryCycle();
                    }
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
                            long nowMs = SystemClock.elapsedRealtime();
                            long eventAt = VisibilityService.lastEventAt;
                            boolean fresh = eventAt > 0L && nowMs - eventAt < 15000L;
                            if (fresh && VisibilityService.lspVisible) {
                                launcherFg = true;
                            } else {
                                if (rootState == -1
                                        || (rootState == 0 && nowMs - lastRootCheck > 30000L)) {
                                    lastRootCheck = nowMs;
                                    rootState = checkRoot();
                                }
                                long checkStartedAt = SystemClock.elapsedRealtime();
                                boolean result = rootState == 1
                                        ? isLauncherTopByRoot() : isLauncherForeground();
                                if (VisibilityService.lastEventAt <= checkStartedAt) {
                                    launcherFg = result;
                                    launcherCheckedAt = checkStartedAt;
                                }
                            }
                        } else if (useUsage) {
                            launcherFg = isLauncherForeground();
                            launcherCheckedAt = SystemClock.elapsedRealtime();
                        } else {
                            launcherFg = true;
                            launcherCheckedAt = SystemClock.elapsedRealtime();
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

    private volatile String homePackage = "";

    private void resolveHomePackage() {
        try {
            Intent intent = new Intent(Intent.ACTION_MAIN);
            intent.addCategory(Intent.CATEGORY_HOME);
            android.content.pm.ResolveInfo info = getPackageManager().resolveActivity(
                    intent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
            if (info != null && info.activityInfo != null) {
                homePackage = info.activityInfo.packageName;
            }
        } catch (Throwable ignored) {}
    }

    private boolean isHomeComponent(String line) {
        if (line == null) return false;
        String pkg = homePackage;
        if (pkg != null && !pkg.isEmpty() && line.contains(pkg + "/")) return true;
        return line.contains("com.android.launcher/");
    }

    private boolean isLauncherTopByRoot() {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c",
                    "dumpsys activity activities | grep -E "
                            + "'ResumedActivity|mResumedActivity|topResumedActivity'"});
            boolean found = false;
            boolean home = false;
            try (java.io.BufferedReader r = new java.io.BufferedReader(
                    new java.io.InputStreamReader(p.getInputStream()))) {
                String line;
                while ((line = r.readLine()) != null) {
                    if (!line.contains("/")) continue;
                    found = true;
                    if (isHomeComponent(line)) home = true;
                }
            }
            int exit = p.waitFor();
            if (exit != 0 || !found) return isLauncherForeground();
            return home;
        } catch (Throwable ignored) {
            return isLauncherForeground();
        } finally {
            if (p != null) p.destroy();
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
            return "com.android.launcher".equals(last)
                    || (!homePackage.isEmpty() && homePackage.equals(last));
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
        MediaSession.Token sessionToken;
        long sessionGeneration;
        boolean valid = false;
    }

    /** MediaController 的 Binder 调用在播放器卡顿时会阻塞，绝不能放主线程。 */
    private void readState(Snapshot s) {
        s.sessionGeneration = sessionsGeneration;
        java.util.List<MediaController> list = controllers;
        SelectedSession selected = selectSession(list, selectedSessionToken);
        if (selected == null) {
            s.valid = true;
            return;
        }
        MediaController act = selected.controller;
        android.media.session.PlaybackState ps = selected.state;
        try {
            s.sessionToken = act.getSessionToken();
            s.playbackPkg = nz(act.getPackageName());
        } catch (Throwable ignored) {}
        if (act != null) {
            MediaMetadata md = act.getMetadata();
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
            if (ps != null) {
                s.st = ps.getState();
                s.pos = ps.getPosition();
                float speed = ps.getPlaybackSpeed() > 0 ? ps.getPlaybackSpeed() : 1f;
                if (s.st == PlaybackState.STATE_PLAYING) {
                    s.pos += (long) ((SystemClock.elapsedRealtime() - ps.getLastPositionUpdateTime()) * speed);
                }
            }
        }
        s.pos = Math.max(0L, s.pos);
        s.valid = true;
    }

    private void refresh() {
        if (!enabled() || lyricServiceDestroyed) return;
        if (reading) {
            if (SystemClock.elapsedRealtime() - readingAt < 3000L) return;
            reading = false;
        }
        reading = true;
        readingAt = SystemClock.elapsedRealtime();
        ensureMediaListener();
        final long generation = ++readGeneration;
        final boolean reload = reloadSessionsOnResume && msm != null;
        final MediaSessionManager manager = msm;
        final long sessionVersion = sessionsGeneration;
        final ComponentName cn = new ComponentName(this, MediaListener.class);
        if (reload) reloadSessionsOnResume = false;
        try {
            io.execute(new Runnable() {
                @Override public void run() {
                    if (reload) {
                        List<MediaController> result = null;
                        boolean success = false;
                        try {
                            result = manager.getActiveSessions(cn);
                            success = result != null;
                        } catch (Exception ignored) {}
                        final List<MediaController> freshList = result;
                        final boolean loaded = success;
                        main.post(new Runnable() {
                            @Override public void run() {
                                if (lyricServiceDestroyed || !running) return;
                                if (generation != readGeneration) return;
                                reading = false;
                                if (desktopSuspended) return;
                                if (manager != msm) return;
                                if (loaded && sessionVersion == sessionsGeneration) {
                                    syncSessions(freshList);
                                }
                                lastPushKey = "";
                                lastWidgetAt = 0L;
                                refresh();
                            }
                        });
                        return;
                    }
                    final Snapshot snap = new Snapshot();
                    try { readState(snap); } catch (Throwable ignored) {}
                    main.post(new Runnable() {
                        @Override public void run() {
                            if (lyricServiceDestroyed) return;
                            if (generation != readGeneration) return;
                            reading = false;
                            if (!snap.valid) return;
                            if (snap.sessionGeneration != sessionsGeneration) return;
                            try { applySnapshot(snap); } catch (Throwable ignored) {}
                        }
                    });
                }
            });
        } catch (java.util.concurrent.RejectedExecutionException e) {
            if (generation == readGeneration) {
                reading = false;
                if (reload) reloadSessionsOnResume = true;
            }
        }
    }

    private static String normalizeSongText(String value) {
        if (value == null) return "";
        return java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
                .trim().replaceAll("\\s+", " ")
                .toLowerCase(java.util.Locale.ROOT);
    }

    private static String songIdentity(String t, String a) {
        return normalizeSongText(t) + "\u0001" + normalizeSongText(a);
    }

    private static boolean bridgeMatchesSong(Snapshot snap, LyriconBridge.SongSnapshot song) {
        if (snap == null || snap.sessionToken == null || song == null
                || song.lyric == null || song.lyric.isEmpty()) return false;
        String mediaTitle = normalizeSongText(snap.t);
        String bridgeTitle = normalizeSongText(song.title);
        if (mediaTitle.isEmpty() || bridgeTitle.isEmpty()
                || !mediaTitle.equals(bridgeTitle)) return false;
        String mediaArtist = normalizeSongText(snap.a);
        String bridgeArtist = normalizeSongText(song.artist);
        if (!mediaArtist.isEmpty() && !bridgeArtist.isEmpty()
                && !mediaArtist.equals(bridgeArtist)) return false;
        return true;
    }

    private static final int PLAYER_LYRIC_CACHE_MAX = 8;

    private static final class PlayerLyricEntry {
        final String identity;
        final long durationMs;
        final Lyric lyric;
        final boolean fromBridge;

        PlayerLyricEntry(String identity, long durationMs, Lyric lyric, boolean fromBridge) {
            this.identity = identity;
            this.durationMs = durationMs;
            this.lyric = lyric;
            this.fromBridge = fromBridge;
        }
    }

    private final java.util.LinkedHashMap<String, PlayerLyricEntry> playerLyricCache =
            new java.util.LinkedHashMap<String, PlayerLyricEntry>(8, 0.75f, true) {
                @Override protected boolean removeEldestEntry(
                        java.util.Map.Entry<String, PlayerLyricEntry> eldest) {
                    return size() > PLAYER_LYRIC_CACHE_MAX;
                }
            };

    private long currentSongDurationMs = 0L;
    private boolean lyricFromPlayerCache = false;
    private String appliedBridgePkg = "";
    private String blockedBridgePkg = "";

    private void rememberCurrentLyric() {
        if (currentSessionToken == null || currentPlaybackPkg.isEmpty()
                || currentSongIdentity.isEmpty() || title == null
                || title.trim().isEmpty() || lyric == null || lyric.isEmpty()
                || lyricIsProviderLine || lyric.lines.size() < 2) {
            return;
        }
        PlayerLyricEntry old = playerLyricCache.get(currentPlaybackPkg);
        if (old != null && old.lyric == lyric
                && old.identity.equals(currentSongIdentity)
                && old.durationMs == currentSongDurationMs) {
            return;
        }
        playerLyricCache.put(currentPlaybackPkg,
                new PlayerLyricEntry(currentSongIdentity, currentSongDurationMs, lyric,
                        lyricFromBridge
                                || (lyricFromPlayerCache && old != null && old.fromBridge)));
    }

    private PlayerLyricEntry findPlayerLyric(String pkg, String identity, long durationMs) {
        if (pkg == null || pkg.isEmpty() || identity == null || identity.isEmpty()) return null;
        PlayerLyricEntry entry = playerLyricCache.get(pkg);
        if (entry == null || !entry.identity.equals(identity)
                || entry.lyric == null || entry.lyric.isEmpty()) {
            return null;
        }
        if (entry.durationMs > 0L && durationMs > 0L
                && Math.abs(entry.durationMs - durationMs) > 2000L) {
            return null;
        }
        return entry;
    }

    private void resetSongState(long position) {
        playbackGeneration++;
        lyricFromPlayerCache = false;
        appliedBridgePkg = "";
        currentSongDurationMs = 0L;
        cancelOnlineFetch();
        lyric = null;
        lyricKey = "";
        providerLine = null;
        lyricIsProviderLine = false;
        lyricFromBridge = false;
        appliedBridgeRevision = -1L;
        lastFetchTry = 0L;
        lastPos = Math.max(0L, position);
        lastIndex = -2;
        lastCur = "";
        flipInit = false;
        showingA = true;
        lastPushKey = "";
        lastWidgetAt = 0L;
    }

    private void applySnapshot(Snapshot snap) {
        String t = nz(snap.t);
        String a = nz(snap.a);
        long pos = Math.max(0L, snap.pos);
        int st = snap.st;
        String lyricInfo = snap.lyricInfo;
        String newProviderLine = snap.providerLine;
        android.graphics.Bitmap art = snap.art;
        LyriconBridge bridge = LyriconBridge.get(this);
        LyriconBridge.SongSnapshot bridgeSong = bridge.getSongSnapshot();
        boolean noSession = snap.sessionToken == null
                || st == PlaybackState.STATE_NONE
                || st == PlaybackState.STATE_STOPPED
                || st == PlaybackState.STATE_ERROR;
        MediaSession.Token newToken = noSession ? null : snap.sessionToken;
        String newPkg = noSession ? "" : nz(snap.playbackPkg);
        if (noSession) {
            t = "";
            a = "";
            lyricInfo = null;
            newProviderLine = null;
            art = null;
            pos = 0L;
        }
        String identity = songIdentity(t, a);
        boolean sessionChanged = !java.util.Objects.equals(currentSessionToken, newToken)
                || !currentPlaybackPkg.equals(newPkg);
        boolean songChanged = sessionChanged || !currentSongIdentity.equals(identity);
        if (diagEnabled) {
            diag(songChanged ? "TRACK_CHANGED" : "TRACK_UNCHANGED",
                    "pkg=" + newPkg + " t=" + t + " a=" + a
                            + " dur=" + snap.durationMs + " pos=" + pos
                            + " sessionChanged=" + sessionChanged);
        }
        if (songChanged) {
            rememberCurrentLyric();
            reconcileAudioLoop();
        }
        if (sessionChanged) {
            if (lyricFromBridge && bridgeSong.revision == appliedBridgeRevision) {
                blockedBridgeRevision = bridgeSong.revision;
                blockedBridgePkg = appliedBridgePkg;
            }
            lastArtGen = Integer.MIN_VALUE;
        }
        if (songChanged) resetSongState(pos);
        currentSessionToken = newToken;
        selectedSessionToken = newToken;
        currentPlaybackPkg = newPkg;
        currentSongIdentity = identity;
        if (snap.durationMs > 0L || songChanged) {
            currentSongDurationMs = Math.max(0L, snap.durationMs);
        }
        int prevPlayState = lastPlayState;
        lastPlayState = st;
        if (st != prevPlayState) {
            requestAudioRefresh();
            reconcileAudioLoop();
        }
        providerLine = newProviderLine;
        boolean blockedForOtherPlayer = bridgeSong.revision == blockedBridgeRevision
                && !newPkg.equals(blockedBridgePkg);
        boolean bridgeMatches = !noSession && bridge.isConnected()
                && !blockedForOtherPlayer
                && bridgeMatchesSong(snap, bridgeSong);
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
            dbg("t=" + t + " infoLen=" + (lyricInfo == null ? -1 : lyricInfo.length())
                    + " bridge=" + (bridgeSong.lyric == null ? 0 : bridgeSong.lyric.lines.size())
                    + "/" + (bridge.isConnected() ? 1 : 0));
        }

        String key = playbackGeneration + "\u0001" + currentPlaybackPkg + "\u0001"
                + t + "\u0001" + a + "\u0001"
                + (lyricInfo == null ? "" : lyricInfo.hashCode());
        boolean sourceChanged = false;
        PlayerLyricEntry restoreEntry = noSession ? null
                : findPlayerLyric(newPkg, identity, snap.durationMs);
        if (!bridgeMatches && lyricFromBridge) {
            rememberCurrentLyric();
            lyric = null;
            lyricKey = "";
            lyricFromBridge = false;
            lyricFromPlayerCache = false;
            appliedBridgeRevision = -1L;
            appliedBridgePkg = "";
            lyricIsProviderLine = false;
            lastFetchTry = 0L;
            lastIndex = -2;
            flipInit = false;
            showingA = true;
            lastPushKey = "";
            sourceChanged = true;
            restoreEntry = findPlayerLyric(newPkg, identity, snap.durationMs);
        }
        if (bridgeMatches) {
            if (!lyricFromBridge || appliedBridgeRevision != bridgeSong.revision) {
                cancelOnlineFetch();
                lyric = bridgeSong.lyric;
                lyricFromBridge = true;
                lyricFromPlayerCache = false;
                appliedBridgePkg = newPkg;
                appliedBridgeRevision = bridgeSong.revision;
                lyricIsProviderLine = false;
                lastIndex = -2;
                flipInit = false;
                showingA = true;
                lastPushKey = "";
                sourceChanged = true;
            }
            lyricKey = key;
        } else if (!key.equals(lyricKey)) {
            if (diagEnabled) diag("LYRIC_SOURCE_CHANGED",
                    "bridge=" + bridgeMatches + " pkg=" + newPkg);
            lyricKey = key;
            lastIndex = -2;
            flipInit = false;
            showingA = true;
            lyric = null;
            lyricIsProviderLine = false;
            lyricFromBridge = false;
            lyricFromPlayerCache = false;
            appliedBridgePkg = "";
            appliedBridgeRevision = -1L;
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
            if (lyric == null && restoreEntry != null) {
                if (diagEnabled) diag("LYRIC_CACHE_HIT",
                        "pkg=" + newPkg + " identity=" + identity);
                cancelOnlineFetch();
                lyric = restoreEntry.lyric;
                lyricFromBridge = false;
                lyricFromPlayerCache = true;
                lyricIsProviderLine = false;
                appliedBridgeRevision = -1L;
                appliedBridgePkg = "";
                lastIndex = -2;
                flipInit = false;
                showingA = true;
                lastPushKey = "";
                sourceChanged = true;
            }
            if (lyric == null && providerLine != null) {
                lyric = providerSingleLine(providerLine);
                lyricIsProviderLine = true;
            }
            if ((lyric == null || lyricIsProviderLine) && !t.isEmpty() && onlineEnabled()) {
                fetchOnline(t, a, snap.durationMs, key, lyricInfo, snap.playbackPkg);
            }
        } else if (providerLine != null && (lyric == null || lyricIsProviderLine)) {
            if (lyric == null || lyric.lines.isEmpty()
                    || !providerLine.equals(lyric.lines.get(0).text)) {
                lyric = providerSingleLine(providerLine);
                lyricIsProviderLine = true;
            }
        }

        if ((lyric == null || lyricIsProviderLine) && !t.isEmpty() && onlineEnabled()
                && SystemClock.elapsedRealtime() - lastFetchTry > 15000) {
            lastFetchTry = SystemClock.elapsedRealtime();
            fetchOnline(t, a, snap.durationMs, key, lyricInfo, snap.playbackPkg);
        }

        if (!noSession) {
            rememberCurrentLyric();
        }
        if (songChanged || sourceChanged) {
            resetWidgetRetryCycle();
            lastPos = pos;
            lastIndex = -2;
            lastCur = "";
            flipInit = false;
            showingA = true;
            lastPushKey = "";
        }
        long displayPos;
        if (noSession) {
            lastPos = 0L;
            displayPos = 0L;
        } else if (songChanged || st == PlaybackState.STATE_PLAYING) {
            lastPos = pos;
            displayPos = pos;
        } else {
            displayPos = lastPos;
        }

        long now = SystemClock.elapsedRealtime();
        if (songChanged || sourceChanged || now - lastWidgetAt >= WIDGET_MS) {
            if (songChanged || sourceChanged) lastPushKey = "";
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
        if (currentSessionToken == null || lyricFromBridge) return;
        final long requestPlaybackGeneration = playbackGeneration;
        final MediaSession.Token requestSession = currentSessionToken;
        final String requestPkg = currentPlaybackPkg;
        final String requestKey = requestPlaybackGeneration + "\u0001"
                + nz(pkg) + "\u0001" + t + "\u0001" + a + "\u0001"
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
                            if (requestPlaybackGeneration != playbackGeneration) return;
                            if (!java.util.Objects.equals(requestSession, currentSessionToken)) return;
                            if (!requestPkg.equals(currentPlaybackPkg)) return;
                            if (!onlineEnabled()) return;
                            if (!key.equals(lyricKey)) return;
                            if (lyricFromBridge) return;
                            if (lyric != null && !lyric.isEmpty() && !lyricIsProviderLine) return;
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
                            lyricFromBridge = false;
                            lyricFromPlayerCache = false;
                            appliedBridgeRevision = -1L;
                            lyricIsProviderLine = false;
                            lastIndex = -2;
                            flipInit = false;
                            lastPushKey = "";
                            rememberCurrentLyric();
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
    private static long audioFrameMs(android.content.SharedPreferences sp) {
        int fps = sp.getInt("audio_line_fps", 0);
        if (fps == 30) return 33L;
        if (fps == 60) return 17L;
        return 40L;
    }

    private boolean shouldScheduleAudio() {
        if (audioLoopDestroyed) return false;
        android.content.SharedPreferences sp = getSharedPreferences("settings", MODE_PRIVATE);
        if (!sp.getBoolean("audio_line_on", false)) return false;
        if (sp.getBoolean("compact", false)) return false;
        if (desktopSuspended) return false;
        if (!desktopVisible(sp)) return false;
        if (title == null || title.isEmpty()) return false;
        if (lastPlayState != android.media.session.PlaybackState.STATE_PLAYING) return false;
        try {
            android.appwidget.AppWidgetManager mgr =
                    android.appwidget.AppWidgetManager.getInstance(this);
            int[] ids = getAudioWidgetIds(mgr, false);
            return ids != null && ids.length > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private final Runnable audioTick = new Runnable() {
        @Override public void run() {
            audioLoopScheduled = false;
            if (!shouldScheduleAudio()) return;
            try { updateAudioLine(); } catch (Throwable ignored) {}
            if (shouldScheduleAudio()) {
                audioLoopScheduled = true;
                android.content.SharedPreferences sp =
                        getSharedPreferences("settings", MODE_PRIVATE);
                audioHandler.postDelayed(this, audioFrameMs(sp));
            }
        }
    };

    private final Runnable reconcileAudioTask = new Runnable() {
        @Override public void run() {
            if (!shouldScheduleAudio()) {
                if (audioLoopScheduled && diagEnabled) {
                    diagRateLimited("AUDIO_LOOP_STOP",
                            "state=" + lastPlayState + " suspended=" + desktopSuspended, 1000L);
                }
                audioHandler.removeCallbacks(audioTick);
                audioLoopScheduled = false;
                return;
            }
            if (!audioLoopScheduled) {
                audioLoopScheduled = true;
                if (diagEnabled) {
                    android.content.SharedPreferences sp =
                            getSharedPreferences("settings", MODE_PRIVATE);
                    diag("AUDIO_LOOP_START", "state=" + lastPlayState
                            + " fps=" + sp.getInt("audio_line_fps", 0));
                }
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
        boolean visible2 = desktopVisible(sp);
        if (!visible2) return;
        int pst2 = lastPlayState;
        boolean playing2 = pst2 == android.media.session.PlaybackState.STATE_PLAYING;
        boolean songAlive = pst2 == android.media.session.PlaybackState.STATE_PLAYING
                || pst2 == android.media.session.PlaybackState.STATE_PAUSED
                || pst2 == android.media.session.PlaybackState.STATE_BUFFERING
                || pst2 == android.media.session.PlaybackState.STATE_CONNECTING;
        boolean hasSong = title != null && !title.isEmpty();
        boolean visibleAudio = sp.getBoolean("audio_line_always", false)
                || (songAlive && hasSong);
        if (!visibleAudio) return;
        if (!force && !playing2) return;
        AppWidgetManager mgr = AppWidgetManager.getInstance(this);
        int[] ids = getAudioWidgetIds(mgr, force);
        if (ids == null || ids.length == 0) {
            if (diagEnabled) diag("WIDGET_PUSH_SKIPPED", "reason=NO_WIDGETS");
            return;
        }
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
        int fpsNow = sp.getInt("audio_line_fps", 0);
        float dt = fpsNow == 30 ? 33f : fpsNow == 60 ? 17f : 40f;
        float ratio = dt / 40f;
        float targetProbability = (float) (1.0 - Math.pow(0.88, ratio));
        float smoothing = (float) (1.0 - Math.pow(0.72, ratio));
        int pstAnim = lastPlayState;
        boolean animating = pstAnim == android.media.session.PlaybackState.STATE_PLAYING;
        if (animating) {
            for (int i = 0; i < bars; i++) {
                if (Math.random() < targetProbability) audioTargets[i] = (float) Math.random();
                audioAmps[i] += (audioTargets[i] - audioAmps[i]) * smoothing;
            }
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
        } catch (Throwable t) {
            if (diagEnabled) diagRateLimited("AUDIO_PUSH_ERROR",
                    "type=" + t.getClass().getSimpleName(), 1000L);
        }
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
    private boolean widgetPushPending = false;
    private boolean widgetForceFull = false;
    private int widgetRetryCount = 0;
    private long widgetRetryAt = 0L;
    private boolean widgetRetryExhausted = false;
    private String widgetFailedKey = "";
    private int lastPartialId = View.NO_ID;
    private int lastPartialMax = 8;

    private void pushWidget(long pos) {
        if (diagEnabled) diag("WIDGET_PUSH_REQUEST", "pos=" + pos);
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

                + "|" + lastPartialId + ":" + lastPartialMax
                + "|" + csp.getBoolean("bg", true) + "|" + csp.getBoolean("bg_tinted", false)
                + "|" + csp.getBoolean("bg_tint_dark", false) + "|" + csp.getBoolean("bg_tint_light", false);
        long nowPush = SystemClock.elapsedRealtime();
        if (widgetPushPending && widgetRetryExhausted && !widgetForceFull) {
            if (diagEnabled) diagRateLimited("WIDGET_PUSH_SKIPPED",
                    "reason=RETRY_EXHAUSTED pos=" + pos, 1000L);
            return;
        }
        if (widgetPushPending && !widgetForceFull
                && widgetRetryAt > 0L && nowPush < widgetRetryAt) {
            if (diagEnabled) diagRateLimited("WIDGET_PUSH_SKIPPED",
                    "reason=RETRY_BACKOFF remain=" + (widgetRetryAt - nowPush), 1000L);
            return;
        }
        boolean pendingRetry = widgetPushPending;
        if (!pendingRetry && cacheKey.equals(lastPushKey)) {
            if (diagEnabled) diagRateLimited("WIDGET_PUSH_SKIPPED",
                    "reason=CACHE_KEY pos=" + pos, 1000L);
            return;
        }
        if (pendingRetry && diagEnabled) {
            diag("WIDGET_RETRY_BEGIN", "retry=" + widgetRetryCount
                    + " forceFull=" + widgetForceFull);
        }
        AppWidgetManager mgr;
        int[] ids;
        try {
            mgr = AppWidgetManager.getInstance(this);
            ids = mgr.getAppWidgetIds(new ComponentName(this, LyricWidgetProvider.class));
        } catch (Throwable t) {
            scheduleWidgetRetry(cacheKey, false);
            if (diagEnabled) diag("WIDGET_PUSH_ERROR", "type=" + t.getClass().getSimpleName());
            return;
        }
        if (ids == null || ids.length == 0) {
            if (diagEnabled) diag("WIDGET_PUSH_SKIPPED", "reason=NO_WIDGETS");
            scheduleWidgetRetry(cacheKey, false);
            return;
        }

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
        ensureFitTemplate(layoutId);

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
        float titleSp = 13f * scale * titleFactor;
        float artistSp = 10f * scale * artistFactor;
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

        // ===== 精确排版：固定区域 + 像素级上下文选择 =====
        int[] rowIds = {R.id.line_prev16, R.id.line_prev15, R.id.line_prev14, R.id.line_prev13,
                R.id.line_prev12, R.id.line_prev11, R.id.line_prev10, R.id.line_prev9,
                R.id.line_prev8, R.id.line_prev7, R.id.line_prev6, R.id.line_prev5,
                R.id.line_prev4, R.id.line_prev3, R.id.line_prev2, R.id.line_prev,
                R.id.text_a, R.id.line_next, R.id.line_next2, R.id.line_next3,
                R.id.line_next4, R.id.line_next5, R.id.line_next6, R.id.line_next7,
                R.id.line_next8, R.id.line_next9, R.id.line_next10, R.id.line_next11,
                R.id.line_next12, R.id.line_next13, R.id.line_next14, R.id.line_next15,
                R.id.line_next16};
        int n = (lyric == null) ? 0 : lyric.lines.size();
        int lsPctF = Math.max(100, Math.min(200, rsp.getInt("line_spacing", 100)));
        int extraPx = Math.round((lsPctF - 100) / 100f * 8f * dens);
        int rowPad = extraPx / 2;
        int margin2dp = Math.round(2f * dens);
        int artistGapPx = Math.round(
                Math.max(0, Math.min(30, rsp.getInt("artist_gap", 8))) * dens);
        final boolean audioVisible = audioVisibleNow(rsp);
        final int audioTierDp = getAudioTierDp(rsp);
        int audioHeightPx = audioVisible ? Math.round(audioTierDp * dens) : 0;

        float prevSpF = 11f * scale * lyricFactor * fontFactor(rsp.getInt("lyric_prev_scale", 100));
        float nextSpF = 11f * scale * lyricFactor * fontFactor(rsp.getInt("lyric_next_scale", 100));
        float curSpF = 17f * scale * lyricFactor * fontFactor(rsp.getInt("lyric_cur_scale", 100));
        float transSpF = 11f * scale * lyricFactor * fontFactor(rsp.getInt("lyric_trans_scale", 100));
        final float baseCurSp = curSpF;
        final float baseTransSp = transSpF;
        int effectiveCurMaxLines = 8;
        int effectiveTransMaxLines = 3;
        boolean mandatoryAdjusted = false;
        boolean mandatoryFitValid = true;

        int limitPx = Math.max(0, contentHpx - Math.round(1f * dens));
        int titleHeightPx = measureText(R.id.title,
                italic(title.isEmpty() ? emptyTitle : title,
                        title.isEmpty() ? itEmptyTitle : itTitle),
                titleSp, contentWpx, 3, false, 0).heightPx;
        int artistHeightPx = measureText(R.id.artist, italic(artist, itArtist),
                artistSp, contentWpx, 3, false, 0).heightPx;
        int currentHeightPx = 0;
        int[] curMeasureIds = {R.id.text_a, R.id.text_b, R.id.glow_a, R.id.glow_b};
        for (int cid : curMeasureIds) {
            currentHeightPx = Math.max(currentHeightPx,
                    measureText(cid, italic(cur, itCurrent), curSpF,
                            contentWpx, 8, true, rowPad).heightPx);
        }
        int transHeightPx = 0;
        if (trans != null && !trans.isEmpty()) {
            transHeightPx = measureText(glowOnTransId(rsp), italic(trans, itTrans),
                    transSpF, contentWpx, 3, false, rowPad).heightPx;
        }
        int audioFitId = getAudioTierId(audioTierDp);
        int actualAudioPx = audioVisible
                ? fitLayoutHeight(audioFitId) + fitVerticalMargins(audioFitId) : 0;
        int fixedPx = titleHeightPx + extraPx + fitVerticalMargins(R.id.title)
                + artistHeightPx + artistGapPx + fitVerticalMargins(R.id.artist)
                + actualAudioPx + fitVerticalMargins(R.id.body)
                + currentHeightPx + fitVerticalMargins(R.id.flip_area)
                + transHeightPx + fitVerticalMargins(R.id.trans_area);

        int upAvail = (idx >= 0 && n > 0) ? Math.min(16, idx) : 0;
        int downAvail = (idx >= 0 && n > 0) ? Math.min(16, n - idx - 1) : 0;
        int[] upPrefix = new int[17];
        int[] downPrefix = new int[17];
        for (int j = 0; j < upAvail; j++) {
            int id = rowIds[15 - j];
            int px = measureText(id, italic(lyric.lines.get(idx - 1 - j).text, itPrev),
                    prevSpF, contentWpx, 8, false, rowPad).heightPx;
            px += fitVerticalMargins(id);
            upPrefix[j + 1] = upPrefix[j] + px;
        }
        for (int j = 0; j < downAvail; j++) {
            int id = rowIds[17 + j];
            int px = measureText(id, italic(lyric.lines.get(idx + 1 + j).text, itNext),
                    nextSpF, contentWpx, 8, false, rowPad).heightPx;
            px += fitVerticalMargins(id);
            downPrefix[j + 1] = downPrefix[j] + px;
        }

        int rows;
        int cap;
        ContextFit fit = new ContextFit();
        if (tight) {
            rows = (int) ((h - head - 10 - transH) / lineH);
            rows = Math.max(1, Math.min(24, rows + rowOffSafe(rsp)));
            cap = rows + 1;
        } else {
            int availablePx = Math.max(0, limitPx - fixedPx);
            fit = chooseContext(24, idx, n, availablePx, upPrefix, downPrefix);
            String rowKey = songHasTrans ? "row_offset_foreign" : "row_offset_cn";
            int rowOff = Math.max(0, Math.min(10, rsp.getInt(rowKey, 5))) - 5;
            int predictedRows = fit.count;
            int requestedRows = Math.max(0, Math.min(24, predictedRows + rowOff));
            if (!songHasTrans && requestedRows > 0) {
                requestedRows = Math.min(24, requestedRows + 2);
            }
            int recoveryRowsLimit = rowOff < 0 ? requestedRows : 24;
            int partialRowsLimit = rowOff < 0 ? requestedRows : 24;
            fit = chooseContext(requestedRows, idx, n, availablePx, upPrefix, downPrefix);
            while (fit.count > 0 && fixedPx + fit.usedPx > limitPx) {
                fit = chooseContext(fit.count - 1, idx, n, availablePx, upPrefix, downPrefix);
            }
            if (fixedPx > limitPx) {
                fit = new ContextFit();
            }

            // 模板同步：与实际 RemoteViews 渲染参数保持一致
            boolean fitGlow = rsp.getBoolean("glow", true);
            configureFitText(R.id.title,
                    italic(title.isEmpty() ? emptyTitle : title,
                            title.isEmpty() ? itEmptyTitle : itTitle),
                    titleSp, 3, 0, extraPx, true);
            configureFitText(R.id.artist, italic(artist, itArtist),
                    artistSp, 3, 0, artistGapPx - artistGapPx / 2, true);
            View fitBody = fitTemplate.findViewById(R.id.body);
            if (fitBody != null) fitBody.setPadding(0, artistGapPx / 2, 0, 0);
            int[] fitAudioIds = {R.id.audio_line_h4, R.id.audio_line_h8,
                    R.id.audio_line_h12, R.id.audio_line_h14, R.id.audio_line_h20};
            for (int fid : fitAudioIds) {
                View v = fitTemplate.findViewById(fid);
                if (v != null) {
                    v.setVisibility(audioVisible && fid == audioFitId
                            ? View.VISIBLE : View.GONE);
                }
            }
            configureFitText(R.id.text_a, italic(cur, itCurrent), curSpF, 8,
                    rowPad, rowPad, true);
            configureFitText(R.id.glow_a, italic(cur, itCurrent), curSpF, 8,
                    rowPad, rowPad, fitGlow);
            configureFitText(R.id.text_b, italic(cur, itCurrent), curSpF, 8,
                    rowPad, rowPad, true);
            configureFitText(R.id.glow_b, italic(cur, itCurrent), curSpF, 8,
                    rowPad, rowPad, fitGlow);
            View fitLayerA = fitTemplate.findViewById(R.id.layer_a);
            View fitLayerB = fitTemplate.findViewById(R.id.layer_b);
            if (fitLayerA != null) fitLayerA.setVisibility(View.VISIBLE);
            if (fitLayerB != null) fitLayerB.setVisibility(View.GONE);
            boolean hasFitTrans = trans != null && !trans.isEmpty();
            configureFitText(R.id.line_trans, italic(trans, itTrans), transSpF, 3,
                    rowPad, rowPad, hasFitTrans && fitGlow);
            configureFitText(R.id.line_trans_plain, italic(trans, itTrans), transSpF, 3,
                    rowPad, rowPad, hasFitTrans && !fitGlow);
            View fitTransArea = fitTemplate.findViewById(R.id.trans_area);
            if (fitTransArea != null) {
                fitTransArea.setVisibility(hasFitTrans ? View.VISIBLE : View.GONE);
            }

            int actualRequiredPx = -1;
            try {
                applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                actualRequiredPx = measureNaturalFitHeight(contentWpx);
            } catch (Exception ignored) {}

            int correctionPx = 0;
            while (actualRequiredPx > limitPx && fit.count > 0) {
                int overflowPx = actualRequiredPx - limitPx;
                correctionPx += Math.max(1, overflowPx);
                int correctedAvailablePx = Math.max(0, limitPx - fixedPx - correctionPx);
                ContextFit nextFit = chooseContext(Math.max(0, fit.count - 1), idx, n,
                        correctedAvailablePx, upPrefix, downPrefix);
                fit = nextFit;
                applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                actualRequiredPx = measureNaturalFitHeight(contentWpx);
            }
            if (actualRequiredPx > limitPx && fit.count == 0) {
                fit = new ContextFit();
                applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                CharSequence fitCurrentText = italic(cur, itCurrent);
                CharSequence fitTranslationText = italic(trans, itTrans);
                mandatoryAdjusted = true;
                mandatoryFitValid = false;
                for (int pct = 99; pct >= 80; pct--) {
                    float factor = pct / 100f;
                    curSpF = baseCurSp * factor;
                    transSpF = baseTransSp * factor;
                    configureMandatoryFit(fitCurrentText, fitTranslationText,
                            curSpF, transSpF, 8, 3, rowPad, fitGlow);
                    actualRequiredPx = measureNaturalFitHeight(contentWpx);
                    if (actualRequiredPx >= 0 && actualRequiredPx <= limitPx) {
                        mandatoryFitValid = true;
                        break;
                    }
                }
                if (!mandatoryFitValid) {
                    curSpF = baseCurSp * 0.80f;
                    transSpF = baseTransSp * 0.80f;
                    int maxTrans = hasFitTrans ? 2 : 0;
                    for (int k = maxTrans; k >= 0; k--) {
                        configureMandatoryFit(fitCurrentText, fitTranslationText,
                                curSpF, transSpF, 8, k, rowPad, fitGlow);
                        int verified = measureNaturalFitHeight(contentWpx);
                        if (verified >= 0 && verified <= limitPx) {
                            effectiveTransMaxLines = k;
                            actualRequiredPx = verified;
                            mandatoryFitValid = true;
                            break;
                        }
                    }
                }
                if (!mandatoryFitValid) {
                    effectiveTransMaxLines = 0;
                    for (int k = 7; k >= 1; k--) {
                        configureMandatoryFit(fitCurrentText, fitTranslationText,
                                curSpF, transSpF, k, 0, rowPad, fitGlow);
                        int verified = measureNaturalFitHeight(contentWpx);
                        if (verified >= 0 && verified <= limitPx) {
                            effectiveCurMaxLines = k;
                            actualRequiredPx = verified;
                            mandatoryFitValid = true;
                            break;
                        }
                    }
                }
                if (!mandatoryFitValid) {
                    effectiveCurMaxLines = 1;
                    effectiveTransMaxLines = 0;
                    configureMandatoryFit(fitCurrentText, fitTranslationText,
                            curSpF, transSpF, 1, 0, rowPad, fitGlow);
                    actualRequiredPx = measureNaturalFitHeight(contentWpx);
                }
                if (actualRequiredPx >= 0) fixedPx = actualRequiredPx;
            }

            // 容量回收：预测偏大时用实测误差修正后尝试恢复
            if (!mandatoryAdjusted && mandatoryFitValid && actualRequiredPx >= 0) {
                int predictedPx = fixedPx + fit.usedPx;
                int deltaPx = actualRequiredPx - predictedPx;
                int correctedAvailablePx = Math.max(0, limitPx - fixedPx - deltaPx);
                ContextFit recover = chooseContext(recoveryRowsLimit, idx, n,
                        correctedAvailablePx, upPrefix, downPrefix);
                if (recover.count > fit.count) {
                    applyFitContext(recover, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                    int recoverHeight = measureNaturalFitHeight(contentWpx);
                    if (recoverHeight >= 0 && recoverHeight <= limitPx) {
                        fit = recover;
                        actualRequiredPx = recoverHeight;
                    } else {
                        applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                    }
                }
            }

            // 严格平衡的剩余空间回收
            int partialFutureId = View.NO_ID;
            int partialFutureMaxLines = 8;
            if (!mandatoryAdjusted && mandatoryFitValid && idx >= 0 && idx < n
                    && actualRequiredPx >= 0 && actualRequiredPx <= limitPx) {
                while (fit.count < recoveryRowsLimit && fit.count < 24
                        && actualRequiredPx < limitPx) {
                    int[] target = getContextCounts(fit.count + 1, idx, n);
                    int newUp = target[0];
                    int newDown = target[1];
                    if (newUp + newDown != fit.count + 1) break;
                    if (newUp < fit.up || newDown < fit.down) break;
                    ContextFit candidate = new ContextFit();
                    candidate.up = newUp;
                    candidate.down = newDown;
                    candidate.count = newUp + newDown;
                    candidate.upPx = upPrefix[newUp];
                    candidate.downPx = downPrefix[newDown];
                    candidate.usedPx = candidate.upPx + candidate.downPx;
                    candidate.centerError = Math.abs(candidate.upPx - candidate.downPx);
                    applyFitContext(candidate, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                    int verified = measureNaturalFitHeight(contentWpx);
                    if (verified >= 0 && verified <= limitPx) {
                        fit = candidate;
                        actualRequiredPx = verified;
                    } else {
                        applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                        actualRequiredPx = measureNaturalFitHeight(contentWpx);
                        break;
                    }
                }
                int nextIndex = idx + fit.down + 1;
                int[] nextTarget = getContextCounts(fit.count + 1, idx, n);
                boolean balanceAllowsFuture = nextTarget[0] == fit.up
                        && nextTarget[1] == fit.down + 1;
                if (balanceAllowsFuture && fit.count < partialRowsLimit && fit.count < 24
                        && fit.down < 16 && nextIndex < n
                        && actualRequiredPx >= 0 && actualRequiredPx < limitPx) {
                    int candidateId = rowIds[17 + fit.down];
                    CharSequence candidateText = italic(lyric.lines.get(nextIndex).text, itNext);
                    android.widget.TextView cv = fitTemplate.findViewById(candidateId);
                    if (cv != null) {
                        int safeHeightPx = actualRequiredPx;
                        for (int k = 8; k >= 1; k--) {
                            configureFitText(candidateId, candidateText, nextSpF, k,
                                    rowPad, rowPad, true);
                            cv.setEllipsize(null);
                            cv.forceLayout();
                            int verified = measureNaturalFitHeight(contentWpx);
                            if (verified >= 0 && verified <= limitPx) {
                                partialFutureId = candidateId;
                                partialFutureMaxLines = k;
                                actualRequiredPx = verified;
                                break;
                            }
                            cv.setVisibility(View.GONE);
                        }
                        if (partialFutureId == View.NO_ID) {
                            cv.setMaxLines(8);
                            cv.setVisibility(View.GONE);
                            applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
                            actualRequiredPx = safeHeightPx;
                        }
                    }
                }
            }
            lastPartialId = partialFutureId;
            lastPartialMax = partialFutureMaxLines;

            if (actualRequiredPx < 0 || actualRequiredPx > limitPx) {
                fit = new ContextFit();
                partialFutureId = View.NO_ID;
                partialFutureMaxLines = 8;
                lastPartialId = View.NO_ID;
                lastPartialMax = 8;
                rows = 0;
                cap = 1;
                applyFitContext(fit, idx, rowIds, prevSpF, nextSpF, rowPad, itPrev, itNext);
            } else {
                rows = fit.count + (partialFutureId != View.NO_ID ? 1 : 0);
                cap = rows + 1;
            }
            if (diagEnabled) {
                diag("LAYOUT_RESULT", "w=" + contentWpx + " h=" + contentHpx
                        + " limit=" + limitPx + " fixed=" + fixedPx
                        + " actual=" + actualRequiredPx
                        + " rows=" + rows + " up=" + fit.up + " down=" + fit.down
                        + " count=" + fit.count + " used=" + fit.usedPx
                        + " partial=" + partialFutureId + "/" + partialFutureMaxLines
                        + " curLines=" + effectiveCurMaxLines
                        + " transLines=" + effectiveTransMaxLines
                        + " curSp=" + curSpF + " transSp=" + transSpF
                        + " adjusted=" + mandatoryAdjusted + " valid=" + mandatoryFitValid);
                if (actualRequiredPx > limitPx) {
                    diag("LAYOUT_OVERFLOW", "overflow=" + (actualRequiredPx - limitPx));
                }
                if (!mandatoryFitValid && actualRequiredPx < 0) {
                    diag("LAYOUT_MEASURE_FAILED", "actual=-1");
                }
            }

            for (int j = 17; j <= 32; j++) {
                rv.setInt(rowIds[j], "setMaxLines", 8);
            }
            // 渲染历史与未来
            for (int k = 0; k < 33; k++) {
                if (k == 16) continue;
                rv.setViewVisibility(rowIds[k], View.GONE);
            }
            for (int j = 0; j < fit.up; j++) {
                int id = rowIds[15 - j];
                rv.setTextViewText(id, italic(lyric.lines.get(idx - 1 - j).text, itPrev));
                rv.setInt(id, "setMaxLines", 8);
                rv.setViewVisibility(id, View.VISIBLE);
            }
            for (int j = 0; j < fit.down; j++) {
                int id = rowIds[17 + j];
                rv.setTextViewText(id, italic(lyric.lines.get(idx + 1 + j).text, itNext));
                rv.setInt(id, "setMaxLines", 8);
                rv.setViewVisibility(id, View.VISIBLE);
            }
            if (partialFutureId != View.NO_ID) {
                rv.setTextViewText(partialFutureId,
                        italic(lyric.lines.get(idx + fit.down + 1).text, itNext));
                rv.setTextViewTextSize(partialFutureId,
                        android.util.TypedValue.COMPLEX_UNIT_SP, nextSpF);
                rv.setViewPadding(partialFutureId, 0, rowPad, 0, rowPad);
                rv.setInt(partialFutureId, "setMaxLines", partialFutureMaxLines);
                rv.setViewVisibility(partialFutureId, View.VISIBLE);
            }
        }
        if (tight) {
            for (int k = 0; k < 33; k++) {
                if (k == 16) continue;
                rv.setViewVisibility(rowIds[k], View.GONE);
            }
            int curShow = 2;
            rv.setInt(R.id.text_a, "setMaxLines", curShow);
            rv.setInt(R.id.text_b, "setMaxLines", curShow);
            rv.setInt(R.id.glow_a, "setMaxLines", curShow);
            rv.setInt(R.id.glow_b, "setMaxLines", curShow);
        }
        if (idx >= 0 && n > 0 && !tight && fixedPx + fit.upPx + fit.downPx > limitPx) {
            long nowLog = SystemClock.elapsedRealtime();
            if (nowLog - lastOverflowLogAt >= 60000L) {
                lastOverflowLogAt = nowLog;
                android.util.Log.w("LyricCardAutoFit", "mandatoryOverflowPx="
                        + (fixedPx + fit.upPx + fit.downPx - limitPx)
                        + " fixed=" + fixedPx);
            }
        }

        boolean glowOn = getSharedPreferences("settings", MODE_PRIVATE).getBoolean("glow", true);        if (!tight) {
            int lsPctC = Math.max(100, Math.min(200, rsp.getInt("line_spacing", 100)));
            int rowPadC = Math.round((lsPctC - 100) / 100f * 8f * dens) / 2;
            int[] currentIds = {R.id.text_a, R.id.text_b, R.id.glow_a, R.id.glow_b};
            for (int id : currentIds) {
                rv.setInt(id, "setMaxLines", effectiveCurMaxLines);
                rv.setViewPadding(id, 0, rowPadC, 0, rowPadC);
            }
            int[] transIds = {R.id.line_trans, R.id.line_trans_plain};
            for (int id : transIds) {
                rv.setInt(id, "setMaxLines", Math.max(1, effectiveTransMaxLines));
                rv.setViewPadding(id, 0, rowPadC, 0, rowPadC);
            }
        }
        boolean renderTrans = trans != null && !trans.isEmpty()
                && (tight || effectiveTransMaxLines > 0);
        rv.setTextViewText(R.id.line_trans, italic(trans, itTrans));
        rv.setTextViewText(R.id.line_trans_plain, italic(trans, itTrans));
        rv.setViewVisibility(R.id.line_trans, renderTrans && glowOn ? View.VISIBLE : View.GONE);
        rv.setViewVisibility(R.id.line_trans_plain, renderTrans && !glowOn ? View.VISIBLE : View.GONE);
        if (!tight) {
            rv.setViewVisibility(R.id.trans_area, renderTrans ? View.VISIBLE : View.GONE);
        }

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
        boolean fullUp = widgetForceFull || layoutChanged || cap != lastCap;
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
            int[] allTiers = {R.id.audio_line_h4, R.id.audio_line_h8, R.id.audio_line_h12, R.id.audio_line_h14, R.id.audio_line_h20};
            int visId = getAudioTierId(audioTierDp);
            boolean audioOn = audioVisible;

            for (int tid : allTiers) {
                rv.setViewVisibility(tid, audioOn && tid == visId ? View.VISIBLE : View.GONE);
            }
        } catch (Throwable ignored) {}
        rv.setViewPadding(R.id.content, padPx("pad_left"), padPx("pad_top"),
                padPx("pad_right"), padPx("pad_bottom"));
        int artistGap = Math.max(0, Math.min(30, sp.getInt("artist_gap", 8)));
        int gapPx = Math.round(artistGap * getResources().getDisplayMetrics().density);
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
        float renderCurSp = tight ? 17f * scale * lyricFactor * curF : curSpF;
        float renderTransSp = tight ? 11f * scale * lyricFactor * transF : transSpF;
        int[] renderCurIds = {R.id.text_a, R.id.text_b, R.id.glow_a, R.id.glow_b};
        for (int id : renderCurIds) {
            rv.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_SP, renderCurSp);
        }
        rv.setTextViewTextSize(R.id.line_trans, TypedValue.COMPLEX_UNIT_SP, renderTransSp);
        rv.setTextViewTextSize(R.id.line_trans_plain, TypedValue.COMPLEX_UNIT_SP, renderTransSp);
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
        long pushStart = SystemClock.elapsedRealtime();
        int successCount = 0;
        int failedCount = 0;
        for (int id : ids) {
            try {
                if (fullUpdate) mgr.updateAppWidget(id, rv);
                else mgr.partiallyUpdateAppWidget(id, rv);
                successCount++;
            } catch (Throwable t) {
                failedCount++;
                if (diagEnabled) diag("WIDGET_PUSH_ERROR",
                        "type=" + t.getClass().getSimpleName());
            }
        }
        if (failedCount == 0 && successCount == ids.length && ids.length > 0) {
            lastPushKey = cacheKey;
            lastCap = cap;
            lastLayoutId = layoutId;
            widgetPushPending = false;
            widgetForceFull = false;
            widgetRetryCount = 0;
            widgetRetryAt = 0L;
            widgetRetryExhausted = false;
            widgetFailedKey = "";
            try {
                android.os.Handler ah = audioHandler;
                if (ah != null) {
                    ah.removeCallbacks(audioConfigRefresh);
                    ah.postDelayed(audioConfigRefresh, 60L);
                }
            } catch (Throwable ignored) {}
            reconcileAudioLoop();
            if (diagEnabled) diag("WIDGET_PUSH_END",
                    "cost=" + (SystemClock.elapsedRealtime() - pushStart)
                            + " ids=" + ids.length + " full=" + fullUpdate
                            + " result=SUBMITTED success=" + successCount
                            + " failed=0 retry=0");
        } else {
            lastPushKey = "";
            widgetForceFull = true;
            widgetRetryExhausted = false;
            widgetFailedKey = cacheKey;
            if (diagEnabled) diag("WIDGET_PUSH_END",
                    "cost=" + (SystemClock.elapsedRealtime() - pushStart)
                            + " ids=" + ids.length + " full=" + fullUpdate
                            + " result=" + (failedCount > 0 ? "PARTIAL_FAILURE" : "FAILED")
                            + " success=" + successCount + " failed=" + failedCount
                            + " retry=" + widgetRetryCount);
            scheduleWidgetRetry(cacheKey, true);
        }
    }

    /** 登记一次投递失败并计算下一次有限重试时间。 */
    private void scheduleWidgetRetry(String failedKey, boolean countFailure) {
        widgetPushPending = true;
        widgetForceFull = true;
        widgetFailedKey = failedKey == null ? "" : failedKey;
        lastPushKey = "";
        lastCap = -1;
        lastBgSetKey = "";
        flipInit = false;
        showingA = true;
        lastIndex = -2;
        if (countFailure) {
            if (widgetRetryCount >= 3) {
                widgetRetryCount = 3;
                widgetRetryExhausted = true;
                widgetForceFull = false;
                widgetRetryAt = 0L;
                if (diagEnabled) diag("WIDGET_RETRY_EXHAUSTED",
                        "retry=" + widgetRetryCount);
                return;
            }
            widgetRetryCount++;
        }
        long delay = widgetRetryCount <= 1 ? 1000L : 2000L;
        widgetRetryAt = SystemClock.elapsedRealtime() + delay;
        widgetRetryExhausted = false;
        if (diagEnabled) diag("WIDGET_RETRY_SCHEDULED",
                "retry=" + widgetRetryCount + " delay=" + delay);
    }

    /** 有效恢复事件：结束旧失败周期，允许立即完整提交。 */
    private void resetWidgetRetryCycle() {
        if (!widgetPushPending && !widgetForceFull && widgetRetryCount == 0) return;
        widgetRetryCount = 0;
        widgetRetryAt = 0L;
        widgetRetryExhausted = false;
        widgetFailedKey = "";
        widgetForceFull = true;
        lastPushKey = "";
        lastCap = -1;
        if (diagEnabled) diag("WIDGET_RECOVERY_RESET", "pending=" + widgetPushPending);
    }

    // ===== 3.3.8 防裁切容量检测（仅普通模式） =====
    private boolean audioVisibleNow(android.content.SharedPreferences rsp) {
        if (!rsp.getBoolean("audio_line_on", false)) return false;
        if (rsp.getBoolean("compact", false)) return false;
        if (rsp.getBoolean("audio_line_always", false)) return true;
        int ps = lastPlayState;
        boolean songAlive = ps == android.media.session.PlaybackState.STATE_PLAYING
                || ps == android.media.session.PlaybackState.STATE_PAUSED
                || ps == android.media.session.PlaybackState.STATE_BUFFERING
                || ps == android.media.session.PlaybackState.STATE_CONNECTING;
        boolean hasSong = title != null && !title.isEmpty();
        return songAlive && hasSong;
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

    private View fitTemplate;
    private String fitTemplateKey = "";

    private void ensureFitTemplate(int layoutId) {
        android.content.res.Configuration cfg = getResources().getConfiguration();
        String key = layoutId + "|" + cfg.toString() + "|"
                + getResources().getDisplayMetrics().densityDpi;
        if (fitTemplate == null || !key.equals(fitTemplateKey)) {
            fitTemplate = android.view.LayoutInflater.from(this)
                    .inflate(layoutId, null, false);
            fitTemplateKey = key;
            fitCache.clear();
        }
    }

    private int fitVerticalMargins(int viewId) {
        if (fitTemplate == null) return 0;
        View v = fitTemplate.findViewById(viewId);
        if (v == null) return 0;
        android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
        if (lp instanceof android.view.ViewGroup.MarginLayoutParams) {
            android.view.ViewGroup.MarginLayoutParams mlp =
                    (android.view.ViewGroup.MarginLayoutParams) lp;
            return mlp.topMargin + mlp.bottomMargin;
        }
        return 0;
    }

    private int fitLayoutHeight(int viewId) {
        if (fitTemplate == null) return 0;
        View v = fitTemplate.findViewById(viewId);
        if (v == null || v.getLayoutParams() == null) return 0;
        return Math.max(0, v.getLayoutParams().height);
    }

    private void configureFitText(int id, CharSequence text, float sp, int maxLines,
                                  int top, int bottom, boolean visible) {
        android.widget.TextView tv = fitTemplate.findViewById(id);
        if (tv == null) throw new IllegalStateException("Missing fit view " + id);
        tv.setText(text == null ? "" : text);
        tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setMaxLines(maxLines);
        tv.setPadding(0, top, 0, bottom);
        tv.setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void configureMandatoryFit(CharSequence currentText, CharSequence translationText,
                                       float currentSp, float translationSp,
                                       int currentMaxLines, int translationMaxLines,
                                       int rowPad, boolean glow) {
        configureFitText(R.id.text_a, currentText, currentSp, currentMaxLines, rowPad, rowPad, true);
        configureFitText(R.id.text_b, currentText, currentSp, currentMaxLines, rowPad, rowPad, true);
        configureFitText(R.id.glow_a, currentText, currentSp, currentMaxLines, rowPad, rowPad, glow);
        configureFitText(R.id.glow_b, currentText, currentSp, currentMaxLines, rowPad, rowPad, glow);
        boolean hasTrans = translationText != null && translationText.length() > 0
                && translationMaxLines > 0;
        configureFitText(R.id.line_trans, translationText, translationSp,
                Math.max(1, translationMaxLines), rowPad, rowPad, hasTrans && glow);
        configureFitText(R.id.line_trans_plain, translationText, translationSp,
                Math.max(1, translationMaxLines), rowPad, rowPad, hasTrans && !glow);
        View transArea = fitTemplate.findViewById(R.id.trans_area);
        if (transArea != null) transArea.setVisibility(hasTrans ? View.VISIBLE : View.GONE);
    }

    private int measureNaturalFitHeight(int contentWpx) {
        android.view.ViewGroup content = fitTemplate.findViewById(R.id.content);
        View body = fitTemplate.findViewById(R.id.body);
        if (content == null || body == null) return -1;
        android.view.ViewGroup.LayoutParams oldLp = body.getLayoutParams();
        int oldLeft = content.getPaddingLeft();
        int oldTop = content.getPaddingTop();
        int oldRight = content.getPaddingRight();
        int oldBottom = content.getPaddingBottom();
        try {
            android.widget.LinearLayout.LayoutParams lp =
                    new android.widget.LinearLayout.LayoutParams(
                            (android.widget.LinearLayout.LayoutParams) oldLp);
            lp.height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.weight = 0f;
            body.setLayoutParams(lp);
            content.setPadding(0, 0, 0, 0);
            content.forceLayout();
            body.forceLayout();
            content.measure(android.view.View.MeasureSpec.makeMeasureSpec(
                            Math.max(1, contentWpx), android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(
                            0, android.view.View.MeasureSpec.UNSPECIFIED));
            return content.getMeasuredHeight();
        } catch (Throwable t) {
            return -1;
        } finally {
            body.setLayoutParams(oldLp);
            content.setPadding(oldLeft, oldTop, oldRight, oldBottom);
        }
    }

    private void applyFitContext(ContextFit fit, int idx, int[] rowIds,
                                 float prevSp, float nextSp, int rowPad,
                                 boolean itPrev, boolean itNext) {
        for (int k = 0; k < 33; k++) {
            if (k == 16) continue;
            View v = fitTemplate.findViewById(rowIds[k]);
            if (v != null) v.setVisibility(View.GONE);
        }
        if (lyric == null) return;
        for (int j = 0; j < fit.up; j++) {
            configureFitText(rowIds[15 - j],
                    italic(lyric.lines.get(idx - 1 - j).text, itPrev),
                    prevSp, 8, rowPad, rowPad, true);
        }
        for (int j = 0; j < fit.down; j++) {
            configureFitText(rowIds[17 + j],
                    italic(lyric.lines.get(idx + 1 + j).text, itNext),
                    nextSp, 8, rowPad, rowPad, true);
        }
    }

    private int glowOnTransId(android.content.SharedPreferences rsp) {
        return rsp.getBoolean("glow", true) ? R.id.line_trans : R.id.line_trans_plain;
    }

    private int rowOffSafe(android.content.SharedPreferences rsp) {
        boolean hasTrans = lyric != null && lyric.trans != null && !lyric.trans.isEmpty();
        String key = hasTrans ? "row_offset_foreign" : "row_offset_cn";
        return Math.max(0, Math.min(10, rsp.getInt(key, 5))) - 5;
    }

    private TextMeasure measureText(int viewId, CharSequence text, float sp, int widthPx,
                                    int maxLines, boolean bold, int extraPx) {
        StringBuilder spanKey = new StringBuilder();
        if (text instanceof android.text.Spanned) {
            android.text.Spanned sp2 = (android.text.Spanned) text;
            for (Object o : sp2.getSpans(0, sp2.length(), Object.class)) {
                spanKey.append(o.getClass().getSimpleName()).append(':')
                        .append(sp2.getSpanStart(o)).append(':')
                        .append(sp2.getSpanEnd(o)).append(':')
                        .append(sp2.getSpanFlags(o));
                if (o instanceof android.text.style.StyleSpan) {
                    spanKey.append(":s").append(((android.text.style.StyleSpan) o).getStyle());
                }
                spanKey.append(';');
            }
        }
        String key = viewId + "|" + fitTemplateKey + "|" + (text == null ? "" : text.toString())
                + "|" + spanKey + "|" + sp + "|" + widthPx + "|" + maxLines + "|" + bold
                + "|" + extraPx + "|" + getResources().getConfiguration().fontScale
                + "|" + getResources().getDisplayMetrics().densityDpi;
        TextMeasure hit = fitCache.get(key);
        if (hit != null) return hit;
        TextMeasure r;
        try {
            android.widget.TextView tv = fitTemplate.findViewById(viewId);
            if (tv == null) throw new IllegalStateException("missing fit view " + viewId);
            tv.setText(text == null ? "" : text);
            tv.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, sp);
            tv.setMaxLines(Math.max(1, maxLines));
            tv.setPadding(0, extraPx, 0, extraPx);
            tv.measure(android.view.View.MeasureSpec.makeMeasureSpec(
                            Math.max(1, widthPx), android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(
                            0, android.view.View.MeasureSpec.UNSPECIFIED));
            r = new TextMeasure(tv.getMeasuredHeight());
            fitCache.put(key, r);
        } catch (Throwable t) {
            r = new TextMeasure(Math.round(sp
                    * getResources().getDisplayMetrics().scaledDensity
                    * 1.25f * Math.max(1, maxLines)) + extraPx * 2);
        }
        return r;
    }

    private static final class ContextFit {
        int up;
        int down;
        int upPx;
        int downPx;
        int count;
        int usedPx;
        int centerError;
    }

    private static ContextFit chooseContext(int maxRows, int idx, int n, int availablePx,
                                            int[] upPrefix, int[] downPrefix) {
        ContextFit best = new ContextFit();
        if (idx < 0 || idx >= n || availablePx <= 0) return best;
        int upAvail = Math.min(16, idx);
        int downAvail = Math.min(16, n - idx - 1);
        int upper = Math.max(0, Math.min(24, Math.min(maxRows, upAvail + downAvail)));
        for (int count = upper; count >= 0; count--) {
            int[] target = getContextCounts(count, idx, n);
            int u = target[0];
            int d = target[1];
            if (u + d != count) continue;
            int upPx = upPrefix[u];
            int downPx = downPrefix[d];
            int usedPx = upPx + downPx;
            if (usedPx > availablePx) continue;
            best.up = u;
            best.down = d;
            best.upPx = upPx;
            best.downPx = downPx;
            best.count = u + d;
            best.usedPx = usedPx;
            best.centerError = Math.abs(upPx - downPx);
            return best;
        }
        return best;
    }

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
