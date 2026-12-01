package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// 基础配置同步包（1.20.1 / 1.20.4 原始通道）
public record ConfigSyncPayload(boolean useTpa) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "config_sync");

    // 读取包体
    public static ConfigSyncPayload read(FriendlyByteBuf buf) {
        return new ConfigSyncPayload(buf.readBoolean());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeBoolean(useTpa);
        return buf;
    }

    // 客户端应用
    public static void handle(ConfigSyncPayload payload) {
        ChatClientHandlers.onConfig(payload.useTpa());
    }
}
