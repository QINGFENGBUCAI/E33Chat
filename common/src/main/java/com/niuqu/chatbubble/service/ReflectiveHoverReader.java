package com.niuqu.chatbubble.service;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;

// 反射式悬停读取，兼容新旧访问器
final class ReflectiveHoverReader implements HoverReader {
    @Override
    public Component showText(HoverEvent hover) {
        Object value = value(hover);
        return value instanceof Component component ? component : null;
    }

    @Override
    public Object value(HoverEvent hover) {
        if (hover == null) return null;
        for (String name : new String[]{"getValue", "value", "text", "component"}) {
            try {
                return hover.getClass().getMethod(name).invoke(hover);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    @Override
    public String actionName(HoverEvent hover) {
        if (hover == null) return null;
        try {
            Object action = hover.getClass().getMethod("getAction").invoke(hover);
            return action != null ? action.toString() : null;
        } catch (ReflectiveOperationException ignored) {
        }
        return hover.getClass().getSimpleName();
    }
}
