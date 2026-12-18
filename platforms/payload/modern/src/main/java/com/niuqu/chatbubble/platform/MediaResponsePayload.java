package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.compat.PayloadId;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

// 媒体分块响应包（1.20.6 - 26.4 自定义负载）
public record MediaResponsePayload(String mediaId, int index, int totalChunks, byte[] chunk)
        implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<MediaResponsePayload> TYPE =
        PayloadId.of("media_response");

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, MediaResponsePayload> CODEC =
        StreamCodec.ofMember(MediaResponsePayload::write, MediaResponsePayload::read);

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
    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(mediaId);
        buf.writeInt(index);
        buf.writeInt(totalChunks);
        buf.writeByteArray(chunk);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
