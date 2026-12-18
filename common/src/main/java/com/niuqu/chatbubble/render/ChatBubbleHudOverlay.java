package com.niuqu.chatbubble.render;

import com.niuqu.chatbubble.chat.notification.MentionNotificationBanner;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.ui.ChatUiShared;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;

// HUD 聊天图标覆盖层
public final class ChatBubbleHudOverlay {
    private static final int ICON_S = 16;
    private static final int SRC_U = 6;
    private static final int SRC_V = 6;
    private static final int SRC_S = 4;
    private static final int TIP_DISP = 4;

    private ChatBubbleHudOverlay() {}

    // 渲染 HUD 覆盖层
    public static void render(Object g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null) return;
        MatrixApi.push(g);
        MatrixApi.translate(g, 0, 0, 300);
        MentionNotificationBanner.INSTANCE.tick();
        Object screen = ScreenCompat.currentScreen();
        if (screen == null) {
            MentionNotificationBanner.INSTANCE.render(g,
                mc.getWindow().getGuiScaledWidth(),
                mc.getWindow().getGuiScaledHeight());
        }
        if (screen != null) { MatrixApi.pop(g); return; }
        Font font = mc.font;
        String keyName = mc.options.keyChat.getTranslatedKeyMessage().getString();
        int screenH = mc.getWindow().getGuiScaledHeight();
        int x = Services.config().hudIconX();
        int iconY = screenH - ICON_S - Services.config().hudIconY();
        int textY = iconY + ICON_S + 1;
        if (!Services.config().hideChatIcon()) {
            drawIcon(g, x, iconY);
            if (Services.config().redDotEnabled() && ChatMessageStore.getUnreadCount() > 0) {
                double wave = Math.abs(Math.sin(System.currentTimeMillis() / 300.0)) * 3;
                int tipX = x + ICON_S - TIP_DISP / 2;
                int tipY = iconY - TIP_DISP / 2 + (int) wave;
                drawScaledTip(g, tipX, tipY, TIP_DISP);
            }
            String keyDisplay = "[" + keyName + "]";
            int keyW = font.width(keyDisplay);
            int keyX = keyW > ICON_S ? x : x + (ICON_S - keyW) / 2;
            GuiTextApi.drawString(g, font, keyDisplay, keyX, textY, 0xFFFFFFFF, false);
        }
        MatrixApi.pop(g);
    }

    // 渲染屏幕通知横幅
    public static void renderBannerForScreen(Object g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null) return;
        Object screen = ScreenCompat.currentScreen();
        if (screen == null) return;
        if (!"ChatBubbleScreen".equals(screen.getClass().getSimpleName())) return;
        MentionNotificationBanner.INSTANCE.tick();
        MentionNotificationBanner.INSTANCE.render(g,
            mc.getWindow().getGuiScaledWidth(),
            mc.getWindow().getGuiScaledHeight());
    }

    // 判断是否悬停图标
    public static boolean isMouseOverIcon(double mx, double my) {
        if (Services.config().hideChatIcon()) return false;
        Minecraft mc = Minecraft.getInstance();
        if (ScreenCompat.currentScreen() != null) return false;
        int screenH = mc.getWindow().getGuiScaledHeight();
        int iconY = screenH - ICON_S - Services.config().hudIconY();
        return mx >= Services.config().hudIconX() && mx <= Services.config().hudIconX() + ICON_S
            && my >= iconY && my <= iconY + ICON_S + mc.font.lineHeight + 2;
    }

    // 绘制聊天图标
    private static void drawIcon(Object g, int x, int y) {
        ChatUiShared.drawTextureIconAlpha(g, ChatUiShared.iconTex("chat_icon"), x, y, ICON_S, 1f);
    }

    // 绘制红点提示
    private static void drawScaledTip(Object g, int x, int y, int disp) {
        Object tex = ChatUiShared.iconTex("private_tip");
        ColoredTextureRenderer.drawWithAlpha(g, tex, x, y, disp, disp,
            (float) SRC_U, (float) SRC_V, SRC_S, SRC_S, 16, 16, 1f);
    }
}
