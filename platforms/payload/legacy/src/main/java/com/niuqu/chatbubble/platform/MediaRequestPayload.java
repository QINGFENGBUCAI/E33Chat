package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// 媒体分块请求包（1.20.1 / 1.20.4 原始通道）
public record MediaRequestPayload(String mediaId) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "media_request");

    // 读取包体
    public static MediaRequestPayload read(FriendlyByteBuf buf) {
        return new MediaRequestPayload(buf.readUtf());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeUtf(mediaId);
        return buf;
    }
}
