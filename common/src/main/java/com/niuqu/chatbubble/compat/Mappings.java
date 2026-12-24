package com.niuqu.chatbubble.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// 运行期映射换算（Fabric 生产为 intermediary）
public final class Mappings {
    // 映射解析器
    private static final Object RESOLVER = findResolver();
    // 类名换算
    private static final Method MAP_CLASS = resolverMethod("mapClassName", 3);
    // 方法名反查
    private static final Method UNMAP_METHOD = resolverMethod("unmapMethodName", 3);
    // 字段名反查
    private static final Method UNMAP_FIELD = resolverMethod("unmapFieldName", 3);
    // 类名反查
    private static final Method UNMAP_CLASS = resolverMethod("unmapClassName", 2);
    // 类名换算缓存
    private static final Map<String, String> CLASS_CACHE = new ConcurrentHashMap<>();
    // 方法名缓存
    private static final Map<Method, String> METHOD_CACHE = new ConcurrentHashMap<>();
    // 字段名缓存
    private static final Map<Field, String> FIELD_CACHE = new ConcurrentHashMap<>();

    // 禁止实例化
    private Mappings() {}

    // 生产环境是否需换算
    public static boolean active() {
        return RESOLVER != null && MAP_CLASS != null;
    }

    // 换算生产环境类名
    public static String intermediaryName(String named) {
        if (!active()) return named;
        String cached = CLASS_CACHE.get(named);
        if (cached != null) return cached.isEmpty() ? null : cached;
        String result = null;
        try {
            result = (String) MAP_CLASS.invoke(RESOLVER, "intermediary", "named", named);
        } catch (Throwable ignored) {
        }
        CLASS_CACHE.put(named, result == null ? "" : result);
        return result;
    }

    // 取成员的原始名称
    public static String named(Method method) {
        if (method == null) return null;
        if (UNMAP_METHOD == null) return method.getName();
        String cached = METHOD_CACHE.get(method);
        if (cached != null) return cached;
        String result = unmap(UNMAP_METHOD, method.getDeclaringClass(), method.getName(), descriptor(method));
        METHOD_CACHE.put(method, result);
        return result;
    }

    // 取字段的原始名称
    public static String named(Field field) {
        if (field == null) return null;
        if (UNMAP_FIELD == null) return field.getName();
        String cached = FIELD_CACHE.get(field);
        if (cached != null) return cached;
        String result = unmap(UNMAP_FIELD, field.getDeclaringClass(), field.getName(), descriptor(field.getType()));
        FIELD_CACHE.put(field, result);
        return result;
    }

    // 取类的原始名称
    public static String namedClassName(Class<?> type) {
        if (type == null) return null;
        if (UNMAP_CLASS == null) return type.getSimpleName();
        try {
            String result = (String) UNMAP_CLASS.invoke(RESOLVER, "named", type.getName());
            if (result == null) return type.getSimpleName();
            int dot = result.lastIndexOf('.');
            return dot < 0 ? result : result.substring(dot + 1);
        } catch (Throwable ignored) {
            return type.getSimpleName();
        }
    }

    // 反查成员名称
    private static String unmap(Method resolver, Class<?> owner, String name, String desc) {
        if (owner == null) return name;
        try {
            String result = (String) resolver.invoke(RESOLVER, owner.getName().replace('.', '/'), name, desc);
            return result == null ? name : result;
        } catch (Throwable ignored) {
            return name;
        }
    }

    // 生成方法描述符
    private static String descriptor(Method method) {
        StringBuilder sb = new StringBuilder("(");
        for (Class<?> type : method.getParameterTypes()) {
            sb.append(descriptor(type));
        }
        return sb.append(')').append(descriptor(method.getReturnType())).toString();
    }

    // 生成类型描述符
    private static String descriptor(Class<?> type) {
        if (type.isArray()) return type.getName().replace('.', '/');
        if (!type.isPrimitive()) return "L" + type.getName().replace('.', '/') + ";";
        if (type == void.class) return "V";
        if (type == int.class) return "I";
        if (type == long.class) return "J";
        if (type == float.class) return "F";
        if (type == double.class) return "D";
        if (type == boolean.class) return "Z";
        if (type == byte.class) return "B";
        if (type == char.class) return "C";
        return "S";
    }

    // 查找映射解析器
    private static Object findResolver() {
        Class<?> loader = Reflect.classOrNull("net.fabricmc.loader.api.FabricLoader");
        if (loader == null) return null;
        try {
            Object instance = loader.getMethod("getInstance").invoke(null);
            return instance.getClass().getMethod("getMappingResolver").invoke(instance);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 查找解析器方法
    private static Method resolverMethod(String name, int params) {
        if (RESOLVER == null) return null;
        for (Method method : RESOLVER.getClass().getMethods()) {
            if (!name.equals(method.getName()) || method.getParameterCount() != params) continue;
            if (method.getParameterTypes()[0] != String.class) continue;
            method.setAccessible(true);
            return method;
        }
        return null;
    }
}
