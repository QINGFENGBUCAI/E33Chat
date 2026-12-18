package com.niuqu.chatbubble.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.niuqu.chatbubble.E33Log;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// 群组离线消息存储（每群最近 100 条）
public final class GroupHistoryStore {
    public static final int MAX_PER_GROUP = 100;
    private static final String FILE_NAME = "e33chat-group-history.json";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<String, Deque<StoredMessage>> history = new LinkedHashMap<>();
    private static MinecraftServer boundServer;

    // 禁止实例化
    private GroupHistoryStore() {}

    // 历史消息
    public static class StoredMessage {
        public UUID sender;
        public String senderName;
        public String content;
        public long time;
        public String quoteSender;
        public String quoteContent;

        // 空构造（反序列化）
        public StoredMessage() {}

        // 构造历史消息
        public StoredMessage(UUID sender, String senderName, String content, long time,
                             String quoteSender, String quoteContent) {
            this.sender = sender;
            this.senderName = senderName;
            this.content = content;
            this.time = time;
            this.quoteSender = quoteSender;
            this.quoteContent = quoteContent;
        }
    }

    // 载入历史
    public static void load(MinecraftServer server) {
        history.clear();
        boundServer = server;
        Path f = file(server);
        if (!Files.exists(f)) return;
        try {
            Root root = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Root.class);
            if (root == null || root.groups == null) return;
            for (var e : root.groups.entrySet()) {
                if (e.getKey() == null || e.getValue() == null) continue;
                Deque<StoredMessage> deque = new ArrayDeque<>();
                for (StoredMessage m : e.getValue()) {
                    if (m == null || m.content == null || m.content.isBlank()) continue;
                    deque.addLast(m);
                    while (deque.size() > MAX_PER_GROUP && deque.pollFirst() != null) {
                    }
                }
                if (!deque.isEmpty()) history.put(e.getKey(), deque);
            }
        } catch (Exception ex) {
            E33Log.warn("[e33chat] Failed to load group history", ex);
        }
    }

    // 追加群组消息
    public static void append(MinecraftServer server, String group, StoredMessage message) {
        if (server == null || group == null || message == null) return;
        if (boundServer != server) load(server);
        Deque<StoredMessage> deque = history.computeIfAbsent(group, k -> new ArrayDeque<>());
        deque.addLast(message);
        while (deque.size() > MAX_PER_GROUP && deque.pollFirst() != null) {
        }
        save(server);
    }

    // 取最近消息快照
    public static List<StoredMessage> recent(String group) {
        Deque<StoredMessage> deque = group != null ? history.get(group) : null;
        return deque == null ? List.of() : new ArrayList<>(deque);
    }

    // 清空群组历史
    public static void clear(MinecraftServer server, String group) {
        if (group == null) return;
        if (history.remove(group) != null && server != null) save(server);
    }

    // 删除已不存在群组的历史
    public static void retain(Set<String> names) {
        if (history.keySet().removeIf(k -> !names.contains(k)) && boundServer != null) save(boundServer);
    }

    // 服务端停止
    public static void onServerStopping(MinecraftServer server) {
        if (server != null) save(server);
        history.clear();
        boundServer = null;
    }

    // 获取存档文件路径
    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT)
            .resolve("serverconfig").resolve(FILE_NAME);
    }

    // 保存历史
    private static void save(MinecraftServer server) {
        if (server == null) return;
        try {
            Path f = file(server);
            Files.createDirectories(f.getParent());
            Root root = new Root();
            root.groups = new LinkedHashMap<>();
            for (var e : history.entrySet()) {
                root.groups.put(e.getKey(), new ArrayList<>(e.getValue()));
            }
            Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            E33Log.warn("[e33chat] Failed to save group history", ex);
        }
    }

    // 存档根结构
    public static class Root {
        public Map<String, List<StoredMessage>> groups;
    }
}
