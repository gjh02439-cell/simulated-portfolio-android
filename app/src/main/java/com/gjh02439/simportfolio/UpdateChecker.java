package com.gjh02439.simportfolio;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 检查更新：用 GitHub 公开 API 查最新 Release，无账号、无 token、无自有服务器。
 * 国内访问 GitHub 可能慢或失败，调用方对自动检查失败一律静默跳过。
 * 纯 Java（正则解析），可在 JVM 上测试版本比较与解析。
 */
public final class UpdateChecker {
    private UpdateChecker() {}

    static final String LATEST_URL =
            "https://api.github.com/repos/gjh02439-cell/simulated-portfolio-android/releases/latest";

    public static final class Release {
        public String tag;      // 如 v0.5.0
        public String htmlUrl;  // Release 页面
    }

    /** 查最新 Release；任何失败都抛异常，由调用方决定静默还是提示。 */
    public static Release fetchLatest() throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(LATEST_URL).openConnection();
        conn.setConnectTimeout(8000);
        conn.setReadTimeout(8000);
        conn.setRequestProperty("User-Agent", "SimulatedPortfolio-Android");
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        try {
            int code = conn.getResponseCode();
            if (code != 200) throw new Exception("HTTP " + code);
            StringBuilder sb = new StringBuilder();
            try (InputStream in = conn.getInputStream();
                 BufferedReader reader = new BufferedReader(
                         new InputStreamReader(in, StandardCharsets.UTF_8))) {
                char[] buf = new char[8192];
                int n;
                while ((n = reader.read(buf)) > 0) {
                    sb.append(buf, 0, n);
                    if (sb.length() > 512 * 1024) break;
                }
            }
            Release r = parseRelease(sb.toString());
            if (r == null) throw new Exception("parse failed");
            return r;
        } finally {
            conn.disconnect();
        }
    }

    private static final Pattern TAG =
            Pattern.compile("\"tag_name\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern HTML_URL =
            Pattern.compile("\"html_url\"\\s*:\\s*\"([^\"]+)\"");

    /** 从 GitHub Release JSON 里取 tag_name 与 html_url；取不到返回 null。 */
    public static Release parseRelease(String json) {
        if (json == null) return null;
        Matcher tag = TAG.matcher(json);
        Matcher url = HTML_URL.matcher(json);
        if (!tag.find() || !url.find()) return null;
        Release r = new Release();
        r.tag = tag.group(1);
        r.htmlUrl = url.group(1);
        return r;
    }

    /**
     * 版本比较：处理 v 前缀与多段数字，逐段按数值比（如 v0.10.0 > v0.9.0）。
     * 返回 >0 表示 a 比 b 新，=0 相同，<0 更旧。非数字段按 0 处理。
     */
    public static int compareVersions(String a, String b) {
        int[] pa = parseVersion(a);
        int[] pb = parseVersion(b);
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? pa[i] : 0;
            int vb = i < pb.length ? pb[i] : 0;
            if (va != vb) return va - vb;
        }
        return 0;
    }

    private static int[] parseVersion(String v) {
        if (v == null) return new int[0];
        String s = v.trim();
        if (s.startsWith("v") || s.startsWith("V")) s = s.substring(1);
        int dash = s.indexOf('-');
        if (dash >= 0) s = s.substring(0, dash);
        String[] parts = s.split("\\.");
        int[] out = new int[parts.length];
        for (int i = 0; i < parts.length; i++) {
            try {
                out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", ""));
            } catch (Exception e) {
                out[i] = 0;
            }
        }
        return out;
    }

    /** latest 是否比 current 新。 */
    public static boolean isNewer(String latestTag, String currentVersion) {
        return compareVersions(latestTag, currentVersion) > 0;
    }
}
