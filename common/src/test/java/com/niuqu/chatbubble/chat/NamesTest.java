package com.niuqu.chatbubble.chat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NamesTest {

    @Test
    void acceptsLetterDigitAndUnderscore() {
        assertTrue(Names.isNameChar('a'));
        assertTrue(Names.isNameChar('Z'));
        assertTrue(Names.isNameChar('0'));
        assertTrue(Names.isNameChar('9'));
        assertTrue(Names.isNameChar('_'));
        // Unicode 字母也算名字字符（中文名检测依赖这一点）
        assertTrue(Names.isNameChar('中'));
    }

    @Test
    void rejectsSeparatorsAndSymbols() {
        assertFalse(Names.isNameChar(' '));
        assertFalse(Names.isNameChar('-'));
        assertFalse(Names.isNameChar('.'));
        assertFalse(Names.isNameChar(':'));
        assertFalse(Names.isNameChar('@'));
        assertFalse(Names.isNameChar('!'));
    }
}
