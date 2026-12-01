package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.server.GroupManager;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// 客户端握手包（1.20.6 - 1.21.10 自定义负载）
public record ClientHelloPayload() implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<ClientHelloPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "client_hello"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, ClientHelloPayload> CODEC =
        StreamCodec.ofMember(ClientHelloPayload::write, ClientHelloPayload::read);

    // 读取包体
    public static ClientHelloPayload read(FriendlyByteBuf buf) {
        return new ClientHelloPayload();
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 发送握手
    public static void send() {
        Services.chatNetwork().sendClientHello();
    }

    // 服务端处理
    public static void handleServer(ServerPlayer player) {
        GroupManager.onClientHello(player);
    }
}
