package com.niuqu.chatbubble.chat.notification;

import com.niuqu.chatbubble.chat.MentionDetector;
import com.niuqu.chatbubble.chat.notification.MentionNotificationBanner.NotificationType;
import com.niuqu.chatbubble.image.BracketCodec;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

// 提及通知控制
public class MentionNotificationController {
    public static final MentionNotificationController INSTANCE = new MentionNotificationController();

    private final Map<String, Long> recentFingerprints = new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Long> e) {
            return size() > 32;
        }
    };

    // 私有构造
    private MentionNotificationController() {}

    // 处理提及消息
    public void onMessageCaptured(Component content, ChatMessageStore.SenderMeta meta,
                                  int messageIndex, String replySender) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String localName = mc.player.getName().getString();
        boolean requireAt = Services.config().mentionRequireAt();
        String text = content.getString();
        if (!MentionDetector.isMentioned(text, localName, requireAt, replySender)) return;
        boolean isOwn = (meta.senderUUID() != null && meta.senderUUID().equals(mc.player.getUUID()))
            || (meta.rawPlayerName() != null && meta.rawPlayerName().equals(localName));
        boolean chatOpen = isChatScreen(mc);
        NotificationType type = (replySender != null && replySender.equals(localName))
            ? NotificationType.QUOTE : NotificationType.MENTION;
        boolean selfNotify = isOwn && (type == NotificationType.QUOTE
            ? Services.config().ownQuoteNotify()
            : Services.config().ownMentionNotify());
        ChatMessageStore.debugLog(() -> "[e33chat] Mention | sender="
            + (meta.rawPlayerName() != null ? meta.rawPlayerName() : "?")
            + " | chatOpen=" + chatOpen
            + " | own=" + isOwn
            + " | type=" + type
            + " | sound=" + Services.config().mentionSoundEnabled()
            + " | banner=" + Services.config().mentionBannerEnabled()
            + " | selfNotify=" + selfNotify
            + " | preview=" + text.substring(0, Math.min(40, text.length())));
        if ((!isOwn || selfNotify) && Services.config().mentionSoundEnabled()) {
            NotificationSounds.playMention();
        }
        if ((!isOwn || selfNotify) && Services.config().mentionBannerEnabled()) {
            enqueueDeduped(meta.senderUUID(), meta.senderName(), content, messageIndex, type);
        }
    }

    // 处理收到私聊
    public void onWhisperReceived(UUID senderUUID, Component senderName, Component content,
                                  int messageIndex) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        boolean chatOpen = isChatScreen(mc);
        String senderStr = senderName.getString().replaceAll("§.", "");
        boolean isOwn = (senderUUID != null && senderUUID.equals(mc.player.getUUID()))
            || mc.player.getName().getString().equals(senderStr);
        ChatMessageStore.debugLog(() -> "[e33chat] Whisper banner | sender=" + senderStr
            + " | chatOpen=" + chatOpen
            + " | own=" + isOwn
            + " | soundWhisper=" + Services.config().soundWhisper()
            + " | banner=" + Services.config().mentionWhisperBanner());
        boolean selfNotify = isOwn && Services.config().ownWhisperNotify();
        if ((!isOwn || selfNotify) && Services.config().soundWhisper()) {
            NotificationSounds.playMention();
        }
        if ((!isOwn || selfNotify) && Services.config().mentionWhisperBanner()) {
            enqueueDeduped(senderUUID, senderName, content, messageIndex, NotificationType.WHISPER);
        }
    }

    // 处理系统消息
    public void onSystemMessage(Component content, int messageIndex) {
        if (Minecraft.getInstance().player == null) return;
        if (!Services.config().systemBannerEnabled()) return;
        enqueueDeduped(new UUID(0, 0), Component.empty(), content, messageIndex,
            NotificationType.SYSTEM);
    }

    // 去重后加入横幅
    private void enqueueDeduped(UUID uuid, Component name, Component content, int index,
                                NotificationType type) {
        Component bannerContent = BracketCodec.toPlaceholderText(content);
        String fp = uuid + "\0" + bannerContent.getString();
        long now = System.currentTimeMillis();
        Long last = recentFingerprints.get(fp);
        if (last != null && now - last < 1000) {
            ChatMessageStore.debugLog(() -> "[e33chat] Banner deduped | fp="
                + fp.substring(0, Math.min(40, fp.length())));
            return;
        }
        recentFingerprints.put(fp, now);
        MentionNotificationBanner.INSTANCE.enqueue(uuid, name, bannerContent, index, type);
        ChatMessageStore.debugLog(() -> "[e33chat] Banner enqueued | queueSize="
            + MentionNotificationBanner.INSTANCE.pendingCount());
    }

    // 是否聊天界面
    private static boolean isChatScreen(Minecraft mc) {
        Object screen = com.niuqu.chatbubble.compat.ScreenCompat.currentScreen();
        return screen != null && "ChatBubbleScreen".equals(screen.getClass().getSimpleName());
    }
}
