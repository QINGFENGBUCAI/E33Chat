package com.niuqu.chatbubble.render;

import net.minecraft.network.chat.Style;

// 可点击文本片段
public final class ClickableSpan {
    public final int x, y, w, h;
    public final Style style;

    // 构造可点击片段
    public ClickableSpan(int x, int y, int w, int h, Style style) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.style = style;
    }
}
