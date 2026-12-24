package com.niuqu.chatbubble.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

// 反射查找工具（兼容生产环境映射）
public final class Reflect {
    // 禁止实例化
    private Reflect() {}

    // 按名称查找类
    public static Class<?> classOrNull(String name) {
        if (name == null) return null;
        Class<?> type = directClass(name);
        if (type != null) return type;
        // 生产环境按映射名查找
        String mapped = Mappings.intermediaryName(name);
        if (mapped == null || mapped.equals(name)) return null;
        return directClass(mapped);
    }

    // 直接加载类
    private static Class<?> directClass(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 按名称序列查找类
    public static Class<?> classNamed(String... names) {
        for (String name : names) {
            Class<?> type = classOrNull(name);
            if (type != null) return type;
        }
        return null;
    }

    // 查找公开方法
    public static Method publicMethod(Class<?> owner, String name, Class<?>... params) {
        if (owner == null || name == null) return null;
        try {
            return owner.getMethod(name, params);
        } catch (Throwable ignored) {
        }
        // 生产环境按映射名匹配
        for (Method method : owner.getMethods()) {
            if (method.getParameterCount() != params.length) continue;
            if (!matches(method.getParameterTypes(), params)) continue;
            if (!name.equals(Mappings.named(method))) continue;
            return method;
        }
        return null;
    }

    // 参数类型是否一致
    private static boolean matches(Class<?>[] actual, Class<?>[] expected) {
        for (int i = 0; i < actual.length; i++) {
            if (actual[i] != expected[i]) return false;
        }
        return true;
    }

    // 按参数实例查找方法
    public static Method methodByArg(Class<?> owner, String name, Object arg) {
        for (Class<?> cur = owner; cur != null; cur = cur.getSuperclass()) {
            for (Method m : cur.getDeclaredMethods()) {
                if (m.getParameterCount() != 1) continue;
                if (!name.equals(m.getName()) && !name.equals(Mappings.named(m))) continue;
                if (!m.getParameterTypes()[0].isInstance(arg)) continue;
                return m;
            }
        }
        return null;
    }

    // 查找字段
    public static Field field(Class<?> owner, String name) {
        if (owner == null || name == null) return null;
        for (Class<?> cur = owner; cur != null; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                if (!name.equals(f.getName()) && !name.equals(Mappings.named(f))) continue;
                f.setAccessible(true);
                return f;
            }
        }
        return null;
    }

    // 读取字段值
    public static Object readField(Object target, String name) {
        if (target == null) return null;
        Field f = field(target.getClass(), name);
        if (f == null) return null;
        try {
            return f.get(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 读取静态字段值
    public static Object staticField(Class<?> owner, String name) {
        Field f = field(owner, name);
        if (f == null) return null;
        try {
            return f.get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 取成员的原始名称
    public static String name(Method method) {
        return Mappings.named(method);
    }

    // 取字段的原始名称
    public static String name(Field field) {
        return Mappings.named(field);
    }

    // 读取字符串字段
    public static String stringField(Object target, String preferred) {
        if (target == null) return null;
        Object direct = readField(target, preferred);
        if (direct instanceof String s) return s;
        for (Class<?> cur = target.getClass(); cur != null; cur = cur.getSuperclass()) {
            for (Field f : cur.getDeclaredFields()) {
                if (f.getType() != String.class) continue;
                try {
                    f.setAccessible(true);
                    Object value = f.get(target);
                    if (value instanceof String s && !s.isEmpty()) return s;
                } catch (Throwable ignored) {
                }
            }
        }
        return null;
    }

    // 装箱类型
    public static Class<?> boxed(Class<?> type) {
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
