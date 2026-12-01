package com.niuqu.chatbubble.chat;
import java.util.UUID;

// 历史消息条目的只读视图（网络层数据由适配层实现）
public interface HistoryEntryView {
    // 发送者标识
    UUID senderUUID();

    // 发送者名称
    String senderName();

    // 消息内容
    String content();

    // 时间戳
    long time();

    // 是否系统消息
    boolean isSystem();

    // 引用内容
    String replyContent();

    // 引用发送者
    String replySender();

    // 群组标识
    String group();
}
