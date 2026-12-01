package com.niuqu.chatbubble.service;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Method;
import java.util.UUID;

// 反射式玩家档案解析，兼容 authlib 新旧访问器
final class ReflectiveProfileResolver implements ProfileResolver {
    @Override
    public String name(GameProfile profile) {
        if (profile == null) return null;
        Object value = invoke(profile, "name", "getName");
        return value instanceof String s ? s : null;
    }

    @Override
    public UUID id(GameProfile profile) {
        if (profile == null) return null;
        Object value = invoke(profile, "id", "getId");
        return value instanceof UUID u ? u : null;
    }

    // 依次尝试候选访问器
    private static Object invoke(Object target, String... names) {
        for (String name : names) {
            try {
                Method m = target.getClass().getMethod(name);
                return m.invoke(target);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }
}
