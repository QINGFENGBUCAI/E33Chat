package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

// 群组聊天消息包（1.20.6 - 1.21.10 自定义负载）
public record GroupChatPayload(UUID senderUUID, String senderName, String groupName,
                               String content, String quoteSender, String quoteContent)
    implements CustomPacketPayload {
    private static final int MAX_TEXT = 2048;

    // 负载标识
    public static final CustomPacketPayload.Type<GroupChatPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "group_chat"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, GroupChatPayload> CODEC =
        StreamCodec.ofMember(GroupChatPayload::write, GroupChatPayload::read);

    // 读取包体
    public static GroupChatPayload read(FriendlyByteBuf buf) {
        return new GroupChatPayload(buf.readUUID(), buf.readUtf(256), buf.readUtf(64),
            buf.readUtf(MAX_TEXT), blankToNull(buf.readUtf(256)), blankToNull(buf.readUtf(MAX_TEXT)));
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeUUID(senderUUID);
        buf.writeUtf(senderName != null ? senderName : "", 256);
        buf.writeUtf(groupName != null ? groupName : "", 64);
        buf.writeUtf(content != null ? content : "", MAX_TEXT);
        buf.writeUtf(quoteSender != null ? quoteSender : "", 256);
        buf.writeUtf(quoteContent != null ? quoteContent : "", MAX_TEXT);
    }

    // 空串转空值
    private static String blankToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handleClient(GroupChatPayload payload) {
        ChatClientHandlers.onGroupChat(payload.senderUUID(), payload.senderName(), payload.groupName(),
            payload.content(), payload.quoteSender(), payload.quoteContent());
    }
}
