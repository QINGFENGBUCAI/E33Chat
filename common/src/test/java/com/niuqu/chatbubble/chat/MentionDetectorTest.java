package com.niuqu.chatbubble.chat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MentionDetectorTest {

    private static final String ME = "Steve";

    @Test
    void requiresAtPrefixWhenConfigured() {
        assertTrue(MentionDetector.isMentioned("@Steve hello", ME, true, null));
        assertTrue(MentionDetector.isMentioned("hey @Steve!", ME, true, null));
        // 没有 @ 前缀，requireAt=true 时不算
        assertFalse(MentionDetector.isMentioned("Steve hello", ME, true, null));
    }

    @Test
    void matchesWithoutAtWhenNotRequired() {
        assertTrue(MentionDetector.isMentioned("Steve hello", ME, false, null));
        assertTrue(MentionDetector.isMentioned("hi Steve how are you", ME, false, null));
        assertFalse(MentionDetector.isMentioned("Alice hello", ME, false, null));
    }

    @Test
    void respectsNameBoundaries() {
        // SteveJr 里的 Steve 后面紧跟名字字符，不应命中
        assertFalse(MentionDetector.isMentioned("@SteveJr hi", ME, true, null));
        assertFalse(MentionDetector.isMentioned("SteveJr hi", ME, false, null));
        // hiSteve 前面是名字字符，不应命中
        assertFalse(MentionDetector.isMentioned("hiSteve", ME, false, null));
    }

    @Test
    void matchesReplySender() {
        // 正文没提名字，但回复发送者是自己
        assertTrue(MentionDetector.isMentioned("看这条消息", ME, true, ME));
        // 回复的是别人则不算
        assertFalse(MentionDetector.isMentioned("看这条消息", ME, true, "Alice"));
    }

    @Test
    void isCaseInsensitive() {
        assertTrue(MentionDetector.isMentioned("@steve hi", ME, true, null));
        assertTrue(MentionDetector.isMentioned("STEVE hi", ME, false, null));
    }

    @Test
    void rejectsNullAndBlankInputs() {
        assertFalse(MentionDetector.isMentioned(null, ME, false, null));
        assertFalse(MentionDetector.isMentioned("@Steve hi", null, false, null));
        assertFalse(MentionDetector.isMentioned("@Steve hi", "  ", false, null));
    }
}
