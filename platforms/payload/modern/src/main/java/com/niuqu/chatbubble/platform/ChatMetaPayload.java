package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// 聊天元数据包（1.20.6 - 1.21.10 自定义负载）
public record ChatMetaPayload(UUID senderUUID, String senderName, String messageHash,
                              String quoteSender, String quoteContent, List<String> mentionTargets)
    implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<ChatMetaPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "chat_meta"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, ChatMetaPayload> CODEC =
        StreamCodec.ofMember(ChatMetaPayload::write, ChatMetaPayload::read);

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
    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(senderUUID.toString());
        buf.writeUtf(senderName != null ? senderName : "");
        buf.writeUtf(messageHash != null ? messageHash : "");
        buf.writeUtf(quoteSender != null ? quoteSender : "");
        buf.writeUtf(quoteContent != null ? quoteContent : "");
        buf.writeVarInt(mentionTargets.size());
        for (String s : mentionTargets) buf.writeUtf(s);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handleClient(ChatMetaPayload payload) {
        ChatClientHandlers.onChatMeta(payload.senderUUID(), payload.senderName(), payload.messageHash(),
            payload.quoteSender(), payload.quoteContent(), payload.mentionTargets());
    }
}
