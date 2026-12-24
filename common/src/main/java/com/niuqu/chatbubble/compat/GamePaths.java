package com.niuqu.chatbubble.compat;

import java.io.File;
import java.lang.reflect.Method;
import java.nio.file.Path;

// 游戏目录跨版本读取
public final class GamePaths {
    private static final Method GET_INSTANCE = findMethod("net.minecraft.client.Minecraft", "getInstance");
    private static Path cached;

    // 禁止实例化
    private GamePaths() {}

    // 取游戏目录
    public static Path gameDir() {
        Path dir = cached;
        if (dir != null) return dir;
        dir = resolve();
        if (dir != null) cached = dir;
        return dir == null ? Path.of(".") : dir;
    }

    // 解析游戏目录
    private static Path resolve() {
        Object instance = invoke(GET_INSTANCE, null);
        if (instance == null) return null;
        Object value = readField(instance, "gameDirectory");
        if (value instanceof File file) return file.toPath();
        if (value instanceof Path path) return path;
        try {
            Method m = Reflect.publicMethod(instance.getClass(), "getGameDirectory");
            if (m == null) return null;
            Object result = m.invoke(instance);
            if (result instanceof File file) return file.toPath();
            if (result instanceof Path path) return path;
        } catch (Throwable ignored) {
        }
        return null;
    }

    // 反射读取字段
    private static Object readField(Object target, String name) {
        return Reflect.readField(target, name);
    }

    // 反射查找静态方法
    private static Method findMethod(String className, String name) {
        return Reflect.publicMethod(Reflect.classOrNull(className), name);
    }

    // 反射调用
    private static Object invoke(Method method, Object target) {
        if (method == null) return null;
        try {
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
