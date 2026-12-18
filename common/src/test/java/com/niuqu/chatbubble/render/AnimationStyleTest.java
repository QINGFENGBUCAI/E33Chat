package com.niuqu.chatbubble.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AnimationStyleTest {

    @Test
    void parsesAllStylesCaseInsensitively() {
        assertEquals(AnimationStyle.SLIDE, AnimationStyle.parse("slide"));
        assertEquals(AnimationStyle.FADE, AnimationStyle.parse("FADE"));
        assertEquals(AnimationStyle.ZOOM, AnimationStyle.parse("Zoom"));
        assertEquals(AnimationStyle.NONE, AnimationStyle.parse("none"));
    }

    @Test
    void defaultsToSlideForNullOrUnknown() {
        assertEquals(AnimationStyle.SLIDE, AnimationStyle.parse(null));
        assertEquals(AnimationStyle.SLIDE, AnimationStyle.parse(""));
        assertEquals(AnimationStyle.SLIDE, AnimationStyle.parse("bogus"));
    }

    @Test
    void parseReturnsSameEnumConstant() {
        // 缓存命中不影响返回值，始终是同一个枚举常量
        assertEquals(AnimationStyle.SLIDE, AnimationStyle.parse("slide"));
        assertEquals(AnimationStyle.SLIDE, AnimationStyle.parse("SLIDE"));
    }
}
