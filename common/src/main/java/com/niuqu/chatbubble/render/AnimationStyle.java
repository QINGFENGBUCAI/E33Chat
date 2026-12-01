package com.niuqu.chatbubble.render;

// 动画样式枚举
public enum AnimationStyle {
    SLIDE,
    FADE,
    ZOOM,
    NONE;

    private static final AnimationStyle[] VALUES = values();

    // 解析样式名称
    public static AnimationStyle parse(String s) {
        if (s == null) return SLIDE;
        for (AnimationStyle v : VALUES) {
            if (v.name().equalsIgnoreCase(s)) return v;
        }
        return SLIDE;
    }
}
