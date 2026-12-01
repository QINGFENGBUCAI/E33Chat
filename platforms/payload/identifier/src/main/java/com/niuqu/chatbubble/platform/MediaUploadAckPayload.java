package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

// 媒体上传确认包（1.21.11 及 26.x 自定义负载）
public record MediaUploadAckPayload(long uploadId, String mediaId, String error)
        implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<MediaUploadAckPayload> TYPE =
        new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("e33chat", "media_upload_ack"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, MediaUploadAckPayload> CODEC =
        StreamCodec.ofMember(MediaUploadAckPayload::write, MediaUploadAckPayload::read);

    // 读取包体
    public static MediaUploadAckPayload read(FriendlyByteBuf buf) {
        return new MediaUploadAckPayload(
            buf.readLong(),
            nullOrEmpty(buf.readUtf()),
            nullOrEmpty(buf.readUtf())
        );
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeLong(uploadId);
        buf.writeUtf(mediaId != null ? mediaId : "");
        buf.writeUtf(error != null ? error : "");
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 空串转空值
    private static String nullOrEmpty(String s) { return s == null || s.isEmpty() ? null : s; }
}
