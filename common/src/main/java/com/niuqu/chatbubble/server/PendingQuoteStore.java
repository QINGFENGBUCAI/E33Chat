package com.niuqu.chatbubble.server;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// 待引用消息暂存
public final class PendingQuoteStore {
    private static final long EXPIRE_MILLIS = 10_000L;
    private static final Map<UUID, PendingQuote> PENDING = new ConcurrentHashMap<>();

    // 禁止实例化
    private PendingQuoteStore() {}

    // 待引用消息
    public record PendingQuote(String quotedSenderName, String quotedContent, String messageHash, long time) {}

    // 记录待引用消息
    public static void put(UUID playerId, String quotedSenderName, String quotedContent, String messageHash) {
        PENDING.put(playerId, new PendingQuote(quotedSenderName, quotedContent, messageHash, System.currentTimeMillis()));
    }

    // 取出待引用消息
    public static PendingQuote take(UUID playerId) {
        PendingQuote quote = PENDING.remove(playerId);
        if (quote != null && System.currentTimeMillis() - quote.time() > EXPIRE_MILLIS) return null;
        return quote;
    }

    // 清空暂存
    public static void clear() {
        PENDING.clear();
    }
}
