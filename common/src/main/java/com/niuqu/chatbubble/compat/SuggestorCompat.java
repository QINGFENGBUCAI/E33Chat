package com.niuqu.chatbubble.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

// 命令补全门面
public final class SuggestorCompat {
    private static final String[] TYPES = {
        "net.minecraft.client.gui.components.CommandSuggestions",
        "net.minecraft.client.gui.components.CommandSuggestor",
        "net.minecraft.client.gui.components.ChatInputSuggestor",
        "net.minecraft.client.gui.screen.ChatInputSuggestor",
        "net.minecraft.client.gui.screen.ChatScreen$ChatInputSuggestor"
    };

    private SuggestorCompat() {}

    // 创建补全器
    public static Object create(Screen screen, EditBox input, Font font, int maxWidth, int maxRows, int color) {
        Class<?> type = findType();
        if (type == null) return null;
        for (Constructor<?> ctor : type.getDeclaredConstructors()) {
            Object[] args = fill(ctor.getParameterTypes(), screen, input, font, maxWidth, maxRows, color);
            if (args == null) continue;
            try {
                ctor.setAccessible(true);
                return ctor.newInstance(args);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 设置可否离开
    public static void setCanLeave(Object suggestor, boolean value) {
        invoke(suggestor, new String[]{"setCanLeave", "setAllowHiding"}, value);
    }

    // 设置窗口激活
    public static void setWindowActive(Object suggestor, boolean value) {
        invoke(suggestor, new String[]{"setWindowActive", "setAllowSuggestions"}, value);
    }

    // 刷新补全
    public static void refresh(Object suggestor) {
        if (suggestor == null) return;
        for (String name : new String[]{"refresh", "updateCommandInfo"}) {
            Method method = Reflect.publicMethod(suggestor.getClass(), name);
            if (method == null) continue;
            try {
                method.invoke(suggestor);
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    // 绘制补全
    public static void render(Object suggestor, Object g, int mouseX, int mouseY) {
        if (suggestor == null || g == null) return;
        for (Method m : suggestor.getClass().getMethods()) {
            String name = Reflect.name(m);
            if (!("render".equals(name) || "extractRenderState".equals(name) || "extractSuggestions".equals(name))
                || m.getParameterCount() != 3) continue;
            Class<?>[] p = m.getParameterTypes();
            if (p[0].isInstance(g) && p[1] == int.class && p[2] == int.class) {
                try {
                    m.invoke(suggestor, g, mouseX, mouseY);
                } catch (Throwable ignored) {
                }
                return;
            }
        }
        renderState(suggestor, g);
    }

    // 26.4 起单参数提交候选窗
    private static void renderState(Object suggestor, Object g) {
        for (String name : new String[]{"extractSuggestions", "extractRenderState"}) {
            for (Method m : suggestor.getClass().getMethods()) {
                if (!name.equals(Reflect.name(m)) || m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isInstance(g)) continue;
                try {
                    m.invoke(suggestor, g);
                } catch (Throwable ignored) {
                }
                return;
            }
        }
    }

    // 处理鼠标点击
    public static boolean mouseClicked(Object suggestor, int mouseX, int mouseY, int button) {
        return InputCompat.mouseClicked(suggestor, mouseX, mouseY, button);
    }

    // 处理滚轮
    public static boolean mouseScrolled(Object suggestor, double scrollY) {
        Object result = invoke(suggestor, new String[]{"mouseScrolled"}, scrollY);
        return result instanceof Boolean ok && ok;
    }

    // 处理按键
    public static boolean keyPressed(Object suggestor, int keyCode, int scanCode, int modifiers) {
        if (suggestor == null) return false;
        Object keyInput = InputCompat.key(keyCode, scanCode, modifiers);
        for (Method m : suggestor.getClass().getMethods()) {
            if (!"keyPressed".equals(Reflect.name(m)) || m.getParameterCount() != 1) continue;
            try {
                Object result = m.invoke(suggestor, keyInput);
                if (result instanceof Boolean ok) return ok;
            } catch (Throwable ignored) {
            }
        }
        Object result = invoke(suggestor, new String[]{"keyPressed"}, keyCode, scanCode, modifiers);
        return result instanceof Boolean ok && ok;
    }

    // 按类型填充参数
    private static Object[] fill(Class<?>[] types, Screen screen, EditBox input, Font font,
                                 int maxWidth, int maxRows, int color) {
        Object[] args = new Object[types.length];
        int booleanIndex = 0;
        int intIndex = 0;
        for (int i = 0; i < types.length; i++) {
            Class<?> t = types[i];
            if (t.isInstance(screen)) {
                args[i] = screen;
            } else if (t.isInstance(input)) {
                args[i] = input;
            } else if (t.isInstance(font)) {
                args[i] = font;
            } else if (t.isInstance(Minecraft.getInstance())) {
                args[i] = Minecraft.getInstance();
            } else if (t == boolean.class) {
                args[i] = booleanIndex++ < 2 ? Boolean.FALSE : Boolean.TRUE;
            } else if (t == int.class) {
                args[i] = intIndex == 0 ? maxWidth : intIndex == 1 ? maxRows : color;
                intIndex++;
            } else {
                return null;
            }
        }
        return args;
    }

    // 查找补全器类型
    private static Class<?> findType() {
        for (String name : TYPES) {
            Class<?> type = Reflect.classOrNull(name);
            if (type != null) return type;
        }
        return null;
    }

    // 反射调用单参方法
    private static Object invoke(Object target, String[] names, Object... args) {
        if (target == null) return null;
        for (String name : names) {
            for (Method m : target.getClass().getMethods()) {
                if (!name.equals(Reflect.name(m)) || m.getParameterCount() != args.length) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(target, args);
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }
}
