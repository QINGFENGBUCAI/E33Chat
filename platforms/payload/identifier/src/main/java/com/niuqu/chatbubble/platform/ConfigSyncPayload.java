package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// 基础配置同步包（1.21.11 及 26.x 自定义负载）
public record ConfigSyncPayload(boolean useTpa) implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<ConfigSyncPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("e33chat", "config_sync"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, ConfigSyncPayload> CODEC =
        StreamCodec.ofMember(ConfigSyncPayload::write, ConfigSyncPayload::read);

    // 读取包体
    public static ConfigSyncPayload read(FriendlyByteBuf buf) {
        return new ConfigSyncPayload(buf.readBoolean());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(useTpa);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handle(ConfigSyncPayload payload) {
        ChatClientHandlers.onConfig(payload.useTpa());
    }
}
