package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.chat.HistoryEntryView;
import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// 聊天历史同步包（1.20.6 - 1.21.10 自定义负载）
public record HistoryPayload(List<HistoryEntry> entries) implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<HistoryPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "chat_history"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, HistoryPayload> CODEC =
        StreamCodec.ofMember(HistoryPayload::write, HistoryPayload::read);

    private static final UUID NULL_UUID = new UUID(0, 0);
    private static final int MAX_ENTRIES = 200;

    // 历史消息行
    public record HistoryEntry(UUID senderUUID, String senderName, String content, long time,
                               boolean isSystem, String replyContent, String replySender,
                               String group) implements HistoryEntryView {}

    // 读取包体
    public static HistoryPayload read(FriendlyByteBuf buf) {
        int count = Math.min(Math.max(buf.readVarInt(), 0), MAX_ENTRIES);
        List<HistoryEntry> entries = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            entries.add(new HistoryEntry(UUID.fromString(buf.readUtf()), buf.readUtf(),
                buf.readUtf(), buf.readLong(), buf.readBoolean(),
                nullOrEmpty(buf.readUtf()), nullOrEmpty(buf.readUtf()), nullOrEmpty(buf.readUtf())));
        }
        return new HistoryPayload(entries);
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        List<HistoryEntry> rows = new ArrayList<>();
        if (entries != null) {
            for (HistoryEntry e : entries) if (e != null) rows.add(e);
        }
        buf.writeVarInt(rows.size());
        for (HistoryEntry e : rows) writeEntry(buf, e);
    }

    // 写入单条历史
    private static void writeEntry(FriendlyByteBuf buf, HistoryEntry e) {
        buf.writeUtf((e.senderUUID() != null ? e.senderUUID() : NULL_UUID).toString());
        buf.writeUtf(e.senderName() != null ? e.senderName() : "");
        buf.writeUtf(e.content() != null ? e.content() : "");
        buf.writeLong(e.time());
        buf.writeBoolean(e.isSystem());
        buf.writeUtf(e.replyContent() != null ? e.replyContent() : "");
        buf.writeUtf(e.replySender() != null ? e.replySender() : "");
        buf.writeUtf(e.group() != null ? e.group() : "");
    }

    // 空串转空值
    private static String nullOrEmpty(String s) {
        return s == null || s.isEmpty() ? null : s;
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handleClient(HistoryPayload payload) {
        ChatClientHandlers.onHistory(payload.entries());
    }
}
