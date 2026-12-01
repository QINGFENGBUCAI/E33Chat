package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.chat.Component;

// 文本序列化版本适配
public final class TextJsonCompat {
    // 禁止外部实例化
    private TextJsonCompat() {}

    // 序列化文本为字符串
    public static String toJson(Component text, Object registries) {
        if (text == null) return null;
        return Services.toJson(text);
    }

    // 反序列化文本
    public static Component fromJson(String json, Object registries) {
        if (json == null) return null;
        return Services.fromJson(json);
    }
}
