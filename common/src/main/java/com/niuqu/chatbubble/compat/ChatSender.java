package com.niuqu.chatbubble.compat;

import net.minecraft.client.player.LocalPlayer;

// 聊天消息发送封装
public final class ChatSender {
    // 禁止外部实例化
    private ChatSender() {}

    // 发送命令消息
    public static void sendCommand(LocalPlayer player, String command) {
        if (player == null || command == null) return;
        player.connection.sendCommand(command);
    }

    // 发送聊天消息
    public static void sendChat(LocalPlayer player, String message) {
        if (player == null || message == null) return;
        player.connection.sendChat(message);
    }
}
