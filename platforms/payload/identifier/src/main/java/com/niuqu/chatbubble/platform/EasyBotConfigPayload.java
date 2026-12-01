package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// EasyBot 兼容配置包（1.21.11 及 26.x 自定义负载）
public record EasyBotConfigPayload(boolean easyBotCompat) implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<EasyBotConfigPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("e33chat", "config_sync_easybot"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, EasyBotConfigPayload> CODEC =
        StreamCodec.ofMember(EasyBotConfigPayload::write, EasyBotConfigPayload::read);

    // 读取包体
    public static EasyBotConfigPayload read(FriendlyByteBuf buf) {
        return new EasyBotConfigPayload(buf.readBoolean());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(easyBotCompat);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handle(EasyBotConfigPayload payload) {
        ChatClientHandlers.onEasyBot(payload.easyBotCompat());
    }
}
