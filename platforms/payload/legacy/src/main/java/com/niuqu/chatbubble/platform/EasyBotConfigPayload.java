package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// EasyBot 兼容配置包（1.20.1 / 1.20.4 原始通道）
public record EasyBotConfigPayload(boolean easyBotCompat) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "config_sync_easybot");

    // 读取包体
    public static EasyBotConfigPayload read(FriendlyByteBuf buf) {
        return new EasyBotConfigPayload(buf.readBoolean());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeBoolean(easyBotCompat);
        return buf;
    }

    // 客户端应用
    public static void handle(EasyBotConfigPayload payload) {
        ChatClientHandlers.onEasyBot(payload.easyBotCompat());
    }
}
