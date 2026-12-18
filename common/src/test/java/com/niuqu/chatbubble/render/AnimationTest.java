package com.niuqu.chatbubble.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnimationTest {

    private static final float EPS = 1e-5f;

    @Test
    void cubicAndQuadEndpoints() {
        assertEquals(0f, Animation.easeOutCubic(0f), EPS);
        assertEquals(1f, Animation.easeOutCubic(1f), EPS);
        assertEquals(0f, Animation.easeOutQuad(0f), EPS);
        assertEquals(1f, Animation.easeOutQuad(1f), EPS);
        // easeOutCubic(0.5) = 1 - 0.5^3 = 0.875
        assertEquals(0.875f, Animation.easeOutCubic(0.5f), EPS);
        // 单调递增
        assertTrue(Animation.easeOutCubic(0.6f) > Animation.easeOutCubic(0.4f));
    }

    @Test
    void backCurveOvershootsNearEnd() {
        // easeOutBack 在接近 1 时应超过 1（回弹特性）
        assertTrue(Animation.easeOutBack(0.9f) > 1f);
        assertEquals(1f, Animation.easeOutBack(1f), EPS);
        assertEquals(0f, Animation.easeOutBack(0f), EPS);
    }

    @Test
    void styleCurveDispatchesAndClamps() {
        assertEquals(1f, Animation.styleCurve(AnimationStyle.NONE, 0.5f), EPS);
        assertEquals(1f, Animation.styleCurve(null, 0.5f), EPS);
        assertEquals(Animation.easeOutQuad(0.5f),
            Animation.styleCurve(AnimationStyle.FADE, 0.5f), EPS);
        assertEquals(Animation.easeOutCubic(0.5f),
            Animation.styleCurve(AnimationStyle.SLIDE, 0.5f), EPS);
        // 越界被钳制
        assertEquals(0f, Animation.styleCurve(AnimationStyle.SLIDE, -1f), EPS);
        assertEquals(1f, Animation.styleCurve(AnimationStyle.SLIDE, 2f), EPS);
    }

    @Test
    void lerpToMovesTowardTargetAndSnaps() {
        assertEquals(5f, Animation.lerpTo(0f, 10f, 0.5f, 0.01f), EPS);
        // 误差小于阈值时直接吸附到目标
        assertEquals(10f, Animation.lerpTo(9.99f, 10f, 0.5f, 0.1f), EPS);
    }

    @Test
    void fadeInOutAlphaPhases() {
        // fadeIn(duration=10)
        assertEquals(0, Animation.fadeIn(0, 10));
        assertEquals(127, Animation.fadeIn(5, 10));
        assertEquals(255, Animation.fadeIn(10, 10));
        assertEquals(255, Animation.fadeIn(20, 10));
        // fadeOut
        assertEquals(255, Animation.fadeOut(0, 10));
        assertEquals(127, Animation.fadeOut(5, 10));
        assertEquals(0, Animation.fadeOut(10, 10));
        // fadeInOut：入2 / 持3 / 出2
        assertEquals(0, Animation.fadeInOut(0, 2, 3, 2));
        assertEquals(255, Animation.fadeInOut(2, 2, 3, 2)); // 进入保持段
        assertEquals(255, Animation.fadeInOut(4, 2, 3, 2)); // 仍在保持段
        assertEquals(127, Animation.fadeInOut(6, 2, 3, 2)); // 淡出一半
        assertEquals(0, Animation.fadeInOut(7, 2, 3, 2));   // 淡出结束
    }

    @Test
    void clampFloatAndInt() {
        assertEquals(5f, Animation.clamp(5f, 0f, 10f), EPS);
        assertEquals(0f, Animation.clamp(-1f, 0f, 10f), EPS);
        assertEquals(10f, Animation.clamp(11f, 0f, 10f), EPS);
        assertEquals(3, Animation.clamp(3, 0, 5));
        assertEquals(0, Animation.clamp(-2, 0, 5));
        assertEquals(5, Animation.clamp(9, 0, 5));
    }
}
