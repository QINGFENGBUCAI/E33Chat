package com.niuqu.chatbubble.platform;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

// 媒体能力同步包（1.20.6 - 1.21.10 自定义负载）
public record MediaCapPayload(boolean mediaEnabled) implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<MediaCapPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "media_cap"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, MediaCapPayload> CODEC =
        StreamCodec.ofMember(MediaCapPayload::write, MediaCapPayload::read);

    // 读取包体
    public static MediaCapPayload read(FriendlyByteBuf buf) {
        return new MediaCapPayload(buf.readBoolean());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeBoolean(mediaEnabled);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }
}
