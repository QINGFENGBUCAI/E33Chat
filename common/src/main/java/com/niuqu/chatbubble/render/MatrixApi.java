package com.niuqu.chatbubble.render;

import com.niuqu.chatbubble.compat.Reflect;

import java.lang.reflect.Method;

// 矩阵变换门面
public final class MatrixApi {
    private MatrixApi() {}

    // 入栈
    public static void push(Object g) {
        invoke(pose(g), "pushPose", "pushMatrix");
    }

    // 位移
    public static void translate(Object g, float x, float y, float z) {
        invokeNumbers(pose(g), "translate", x, y, z);
    }

    // 缩放
    public static void scale(Object g, float x, float y, float z) {
        invokeNumbers(pose(g), "scale", x, y, z);
    }

    // 出栈
    public static void pop(Object g) {
        invoke(pose(g), "popPose", "popMatrix");
    }

    // 取矩阵栈
    private static Object pose(Object g) {
        if (g == null) return null;
        for (String name : new String[]{"pose", "matrix", "matrices"}) {
            Method m = Reflect.publicMethod(g.getClass(), name);
            if (m == null || m.getParameterCount() != 0) continue;
            try {
                return m.invoke(g);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 无参调用
    private static void invoke(Object target, String... names) {
        if (target == null) return;
        for (String name : names) {
            Method m = Reflect.publicMethod(target.getClass(), name);
            if (m == null || m.getParameterCount() != 0) continue;
            try {
                m.invoke(target);
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    // 数值参数调用（优先三参数，回退到二维两参数）
    private static void invokeNumbers(Object target, String name, float x, float y, float z) {
        if (target == null) return;
        for (Method m : target.getClass().getMethods()) {
            if (!name.equals(Reflect.name(m)) || m.getParameterCount() != 3) continue;
            Class<?>[] p = m.getParameterTypes();
            if (!number(p[0]) || !number(p[1]) || !number(p[2])) continue;
            try {
                m.setAccessible(true);
                m.invoke(target, convert(p[0], x), convert(p[1], y), convert(p[2], z));
                return;
            } catch (Throwable ignored) {
            }
        }
        for (Method m : target.getClass().getMethods()) {
            if (!name.equals(Reflect.name(m)) || m.getParameterCount() != 2) continue;
            Class<?>[] p = m.getParameterTypes();
            if (!number(p[0]) || !number(p[1])) continue;
            try {
                m.setAccessible(true);
                m.invoke(target, convert(p[0], x), convert(p[1], y));
                return;
            } catch (Throwable ignored) {
            }
        }
    }

    // 是否数值类型
    private static boolean number(Class<?> type) {
        return type == float.class || type == double.class || type == int.class;
    }

    // 转换数值
    private static Object convert(Class<?> type, float value) {
        if (type == double.class) return (double) value;
        if (type == int.class) return (int) value;
        return value;
    }
}
