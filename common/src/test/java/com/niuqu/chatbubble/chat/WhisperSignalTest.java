package com.niuqu.chatbubble.chat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WhisperSignalTest {

    @Test
    void detectsChineseWhisperWords() {
        assertTrue(WhisperSignal.containsZh("悄悄告诉你一个秘密"));
        assertTrue(WhisperSignal.containsZh("Alice 对你说 hello"));
        assertTrue(WhisperSignal.containsZh("来私聊"));
    }

    @Test
    void ignoresPlainTextAndNull() {
        assertFalse(WhisperSignal.containsZh("just a normal message"));
        assertFalse(WhisperSignal.containsZh(""));
        assertFalse(WhisperSignal.containsZh(null));
    }

    @Test
    void matchesEnglishWhisperKeywordsAsWholeWords() {
        assertTrue(WhisperSignal.EN.matcher("send me a msg later").find());
        assertTrue(WhisperSignal.EN.matcher("/tell Alice hi").find());
        assertTrue(WhisperSignal.EN.matcher("pm me").find());
        assertTrue(WhisperSignal.EN.matcher("please message me").find());
        // 必须是整词，massage 里的 msg 不算
        assertFalse(WhisperSignal.EN.matcher("I need a massage").find());
    }
}
