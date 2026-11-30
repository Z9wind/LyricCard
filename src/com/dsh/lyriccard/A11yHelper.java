package com.dsh.lyriccard;

import android.content.Context;

import java.io.BufferedReader;
import java.io.InputStreamReader;

/** root 下直接读写无障碍服务列表，用于开启/恢复 KeepAliveA11yService。 */
public final class A11yHelper {
    public static final String COMPONENT = "com.dsh.lyriccard/com.dsh.lyriccard.KeepAliveA11yService";

    private A11yHelper() {}

    public static boolean isRooted() {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", "id"});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = r.readLine();
            r.close();
            p.waitFor();
            return line != null && line.contains("uid=0");
        } catch (Throwable t) {
            return false;
        }
    }

    /** 读当前列表并补上本组件；已存在则只确保开关为 1。返回是否成功。 */
    public static boolean ensureEnabled() {
        try {
            String cur = execGet("settings get secure enabled_accessibility_services");
            if (cur == null) return false;
            cur = cur.trim();
            if ("null".equals(cur) || "".equals(cur)) cur = "";
            if (!cur.contains(COMPONENT)) {
                String next = cur.isEmpty() ? COMPONENT : cur + ":" + COMPONENT;
                exec("settings put secure enabled_accessibility_services '" + next + "'");
            }
            exec("settings put secure accessibility_enabled 1");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String execGet(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
            r.close();
            p.waitFor();
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void exec(String cmd) {
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            p.waitFor();
        } catch (Throwable ignored) {}
    }
}
