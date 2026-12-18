package com.niuqu.chatbubble.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

// 界面宿主构造
public final class ScreenHosts {
    private ScreenHosts() {}

    // 为界面创建宿主
    public static ScreenHost of(Screen screen) {
        return new Host(screen);
    }

    // 界面宿主实现
    private static final class Host implements ScreenHost {
        private final Screen screen;

        Host(Screen screen) {
            this.screen = screen;
        }

        @Override public int width() { return screen.width; }
        @Override public int height() { return screen.height; }
        @Override public Font font() { return Minecraft.getInstance().font; }
        @Override public Screen screen() { return screen; }

        @Override
        public void addChild(GuiEventListener child) {
            if (child == null) return;
            for (String name : new String[]{"addRenderableWidget", "addWidget"}) {
                Method m = findMethod(screen.getClass(), name, child);
                if (m == null) continue;
                try {
                    m.setAccessible(true);
                    m.invoke(screen, child);
                    return;
                } catch (Throwable ignored) {
                }
            }
        }

        @Override
        public void focus(GuiEventListener child) {
            screen.setFocused(child);
        }

        @Override
        public void openScreen(Screen target) {
            ScreenCompat.setScreen(target);
        }

        @Override
        public void renderChildren(Object g, int mouseX, int mouseY, float partialTick) {
            Object list = renderables();
            if (list instanceof Iterable<?> it) {
                for (Object child : it) renderChild(child, g, mouseX, mouseY, partialTick);
                return;
            }
            for (GuiEventListener child : screen.children()) {
                renderChild(child, g, mouseX, mouseY, partialTick);
            }
        }

        // 读取可绘制控件列表
        private Object renderables() {
            try {
                Field f = Screen.class.getField("renderables");
                return f.get(screen);
            } catch (Throwable ignored) {
                return null;
            }
        }

        @Override
        public void openConfigScreen() {
            openByClass("com.niuqu.chatbubble.config.ChatBubbleConfigScreen",
                new Class<?>[]{Screen.class}, new Object[]{screen});
        }

        @Override
        public void openPlayerProfile(String name) {
            openByClass("com.niuqu.chatbubble.ui.PlayerProfileScreen",
                new Class<?>[]{Screen.class, String.class}, new Object[]{screen, name});
        }

        @Override
        public void openPanelCrop() {
            openByClass("com.niuqu.chatbubble.ui.PanelCropScreen",
                new Class<?>[]{Screen.class}, new Object[]{screen});
        }

        // 反射打开界面
        private void openByClass(String className, Class<?>[] types, Object[] args) {
            try {
                Class<?> type = Class.forName(className);
                Constructor<?> ctor = type.getConstructor(types);
                ScreenCompat.setScreen((Screen) ctor.newInstance(args));
            } catch (Throwable ignored) {
            }
        }
    }

    // 查找单参数方法（含 protected）
    private static Method findMethod(Class<?> type, String name, Object arg) {
        return Reflect.methodByArg(type, name, arg);
    }

    // 反射绘制控件
    private static void renderChild(Object child, Object g, int mouseX, int mouseY, float partialTick) {
        if (child == null || g == null) return;
        if (!renderLegacy(child, g, mouseX, mouseY, partialTick)) renderState(child, g);
    }

    // 26.4 之前：四参数绘制
    private static boolean renderLegacy(Object child, Object g, int mouseX, int mouseY, float partialTick) {
        for (String name : new String[]{"render", "extractRenderState"}) {
            for (Method m : child.getClass().getMethods()) {
                if (!name.equals(m.getName()) || m.getParameterCount() != 4) continue;
                Class<?>[] p = m.getParameterTypes();
                if (p[0].isInstance(g) && p[1] == int.class && p[2] == int.class && p[3] == float.class) {
                    try {
                        m.invoke(child, g, mouseX, mouseY, partialTick);
                    } catch (Throwable ignored) {
                    }
                    return true;
                }
            }
        }
        return false;
    }

    // 26.4 起：单参数状态提交
    private static void renderState(Object child, Object g) {
        for (String name : new String[]{"extractRenderState", "render"}) {
            for (Method m : child.getClass().getMethods()) {
                if (!name.equals(m.getName()) || m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isInstance(g)) continue;
                try {
                    m.invoke(child, g);
                } catch (Throwable ignored) {
                }
                return;
            }
        }
    }
}
