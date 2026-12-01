package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.server.PendingQuoteStore;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// 引用同步包（1.20.6 - 1.21.10 自定义负载）
public record QuoteSyncPayload(String quotedSenderName, String quotedContent, String messageHash)
    implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<QuoteSyncPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "quote_sync"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, QuoteSyncPayload> CODEC =
        StreamCodec.ofMember(QuoteSyncPayload::write, QuoteSyncPayload::read);

    // 读取包体
    public static QuoteSyncPayload read(FriendlyByteBuf buf) {
        return new QuoteSyncPayload(buf.readUtf(), buf.readUtf(), buf.readUtf());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(quotedSenderName != null ? quotedSenderName : "");
        buf.writeUtf(quotedContent != null ? quotedContent : "");
        buf.writeUtf(messageHash != null ? messageHash : "");
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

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
