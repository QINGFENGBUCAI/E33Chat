package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.server.PendingQuoteStore;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// 引用同步包（1.20.1 / 1.20.4 原始通道）
public record QuoteSyncPayload(String quotedSenderName, String quotedContent, String messageHash) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "quote_sync");

    // 读取包体
    public static QuoteSyncPayload read(FriendlyByteBuf buf) {
        return new QuoteSyncPayload(buf.readUtf(), buf.readUtf(), buf.readUtf());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeUtf(quotedSenderName != null ? quotedSenderName : "");
        buf.writeUtf(quotedContent != null ? quotedContent : "");
        buf.writeUtf(messageHash != null ? messageHash : "");
        return buf;
    }

    // 发送引用
    public static void send(String quotedSender, String quotedContent, String messageHash) {
        Services.chatNetwork().sendQuote(quotedSender, quotedContent, messageHash);
    }

    // 服务端记录
    public static void handleServer(ServerPlayer player, QuoteSyncPayload payload) {
        PendingQuoteStore.put(player.getUUID(), payload.quotedSenderName(), payload.quotedContent(),
            payload.messageHash());
    }
}
