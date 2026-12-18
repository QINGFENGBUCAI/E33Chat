package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.service.Identifiers;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import net.minecraft.client.Minecraft;

import java.util.HashMap;
import java.util.Map;

// 聊天界面共享资源
public final class ChatUiShared {
    public static final int BAR_H = 26;

    private static int inputX;
    private static int inputY;

    private static String iconTheme = "";
    private static final Map<String, Object> iconCache = new HashMap<>();

    private ChatUiShared() {}

    // 取图标纹理
    public static Object iconTex(String name) {
        String theme = Services.config().theme().toLowerCase();
        if (!theme.equals(iconTheme)) {
            iconCache.clear();
            iconTheme = theme;
        }
        Object id = iconCache.get(name);
        if (id == null) {
            id = Identifiers.parse("e33chat:textures/gui/" + theme + "/" + name + ".png");
            iconCache.put(name, id);
        }
        return id;
    }

    // 绘制透明图标
    public static void drawTextureIconAlpha(Object g, Object tex, int x, int y, int size, float alpha) {
        if (alpha <= 0.003f || tex == null) return;
        if (size < 16) {
            ColoredTextureRenderer.drawWithAlpha(g, tex, x, y, size, size, 1f, 1f, 14, 14, 16, 16, alpha);
        } else {
            ColoredTextureRenderer.drawWithAlpha(g, tex, x, y, size, size, 0f, 0f, size, size, size, size, alpha);
        }
    }

    // 限制面板横坐标
    public static int clampPanelX(int px, int pw, int panelX, int panelW) {
        int screenW = Minecraft.getInstance().getWindow().getGuiScaledWidth();
        int max = Math.min(panelX + panelW - pw - 2, screenW - pw - 2);
        return Animation.clamp(px, Math.min(panelX + 2, max), max);
    }

    // 记录输入框位置
    public static void setInputPosition(int x, int y) {        inputX = x;
        inputY = y;
    }

    // 输入框横坐标
    public static int inputX() { return inputX; }

    // 输入框纵坐标
    public static int inputY() { return inputY; }
}
