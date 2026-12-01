package com.niuqu.chatbubble.server;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.service.ChatNetwork;
import com.niuqu.chatbubble.service.Permissions;
import com.niuqu.chatbubble.service.PlayerMessages;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

// 群组管理器
public final class GroupManager {
    public static final int MAX_NAME_LEN = 12;

    private static final long SAY_COOLDOWN_MS = 500;
    private static final int MAX_CONTENT = 1024;
    private static final String FILE_NAME = "e33chat-groups.json";

    // 群组数据
    public static final class Group {
        public UUID owner;
        public LinkedHashSet<UUID> members = new LinkedHashSet<>();

        // 构造群组数据
        Group(UUID owner, LinkedHashSet<UUID> members) {
            this.owner = owner;
            this.members = members;
        }
    }

    private static final Map<String, Group> groups = new LinkedHashMap<>();
    private static final Set<UUID> modClients = new HashSet<>();
    private static final Map<UUID, Long> lastSay = new HashMap<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MinecraftServer boundServer;

    // 禁止实例化
    private GroupManager() {}

    // 校验群组名称
    public static boolean isValidGroupName(String name) {
        if (name == null || name.isEmpty() || name.length() > MAX_NAME_LEN) return false;
        if (name.charAt(0) == '#') return false;
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (Character.isWhitespace(c)) return false;
            if (c == '[' || c == ']' || c == '<' || c == '>' || c == '§') return false;
        }
        return true;
    }

    // 拆分群聊发言
    public static String[] splitSay(String rest) {
        String s = rest == null ? "" : rest.trim();
        for (int i = 0; i < s.length(); i++) {
            if (Character.isWhitespace(s.charAt(i))) {
                return new String[]{s.substring(0, i), s.substring(i + 1).trim()};
            }
        }
        return new String[]{s, ""};
    }

    // 判断群组是否存在
    public static boolean exists(String name) {
        return name != null && groups.containsKey(name);
    }

    // 判断是否群成员
    public static boolean isMember(String name, UUID id) {
        Group g = name != null ? groups.get(name) : null;
        return g != null && g.members.contains(id);
    }

    // 获取群组快照
    public static Map<String, Group> snapshot() {
        return Collections.unmodifiableMap(groups);
    }

    // 创建群组
    public static void create(ServerPlayer player, String name) {
        if (!guard(player)) return;
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        ensureLoaded(server);
        if (!isValidGroupName(name)) { fail(player, "e33chat.group.bad_name", MAX_NAME_LEN); return; }
        if (groups.containsKey(name)) { fail(player, "e33chat.group.exists", name); return; }
        if (ServerChatState.groupCreateOpOnly() && !Permissions.isOp(player)) {
            fail(player, "e33chat.group.op_only");
            return;
        }
        int max = ServerChatState.groupMaxCount();
        if (groups.size() >= max) { fail(player, "e33chat.group.limit", max); return; }
        LinkedHashSet<UUID> members = new LinkedHashSet<>();
        members.add(player.getUUID());
        groups.put(name, new Group(player.getUUID(), members));
        save(server);
        ok(player, "e33chat.group.created", name);
        broadcastGroupList(server);
    }

    // 加入群组
    public static void join(ServerPlayer player, String name) {
        if (!guard(player)) return;
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        ensureLoaded(server);
        Group g = groups.get(name);
        if (g == null) { fail(player, "e33chat.group.missing", name); return; }
        if (g.members.contains(player.getUUID())) { fail(player, "e33chat.group.already_in", name); return; }
        int max = ServerChatState.groupMaxMembers();
        if (g.members.size() >= max) { fail(player, "e33chat.group.full", name, max); return; }
        g.members.add(player.getUUID());
        save(server);
        ok(player, "e33chat.group.joined", name);
        broadcastGroupList(server);
    }

    // 退出群组
    public static void leave(ServerPlayer player, String name) {
        if (!guard(player)) return;
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        ensureLoaded(server);
        Group g = groups.get(name);
        if (g == null || !g.members.remove(player.getUUID())) {
            fail(player, "e33chat.group.not_member_short", name);
            return;
        }
        if (g.members.isEmpty()) {
            groups.remove(name);
            ok(player, "e33chat.group.disbanded_empty", name);
        } else {
            if (player.getUUID().equals(g.owner)) {
                g.owner = g.members.iterator().next();
            }
            ok(player, "e33chat.group.left", name);
        }
        save(server);
        broadcastGroupList(server);
    }

    // 删除群组
    public static void delete(ServerPlayer player, String name) {
        if (!guard(player)) return;
        MinecraftServer server = player.level().getServer();
        if (server == null) return;
        ensureLoaded(server);
        Group g = groups.get(name);
        if (g == null) { fail(player, "e33chat.group.missing", name); return; }
        if (!player.getUUID().equals(g.owner) && !Permissions.isOp(player)) {
            fail(player, "e33chat.group.not_owner", name);
            return;
        }
        groups.remove(name);
        save(server);
        ok(player, "e33chat.group.deleted", name);
        broadcastGroupList(server);
    }

    // 发送群聊消息
    public static void say(ServerPlayer sender, String name, String content) {
        if (!ServerChatState.groupsEnabled()) { fail(sender, "e33chat.group.disabled"); return; }
        MinecraftServer server = sender.level().getServer();
        if (server == null) return;
        ensureLoaded(server);
        Group g = groups.get(name);
        if (g == null) { fail(sender, "e33chat.group.missing", name); return; }
        if (!g.members.contains(sender.getUUID())) { fail(sender, "e33chat.group.not_member_short", name); return; }
        long now = System.currentTimeMillis();
        Long last = lastSay.get(sender.getUUID());
        if (last != null && now - last < SAY_COOLDOWN_MS) { fail(sender, "e33chat.group.cooldown"); return; }
        String text = content == null ? "" : content.trim();
        if (text.isEmpty()) { fail(sender, "e33chat.group.empty"); return; }
        if (text.length() > MAX_CONTENT) text = text.substring(0, MAX_CONTENT);
        lastSay.put(sender.getUUID(), now);
        String senderName = sender.getName().getString();
        PendingQuoteStore.PendingQuote quote = PendingQuoteStore.take(sender.getUUID());
        String vanillaLine = "[" + name + "] <" + senderName + "> " + text;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (!g.members.contains(p.getUUID())) continue;
            if (modClients.contains(p.getUUID())) {
                Services.chatNetwork().sendGroupChat(p, sender.getUUID(), senderName, name, text,
                    quote != null ? quote.quotedSenderName() : null,
                    quote != null ? quote.quotedContent() : null);
            } else {
                PlayerMessages.send(p, Component.literal(vanillaLine));
            }
        }
        ServerChatState.addHistory(sender.getUUID(), senderName, text, now, false,
            quote != null ? quote.quotedContent() : null,
            quote != null ? quote.quotedSenderName() : null,
            name);
    }

    // 处理客户端握手
    public static void onClientHello(ServerPlayer player) {
        modClients.add(player.getUUID());
        MinecraftServer server = player.level().getServer();
        if (server != null) ensureLoaded(server);
        sendGroupList(player);
    }

    // 处理玩家退出
    public static void onPlayerLoggedOut(UUID id) {
        modClients.remove(id);
        lastSay.remove(id);
    }

    // 发送群组列表
    public static void sendGroupList(ServerPlayer player) {
        MinecraftServer server = player.level().getServer();
        boolean enabled = ServerChatState.groupsEnabled() && isDedicated(server);
        List<String> names = new ArrayList<>(groups.keySet());
        List<Integer> counts = new ArrayList<>();
        List<String> mine = new ArrayList<>();
        for (var e : groups.entrySet()) {
            counts.add(e.getValue().members.size());
            if (e.getValue().members.contains(player.getUUID())) mine.add(e.getKey());
        }
        Services.chatNetwork().sendGroupList(player, enabled, names, counts, mine);
    }

    // 是否独立服务器
    private static boolean isDedicated(MinecraftServer server) {
        return server != null && server.isDedicatedServer();
    }

    // 广播群组列表
    public static void broadcastGroupList(MinecraftServer server) {
        if (server == null) return;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (modClients.contains(p.getUUID())) sendGroupList(p);
        }
    }

    // 分发群组操作
    public static void handleAction(ServerPlayer player, int action, String name) {
        switch (action) {
            case ChatNetwork.GROUP_CREATE -> create(player, name);
            case ChatNetwork.GROUP_JOIN -> join(player, name);
            case ChatNetwork.GROUP_LEAVE -> leave(player, name);
            case ChatNetwork.GROUP_DELETE -> delete(player, name);
            default -> { }
        }
    }

    // 确保已加载
    private static void ensureLoaded(MinecraftServer server) {
        if (boundServer == server) return;
        load(server);
    }

    // 获取存档文件路径
    private static Path file(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT)
            .resolve("serverconfig").resolve(FILE_NAME);
    }

    // 加载群组数据
    private static void load(MinecraftServer server) {
        groups.clear();
        boundServer = server;
        Path f = file(server);
        if (!Files.exists(f)) return;
        try {
            String json = Files.readString(f, StandardCharsets.UTF_8);
            Root root = GSON.fromJson(json, Root.class);
            if (root == null || root.groups == null) return;
            for (var e : root.groups.entrySet()) {
                if (e.getValue() == null || e.getValue().members == null) continue;
                if (!isValidGroupName(e.getKey())) continue;
                groups.put(e.getKey(), new Group(e.getValue().owner, new LinkedHashSet<>(e.getValue().members)));
            }
        } catch (Exception ex) {
            E33Log.warn("[e33chat] Failed to load groups", ex);
        }
    }

    // 保存群组数据
    private static void save(MinecraftServer server) {
        if (server == null) return;
        try {
            Path f = file(server);
            Files.createDirectories(f.getParent());
            Root root = new Root();
            root.groups = new LinkedHashMap<>();
            for (var e : groups.entrySet()) {
                StoredGroup sg = new StoredGroup();
                sg.owner = e.getValue().owner;
                sg.members = new ArrayList<>(e.getValue().members);
                root.groups.put(e.getKey(), sg);
            }
            Files.writeString(f, GSON.toJson(root), StandardCharsets.UTF_8);
        } catch (IOException ex) {
            E33Log.warn("[e33chat] Failed to save groups", ex);
        }
    }

    // 服务端停止处理
    public static void onServerStopping(MinecraftServer server) {
        if (server != null) save(server);
        groups.clear();
        modClients.clear();
        lastSay.clear();
        boundServer = null;
    }

    // 校验群组开关
    private static boolean guard(ServerPlayer p) {
        if (ServerChatState.groupsEnabled()) return true;
        fail(p, "e33chat.group.disabled");
        return false;
    }

    // 发送提示
    private static void ok(ServerPlayer p, String key, Object... args) {
        PlayerMessages.send(p, Component.translatable(key, args));
    }

    // 发送失败提示
    private static void fail(ServerPlayer p, String key, Object... args) {
        PlayerMessages.send(p, Component.translatable(key, args));
    }

    // 存档根结构
    public static class Root {
        public Map<String, StoredGroup> groups;
    }

    // 存档群组结构
    public static class StoredGroup {
        public UUID owner;
        public List<UUID> members;
    }
}
