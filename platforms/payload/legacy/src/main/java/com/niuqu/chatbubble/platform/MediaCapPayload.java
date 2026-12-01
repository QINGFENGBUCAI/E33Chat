package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// 媒体能力同步包（1.20.1 / 1.20.4 原始通道）
public record MediaCapPayload(boolean mediaEnabled) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "media_cap");

    // 读取包体
    public static MediaCapPayload read(FriendlyByteBuf buf) {
        return new MediaCapPayload(buf.readBoolean());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeBoolean(mediaEnabled);
        return buf;
    }
}
