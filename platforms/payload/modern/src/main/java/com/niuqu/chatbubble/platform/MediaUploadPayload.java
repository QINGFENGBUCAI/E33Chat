package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// 媒体分块上传包（1.20.6 - 1.21.10 自定义负载）
public record MediaUploadPayload(long uploadId, int index, int totalChunks,
                                 int totalBytes, String contentType, byte[] chunk)
        implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<MediaUploadPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "media_upload"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, MediaUploadPayload> CODEC =
        StreamCodec.ofMember(MediaUploadPayload::write, MediaUploadPayload::read);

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
    public void write(FriendlyByteBuf buf) {
        buf.writeLong(uploadId);
        buf.writeInt(index);
        buf.writeInt(totalChunks);
        buf.writeInt(totalBytes);
        buf.writeUtf(contentType != null ? contentType : "");
        buf.writeByteArray(chunk);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
