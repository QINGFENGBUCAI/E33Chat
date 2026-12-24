package com.niuqu.chatbubble.render;

import com.niuqu.chatbubble.compat.Reflect;
import net.minecraft.client.gui.Font;
import net.minecraft.util.FormattedCharSequence;

import java.lang.reflect.Method;

// 文本绘制门面
public final class GuiTextApi {
    private GuiTextApi() {}

    // 绘制字符串
    public static int drawString(Object g, Font font, String text, int x, int y, int color, boolean shadow) {
        if (g == null || font == null || text == null) return 0;
        Object result = invokeText(g, font, text, x, y, color, shadow);
        return result instanceof Number n ? n.intValue() : 0;
    }

    // 绘制字符串别名
    public static int draw(Object g, Font font, String text, int x, int y, int color, boolean shadow) {
        return drawString(g, font, text, x, y, color, shadow);
    }

    // 绘制有序文本
    public static int drawOrdered(Object g, Font font, FormattedCharSequence text,
                                  int x, int y, int color, boolean shadow) {
        if (g == null || font == null || text == null) return 0;
        Object result = invokeText(g, font, text, x, y, color, shadow);
        return result instanceof Number n ? n.intValue() : 0;
    }

    // 绘制文本（兼容 drawString / text）
    private static Object invokeText(Object g, Object... args) {
        Object result = invoke(g, "drawString", args);
        return result != null ? result : invoke(g, "text", args);
    }

    // 绘制矩形边框
    public static void border(Object g, int x, int y, int w, int h, int color) {
        GuiApi.fill(g, x, y, x + w, y + 1, color);
        GuiApi.fill(g, x, y + h - 1, x + w, y + h, color);
        GuiApi.fill(g, x, y, x + 1, y + h, color);
        GuiApi.fill(g, x + w - 1, y, x + w, y + h, color);
    }

    // 开启裁剪
    public static void scissorOn(Object g, int x1, int y1, int x2, int y2) {
        invoke(g, "enableScissor", x1, y1, x2, y2);
    }

    // 关闭裁剪
    public static void scissorOff(Object g) {
        invoke(g, "disableScissor");
    }

    // 绘制文本
    public static void drawText(Object g, Object text, int x, int y, int color, boolean shadow) {
        Font font = net.minecraft.client.Minecraft.getInstance().font;
        if (text instanceof net.minecraft.network.chat.Component c) {
            drawString(g, font, c.getString(), x, y, color, shadow);
        } else if (text != null) {
            drawString(g, font, text.toString(), x, y, color, shadow);
        }
    }

    // 显示悬浮提示
    public static void tooltip(Object g, Object text, int x, int y) {
        tooltip(g, net.minecraft.client.Minecraft.getInstance().font, text, x, y);
    }

    // 显示悬浮提示
    public static void tooltip(Object g, Font font, Object text, int x, int y) {
        if (g == null || font == null || text == null) return;
        invoke(g, "setTooltipForNextFrame", font, text, x, y);
    }

    // 反射调用匹配方法
    private static Object invoke(Object target, String name, Object... args) {
        if (target == null) return null;
        for (Method m : target.getClass().getMethods()) {
            if (!name.equals(Reflect.name(m)) || m.getParameterCount() != args.length) continue;
            if (!compatible(m.getParameterTypes(), args)) continue;
            try {
                m.setAccessible(true);
                return m.invoke(target, args);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 参数类型兼容判断
    private static boolean compatible(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Object arg = args[i];
            if (arg == null) {
                if (types[i].isPrimitive()) return false;
            } else if (!boxed(types[i]).isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    // 装箱类型
    private static Class<?> boxed(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == float.class) return Float.class;
        if (type == double.class) return Double.class;
        if (type == boolean.class) return Boolean.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return type;
    }
}
