package com.niuqu.chatbubble.server;

import com.niuqu.chatbubble.chat.HistoryEntryView;
import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.config.ServerConfigManager;
import com.niuqu.chatbubble.service.ChatNetwork;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 服务端聊天状态（配置缓存、历史、提及与生命周期）
public final class ServerChatState {
    private static final Pattern MENTION_PATTERN = Pattern.compile("@([\\p{L}\\p{N}_]+)");
    private static final int HISTORY_MAX = 50;
    private static final Object HISTORY_LOCK = new Object();
    private static final Deque<HistoryRecord> historyBuffer = new ArrayDeque<>();

    private static boolean historyEnabled;
    private static boolean useTpa;
    private static boolean templateDebug;
    private static boolean mediaEnabled;
    private static boolean mediaAutoClean = true;
    private static boolean easyBotCompat = true;
    private static boolean groupsEnabled = true;
    private static int groupMaxCount = 20;
    private static int groupMaxMembers = 50;
    private static boolean groupCreateOpOnly = false;
    private static List<String> chatTemplates = List.of();
    private static List<String> whisperTemplates = List.of();
    private static boolean configLoaded;

    // 禁止实例化
    private ServerChatState() {}

    // 历史条目
    public record HistoryRecord(UUID senderUUID, String senderName, String content, long time,
                                boolean isSystem, String replyContent, String replySender,
                                String group) implements HistoryEntryView {}

    // 配置文件路径
    public static Path configPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT)
            .resolve("serverconfig").resolve("e33chat-server.json");
    }

    // 载入服务端配置
    public static void loadConfig(ServerConfig config) {
        useTpa = config.use_tpa;
        historyEnabled = config.history_enabled;
        templateDebug = config.template_debug;
        mediaEnabled = config.media_enabled;
        mediaAutoClean = config.media_auto_clean == null || config.media_auto_clean;
        easyBotCompat = config.easy_bot_compat == null || config.easy_bot_compat;
        groupsEnabled = config.groups_enabled == null || config.groups_enabled;
        groupMaxCount = config.group_max_count != null ? config.group_max_count : 20;
        groupMaxMembers = config.group_max_members != null ? config.group_max_members : 50;
        groupCreateOpOnly = config.group_create_op_only != null && config.group_create_op_only;
        chatTemplates = config.chat_templates != null ? config.chat_templates : List.of();
        whisperTemplates = config.whisper_templates != null ? config.whisper_templates : List.of();
        MediaServerState.invalidateConfig();
    }

    // 首次使用时加载配置
    private static void ensureConfig(MinecraftServer server) {
        if (configLoaded) return;
        configLoaded = true;
        loadConfig(ServerConfigManager.load(configPath(server)));
    }

    // 广播服务端配置
    public static void broadcastServerConfig(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            sendServerConfigTriple(player);
        }
    }

    // 发送完整配置
    public static void sendServerConfigTriple(ServerPlayer player) {
        ChatNetwork net = Services.chatNetwork();
        net.sendConfig(player, useTpa);
        net.sendConfigV2(player, useTpa, new ArrayList<>(chatTemplates), new ArrayList<>(whisperTemplates), templateDebug);
        net.sendMediaCap(player, mediaEnabled);
        net.sendEasyBot(player, easyBotCompat);
    }

    // 玩家加入
    public static void onJoin(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        ensureConfig(server);
        sendServerConfigTriple(player);
        GroupManager.sendGroupList(player);
        if (!historyEnabled) return;
        List<HistoryRecord> snapshot = snapshotHistory();
        // 群组消息走独立补发，避免私密群内容泄露与重复
        snapshot.removeIf(e -> e.group() != null);
        if (snapshot.isEmpty()) return;
        Services.chatNetwork().sendHistory(player, snapshot);
    }

    // 玩家断开
    public static void onPlayerLoggedOut(UUID id) {
        GroupManager.onPlayerLoggedOut(id);
    }

    // 服务端停止
    public static void onServerStopping(MinecraftServer server) {
        GroupManager.onServerStopping(server);
        configLoaded = false;
        PendingQuoteStore.clear();
        synchronized (HISTORY_LOCK) {
            historyBuffer.clear();
        }
    }

    // 处理玩家聊天
    public static void onServerChat(ServerPlayer sender, String rawText) {
        MinecraftServer server = sender.level().getServer();
        if (server == null) return;
        int playerCount = server.getPlayerList().getPlayerCount();
        List<String> mentions = extractMentions(rawText, playerCount);
        PendingQuoteStore.PendingQuote quote = PendingQuoteStore.take(sender.getUUID());
        String messageHash = quote != null ? quote.messageHash() : String.valueOf(rawText.hashCode());
        String quoteSender = quote != null ? quote.quotedSenderName() : "";
        String quoteContent = quote != null ? quote.quotedContent() : "";
        if (quote != null || !mentions.isEmpty()) {
            ChatNetwork.ChatMeta meta = new ChatNetwork.ChatMeta(sender.getUUID(),
                sender.getName().getString(), messageHash, quoteSender, quoteContent, mentions);
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                Services.chatNetwork().sendChatMeta(player, meta);
            }
        }
        addHistory(new HistoryRecord(sender.getUUID(), sender.getName().getString(), rawText,
            System.currentTimeMillis(), false,
            quote != null ? quote.quotedContent() : null,
            quote != null ? quote.quotedSenderName() : null, null));
    }

    // 写入历史
    public static void addHistory(HistoryRecord entry) {
        if (entry == null) return;
        synchronized (HISTORY_LOCK) {
            historyBuffer.addLast(entry);
            while (historyBuffer.size() > HISTORY_MAX && historyBuffer.pollFirst() != null) {
            }
        }
    }

    // 写入历史字段
    public static void addHistory(UUID senderUUID, String senderName, String content, long time,
                                  boolean isSystem, String replyContent, String replySender, String group) {
        addHistory(new HistoryRecord(senderUUID, senderName, content, time, isSystem,
            replyContent, replySender, group));
    }

    // 历史快照
    public static List<HistoryRecord> snapshotHistory() {
        synchronized (HISTORY_LOCK) {
            return new ArrayList<>(historyBuffer);
        }
    }

    // 反射读取聊天原文（跨版本事件字段差异）
    public static String rawChatText(Object message) {
        if (message == null) return "";
        for (String name : new String[]{"getContent", "signedContent", "decoratedContent", "getRawText", "getMessage"}) {
            try {
                java.lang.reflect.Method method =
                    com.niuqu.chatbubble.compat.Reflect.publicMethod(message.getClass(), name);
                if (method == null) continue;
                Object v = method.invoke(message);
                if (v instanceof Component c) return c.getString();
                if (v != null) return String.valueOf(v);
            } catch (Throwable ignored) {
            }
        }
        return "";
    }

    // 解析提及
    private static List<String> extractMentions(String text, int playerCount) {        if (playerCount <= 1) return Collections.emptyList();
        List<String> mentions = new ArrayList<>();
        Matcher m = MENTION_PATTERN.matcher(text);
        while (m.find()) mentions.add(m.group(1));
        return mentions;
    }

    // 由当前状态生成配置
    public static ServerConfig toServerConfig() {
        ServerConfig cfg = new ServerConfig();
        cfg.use_tpa = useTpa;
        cfg.history_enabled = historyEnabled;
        cfg.template_debug = templateDebug;
        cfg.media_enabled = mediaEnabled;
        cfg.media_auto_clean = mediaAutoClean;
        cfg.easy_bot_compat = easyBotCompat;
        cfg.groups_enabled = groupsEnabled;
        cfg.group_max_count = groupMaxCount;
        cfg.group_max_members = groupMaxMembers;
        cfg.group_create_op_only = groupCreateOpOnly;
        cfg.chat_templates = new ArrayList<>(chatTemplates);
        cfg.whisper_templates = new ArrayList<>(whisperTemplates);
        return cfg;
    }

    // 设置模板
    public static void setTemplates(List<String> chat, List<String> whisper, boolean debug) {
        chatTemplates = chat;
        whisperTemplates = whisper;
        templateDebug = debug;
    }

    public static boolean useTpa() { return useTpa; }
    public static boolean historyEnabled() { return historyEnabled; }
    public static boolean templateDebug() { return templateDebug; }
    public static boolean mediaEnabled() { return mediaEnabled; }
    public static boolean mediaAutoClean() { return mediaAutoClean; }
    public static boolean easyBotCompat() { return easyBotCompat; }
    public static boolean groupsEnabled() { return groupsEnabled; }
    public static int groupMaxCount() { return groupMaxCount; }
    public static int groupMaxMembers() { return groupMaxMembers; }
    public static boolean groupCreateOpOnly() { return groupCreateOpOnly; }
    public static List<String> chatTemplates() { return chatTemplates; }
    public static List<String> whisperTemplates() { return whisperTemplates; }
}
