package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.compat.GuiCompat;
import com.niuqu.chatbubble.compat.InputCompat;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHost;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// 睡眠状态界面核心
public class BedScreenCore implements ScreenCore {
    private static Screen screenBeforeSleep;

    private final ScreenHost host;

    // 构造睡眠界面核心
    public BedScreenCore(ScreenHost host) {
        this.host = host;
    }

    // 记录睡前界面
    public static void setScreenBeforeSleep(Screen screen) {
        screenBeforeSleep = screen;
    }

    // 初始化界面控件
    public void init() {
        host.addChild(GuiCompat.button(Component.translatable("multiplayer.stopSleeping"), b -> sendWakeUp(),
            host.width() / 2 - 100, host.height() - 40, 200, 20));
    }

    // 检测睡眠状态
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !mc.player.isSleeping()) {
            host.openScreen(null);
            if (screenBeforeSleep != null && "ChatBubbleScreen".equals(screenBeforeSleep.getClass().getSimpleName())) {
                host.openScreen(screenBeforeSleep);
            }
            screenBeforeSleep = null;
        }
    }

    // 处理按键事件
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) {
            sendWakeUp();
            return true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (InputCompat.keyMatches(mc.options.keyChat, keyCode, scanCode)) {
            openChat();
            return true;
        }
        return false;
    }

    // 是否暂停游戏
    public boolean shouldPause() {
        return false;
    }

    // 发送起床请求
    private void sendWakeUp() {
        Object player = Minecraft.getInstance().player;
        if (player == null) return;
        try {
            java.lang.reflect.Method method =
                com.niuqu.chatbubble.compat.Reflect.publicMethod(player.getClass(), "stopSleeping");
            if (method != null) method.invoke(player);
        } catch (Throwable ignored) {
        }
    }

    // 打开聊天界面
    private void openChat() {
        try {
            Class<?> type = Class.forName("com.niuqu.chatbubble.ChatBubbleScreen");
            host.openScreen((Screen) type.getConstructor(String.class).newInstance(""));
        } catch (Throwable ignored) {
        }
    }
}
