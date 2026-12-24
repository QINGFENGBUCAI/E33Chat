package com.niuqu.chatbubble.config;

import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

// 服务端配置网络传输对象
public record ServerConfigDto(boolean useTpa, boolean historyEnabled, boolean templateDebug,
                              boolean mediaEnabled, boolean mediaAutoClean, boolean easyBotCompat,
                              boolean groupsEnabled,
                              List<String> chatTemplates, List<String> whisperTemplates) {
    private static final int MAX_LIST_ENTRIES = 256;

    // 编码配置数据
    public static void encode(ServerConfigDto dto, FriendlyByteBuf buf) {
        buf.writeBoolean(dto.useTpa);
        buf.writeBoolean(dto.historyEnabled);
        buf.writeBoolean(dto.templateDebug);
        buf.writeBoolean(dto.mediaEnabled);
        buf.writeBoolean(dto.mediaAutoClean);
        buf.writeBoolean(dto.easyBotCompat);
        buf.writeBoolean(dto.groupsEnabled);
        writeList(buf, dto.chatTemplates);
        writeList(buf, dto.whisperTemplates);
    }

    // 解码配置数据
    public static ServerConfigDto decode(FriendlyByteBuf buf) {
        boolean useTpa = buf.readBoolean();
        boolean history = buf.readBoolean();
        boolean debug = buf.readBoolean();
        boolean media = buf.readBoolean();
        boolean autoClean = buf.readBoolean();
        boolean easyBot = buf.readBoolean();
        boolean groups = buf.readBoolean();
        List<String> chat = readList(buf);
        List<String> whisper = readList(buf);
        return new ServerConfigDto(useTpa, history, debug, media, autoClean, easyBot, groups, chat, whisper);
    }

    // 由服务端配置生成
    public static ServerConfigDto of(ServerConfig cfg) {
        return new ServerConfigDto(cfg.use_tpa, cfg.history_enabled, cfg.template_debug,
            cfg.media_enabled, !Boolean.FALSE.equals(cfg.media_auto_clean),
            !Boolean.FALSE.equals(cfg.easy_bot_compat), !Boolean.FALSE.equals(cfg.groups_enabled),
            cfg.chat_templates != null ? new ArrayList<>(cfg.chat_templates) : List.of(),
            cfg.whisper_templates != null ? new ArrayList<>(cfg.whisper_templates) : List.of());
    }

    // 读取字符串列表
    private static List<String> readList(FriendlyByteBuf buf) {
        int count = Math.min(Math.max(buf.readInt(), 0), MAX_LIST_ENTRIES);
        List<String> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) out.add(readString(buf));
        return out;
    }

    // 写入字符串列表
    private static void writeList(FriendlyByteBuf buf, List<String> list) {
        buf.writeInt(list.size());
        for (String s : list) writeString(buf, s);
    }

    // 跨版本写字符串
    private static void writeString(FriendlyByteBuf buf, String value) {
        java.lang.reflect.Method method = com.niuqu.chatbubble.compat.Reflect.publicMethod(
            FriendlyByteBuf.class, "writeString", String.class);
        if (method == null) {
            method = com.niuqu.chatbubble.compat.Reflect.publicMethod(FriendlyByteBuf.class, "writeUtf", String.class);
        }
        if (method == null) return;
        try {
            method.invoke(buf, value);
        } catch (Throwable ignored) {
        }
    }

    // 跨版本读字符串
    private static String readString(FriendlyByteBuf buf) {
        java.lang.reflect.Method method = com.niuqu.chatbubble.compat.Reflect.publicMethod(
            FriendlyByteBuf.class, "readString");
        if (method == null) {
            method = com.niuqu.chatbubble.compat.Reflect.publicMethod(FriendlyByteBuf.class, "readUtf");
        }
        if (method == null) return "";
        try {
            Object value = method.invoke(buf);
            return value instanceof String s ? s : "";
        } catch (Throwable ignored) {
            return "";
        }
    }
}
