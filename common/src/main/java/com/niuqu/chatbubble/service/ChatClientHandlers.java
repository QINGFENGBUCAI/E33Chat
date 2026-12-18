package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.chat.GroupChannelState;
import com.niuqu.chatbubble.chat.HistoryEntryView;
import com.niuqu.chatbubble.image.MediaClient;
import com.niuqu.chatbubble.render.BlurRenderer;
import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.List;
import java.util.UUID;

// 客户端网络负载应用
public final class ChatClientHandlers {
    // 禁止实例化
    private ChatClientHandlers() {}

    // 聊天元数据
    public static void onChatMeta(UUID senderUUID, String senderName, String messageHash,
                                  String quoteSender, String quoteContent, List<String> mentions) {
        ChatMessageStore.applyChatMeta(senderUUID, senderName, messageHash, quoteSender, quoteContent, mentions);
    }

    // 历史消息
    public static void onHistory(List<? extends HistoryEntryView> entries) {
        ChatMessageStore.addHistoryMessages(entries);
    }

    // 基础配置
    public static void onConfig(boolean useTpa) {
        ChatMessageStore.setServerUseTpa(useTpa);
    }

    // 完整配置
    public static void onConfigV2(boolean useTpa, List<String> chat, List<String> whisper, boolean debug) {
        ChatMessageStore.setServerConfig(useTpa, chat, whisper, debug);
    }

    // EasyBot 兼容
    public static void onEasyBot(boolean enabled) {
        ChatMessageStore.setEasyBotCompat(enabled);
    }

    // 媒体能力
    public static void onMediaCap(boolean enabled) {
        MediaClient.setServerEnabled(enabled);
    }

    // 群聊消息
    public static void onGroupChat(UUID senderUUID, String senderName, String group, String content,
                                   String quoteSender, String quoteContent) {
        ChatMessageStore.addGroupMessage(Component.literal(content), senderUUID,
            Component.literal(senderName), group, quoteSender, quoteContent);
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || senderUUID == null || !senderUUID.equals(mc.player.getUUID())) {
            GroupChannelState.markUnread(group);
        }
    }

    // 群组列表
    public static void onGroupList(boolean enabled, List<String> names, List<Integer> counts, List<String> myGroups) {
        GroupChannelState.enabled = enabled;
        GroupChannelState.applyDirectory(names, counts, myGroups);
    }

    // 群组成员
    public static void onGroupMembers(String group, int total, List<String> names, List<String> roles) {
        GroupChannelState.applyMembers(group, total, names, roles);
    }

    // 群组状态
    public static void onGroupState(List<String> groups, List<Boolean> inviteOnly,
                                    List<Boolean> invited, List<String> roles) {
        GroupChannelState.applyState(groups, inviteOnly, invited, roles);
    }

    // 打开服务端配置界面
    public static void onServerConfigScreen(boolean useTpa, boolean history, boolean debug, boolean media,
                                            boolean autoClean, boolean easyBot, boolean groups,
                                            List<String> chat, List<String> whisper) {
        Minecraft mc = Minecraft.getInstance();
        Object parent = screenOf(mc);
        try {
            Class<?> type = Class.forName("com.niuqu.chatbubble.config.ServerConfigScreen");
            for (Constructor<?> ctor : type.getConstructors()) {
                if (ctor.getParameterCount() != 10) continue;
                if (parent != null && !ctor.getParameterTypes()[0].isInstance(parent)) continue;
                Object screen = ctor.newInstance(parent, useTpa, history, debug, media, autoClean,
                    easyBot, groups, chat, whisper);
                setScreen(mc, screen);
                return;
            }
        } catch (Throwable ignored) {
        }
    }

    // 进入服务器
    public static void onJoin() {
        GroupChannelState.reset();
        ChatMessageStore.resetOwnDecoratedName();
        BlurRenderer.setDisconnecting(false);
        Services.chatNetwork().sendClientHello();
    }

    // 断开服务器
    public static void onDisconnect() {
        GroupChannelState.reset();
        ChatMessageStore.resetOwnDecoratedName();
        BlurRenderer.setDisconnecting(true);
        BlurRenderer.cleanup();
    }

    // 读取当前界面
    private static Object screenOf(Minecraft mc) {
        try {
            Field f = Minecraft.class.getField("screen");
            return f.get(mc);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 设置当前界面
    private static void setScreen(Minecraft mc, Object screen) {
        for (var m : Minecraft.class.getMethods()) {
            if (!"setScreen".equals(m.getName()) || m.getParameterCount() != 1) continue;
            if (m.getParameterTypes()[0].isInstance(screen)) {
                try {
                    m.invoke(mc, screen);
                } catch (Throwable ignored) {
                }
                return;
            }
        }
    }
}
