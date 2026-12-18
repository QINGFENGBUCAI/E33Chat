package com.niuqu.chatbubble.service;

import net.minecraft.commands.CommandSourceStack;
import java.lang.reflect.Method;
import java.util.function.Predicate;

// 跨版本权限判定
public final class Permissions {
    private static Predicate<CommandSourceStack> opPredicate;

    // 禁止实例化
    private Permissions() {}

    // 管理员判定谓词（26.4 起命令节点要求 PermissionProviderCheck）
    @SuppressWarnings("unchecked")
    public static Predicate<CommandSourceStack> opPredicate() {
        if (opPredicate == null) {
            Object check = buildProviderCheck(2);
            opPredicate = check instanceof Predicate<?> p
                ? (Predicate<CommandSourceStack>) p : Permissions::isOp;
        }
        return opPredicate;
    }

    // 构造 26.4 权限检查器
    private static Object buildProviderCheck(int level) {
        try {
            Class<?> levelType = Class.forName("net.minecraft.server.permissions.PermissionLevel");
            Object permissionLevel = levelType.getMethod("byId", int.class).invoke(null, level);
            Class<?> permissionType = Class.forName("net.minecraft.server.permissions.Permission");
            Object permission = Class.forName("net.minecraft.server.permissions.Permission$HasCommandLevel")
                .getConstructor(levelType).newInstance(permissionLevel);
            Object require = Class.forName("net.minecraft.server.permissions.PermissionCheck$Require")
                .getConstructor(permissionType).newInstance(permission);
            Class<?> checkType = Class.forName("net.minecraft.server.permissions.PermissionCheck");
            return Class.forName("net.minecraft.server.permissions.PermissionProviderCheck")
                .getConstructor(checkType).newInstance(require);
        } catch (Throwable ignored) {
            return null;
        }
    }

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
