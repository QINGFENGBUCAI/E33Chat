package com.niuqu.chatbubble.chat.notification;

import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.network.chat.Component;

import java.util.UUID;

// 聊天消息效果
public class ChatMessageEffects implements ChatMessageStore.MessageEffectObserver {
    // 处理提及或引用
    @Override
    public void onMentionOrQuote(Component content, ChatMessageStore.SenderMeta meta,
                                 int index, String replySender) {
        MentionNotificationController.INSTANCE.onMessageCaptured(content, meta, index, replySender);
    }

    // 处理收到私聊
    @Override
    public void onWhisperReceived(UUID senderUUID, Component senderName, Component content, int index) {
        MentionNotificationController.INSTANCE.onWhisperReceived(senderUUID, senderName, content, index);
    }

    // 处理系统消息
    @Override
    public void onSystemMessage(Component content, int index) {
        MentionNotificationController.INSTANCE.onSystemMessage(content, index);
    }

    // 播放公共消息音效
    @Override
    public void onPublicChatSound() {
        NotificationSounds.playChime();
    }

    // 播放引用消息音效
    @Override
    public void onQuoteSound() {
        NotificationSounds.playChime();
    }
}
