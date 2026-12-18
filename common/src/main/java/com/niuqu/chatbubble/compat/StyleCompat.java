package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.net.URI;
import java.util.Optional;
import java.util.function.BiConsumer;

// 文本样式版本适配
public final class StyleCompat {
    private static final Method VISIT_STYLED = findVisitMethod(true);
    private static final Method VISIT_LEGACY = VISIT_STYLED == null ? findVisitMethod(false) : null;

    // 禁止外部实例化
    private StyleCompat() {}

    // 遍历带样式文本（26.4 起 visit 增加默认值参数）
    public static void visit(FormattedText text, Style baseStyle, BiConsumer<Style, String> consumer) {
        if (text == null || consumer == null) return;
        FormattedText.StyledContentConsumer<Object> collector = (style, part) -> {
            consumer.accept(style, part);
            return Optional.empty();
        };
        try {
            if (VISIT_STYLED != null) {
                VISIT_STYLED.invoke(text, collector, Optional.empty(), baseStyle);
            } else if (VISIT_LEGACY != null) {
                VISIT_LEGACY.invoke(text, collector, baseStyle);
            }
        } catch (Throwable ignored) {
        }
    }

    // 查找 visit 方法
    private static Method findVisitMethod(boolean withDefaultValue) {
        try {
            Class<?> consumerType = Class.forName("net.minecraft.network.chat.FormattedText$StyledContentConsumer");
            return withDefaultValue
                ? FormattedText.class.getMethod("visit", consumerType, Object.class, Style.class)
                : FormattedText.class.getMethod("visit", consumerType, Style.class);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 提取点击事件值
    public static String clickValue(ClickEvent click) {
        return Services.clickValue(click);
    }

    // 创建打开链接事件
    public static ClickEvent openUrl(String url) {
        if (url == null) return null;
        Object openUrl = newInstance("net.minecraft.network.chat.ClickEvent$OpenUrl", URI.class, URI.create(url));
        if (openUrl instanceof ClickEvent click) return click;
        Object legacy = newInstance("net.minecraft.network.chat.ClickEvent",
            new Class<?>[]{findClass("net.minecraft.network.chat.ClickEvent$Action"), String.class},
            new Object[]{enumConstant("net.minecraft.network.chat.ClickEvent$Action", "OPEN_URL"), url});
        return legacy instanceof ClickEvent click ? click : null;
    }

    // 创建文本悬停事件
    public static HoverEvent showText(Component text) {
        if (text == null) return null;
        Object event = newInstance("net.minecraft.network.chat.HoverEvent$ShowText", Component.class, text);
        if (event instanceof HoverEvent hover) return hover;
        Object legacy = newInstance("net.minecraft.network.chat.HoverEvent",
            new Class<?>[]{findClass("net.minecraft.network.chat.HoverEvent$Action"), Object.class},
            new Object[]{enumConstant("net.minecraft.network.chat.HoverEvent$Action", "SHOW_TEXT"), text});
        return legacy instanceof HoverEvent hover ? hover : null;
    }

    // 提取悬停文本
    public static Component hoverShowText(HoverEvent hover) {
        return Services.hoverShowText(hover);
    }

    // 提取悬停事件值
    public static Object hoverValue(HoverEvent hover) {
        return Services.hoverValue(hover);
    }

    // 反射构造实例
    private static Object newInstance(String className, Class<?> type, Object value) {
        Class<?> target = findClass(className);
        if (target == null || type == null) return null;
        return newInstance(target, type, value);
    }

    // 反射构造实例
    private static Object newInstance(Class<?> target, Class<?> type, Object value) {
        return newInstance(target, new Class<?>[]{type}, new Object[]{value});
    }

    // 反射构造实例
    private static Object newInstance(String className, Class<?>[] types, Object[] values) {
        Class<?> target = findClass(className);
        return target == null ? null : newInstance(target, types, values);
    }

    // 反射构造实例
    private static Object newInstance(Class<?> target, Class<?>[] types, Object[] values) {
        try {
            Constructor<?> ctor = target.getConstructor(types);
            return ctor.newInstance(values);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 取枚举常量
    private static Object enumConstant(String className, String name) {
        Class<?> target = findClass(className);
        if (target == null || !target.isEnum()) return null;
        for (Object constant : target.getEnumConstants()) {
            if (((Enum<?>) constant).name().equals(name)) return constant;
        }
        return null;
    }

    // 按名称查找类
    private static Class<?> findClass(String name) {
        return Reflect.classOrNull(name);
    }
}
