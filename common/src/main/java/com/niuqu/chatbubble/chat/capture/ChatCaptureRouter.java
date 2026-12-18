package com.niuqu.chatbubble.chat.capture;

import com.niuqu.chatbubble.chat.MessagePresentation;
import com.niuqu.chatbubble.image.BracketCodec;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.BlockList;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.store.ChatMessageStore.SenderMeta;
import com.niuqu.chatbubble.store.EchoTracker;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.UUID;

// 聊天消息捕获路由
public final class ChatCaptureRouter {
    // 捕获回调
    public interface Sink {
        // 取消原版入库
        void cancel();

        // 提交到原版聊天
        void addToVanilla(Component line);
    }

    private static Component lastComponent;
    private static boolean reposting;
    private static String lastRepostText;
    private static long lastRepostTime;

    // 禁止实例化
    private ChatCaptureRouter() {}

    // 捕获并入库消息
    public static void capture(Component finalComponent, Sink sink) {
        var cfg = Services.config();
        if (cfg == null || !cfg.enabled()) return;
        if (reposting) return;
        if (finalComponent == lastComponent) return;
        lastComponent = finalComponent;
        String text = finalComponent.getString();
        if (ChatMessageStore.consumeSuppressCapture()) {
            sink.cancel();
            Component name = ChatMessageStore.extractWhisperDisplayName(finalComponent,
                ChatMessageStore.ownDisplayName());
            ChatMessageStore.cacheOwnDecoratedName(name);
            ChatMessageStore.updateLatestOwnSenderName(name);
            ChatMessageStore.consumeSuppressQuoted();
            return;
        }
        SenderMeta meta = ChatMessageStore.consumePendingMeta();
        if (meta == null) {
            if (ChatMessageStore.isRecentDuplicate(text)) return;
            int lt = text.indexOf('<');
            boolean chatShape = lt >= 0 && text.indexOf('>', lt) > lt;
            if (chatShape && !ChatClassifier.isJoinLeaveMessage(text)) {
                var cp = Minecraft.getInstance().player;
                var conn = cp != null ? cp.connection : null;
                if (conn != null) {
                    SenderMeta parsed = ChatPipeline.tryParsePlayerLine(
                        finalComponent, text, "CaptureFallback");
                    if (parsed != null) meta = parsed;
                }
            }
            if (meta == null) {
                meta = new SenderMeta(
                    new UUID(0, 0),
                    Component.translatable("e33chat.sender.system"),
                    finalComponent,
                    true,
                    null,
                    false, null
                );
            }
        }
        if (!meta.whisper() && !meta.isSystem()) {
            String sn = meta.senderName().getString();
            int wi = sn.indexOf("悄悄地对你说");
            if (wi > 0) {
                String partner = sn.substring(0, wi).trim();
                if (!partner.isEmpty()) {
                    Component decorated = ChatMessageStore.extractWhisperDisplayName(finalComponent,
                        Component.literal(partner));
                    String chatName = decorated.getString().isBlank() ? partner : decorated.getString();
                    meta = new SenderMeta(meta.senderUUID(), decorated,
                        meta.rawContent(), meta.isSystem(), chatName, true, chatName);
                }
            }
        }
        if (!meta.whisper()) {
            String partner = MessagePresentation.outgoingWhisperPartner(text);
            if (partner != null && MessagePresentation.hasWhisperKeywordBeforeColon(text)) {
                var self = Minecraft.getInstance().player;
                UUID ownId = self != null ? self.getUUID() : meta.senderUUID();
                String ownRaw = self != null ? self.getName().getString() : meta.rawPlayerName();
                Component content = meta.rawContent() != null && !meta.rawContent().getString().isBlank()
                    ? meta.rawContent()
                    : Component.literal(MessagePresentation.extractWhisperContent(text, partner));
                ChatMessageStore.debugLog(() -> "[e33chat] Outgoing whisper normalized | text='" + text
                    + "' | partner=" + partner + " | content='" + content.getString() + "'");
                meta = new SenderMeta(ownId, ChatMessageStore.ownDisplayName(),
                    content, false, ownRaw, true, partner);
            }
        }
        if (BlockList.isPlayerBlocked(meta.rawPlayerName(), meta.senderName(), cfg.blockedPlayers())) {
            final String blockedName = meta.senderName().getString();
            sink.cancel();
            ChatMessageStore.debugLog(() -> "[e33chat] Blocked message dropped | sender='" + blockedName + "'");
            return;
        }
        EchoTracker.EchoMatch echo = ChatMessageStore.consumeEchoIfSenderMatches(
            meta.senderUUID(), meta.senderName(), text);
        if (echo.matched()) {
            if (meta.whisper()) {
                sink.cancel();
            } else if (echo.quoted()) {
                sink.cancel();
                repostToVanilla(meta.senderName(), ChatMessageStore.extractWhisperContent(text, meta), true, sink);
            } else {
                rewriteVanillaImageCode(finalComponent, sink);
            }
            return;
        }
        if (ChatMessageStore.consumeEchoBySystemChat(text).matched()) {
            rewriteVanillaImageCode(finalComponent, sink);
            return;
        }
        if (meta.whisper()) {
            sink.cancel();
        }
        String rawStr = meta.rawContent().getString();
        String finalStr = finalComponent.getString();
        Component content;
        if (finalStr.contains(rawStr)) {
            content = meta.rawContent();
        } else if (!rawStr.isBlank()
                && !BracketCodec.parseOrExtract(meta.rawContent()).images().isEmpty()) {
            content = meta.rawContent();
        } else {
            content = finalComponent;
        }
        if (cfg.colorCodes() && content.getString().indexOf('&') >= 0) {
            content = MessagePresentation.parseColorCodes(content.getString());
        }
        Component logComp = finalComponent;
        Component logContent = content;
        SenderMeta logMeta = meta;
        ChatMessageStore.debugLog(() -> "[e33chat] Capture | final='" + logComp.getString()
            + "' | content='" + logContent.getString() + "' | whisper=" + logMeta.whisper()
            + " | partner=" + logMeta.whisperPartner() + " | isSystem=" + logMeta.isSystem());
        if (!meta.whisper()) rewriteVanillaImageCode(finalComponent, sink);
        ChatMessageStore.addMessage(content, meta.senderUUID(), meta.senderName(), meta.isSystem(),
            meta.rawPlayerName(), meta.whisper(), meta.whisperPartner(), false);
    }

    // 重投到原版聊天
    private static void repostToVanilla(Component name, String content, boolean quoting, Sink sink) {
        Component tag = (quoting
            ? Component.translatable("e33chat.banner.quote").withStyle(ChatFormatting.YELLOW)
            : Component.translatable("e33chat.banner.whisper").withStyle(ChatFormatting.LIGHT_PURPLE));
        Component reformatted = Component.empty()
            .append(Component.literal("<")).append(name).append(Component.literal(">")).append(tag)
            .append(Component.literal(content));
        String repostStr = reformatted.getString();
        long nowMs = System.currentTimeMillis();
        if (ChatMessageStore.isRepostDuplicate(lastRepostText, lastRepostTime, repostStr, nowMs)) {
            ChatMessageStore.debugLog(() -> "[e33chat] Repost deduped | '" + repostStr + "'");
            return;
        }
        lastRepostText = repostStr;
        lastRepostTime = nowMs;
        ChatMessageStore.debugLog(() -> "[e33chat] Repost to vanilla | '" + repostStr
            + "' | quoting=" + quoting);
        reposting = true;
        sink.addToVanilla(reformatted);
        reposting = false;
    }

    // 替换图片占位码
    private static void rewriteVanillaImageCode(Component finalComponent, Sink sink) {
        Component placeholder = BracketCodec.toPlaceholderText(finalComponent);
        if (placeholder == finalComponent) return;
        sink.cancel();
        reposting = true;
        sink.addToVanilla(placeholder);
        reposting = false;
    }
}
