package com.niuqu.chatbubble.service;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

// 引用消息网络发送
public interface QuoteNetwork {
    QuoteNetwork NONE = (player, meta) -> {};

    // 发送引用元数据
    void send(ServerPlayer player, QuoteMeta meta);

    // 引用元数据
    record QuoteMeta(UUID senderId, String senderName, String messageHash,
                     String quotedSenderName, String quotedContent) {}
}
