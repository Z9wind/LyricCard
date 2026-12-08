package com.dsh.lyriccard;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/** 诊断日志的内存有界缓冲，仅开发者模式开启时写入。 */
public final class DiagnosticLog {
    public static final int MAX_ENTRIES = 10000;
    public static final int MAX_BYTES = 2097152;
    public static final int MAX_LINE_BYTES = 4096;

    private static final ArrayDeque<String> LINES = new ArrayDeque<>();
    private static long usedBytes = 0L;
    private static long dropped = 0L;

    private DiagnosticLog() {}

    public static synchronized void append(String line) {
        if (line == null || line.isEmpty()) return;
        String text = truncate(line);
        int bytes = utf8Length(text);
        while (!LINES.isEmpty()
                && (LINES.size() >= MAX_ENTRIES || usedBytes + bytes > MAX_BYTES)) {
            String removed = LINES.pollFirst();
            if (removed != null) usedBytes -= utf8Length(removed);
            dropped++;
        }
        LINES.addLast(text);
        usedBytes += bytes;
    }

    public static synchronized List<String> snapshot() {
        return new ArrayList<>(LINES);
    }

    public static synchronized void clear() {
        LINES.clear();
        usedBytes = 0L;
        dropped = 0L;
    }

    public static synchronized int size() {
        return LINES.size();
    }

    public static synchronized long droppedCount() {
        return dropped;
    }

    private static String truncate(String line) {
        if (utf8Length(line) <= MAX_LINE_BYTES) return line;
        StringBuilder sb = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < line.length(); ) {
            int cp = line.codePointAt(i);
            int len = Character.charCount(cp);
            int cpBytes = utf8Length(new String(Character.toChars(cp)));
            if (bytes + cpBytes > MAX_LINE_BYTES) break;
            sb.appendCodePoint(cp);
            bytes += cpBytes;
            i += len;
        }
        return sb.toString();
    }

    private static int utf8Length(String s) {
        try {
            return s.getBytes("UTF-8").length;
        } catch (Throwable t) {
            return s.length();
        }
    }
}
