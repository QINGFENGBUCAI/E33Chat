package com.niuqu.chatbubble.compat;

import com.mojang.authlib.GameProfile;
import com.niuqu.chatbubble.service.Identifiers;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;

// 界面接口版本适配
public final class GuiCompat {
    // 禁止外部实例化
    private GuiCompat() {}

    // 创建按钮控件
    public static Button button(Component message, Button.OnPress action, int x, int y, int w, int h) {
        return Button.builder(message, action).bounds(x, y, w, h).build();
    }

    // 创建资源标识
    public static Object id(String namespace, String path) {
        return Identifiers.of(namespace, path);
    }

    // 添加可绘制子元素
    public static <T extends AbstractWidget> T addDrawableChild(Screen screen, T widget) {
        if (screen == null || widget == null) return widget;
        if (invokeOne(screen, "addRenderableWidget", widget)) return widget;
        if (invokeOne(screen, "addWidget", widget)) return widget;
        invokeOne(screen, "addRenderableOnly", widget);
        return widget;
    }

    // 清空屏幕子元素
    public static void clearChildren(Screen screen) {
        if (screen == null) return;
        if (invokeNoArg(screen, "clearWidgets")) return;
        if (invokeNoArg(screen, "clearChildren")) return;
        clearListField(screen, "children");
        clearListField(screen, "renderables");
        clearListField(screen, "narratables");
    }

    // 切换当前屏幕
    public static void setScreen(Minecraft client, Screen screen) {
        if (client == null) return;
        if (invokeOne(client, "setScreen", screen)) return;
        invokeOne(client, "setScreenAndShow", screen);
    }

    // 获取玩家名称
    public static String profileName(GameProfile profile) {
        return Services.profileName(profile);
    }

    // 获取玩家标识
    public static UUID profileId(GameProfile profile) {
        return Services.profileId(profile);
    }

    // 反射调用无参方法
    private static boolean invokeNoArg(Object target, String name) {
        Class<?> cur = target.getClass();
        while (cur != null) {
            for (Method m : cur.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != 0) continue;
                try {
                    m.setAccessible(true);
                    m.invoke(target);
                    return true;
                } catch (Throwable ignored) {
                    return false;
                }
            }
            cur = cur.getSuperclass();
        }
        return false;
    }

    // 反射调用单参方法
    private static boolean invokeOne(Object target, String name, Object arg) {
        Class<?> cur = target.getClass();
        while (cur != null) {
            for (Method m : cur.getDeclaredMethods()) {
                Class<?>[] params = m.getParameterTypes();
                if (!m.getName().equals(name) || params.length != 1) continue;
                if (!params[0].isInstance(arg)) continue;
                try {
                    m.setAccessible(true);
                    m.invoke(target, arg);
                    return true;
                } catch (Throwable ignored) {
                    return false;
                }
            }
            cur = cur.getSuperclass();
        }
        return false;
    }

    // 清空列表字段
    private static void clearListField(Object target, String name) {
        try {
            Field f = findField(target.getClass(), name);
            if (f == null) return;
            f.setAccessible(true);
            Object value = f.get(target);
            if (value instanceof List<?> list) list.clear();
        } catch (Throwable ignored) {
        }
    }

    // 查找字段
    private static Field findField(Class<?> type, String name) {
        Class<?> cur = type;
        while (cur != null) {
            try {
                return cur.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }
}
