package com.niuqu.chatbubble.chat.capture;

import com.niuqu.chatbubble.chat.MessagePresentation;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.store.ChatMessageStore.SenderMeta;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.UUID;

// 聊天监听路由
public final class ChatListenerRouter {
    public static final int KIND_NORMAL = 0;
    public static final int KIND_INCOMING = 1;
    public static final int KIND_OUTGOING = 2;

    // 禁止实例化
    private ChatListenerRouter() {}

    // 处理玩家聊天
    public static void onPlayerChat(Component raw, UUID senderId, String name, Component decorated,
                                    Component paramsName, int kind, String outgoingPartner) {
        String rawStr = raw.getString();
        if (rawStr.startsWith("xaero-waypoint:")
            || rawStr.startsWith("xaero_waypoint:")
            || rawStr.startsWith("xaero_waypoint_add:")) {
            return;
        }
        String decoratedStr = decorated.getString();
        boolean isWhisper = kind != KIND_NORMAL;
        boolean isOutgoing = kind == KIND_OUTGOING;
        String whisperPartner = kind == KIND_OUTGOING ? outgoingPartner : (isWhisper ? name : null);
        if (!isWhisper && MessagePresentation.hasWhisperKeywordBeforeColon(decoratedStr)) {
            isWhisper = true;
            var self = Minecraft.getInstance().player;
            String decoratedLower = decoratedStr.toLowerCase(Locale.ROOT);
            if (decoratedStr.contains("对你说") || decoratedLower.contains("whispers to you")) {
                if (self != null) whisperPartner = name;
            } else {
                String outgoing = MessagePresentation.outgoingWhisperPartner(decoratedStr);
                if (outgoing != null) {
                    whisperPartner = outgoing;
                    isOutgoing = true;
                }
            }
        }
        String pattern = "<" + name + "> ";
        int idx = rawStr.indexOf(pattern);
        int contentStart = idx >= 0 ? idx + pattern.length() : -1;
        int prefixEnd = idx;
        if (contentStart < 0) {
            int i2 = rawStr.indexOf(name + "> ");
            if (i2 > 0) {
                int open = rawStr.lastIndexOf('<', i2);
                if (open >= 0 && rawStr.indexOf('>', open) == i2 + name.length()) {
                    contentStart = i2 + name.length() + 2;
                    prefixEnd = open;
                }
            }
        }
        if (contentStart >= 0) {
            String cleanContent = rawStr.substring(contentStart);
            Component displayName = ChatPipeline.extractDecoratedName(raw, cleanContent, name,
                Component.literal((rawStr.substring(0, prefixEnd) + name).trim()));
            Component contentComp = ChatMessageStore.sliceStyled(raw, contentStart, rawStr.length());
            ChatMessageStore.setPendingMeta(new SenderMeta(
                senderId != null ? senderId : new UUID(0, 0),
                displayName, contentComp, false, name, isWhisper, whisperPartner));
            return;
        }
        Component playerContent = raw;
        Component senderName = Component.literal(name);
        if (isWhisper) {
            playerContent = Component.literal(
                MessagePresentation.extractWhisperContent(rawStr, name));
            Component fallback = isOutgoing ? ChatMessageStore.ownDisplayNameOr(paramsName) : senderName;
            senderName = ChatMessageStore.extractWhisperDisplayName(decorated, fallback);
        } else {
            senderName = ChatPipeline.extractDecoratedName(decorated, rawStr, name, senderName);
        }
        var self = Minecraft.getInstance().player;
        if (senderId != null && self != null && senderId.equals(self.getUUID())) {
            ChatMessageStore.cacheOwnDecoratedName(senderName);
        }
        ChatMessageStore.debugLog("[e33chat] PlayerChat | raw='" + rawStr + "' | sender='"
            + senderName.getString() + "' | content='" + playerContent.getString() + "'");
        ChatMessageStore.setPendingMeta(new SenderMeta(
            senderId != null ? senderId : new UUID(0, 0),
            senderName, playerContent, false, name, isWhisper, whisperPartner));
    }

    // 处理伪装聊天
    public static void onProfileless(Component message, Component decoratedLine, Component senderName,
                                     int kind, String outgoingPartner) {
        String msgStr = message.getString();
        if (msgStr.startsWith("xaero-waypoint:")
            || msgStr.startsWith("xaero_waypoint:")
            || msgStr.startsWith("xaero_waypoint_add:")) {
            return;
        }
        boolean hasSender = senderName != null
            && !senderName.getString().replaceAll("§.", "").trim().isEmpty();
        String decoratedStr = decoratedLine.getString();
        boolean isWhisper = kind != KIND_NORMAL;
        boolean isOutgoing = kind == KIND_OUTGOING;
        String whisperPartner = kind == KIND_OUTGOING ? outgoingPartner
            : (isWhisper && hasSender ? senderName.getString() : null);
        if (!isWhisper) {
            SenderMeta wm = WhisperDetector.detectWhisperInSystemMessage(
                decoratedLine, decoratedStr, "disguised");
            if (wm != null) {
                ChatMessageStore.setPendingMeta(wm);
                return;
            }
        }
        if (hasSender) {
            Component disContent = message;
            Component disSender = senderName;
            if (isWhisper) {
                disContent = Component.literal(
                    MessagePresentation.extractWhisperContent(msgStr, senderName.getString()));
                Component fallback = isOutgoing ? ChatMessageStore.ownDisplayNameOr(senderName) : disSender;
                disSender = ChatMessageStore.extractWhisperDisplayName(decoratedLine, fallback);
            } else {
                disSender = ChatPipeline.extractDecoratedName(
                    decoratedLine, msgStr, senderName.getString(), disSender);
            }
            ChatMessageStore.debugLog("[e33chat] Disguised | raw='" + msgStr + "' | whisper=" + isWhisper
                + " | partner=" + whisperPartner + " | sender='" + disSender.getString()
                + "' | content='" + disContent.getString() + "'");
            ChatMessageStore.setPendingMeta(new SenderMeta(
                new UUID(0, 0), disSender, disContent, false,
                senderName.getString(), isWhisper, whisperPartner));
            return;
        }
        if (!isOutgoing
            && (!ChatMessageStore.serverChatTemplates().isEmpty()
                || !ChatMessageStore.serverWhisperTemplates().isEmpty())) {
            SenderMeta tpl = TemplateLayer.matchByTemplate(message, msgStr, "Disguised");
            if (tpl != null) {
                ChatMessageStore.setPendingMeta(tpl);
                return;
            }
        }
        var connection = Minecraft.getInstance().player != null
            ? Minecraft.getInstance().player.connection : null;
        SenderMeta tc = TellClickDetector.detectByTellClick(message, msgStr);
        if (tc != null) {
            ChatMessageStore.setPendingMeta(tc);
            return;
        }
        if (!isWhisper && ChatClassifier.isJoinLeaveMessage(msgStr)) {
            ChatMessageStore.debugLog(() -> "[e33chat] Disguised(join/leave -> system) | text='" + msgStr + "'");
            boolean isSystem = isSystemAsGray();
            ChatMessageStore.setPendingMeta(new SenderMeta(new UUID(0, 0),
                Component.translatable("e33chat.sender.system"), message, isSystem, null, false, null));
            return;
        }
        if (connection != null && !isWhisper) {
            SenderMeta parsed = ChatPipeline.tryParsePlayerLine(message, msgStr, "Disguised");
            if (parsed != null) {
                ChatMessageStore.setPendingMeta(parsed);
                return;
            }
        }
        ChatMessageStore.debugLog(() -> "[e33chat] Disguised(guard fallback -> gray) | text='" + msgStr + "'");
        boolean isSystem = isSystemAsGray();
        ChatMessageStore.debugLog(() -> "[e33chat] systemChatAsBubble config="
            + (Services.config() != null ? Services.config().systemChatAsBubble() : "null")
            + " | isSystem=" + isSystem);
        ChatMessageStore.setPendingMeta(new SenderMeta(
            new UUID(0, 0), Component.translatable("e33chat.sender.system"),
            message, isSystem, null, false, null));
    }

    // 处理系统消息
    public static void onSystem(Component message) {
        if (ChatClassifier.classifyByKey(message)) return;
        String sysText = message.getString();
        if (EchoSuppressor.trySuppressOutgoingEcho(sysText)) return;
        ChatMessageStore.debugLog(() -> "[e33chat] System | text='" + sysText + "'");
        String text = message.getString();
        var connection = Minecraft.getInstance().player != null
            ? Minecraft.getInstance().player.connection : null;
        if ((!ChatMessageStore.serverChatTemplates().isEmpty()
                || !ChatMessageStore.serverWhisperTemplates().isEmpty()) && connection != null) {
            SenderMeta tpl = TemplateLayer.matchByTemplate(message, text);
            if (tpl != null) {
                ChatMessageStore.setPendingMeta(tpl);
                return;
            }
        }
        if (ChatMessageStore.isEasyBotCompat()) {
            SenderMeta eb = EasyBotParser.tryParse(message, text);
            if (eb != null) {
                ChatMessageStore.debugLog(() -> "[e33chat] System(EasyBot) | name='"
                    + eb.senderName().getString() + "' | content='" + eb.rawContent().getString() + "'");
                ChatMessageStore.setPendingMeta(eb);
                return;
            }
            int open = text.indexOf('<');
            if (open >= 0 && text.indexOf('>', open) > open) {
                ChatMessageStore.debugLog(() -> "[e33chat] System(EasyBot miss) | text='" + text + "'");
            }
        }
        SenderMeta wm = WhisperDetector.detectWhisperInSystemMessage(message, text, "whisper");
        if (wm != null) {
            ChatMessageStore.setPendingMeta(wm);
            return;
        }
        SenderMeta tc = TellClickDetector.detectByTellClick(message, text);
        if (tc != null) {
            ChatMessageStore.setPendingMeta(tc);
            return;
        }
        if (ChatClassifier.isJoinLeaveMessage(text)) {
            ChatMessageStore.debugLog(() -> "[e33chat] System(join/leave -> system) | text='" + text + "'");
            boolean isSystem = isSystemAsGray();
            ChatMessageStore.setPendingMeta(new SenderMeta(new UUID(0, 0),
                Component.translatable("e33chat.sender.system"), message, isSystem, null, false, null));
            return;
        }
        if (connection != null) {
            SenderMeta parsed = ChatPipeline.tryParsePlayerLine(message, text, "System");
            if (parsed != null) {
                ChatMessageStore.setPendingMeta(parsed);
                return;
            }
        }
        ChatMessageStore.debugLog(() -> "[e33chat] System(guard fallback -> gray) | text='" + text + "'");
        boolean isSystem = isSystemAsGray();
        ChatMessageStore.debugLog(() -> "[e33chat] systemChatAsBubble config="
            + (Services.config() != null ? Services.config().systemChatAsBubble() : "null")
            + " | isSystem=" + isSystem);
        ChatMessageStore.setPendingMeta(new SenderMeta(
            new UUID(0, 0), Component.translatable("e33chat.sender.system"),
            message, isSystem, null, false, null));
    }

    // 系统消息是否按灰字处理
    private static boolean isSystemAsGray() {
        var cfg = Services.config();
        return cfg == null || !cfg.systemChatAsBubble();
    }
}
