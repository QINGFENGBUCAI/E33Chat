package com.niuqu.chatbubble.service;

import java.lang.reflect.Method;

// 跨版本权限判定
public final class Permissions {
    // 禁止实例化
    private Permissions() {}

    // 判定管理员（2 级）
    public static boolean isOp(Object target) {
        if (target == null) return false;
        if (invokeInt(target, "hasPermissions", 2)) return true;
        if (invokeInt(target, "hasPermission", 2)) return true;
        try {
            Object level = target.getClass().getMethod("getPermissionLevel").invoke(target);
            if (level instanceof Integer i && i >= 2) return true;
        } catch (Throwable ignored) {
        }
        try {
            Object v = target.getClass().getMethod("canUseGameMasterBlocks").invoke(target);
            if (v instanceof Boolean b && b) return true;
        } catch (Throwable ignored) {
        }
        try {
            Object source = target.getClass().getMethod("createCommandSourceStack").invoke(target);
            return isOp(source);
        } catch (Throwable ignored) {
        }
        return false;
    }

    // 反射调用整型判定
    private static boolean invokeInt(Object target, String name, int arg) {
        try {
            Method m = target.getClass().getMethod(name, int.class);
            Object v = m.invoke(target, arg);
            return v instanceof Boolean b && b;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
