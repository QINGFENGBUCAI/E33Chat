package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.server.GroupManager;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// 客户端握手包（1.20.1 / 1.20.4 原始通道）
public record ClientHelloPayload() {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "client_hello");

    // 读取包体
    public static ClientHelloPayload read(FriendlyByteBuf buf) {
        return new ClientHelloPayload();
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        return buf;
    }

    // 发送握手
    public static void send() {
        Services.chatNetwork().sendClientHello();
    }

    // 服务端处理
    public static void handleServer(ServerPlayer player) {
        GroupManager.onClientHello(player);
    }
}
