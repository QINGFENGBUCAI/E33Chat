package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.compat.Reflect;
import net.minecraft.network.chat.Component;

import java.lang.reflect.Method;

// 跨版本玩家消息发送
public final class PlayerMessages {
    // 禁止实例化
    private PlayerMessages() {}

    // 发送聊天栏消息
    public static void send(Object player, Component message) {
        if (player == null || message == null) return;
        for (String name : new String[]{"displayClientMessage", "sendSystemMessage"}) {
            for (Method m : player.getClass().getMethods()) {
                if (!name.equals(Reflect.name(m))) continue;
                Class<?>[] types = m.getParameterTypes();
                if (types.length == 2 && types[0].isInstance(message) && types[1] == boolean.class) {
                    try {
                        m.invoke(player, message, false);
                        return;
                    } catch (Throwable ignored) {
                    }
                }
                if (types.length == 1 && types[0].isInstance(message)) {
                    try {
                        m.invoke(player, message);
                        return;
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }
}
