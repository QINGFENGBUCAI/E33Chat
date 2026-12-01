package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

// 媒体上传确认包（1.20.1 / 1.20.4 原始通道）
public record MediaUploadAckPayload(long uploadId, String mediaId, String error) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "media_upload_ack");

    // 读取包体
    public static MediaUploadAckPayload read(FriendlyByteBuf buf) {
        return new MediaUploadAckPayload(
            buf.readLong(),
            nullOrEmpty(buf.readUtf()),
            nullOrEmpty(buf.readUtf())
        );
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeLong(uploadId);
        buf.writeUtf(mediaId != null ? mediaId : "");
        buf.writeUtf(error != null ? error : "");
        return buf;
    }

    // 空串转空值
    private static String nullOrEmpty(String s) { return s == null || s.isEmpty() ? null : s; }
}
