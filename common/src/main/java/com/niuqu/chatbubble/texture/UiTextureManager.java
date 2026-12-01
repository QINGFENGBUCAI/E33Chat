package com.niuqu.chatbubble.texture;

import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.service.Identifiers;
import com.niuqu.chatbubble.service.Services;

// UI纹理地址管理
public final class UiTextureManager {
    // 禁止实例化
    private UiTextureManager() {}

    // 取当前主题纹理路径
    public static String key(UiElement el) {
        return el.texturePath(currentTheme());
    }

    // 取指定主题纹理路径
    public static String key(UiElement el, ChatBubbleTheme theme) {
        return el.texturePath(theme);
    }

    // 取当前主题纹理标识
    public static Object id(UiElement el) {
        return Identifiers.parse(key(el));
    }

    // 取指定主题纹理标识
    public static Object id(UiElement el, ChatBubbleTheme theme) {
        return Identifiers.parse(key(el, theme));
    }

    // 取当前主题
    public static ChatBubbleTheme currentTheme() {
        return Services.config().theme().equalsIgnoreCase("light")
            ? ChatBubbleTheme.LIGHT : ChatBubbleTheme.DARK;
    }
}
