package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.chat.notification.ChatMessageEffects;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.render.ChatBubbleHudOverlay;
import com.niuqu.chatbubble.store.ChatMessageStore;
import net.minecraft.client.Minecraft;

// 客户端 HUD 入口
public final class ClientHudHooks {
    private static boolean leftWasDown;

    private ClientHudHooks() {}

    // 安装消息效果观察者
    public static void init() {
        ChatMessageStore.setMessageEffectObserver(new ChatMessageEffects());
    }

    // 客户端帧更新
    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (!Services.config().enabled()) return;
        ChatMessageStore.setCurrentWorld(worldKey(mc));
        ChatMessageStore.maybeAutoSave();
        if (ScreenCompat.currentScreen() == null) {
            boolean down = mc.mouseHandler.isLeftPressed();
            if (down && !leftWasDown) {
                double mx = mc.mouseHandler.xpos()
                    * (double) mc.getWindow().getGuiScaledWidth() / (double) mc.getWindow().getWidth();
                double my = mc.mouseHandler.ypos()
                    * (double) mc.getWindow().getGuiScaledHeight() / (double) mc.getWindow().getHeight();
                if (ChatBubbleHudOverlay.isMouseOverIcon(mx, my)) openChat();
            }
            leftWasDown = down;
        } else {
            leftWasDown = false;
        }
    }

    // 渲染 HUD
    public static void render(Object g) {
        if (!Services.config().enabled()) return;
        ChatBubbleHudOverlay.render(g);
    }

    // 渲染屏内横幅
    public static void renderScreenBanner(Object g) {
        if (!Services.config().enabled()) return;
        ChatBubbleHudOverlay.renderBannerForScreen(g);
    }

    // 打开聊天界面
    private static void openChat() {
        try {
            Object screen = Class.forName("com.niuqu.chatbubble.ChatBubbleScreen")
                .getConstructor(String.class).newInstance("");
            ScreenCompat.setScreen(screen);
        } catch (Throwable ignored) {
        }
    }

    // 计算世界键
    private static String worldKey(Minecraft mc) {
        if (mc.player == null || mc.level == null) return null;
        if (mc.getSingleplayerServer() != null) {
            return "SP:" + mc.getSingleplayerServer().getWorldData().getLevelName();
        }
        if (mc.getCurrentServer() != null) {
            return "MP:" + mc.getCurrentServer().name;
        }
        return "world";
    }
}
