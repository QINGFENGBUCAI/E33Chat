package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.service.Identifiers;

import java.lang.reflect.Constructor;

// 自定义负载标识构造
public final class PayloadId {
    private static final Constructor<?> TYPE_CONSTRUCTOR = findTypeConstructor();

    // 禁止实例化
    private PayloadId() {}

    // 生成负载标识
    @SuppressWarnings("unchecked")
    public static <T> T of(String path) {
        try {
            return (T) TYPE_CONSTRUCTOR.newInstance(Identifiers.of("e33chat", path));
        } catch (Throwable t) {
            throw new IllegalStateException("Payload type unavailable: " + path, t);
        }
    }

    // 查找标识构造器
    private static Constructor<?> findTypeConstructor() {
        Class<?> type = Reflect.classOrNull("net.minecraft.network.protocol.common.custom.CustomPacketPayload$Type");
        if (type == null) throw new IllegalStateException("CustomPacketPayload.Type not found");
        for (Constructor<?> c : type.getDeclaredConstructors()) {
            if (c.getParameterCount() != 1) continue;
            c.setAccessible(true);
            return c;
        }
        throw new IllegalStateException("CustomPacketPayload.Type constructor not found");
    }
}
