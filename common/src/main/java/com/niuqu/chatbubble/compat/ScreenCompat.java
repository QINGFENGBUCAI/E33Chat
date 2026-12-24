package com.niuqu.chatbubble.compat;

import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Method;

// 界面交互桥
public final class ScreenCompat {
    private ScreenCompat() {}

    // 设置焦点
    public static void setFocused(Screen screen, GuiEventListener child) {
        if (screen != null) screen.setFocused(child);
    }

    // 取消焦点
    public static void blur(Screen screen) {
        if (screen != null) screen.setFocused(null);
    }

    // 取当前焦点
    public static GuiEventListener getFocused(Screen screen) {
        return screen == null ? null : screen.getFocused();
    }

    // 是否按下 Shift
    public static boolean hasShiftDown() {
        try {
            Method method = Reflect.publicMethod(Screen.class, "hasShiftDown");
            return method != null && (boolean) method.invoke(null);
        } catch (Throwable ignored) {
            return false;
        }
    }

    // 设置输入框文字颜色
    public static void setTextColors(net.minecraft.client.gui.components.EditBox field, int color, int uneditable) {
        if (field == null) return;
        invokeInt(field, new String[]{"setTextColor"}, color);
        invokeInt(field, new String[]{"setTextColorUneditable", "setUneditableColor"}, uneditable);
    }

    // 设置可否失焦
    public static void setCanLoseFocus(net.minecraft.client.gui.components.EditBox field, boolean value) {
        if (field == null) return;
        invokeBoolean(field, new String[]{"setCanLoseFocus", "setFocusUnlocked"}, value);
    }

    // 取聊天栏组件
    public static Object getChat() {
        Object mc = net.minecraft.client.Minecraft.getInstance();
        Object gui = field(mc, "gui");
        Object chat = call(gui, "getChat");
        if (chat == null) chat = call(field(gui, "hud"), "getChat");
        return chat;
    }

    // 向玩家发送消息
    public static void displayMessage(net.minecraft.network.chat.Component text) {
        Object player = net.minecraft.client.Minecraft.getInstance().player;
        if (player == null || text == null) return;
        Method direct = Reflect.publicMethod(player.getClass(), "displayClientMessage",
            net.minecraft.network.chat.Component.class, boolean.class);
        if (direct != null) {
            try {
                direct.invoke(player, text, false);
                return;
            } catch (Throwable ignored) {
            }
        }
        Method system = Reflect.publicMethod(player.getClass(), "sendSystemMessage",
            net.minecraft.network.chat.Component.class);
        if (system == null) return;
        try {
            system.invoke(player, text);
        } catch (Throwable ignored) {
        }
    }

    // 反射取字段
    private static Object field(Object target, String name) {
        return Reflect.readField(target, name);
    }

    // 反射无参调用
    private static Object call(Object target, String name) {
        if (target == null) return null;
        Method method = Reflect.publicMethod(target.getClass(), name);
        if (method == null) return null;
        try {
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 当前毫秒时间
    public static long now() {
        return System.currentTimeMillis();
    }

    // 取当前界面
    public static Object currentScreen() {
        Object mc = net.minecraft.client.Minecraft.getInstance();
        Object screen = Reflect.readField(mc, "screen");
        if (screen != null) return screen;
        return call(field(mc, "gui"), "screen");
    }

    // 切换界面
    public static void setScreen(Object screen) {
        Object mc = net.minecraft.client.Minecraft.getInstance();
        for (String name : new String[]{"setScreenAndShow", "setScreen"}) {
            Method method = Reflect.publicMethod(mc.getClass(), name, net.minecraft.client.gui.screens.Screen.class);
            if (method == null) continue;
            try {
                method.invoke(mc, screen);
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    // 清空聊天栏
    public static void clearChat(Object chatHud) {
        if (chatHud == null) return;
        Method clear = Reflect.publicMethod(chatHud.getClass(), "clearMessages", boolean.class);
        if (clear != null) {
            try {
                clear.invoke(chatHud, true);
                return;
            } catch (Throwable ignored) {
            }
        }
        Method reset = Reflect.publicMethod(chatHud.getClass(), "reset");
        if (reset == null) return;
        try {
            reset.invoke(chatHud);
        } catch (Throwable ignored) {
        }
    }

    // 转发按键到控件
    public static boolean keyPressed(GuiEventListener child, int keyCode, int scanCode, int modifiers) {
        if (child == null) return false;
        Object keyInput = InputCompat.key(keyCode, scanCode, modifiers);
        for (java.lang.reflect.Method m : child.getClass().getMethods()) {
            if (!"keyPressed".equals(Reflect.name(m))) continue;
            try {
                if (m.getParameterCount() == 1 && keyInput != null
                    && m.getParameterTypes()[0].isInstance(keyInput)) {
                    Object r = m.invoke(child, keyInput);
                    if (r instanceof Boolean b) return b;
                } else if (m.getParameterCount() == 3
                    && m.getParameterTypes()[0] == int.class
                    && m.getParameterTypes()[1] == int.class
                    && m.getParameterTypes()[2] == int.class) {
                    Object r = m.invoke(child, keyCode, scanCode, modifiers);
                    if (r instanceof Boolean b) return b;
                }
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    // 反射调用整数参数方法
    private static void invokeInt(Object target, String[] names, int value) {
        for (String name : names) {
            Method method = Reflect.publicMethod(target.getClass(), name, int.class);
            if (method == null) continue;
            try {
                method.invoke(target, value);
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    // 反射调用布尔参数方法
    private static void invokeBoolean(Object target, String[] names, boolean value) {
        for (String name : names) {
            Method method = Reflect.publicMethod(target.getClass(), name, boolean.class);
            if (method == null) continue;
            try {
                method.invoke(target, value);
                return;
            } catch (Throwable ignored) {
            }
        }
    }
}
