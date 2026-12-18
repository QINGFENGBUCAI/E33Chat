package com.niuqu.chatbubble.render;

import com.niuqu.chatbubble.compat.StyleCompat;
import com.niuqu.chatbubble.image.BracketCodec;
import com.niuqu.chatbubble.image.ImageLoader;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

// 消息布局缓存
public final class MessageLayout {
    public static final int NAME_H = 10;
    public static final int TIME_SEP_H = 14;
    private static final int EMOTE_MAX_SIZE = 32;

    private final Font font;
    private final Map<ChatMessageStore.ChatMessage, Integer> heights = new IdentityHashMap<>();
    private final Map<ChatMessageStore.ChatMessage, Integer> maxLineWidths = new IdentityHashMap<>();
    private final Map<ChatMessageStore.ChatMessage, Map<Integer, List<FormattedCharSequence>>> lineCache =
        new IdentityHashMap<>();
    private long layoutKey = Long.MIN_VALUE;
    private int[] offsets = new int[0];
    private boolean[] grouped = new boolean[0];
    private boolean[] sepBefore = new boolean[0];
    private int[] fullIndex = new int[0];
    private int totalHeight;

    public MessageLayout(Font font) {
        this.font = font;
    }

    // 获取布局版本号
    public long epoch(int panelW) {
        long e = panelW;
        e = e * 1000003L + font.lineHeight;
        e = e * 1000003L + Appearance.avatarSize();
        e = e * 1000003L + Appearance.bubbleSizePx();
        e = e * 1000003L + ImageLoader.version();
        return e;
    }

    // 清空消息缓存
    public void invalidate() {
        heights.clear();
        maxLineWidths.clear();
        lineCache.clear();
    }

    // 确保消息布局缓存
    public void ensure(List<ChatMessageStore.ChatMessage> list, long key, int panelW) {
        if (key == layoutKey && offsets.length == list.size()) return;
        int n = list.size();
        offsets = new int[n];
        grouped = new boolean[n];
        sepBefore = new boolean[n];
        fullIndex = new int[n];
        boolean hideAvatars = Services.config().hideRepeatedAvatars() != null
            && Services.config().hideRepeatedAvatars();
        int gap = Appearance.messageGap();
        ChatMessageStore.ChatMessage prev = null;
        long lastKey = 0L;
        boolean hasKey = false;
        int totalH = 0;
        List<ChatMessageStore.ChatMessage> fullList = ChatMessageStore.getMessages();
        int fullIdx = 0;
        for (int i = 0; i < n; i++) {
            ChatMessageStore.ChatMessage msg = list.get(i);
            while (fullIdx < fullList.size() && fullList.get(fullIdx) != msg) fullIdx++;
            fullIndex[i] = fullIdx;
            if (!msg.isSystem()) {
                long groupKey = timeKeyValue(msg.time());
                if (!hasKey || groupKey != lastKey) {
                    hasKey = true;
                    lastKey = groupKey;
                    totalH += TIME_SEP_H + gap;
                    prev = null;
                    sepBefore[i] = true;
                }
            }
            boolean isGrouped = hideAvatars && MessageGrouping.isSameGroup(prev, msg);
            grouped[i] = isGrouped;
            if (prev != null) totalH += isGrouped ? MessageGrouping.groupedGap(gap) : gap;
            offsets[i] = totalH;
            totalH += height(msg, panelW) - (isGrouped ? NAME_H : 0);
            prev = msg;
        }
        totalHeight = totalH + gap;
        layoutKey = key;
    }

    // 生成时间分组数值
    private static long timeKeyValue(long t) {
        int interval = Services.config().timeSeparatorMinutes();
        return interval <= 0 ? 0L : t / (interval * 60_000L);
    }

    // 查找首个可见消息
    public int firstVisible(List<ChatMessageStore.ChatMessage> list, int scrollTop, int panelW) {
        int lo = 0;
        int hi = list.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (offsets[mid] > scrollTop) hi = mid; else lo = mid + 1;
        }
        int idx = lo;
        while (idx > 0) {
            int prev = idx - 1;
            int ph = height(list.get(prev), panelW) - (grouped[prev] ? NAME_H : 0);
            if (offsets[prev] + ph > scrollTop) idx = prev; else break;
        }
        return idx;
    }

    // 获取消息高度
    public int height(ChatMessageStore.ChatMessage msg, int panelW) {
        Integer cached = heights.get(msg);
        if (cached != null) return cached;
        int h;
        if (msg.isSystem()) {
            List<FormattedCharSequence> lines = wrap(msg.content(), panelW - UiTokens.PAD * 2 - 20);
            h = lines.size() * font.lineHeight + 4;
        } else {
            int bubbleMaxW = panelW - Appearance.avatarSize() - UiTokens.PAD * 2
                - UiTokens.BUBBLE_PAD_X * 2 - 16;
            BracketCodec.ParseResult parsed = MessageImageCache.parse(msg);
            if (!parsed.images().isEmpty()
                    && parsed.images().stream().allMatch(BracketCodec.ImageRef::emote)
                    && parsed.textWithoutImages().getString().isBlank()) {
                h = NAME_H + font.lineHeight + 2 + EMOTE_MAX_SIZE + 2;
                heights.put(msg, h);
                return h;
            }
            if (!parsed.images().isEmpty()) {
                List<FormattedCharSequence> imgLines = wrap(parsed.textWithoutImages(), bubbleMaxW);
                int textH = imgLines.size() * font.lineHeight;
                int imgH = 0;
                for (var ref : parsed.images()) imgH += MessageImageCache.edgeHeight(ref.url(), panelW) + 2;
                h = NAME_H + textH + imgH;
                if (msg.replyContent() != null) h += font.lineHeight + 7;
                heights.put(msg, h);
                return h;
            }
            float s = Appearance.bubbleScale(font.lineHeight);
            List<FormattedCharSequence> lines = wrap(parsed.textWithoutImages(),
                Appearance.bubbleWrapWidth(bubbleMaxW, font.lineHeight));
            double contentH = lines.size() * font.lineHeight + UiTokens.BUBBLE_PAD_Y * 2;
            if (msg.replyContent() != null) contentH += font.lineHeight + 7;
            h = NAME_H + (int) (contentH * s);
        }
        heights.put(msg, h);
        return h;
    }

    // 换行排版文本
    public List<FormattedCharSequence> wrap(Component c, int width) {
        List<Component> paras = new ArrayList<>();
        MutableComponent[] cur = { Component.empty() };
        StyleCompat.visit(c, Style.EMPTY, (style, text) -> {
            int start = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) == '\n') {
                    if (i > start) cur[0].append(Component.literal(text.substring(start, i)).withStyle(style));
                    paras.add(cur[0]);
                    cur[0] = Component.empty();
                    start = i + 1;
                }
            }
            if (start < text.length()) cur[0].append(Component.literal(text.substring(start)).withStyle(style));
        });
        paras.add(cur[0]);
        while (!paras.isEmpty() && paras.get(0).getString().isEmpty()) paras.remove(0);
        while (!paras.isEmpty() && paras.get(paras.size() - 1).getString().isEmpty()) paras.remove(paras.size() - 1);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component p : paras) out.addAll(font.split(p, width));
        if (out.isEmpty()) out.addAll(font.split(c, width));
        return out;
    }

    // 缓存换行结果
    public List<FormattedCharSequence> wrapCached(ChatMessageStore.ChatMessage msg, Component c, int width) {
        if (lineCache.size() > 512) lineCache.clear();
        var byWidth = lineCache.computeIfAbsent(msg, k -> new HashMap<>());
        List<FormattedCharSequence> hit = byWidth.get(width);
        if (hit != null) return hit;
        List<FormattedCharSequence> lines = wrap(c, width);
        byWidth.put(width, lines);
        return lines;
    }

    // 读取行宽缓存
    public Integer maxLineWidth(ChatMessageStore.ChatMessage msg) {
        return maxLineWidths.get(msg);
    }

    // 写入行宽缓存
    public void putMaxLineWidth(ChatMessageStore.ChatMessage msg, int width) {
        maxLineWidths.put(msg, width);
    }

    // 行宽缓存数量
    public int maxLineWidthCount() {
        return maxLineWidths.size();
    }

    // 消息偏移表
    public int[] offsets() {
        return offsets;
    }

    // 消息分组表
    public boolean[] grouped() {
        return grouped;
    }

    // 消息分隔表
    public boolean[] sepBefore() {
        return sepBefore;
    }

    // 消息完整序号表
    public int[] fullIndex() {
        return fullIndex;
    }

    // 布局总高度
    public int totalHeight() {
        return totalHeight;
    }
}
