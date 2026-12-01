package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// 媒体分块响应包（1.20.1 / 1.20.4 原始通道）
public record MediaResponsePayload(String mediaId, int index, int totalChunks, byte[] chunk) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "media_response");

    // 读取包体
    public static MediaResponsePayload read(FriendlyByteBuf buf) {
        return new MediaResponsePayload(
            buf.readUtf(),
            buf.readInt(),
            buf.readInt(),
            buf.readByteArray()
        );
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeUtf(mediaId);
        buf.writeInt(index);
        buf.writeInt(totalChunks);
        buf.writeByteArray(chunk);
        return buf;
    }
}
