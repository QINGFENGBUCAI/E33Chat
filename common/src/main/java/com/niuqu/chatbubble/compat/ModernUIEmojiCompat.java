package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.E33Log;
import net.minecraft.client.gui.components.EditBox;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// 表情短码兼容适配
public final class ModernUIEmojiCompat {
    private static final Pattern SHORTCODE_PATTERN = Pattern.compile(":[A-Za-z0-9_+\\-]+:");

    private static boolean resolved;
    private static boolean available;
    private static boolean enabledFlag = true;
    private static Object manager;
    private static Method lookupMethod;

    private ModernUIEmojiCompat() {}

    // 解析表情接口
    private static void resolve() {
        if (resolved) return;
        resolved = true;
        try {
            Class<?> clientClass = Class.forName("icyllis.modernui.mc.ModernUIClient");
            try {
                Field enabledField = clientClass.getField("sEmojiShortcodes");
                enabledFlag = enabledField.getBoolean(null);
            } catch (NoSuchFieldException e) {
                enabledFlag = true;
            }
            Class<?> managerClass = Class.forName("icyllis.modernui.mc.FontResourceManager");
            manager = managerClass.getMethod("getInstance").invoke(null);
            lookupMethod = managerClass.getMethod("lookupEmojiShortcode", String.class);
            available = true;
        } catch (Throwable t) {
            E33Log.debug("[e33chat] ModernUI emoji shortcodes not available: {}", t.toString());
        }
    }

    // 判断功能是否启用
    public static boolean isEnabled() {
        resolve();
        return available && enabledFlag;
    }

    // 查询表情短码
    public static String lookup(String shortcode) {
        resolve();
        if (!available || shortcode == null) return null;
        try {
            return (String) lookupMethod.invoke(manager, shortcode);
        } catch (Throwable t) {
            E33Log.debug("[e33chat] ModernUI emoji lookup failed: {}", t.toString());
            return null;
        }
    }

    // 替换输入框短码
    public static boolean replaceIn(EditBox field) {
        if (!isEnabled() || field == null) return false;
        String text = field.getValue();
        if (text.indexOf(':') < 0 || text.startsWith("/")) return false;
        boolean any = false;
        while (true) {
            Matcher matcher = SHORTCODE_PATTERN.matcher(field.getValue());
            boolean replaced = false;
            while (matcher.find()) {
                String replacement = lookup(matcher.group());
                if (replacement != null) {
                    select(field, matcher.start(), matcher.end());
                    insert(field, replacement);
                    any = true;
                    replaced = true;
                    break;
                }
            }
            if (!replaced) break;
        }
        return any;
    }

    // 选中输入区间
    private static void select(EditBox field, int start, int end) {
        try {
            field.setCursorPosition(start);
            field.setHighlightPos(end);
        } catch (Throwable ignored) {
        }
    }

    // 写入替换文本
    private static void insert(EditBox field, String replacement) {
        try {
            Method m = Reflect.publicMethod(EditBox.class, "insertText", String.class);
            if (m != null) m.invoke(field, replacement);
            else field.setValue(field.getValue() + replacement);
        } catch (Throwable ignored) {
            field.setValue(field.getValue() + replacement);
        }
    }
}
