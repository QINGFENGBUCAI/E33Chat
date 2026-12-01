package com.niuqu.chatbubble.chat.capture;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

// 聊天消息分类
public final class ChatClassifier {
    // 私有构造
    private ChatClassifier() {}

    // 取名字候选列表
    public static String[] nameCandidates(PlayerInfo info) {
        var out = new java.util.LinkedHashSet<String>();
        String profile = Services.profileName(info.getProfile());
        addNameVariants(out, profile);
        var tab = info.getTabListDisplayName();
        if (tab != null) addNameVariants(out, tab.getString().trim());
        return out.toArray(new String[0]);
    }

    // 添加名字变体
    public static void addNameVariants(java.util.Set<String> out, String name) {
        if (name == null || name.isEmpty()) return;
        out.add(name);
        String stripped = name.replaceAll("§.", "");
        if (!stripped.isEmpty()) out.add(stripped);
    }

    // 是否原版广播
    public static boolean isVanillaBroadcast(Component message) {
        if (message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc) {
            String key = tc.getKey();
            return key.startsWith("chat.type.advancement.")
                || key.startsWith("death.")
                || key.startsWith("multiplayer.player.")
                || key.startsWith("commands.")
                || key.equals("chat.type.admin")
                || key.equals("chat.type.announcement")
                || key.equals("chat.type.emote")
                || key.startsWith("chat.type.team.");
        }
        return false;
    }

    private static final java.util.List<String> JOIN_LEAVE_SUFFIXES = java.util.List.of(
        "joined the game", "left the game",
        "加入了游戏", "离开了游戏",
        "加入游戏", "离开游戏");

    // 是否进退服消息
    public static boolean isJoinLeaveMessage(String text) {
        if (text == null) return false;
        String t = text.replaceAll("§.", "").trim();
        for (String suffix : JOIN_LEAVE_SUFFIXES) {
            if (t.endsWith(suffix)) return true;
        }
        return false;
    }

    // 参数转文本组件
    public static Component argAsComponent(Object arg) {
        return arg instanceof Component c ? c : Component.literal(String.valueOf(arg));
    }

    // 解析在线玩家
    public static PlayerInfo resolveOnlinePlayer(String displayName) {
        var player = Minecraft.getInstance().player;
        if (player == null || player.connection == null || displayName.isEmpty()) return null;
        var online = player.connection.getOnlinePlayers();
        for (var info : online) {
            for (String cand : nameCandidates(info)) {
                if (cand.equals(displayName)) return info;
            }
        }
        PlayerInfo best = null;
        int bestLen = 0;
        for (var info : online) {
            for (String cand : nameCandidates(info)) {
                if (cand.length() >= 3 && cand.length() > bestLen && displayName.contains(cand)) {
                    best = info;
                    bestLen = cand.length();
                }
            }
        }
        return best;
    }

    // 按语言键分类
    public static boolean classifyByKey(Component message) {
        if (!(message.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents tc)) return false;
        String key = tc.getKey();
        Object[] args = tc.getArgs();
        if (key.equals("commands.message.display.incoming") && args.length >= 2) {
            Component name = argAsComponent(args[0]);
            Component content = argAsComponent(args[1]);
            String displayName = name.getString().replaceAll("§.", "").trim();
            var info = resolveOnlinePlayer(displayName);
            String profile = info != null ? Services.profileName(info.getProfile()) : displayName;
            UUID uuid = info != null ? Services.profileId(info.getProfile()) : new UUID(0, 0);
            ChatMessageStore.debugLog(() -> "[e33chat] Key(whisper in) | name=" + profile + " | content='" + content.getString() + "'");
            ChatMessageStore.setPendingMeta(new ChatMessageStore.SenderMeta(uuid, name, content, false, profile, true, profile));
            return true;
        }
        if (key.equals("commands.message.display.outgoing")) {
            if (ChatMessageStore.hasPendingWhisperEcho()) {
                ChatMessageStore.consumeWhisperEcho();
                ChatMessageStore.markSuppressCapture();
                ChatMessageStore.debugLog(() -> "[e33chat] Key(whisper echo suppressed)");
                return true;
            }
            var player = Minecraft.getInstance().player;
            if (player != null && args.length >= 2) {
                String partner = argAsComponent(args[0]).getString().replaceAll("§.", "").trim();
                Component content = argAsComponent(args[1]);
                String own = player.getName().getString();
                ChatMessageStore.debugLog(() -> "[e33chat] Key(whisper out) | partner=" + partner + " | content='" + content.getString() + "'");
                ChatMessageStore.setPendingMeta(new ChatMessageStore.SenderMeta(player.getUUID(),
                    ChatMessageStore.ownDisplayName(), content, false, own, true, partner));
                return true;
            }
            return false;
        }
        if (key.equals("chat.type.text") && args.length >= 2) {
            Component name = argAsComponent(args[0]);
            Component content = argAsComponent(args[1]);
            String contentStr = content.getString();
            if (contentStr.startsWith("xaero-waypoint:")
                || contentStr.startsWith("xaero_waypoint:")
                || contentStr.startsWith("xaero_waypoint_add:")) {
                ChatMessageStore.debugLog(() -> "[e33chat] Key(waypoint data) -> system");
                ChatMessageStore.setPendingMeta(new ChatMessageStore.SenderMeta(new UUID(0, 0),
                    Component.translatable("e33chat.sender.system"), message, true, null, false, null));
                return true;
            }
            String displayName = name.getString().replaceAll("§.", "").trim();
            var info = resolveOnlinePlayer(displayName);
            String profile;
            UUID uuid;
            if (info != null) {
                profile = Services.profileName(info.getProfile());
                uuid = Services.profileId(info.getProfile());
            } else {
                UUID su = ChatMessageStore.findSeenUuid(displayName);
                if (su != null) {
                    profile = displayName;
                    uuid = su;
                } else {
                    profile = displayName;
                    uuid = new UUID(0, 0);
                }
            }
            ChatMessageStore.debugLog(() -> "[e33chat] Key(chat) | name=" + profile + " | display='" + name.getString() + "' | content='" + content.getString() + "'");
            ChatMessageStore.setPendingMeta(new ChatMessageStore.SenderMeta(uuid, name, content, false, profile, false, null));
            return true;
        }
        if (isVanillaBroadcast(message)) {
            boolean isSystem = Services.config() == null || !Services.config().systemChatAsBubble();
            ChatMessageStore.debugLog(() -> "[e33chat] Key(broadcast) | key=" + key);
            ChatMessageStore.setPendingMeta(new ChatMessageStore.SenderMeta(new UUID(0, 0),
                Component.translatable("e33chat.sender.system"), message, isSystem, null, false, null));
            return true;
        }
        return false;
    }
}
