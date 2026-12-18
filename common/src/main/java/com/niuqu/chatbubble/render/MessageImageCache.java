package com.niuqu.chatbubble.render;

import com.niuqu.chatbubble.image.AnimatedImageLoader;
import com.niuqu.chatbubble.image.BracketCodec;
import com.niuqu.chatbubble.image.ImageEntry;
import com.niuqu.chatbubble.image.ImageLoader;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;

import java.util.IdentityHashMap;
import java.util.Map;

// 消息图片缓存
public final class MessageImageCache {
    private static final Map<ChatMessageStore.ChatMessage, BracketCodec.ParseResult> PARSED =
        new IdentityHashMap<>();

    private MessageImageCache() {}

    // 解析消息图片
    public static BracketCodec.ParseResult parse(ChatMessageStore.ChatMessage msg) {
        if (!Services.config().receiveImages()) {
            return new BracketCodec.ParseResult(
                BracketCodec.toPlaceholderText(msg.content()), java.util.List.of());
        }
        BracketCodec.ParseResult cached = PARSED.get(msg);
        if (cached != null) return cached;
        cached = BracketCodec.parseOrExtract(msg.content());
        PARSED.put(msg, cached);
        return cached;
    }

    // 清空解析缓存
    public static void invalidate() {
        PARSED.clear();
    }

    // 获取动图条目
    public static AnimatedImageLoader.Entry animated(String url) {
        var entry = AnimatedImageLoader.getOrLoad(url, null);
        if (entry != null) return entry;
        return url != null && url.startsWith("e33chat://media/")
            ? AnimatedImageLoader.getOrLoadAny(url, null)
            : null;
    }

    // 判断动图加载中
    public static boolean pending(AnimatedImageLoader.Entry animated) {
        return animated != null && !animated.ready() && !animated.failed() && !animated.staticImage();
    }

    // 获取动图纹理
    public static AnimatedImageLoader.FrameTex frame(AnimatedImageLoader.Entry animated) {
        if (animated == null || !animated.ready()) return null;
        var tex = animated.texture();
        return tex == null ? null
            : new AnimatedImageLoader.FrameTex(tex, animated.width(), animated.height());
    }

    // 计算图片显示高度
    public static int edgeHeight(String url, int panelW) {
        int maxW = Math.max(80, panelW - Appearance.avatarSize() - UiTokens.PAD * 2 - 16);
        var animated = animated(url);
        if (animated != null && animated.ready() && animated.width() > 0 && animated.height() > 0) {
            float ratio = Math.min((float) maxW / animated.width(),
                (float) maxW / animated.height());
            ratio = Math.min(1f, ratio);
            return Math.max(1, (int) (animated.height() * ratio));
        }
        ImageEntry entry = pending(animated) ? null : ImageLoader.getOrLoad(url);
        if (entry != null && entry.state() == ImageEntry.State.LOADED
                && entry.width() > 0 && entry.height() > 0) {
            float ratio = Math.min((float) maxW / entry.width(),
                (float) maxW / entry.height());
            ratio = Math.min(1f, ratio);
            return Math.max(1, (int) (entry.height() * ratio));
        }
        return maxW;
    }
}
