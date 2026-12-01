package com.niuqu.chatbubble.chat.capture;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.chat.MessagePresentation;
import com.niuqu.chatbubble.store.ChatMessageStore;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

// 聊天解析流程
public final class ChatPipeline {
    // 私有构造
    private ChatPipeline() {}

    // 提取装饰名字
    public static Component extractDecoratedName(Component fullLine, String contentStr,
                                                 String rawName, Component fallback) {
        if (contentStr == null || contentStr.isEmpty()) return fallback;
        String fullStr = fullLine.getString();
        int idx = fullStr.lastIndexOf(contentStr);
        if (idx <= 0) return fallback;
        Component name = cleanNameArea(fullLine, 0, idx, rawName, fallback);
        if (MessagePresentation.isWhisperDecoration(name.getString())) {
            ChatMessageStore.debugLog(() -> "[e33chat] Name(skip: whisper decoration) | name='"
                + name.getString() + "' | line='" + fullStr + "'");
            return fallback;
        }
        return name;
    }

    // 清理名字区域
    public static Component cleanNameArea(Component fullLine, int a, int b,
                                          String rawName, Component fallback) {
        String fullStr = fullLine.getString();
        while (a < b && Character.isWhitespace(fullStr.charAt(a))) a++;
        while (b > a) {
            char ch = fullStr.charAt(b - 1);
            if (Character.isWhitespace(ch) || ch == ':' || ch == '：' || ch == '»') { b--; continue; }
            if (ch == '>') {
                int open = 0;
                int close = 0;
                for (int i = a; i < b; i++) {
                    char c = fullStr.charAt(i);
                    if (c == '<') open++;
                    else if (c == '>') close++;
                }
                if (close > open) { b--; continue; }
            }
            break;
        }
        if (b <= a) return fallback;
        Component nameArea = ChatMessageStore.sliceStyled(fullLine, a, b);
        String ns = nameArea.getString();
        if (rawName != null && !rawName.isEmpty()) {
            String bracketed = "<" + rawName + ">";
            int p = ns.indexOf(bracketed);
            if (p >= 0) {
                var out = Component.empty();
                if (p > 0) out.append(ChatMessageStore.sliceStyled(nameArea, 0, p));
                out.append(ChatMessageStore.sliceStyled(nameArea, p + 1, p + 1 + rawName.length()));
                int tail = p + bracketed.length();
                if (tail < ns.length()) out.append(ChatMessageStore.sliceStyled(nameArea, tail, ns.length()));
                return out;
            }
            if (ns.length() > 2 && ns.charAt(0) == '<' && ns.charAt(ns.length() - 1) == '>') {
                return ChatMessageStore.sliceStyled(nameArea, 1, ns.length() - 1);
            }
        }
        return nameArea;
    }

    // 解析玩家发言行
    public static ChatMessageStore.SenderMeta tryParsePlayerLine(
            Component message, String text, String logTag) {
        var self = Minecraft.getInstance().player;
        if (self == null) return null;
        var connection = self.connection;
        if (connection == null) return null;
        var namesSet = new LinkedHashSet<String>();
        connection.getOnlinePlayers().forEach(info -> {
            for (String cand : ChatClassifier.nameCandidates(info)) namesSet.add(cand);
        });
        namesSet.addAll(ChatMessageStore.knownNameVariants());
        var onlineNames = new ArrayList<>(namesSet);
        var parsed = MessagePresentation.parseDecoratedPlayerLine(text, onlineNames);
        if (!parsed.isPresent()) return null;
        var pl = parsed.orElseThrow();
        if (pl.playerName() == null || pl.playerName().isBlank()) {
            ChatMessageStore.debugLog(() -> "[e33chat] " + logTag + "(blank display) | text='" + text + "'");
            return null;
        }
        int nameIdx = pl.nameStart();
        int nameEnd = pl.nameEnd();
        int contentStart = pl.contentStart();
        if (MessagePresentation.isWhitespaceOnlyGap(text, nameEnd, contentStart)) {
            ChatMessageStore.debugLog(() -> "[e33chat] " + logTag + "(line skip: broadcast sentence) | text='" + text + "'");
            return null;
        }
        var info = connection.getOnlinePlayers().stream()
            .filter(i -> {
                for (String cand : ChatClassifier.nameCandidates(i))
                    if (cand.equals(pl.playerName())) return true;
                return false;
            }).findFirst().orElse(null);
        UUID uid;
        if (info != null) {
            uid = Services.profileId(info.getProfile());
        } else {
            UUID su = ChatMessageStore.findSeenUuid(pl.playerName());
            uid = su != null ? su : new UUID(0, 0);
        }
        String prefix = (text.substring(0, nameIdx) + pl.playerName()).trim();
        Component plainFallback = MessagePresentation.isWhisperDecoration(prefix)
            ? Component.literal(pl.playerName()) : Component.literal(prefix);
        Component displayName = extractDecoratedName(message, pl.content(), pl.playerName(), plainFallback);
        Component contentComp = ChatMessageStore.sliceStyled(message, contentStart, text.length());
        ChatMessageStore.debugLog(() -> "[e33chat] " + logTag + "(player line) | name=" + pl.playerName() + " | content='" + pl.content() + "'");
        return new ChatMessageStore.SenderMeta(
            uid, displayName, contentComp, false,
            info != null ? Services.profileName(info.getProfile()) : pl.playerName(),
            false, null);
    }
}
