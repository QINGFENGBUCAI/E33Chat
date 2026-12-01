package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// 媒体分块上传包（1.20.1 / 1.20.4 原始通道）
public record MediaUploadPayload(long uploadId, int index, int totalChunks,
                                 int totalBytes, String contentType, byte[] chunk) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "media_upload");

    // 读取包体
    public static MediaUploadPayload read(FriendlyByteBuf buf) {
        return new MediaUploadPayload(
            buf.readLong(),
            buf.readInt(),
            buf.readInt(),
            buf.readInt(),
            buf.readUtf(),
            buf.readByteArray()
        );
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeLong(uploadId);
        buf.writeInt(index);
        buf.writeInt(totalChunks);
        buf.writeInt(totalBytes);
        buf.writeUtf(contentType != null ? contentType : "");
        buf.writeByteArray(chunk);
        return buf;
    }
}
