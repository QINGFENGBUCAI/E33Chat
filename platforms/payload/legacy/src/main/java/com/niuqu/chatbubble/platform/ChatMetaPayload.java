package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// 聊天元数据包（1.20.1 / 1.20.4 原始通道）
public record ChatMetaPayload(UUID senderUUID, String senderName, String messageHash,
                              String quoteSender, String quoteContent, List<String> mentionTargets) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "chat_meta");
    private static final int MAX_MENTION_TARGETS = 200;

    // 读取包体
    public static ChatMetaPayload read(FriendlyByteBuf buf) {
        UUID uuid = UUID.fromString(buf.readUtf());
        String name = buf.readUtf();
        String hash = buf.readUtf();
        String quoteSender = buf.readUtf();
        String quoteContent = buf.readUtf();
        int count = Math.min(Math.max(buf.readVarInt(), 0), MAX_MENTION_TARGETS);
        List<String> mentions = new ArrayList<>(count);
        for (int i = 0; i < count; i++) mentions.add(buf.readUtf());
        return new ChatMetaPayload(uuid, name, hash, quoteSender, quoteContent, mentions);
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeUtf(senderUUID.toString());
        buf.writeUtf(senderName != null ? senderName : "");
        buf.writeUtf(messageHash != null ? messageHash : "");
        buf.writeUtf(quoteSender != null ? quoteSender : "");
        buf.writeUtf(quoteContent != null ? quoteContent : "");
        buf.writeVarInt(mentionTargets.size());
        for (String s : mentionTargets) buf.writeUtf(s);
        return buf;
    }

    // 客户端应用
    public static void handleClient(ChatMetaPayload payload) {
        ChatClientHandlers.onChatMeta(payload.senderUUID(), payload.senderName(), payload.messageHash(),
            payload.quoteSender(), payload.quoteContent(), payload.mentionTargets());
    }
}
