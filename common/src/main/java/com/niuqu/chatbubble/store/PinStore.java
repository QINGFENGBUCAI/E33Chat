package com.niuqu.chatbubble.store;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.compat.GamePaths;

import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

// 侧栏置顶存储
public final class PinStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final List<String> players = new ArrayList<>();
    private static final List<String> groups = new ArrayList<>();
    private static boolean loaded;

    // 禁止实例化
    private PinStore() {}

    // 置顶数据文件
    private static Path file() {
        return GamePaths.gameDir().resolve("config/e33chat/pins.json");
    }

    // 载入置顶数据
    private static void ensureLoaded() {
        if (loaded) return;
        loaded = true;
        Path path = file();
        if (!Files.exists(path)) return;
        try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            Data data = GSON.fromJson(r, Data.class);
            if (data == null) return;
            if (data.players != null) players.addAll(data.players);
            if (data.groups != null) groups.addAll(data.groups);
        } catch (Exception e) {
            E33Log.warn("[e33chat] Failed to load pins", e);
        }
    }

    // 保存置顶数据
    private static void save() {
        Path path = file();
        try {
            Files.createDirectories(path.getParent());
            Data data = new Data();
            data.players = new ArrayList<>(players);
            data.groups = new ArrayList<>(groups);
            Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
            try (Writer w = new OutputStreamWriter(Files.newOutputStream(tmp), StandardCharsets.UTF_8)) {
                GSON.toJson(data, w);
            }
            try {
                Files.move(tmp, path,
                    java.nio.file.StandardCopyOption.REPLACE_EXISTING,
                    java.nio.file.StandardCopyOption.ATOMIC_MOVE);
            } catch (java.nio.file.AtomicMoveNotSupportedException e) {
                Files.move(tmp, path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (Exception e) {
            E33Log.warn("[e33chat] Failed to save pins", e);
        }
    }

    // 判断玩家是否置顶
    public static boolean isPinnedPlayer(String name) {
        if (name == null || name.isEmpty()) return false;
        ensureLoaded();
        for (String n : players) {
            if (name.equalsIgnoreCase(n)) return true;
        }
        return false;
    }

    // 切换玩家置顶
    public static void togglePlayer(String name) {
        if (name == null || name.isEmpty()) return;
        ensureLoaded();
        String hit = null;
        for (String n : players) {
            if (name.equalsIgnoreCase(n)) { hit = n; break; }
        }
        if (hit != null) players.remove(hit);
        else players.add(name);
        save();
    }

    // 判断群聊是否置顶
    public static boolean isPinnedGroup(String name) {
        if (name == null || name.isEmpty()) return false;
        ensureLoaded();
        return groups.contains(name);
    }

    // 切换群聊置顶
    public static void toggleGroup(String name) {
        if (name == null || name.isEmpty()) return;
        ensureLoaded();
        if (!groups.remove(name)) groups.add(name);
        save();
    }

    // 玩家置顶优先排序
    public static void sortPlayers(List<String> rows) {
        ensureLoaded();
        rows.sort((a, b) -> Boolean.compare(!isPinnedPlayer(a), !isPinnedPlayer(b)));
    }

    // 群聊置顶优先排序
    public static void sortGroups(List<String> rows) {
        ensureLoaded();
        rows.sort((a, b) -> Boolean.compare(!isPinnedGroup(a), !isPinnedGroup(b)));
    }

    // 置顶数据模型
    private static final class Data {
        List<String> players;
        List<String> groups;
    }
}
