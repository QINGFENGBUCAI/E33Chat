package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

// 群组聊天消息包（1.20.1 / 1.20.4 原始通道）
public record GroupChatPayload(UUID senderUUID, String senderName, String groupName,
                               String content, String quoteSender, String quoteContent) {
    private static final int MAX_TEXT = 2048;

    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "group_chat");

    // 读取包体
    public static GroupChatPayload read(FriendlyByteBuf buf) {
        return new GroupChatPayload(buf.readUUID(), buf.readUtf(256), buf.readUtf(64),
            buf.readUtf(MAX_TEXT), blankToNull(buf.readUtf(256)), blankToNull(buf.readUtf(MAX_TEXT)));
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeUUID(senderUUID);
        buf.writeUtf(senderName != null ? senderName : "", 256);
        buf.writeUtf(groupName != null ? groupName : "", 64);
        buf.writeUtf(content != null ? content : "", MAX_TEXT);
        buf.writeUtf(quoteSender != null ? quoteSender : "", 256);
        buf.writeUtf(quoteContent != null ? quoteContent : "", MAX_TEXT);
        return buf;
    }

    // 空串转空值
    private static String blankToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    // 客户端应用
    public static void handleClient(GroupChatPayload payload) {
        ChatClientHandlers.onGroupChat(payload.senderUUID(), payload.senderName(), payload.groupName(),
            payload.content(), payload.quoteSender(), payload.quoteContent());
    }
}
