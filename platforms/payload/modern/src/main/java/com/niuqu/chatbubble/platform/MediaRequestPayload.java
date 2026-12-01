package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// 媒体分块请求包（1.20.6 - 1.21.10 自定义负载）
public record MediaRequestPayload(String mediaId) implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<MediaRequestPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "media_request"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, MediaRequestPayload> CODEC =
        StreamCodec.ofMember(MediaRequestPayload::write, MediaRequestPayload::read);

    // 读取包体
    public static MediaRequestPayload read(FriendlyByteBuf buf) {
        return new MediaRequestPayload(buf.readUtf());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(mediaId);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
