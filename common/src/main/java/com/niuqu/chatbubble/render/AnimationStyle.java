package com.niuqu.chatbubble.render;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 动画样式枚举
public enum AnimationStyle {
    SLIDE,
    FADE,
    ZOOM,
    NONE;

    private static final AnimationStyle[] VALUES = values();
    private static final Map<String, AnimationStyle> CACHE = new ConcurrentHashMap<>();

    // 解析样式名称
    public static AnimationStyle parse(String s) {
        if (s == null) return SLIDE;
        return CACHE.computeIfAbsent(s, k -> {
            for (AnimationStyle v : VALUES) {
                if (v.name().equalsIgnoreCase(k)) return v;
            }
            return SLIDE;
        });
    }
}
