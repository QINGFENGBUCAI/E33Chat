package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// 完整配置同步包（1.20.1 / 1.20.4 原始通道）
public record ConfigSyncV2Payload(boolean useTpa, List<String> chatTemplates,
                                  List<String> whisperTemplates, boolean templateDebug) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "config_sync_v2");
    private static final int MAX_LIST_ENTRIES = 256;

    // 读取包体
    public static ConfigSyncV2Payload read(FriendlyByteBuf buf) {
        return new ConfigSyncV2Payload(buf.readBoolean(), readList(buf), readList(buf), buf.readBoolean());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeBoolean(useTpa);
        writeList(buf, chatTemplates);
        writeList(buf, whisperTemplates);
        buf.writeBoolean(templateDebug);
        return buf;
    }

    // 读取字符串列表
    private static List<String> readList(FriendlyByteBuf buf) {
        int count = Math.min(Math.max(buf.readInt(), 0), MAX_LIST_ENTRIES);
        List<String> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) out.add(buf.readUtf());
        return out;
    }

    // 写入字符串列表
    private static void writeList(FriendlyByteBuf buf, List<String> list) {
        buf.writeInt(list.size());
        for (String s : list) buf.writeUtf(s);
    }

    // 客户端应用
    public static void handle(ConfigSyncV2Payload payload) {
        ChatClientHandlers.onConfigV2(payload.useTpa(), payload.chatTemplates(),
            payload.whisperTemplates(), payload.templateDebug());
    }
}
