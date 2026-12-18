package com.niuqu.chatbubble.devtest;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// 行为测试结果收集与落盘
public final class TestReport {
    private static final List<Case> CASES = new ArrayList<>();

    // 单条用例结果
    public record Case(String name, boolean passed, String error, long durationMs) {}

    // 禁止实例化
    private TestReport() {}

    // 记录通过
    public static void ok(String name, long start) {
        CASES.add(new Case(name, true, null, System.currentTimeMillis() - start));
    }

    // 记录失败（异常）
    public static void fail(String name, long start, Throwable t) {
        String msg = t == null ? "unknown"
            : (t.getMessage() == null ? t.getClass().getName() : t.getMessage());
        CASES.add(new Case(name, false, truncate(msg, 500), System.currentTimeMillis() - start));
    }

    // 记录失败（文本）
    public static void fail(String name, long start, String message) {
        CASES.add(new Case(name, false, truncate(message, 500), System.currentTimeMillis() - start));
    }

    // 截断超长文本
    private static String truncate(String s, int max) {
        return s == null ? null : (s.length() <= max ? s : s.substring(0, max));
    }

    // 结果输出路径
    private static Path resultPath() {
        String p = System.getProperty("e33.testResult");
        if (p != null && !p.isBlank()) return Paths.get(p);
        return Paths.get(System.getProperty("user.dir"), "e33-test-result.json");
    }

    // 写出结果并返回是否全部通过
    public static boolean write(String side, String version) {
        boolean allPassed = CASES.stream().allMatch(Case::passed);
        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append("  \"side\": \"").append(side).append("\",\n");
        sb.append("  \"version\": \"").append(escape(version == null ? "" : version)).append("\",\n");
        sb.append("  \"passed\": ").append(allPassed).append(",\n");
        sb.append("  \"timestamp\": \"").append(Instant.now()).append("\",\n");
        sb.append("  \"cases\": [");
        for (int i = 0; i < CASES.size(); i++) {
            Case c = CASES.get(i);
            sb.append("\n    {");
            sb.append("\"name\": \"").append(escape(c.name())).append("\", ");
            sb.append("\"passed\": ").append(c.passed()).append(", ");
            sb.append("\"durationMs\": ").append(c.durationMs()).append(", ");
            sb.append("\"error\": ").append(c.error() == null ? "null" : ("\"" + escape(c.error()) + "\""));
            sb.append("}").append(i == CASES.size() - 1 ? "" : ",");
        }
        sb.append(CASES.isEmpty() ? "" : "\n  ");
        sb.append("]\n}\n");
        try {
            Path path = resultPath();
            Path parent = path.getParent();
            if (parent != null) Files.createDirectories(parent);
            Files.write(path, sb.toString().getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            System.err.println("[e33devtest] failed to write report: " + e);
        }
        return allPassed;
    }

    // JSON 字符串转义
    private static String escape(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) b.append(String.format("\\u%04x", (int) c));
                    else b.append(c);
                }
            }
        }
        return b.toString();
    }
}
