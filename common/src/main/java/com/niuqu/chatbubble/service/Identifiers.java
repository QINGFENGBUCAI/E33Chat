package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.compat.Reflect;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;

// 资源标识跨版本构造
public final class Identifiers {
    private static final String[] ID_CLASSES = {
        "net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation"
    };
    private static final Method OF = findStatic(ID_CLASSES, "of", String.class, String.class);
    private static final Method FROM_NAMESPACE = findStatic(ID_CLASSES, "fromNamespaceAndPath", String.class, String.class);
    private static final Constructor<?> CONSTRUCTOR = findConstructor(ID_CLASSES, String.class, String.class);
    private static final Method GET_NAMESPACE = findInstance("getNamespace");
    private static final Method GET_PATH = findInstance("getPath");

    // 禁止实例化
    private Identifiers() {}

    // 构造资源标识
    public static Object of(String namespace, String path) {
        try {
            if (OF != null) return OF.invoke(null, namespace, path);
            if (FROM_NAMESPACE != null) return FROM_NAMESPACE.invoke(null, namespace, path);
            if (CONSTRUCTOR != null) return CONSTRUCTOR.newInstance(namespace, path);
        } catch (Throwable ignored) {
        }
        return null;
    }

    // 解析字符串资源标识
    public static Object parse(String key) {
        if (key == null) return null;
        int sep = key.indexOf(':');
        String namespace = sep < 0 ? "minecraft" : key.substring(0, sep);
        String path = sep < 0 ? key : key.substring(sep + 1);
        return of(namespace, path);
    }

    // 取命名空间
    public static String namespace(Object id) {
        return invokeString(GET_NAMESPACE, id);
    }

    // 取路径
    public static String path(Object id) {
        return invokeString(GET_PATH, id);
    }

    // 反射取值并转字符串
    private static String invokeString(Method method, Object target) {
        if (method == null || target == null) return null;
        try {
            Object value = method.invoke(target);
            return value == null ? null : value.toString();
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 查找静态方法
    private static Method findStatic(String[] classNames, String name, Class<?>... params) {
        for (String className : classNames) {
            Method method = Reflect.publicMethod(Reflect.classOrNull(className), name, params);
            if (method != null) return method;
        }
        return null;
    }

    // 查找实例方法
    private static Method findInstance(String name) {
        for (String className : new String[]{"net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation"}) {
            Method method = Reflect.publicMethod(Reflect.classOrNull(className), name);
            if (method != null) return method;
        }
        return null;
    }

    // 查找构造器
    private static Constructor<?> findConstructor(String[] classNames, Class<?>... params) {
        for (String className : classNames) {
            Class<?> type = Reflect.classOrNull(className);
            if (type == null) continue;
            try {
                return type.getConstructor(params);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
