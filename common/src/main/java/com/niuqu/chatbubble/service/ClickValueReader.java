package com.niuqu.chatbubble.service;
import net.minecraft.network.chat.ClickEvent;
import java.lang.reflect.Method;

// 点击事件取值（ClickEvent 在 1.21.5+ 变为记录结构，由适配层或反射兜底）
public interface ClickValueReader {
    // 反射兜底实现：依次尝试新旧访问器
    ClickValueReader REFLECTIVE = click -> {
        if (click == null) return null;
        for (String name : new String[]{"getValue", "command", "value", "uri", "path", "file"}) {
            try {
                Method m = click.getClass().getMethod(name);
                Object value = m.invoke(click);
                if (value == null) continue;
                if (value instanceof java.io.File file) return file.getPath();
                return value.toString();
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    };

    // 取点击事件的字符串值
    String clickValue(ClickEvent click);

    // 取点击行为名
    static String actionName(ClickEvent click) {
        if (click == null) return "";
        try {
            Object action = click.getClass().getMethod("action").invoke(click);
            if (action instanceof Enum<?> e) return e.name();
            if (action != null) return action.toString();
        } catch (ReflectiveOperationException ignored) {
        }
        try {
            Object action = click.getClass().getMethod("getAction").invoke(click);
            if (action instanceof Enum<?> e) return e.name();
            if (action != null) return action.toString();
        } catch (ReflectiveOperationException ignored) {
        }
        return click.getClass().getSimpleName().toUpperCase();
    }

    // 是否为建议命令点击事件
    static boolean isSuggestCommand(ClickEvent click) {
        return "SUGGEST_COMMAND".equals(actionName(click));
    }
}
