package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// 完整配置同步包（1.20.6 - 1.21.10 自定义负载）
public record ConfigSyncV2Payload(boolean useTpa, List<String> chatTemplates,
                                  List<String> whisperTemplates, boolean templateDebug)
    implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<ConfigSyncV2Payload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "config_sync_v2"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, ConfigSyncV2Payload> CODEC =
        StreamCodec.ofMember(ConfigSyncV2Payload::write, ConfigSyncV2Payload::read);

    private static final int MAX_LIST_ENTRIES = 256;

    // 读取包体
    public static ConfigSyncV2Payload read(FriendlyByteBuf buf) {
        return new ConfigSyncV2Payload(buf.readBoolean(), readList(buf), readList(buf), buf.readBoolean());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(useTpa);
        writeList(buf, chatTemplates);
        writeList(buf, whisperTemplates);
        buf.writeBoolean(templateDebug);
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

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handle(ConfigSyncV2Payload payload) {
        ChatClientHandlers.onConfigV2(payload.useTpa(), payload.chatTemplates(),
            payload.whisperTemplates(), payload.templateDebug());
    }
}
