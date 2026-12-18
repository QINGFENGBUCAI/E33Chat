package com.niuqu.chatbubble.compat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

// 输入接口版本适配
public final class InputCompat {
    private static final String[] VERSION = {null};

    // 禁止外部实例化
    private InputCompat() {}

    // 转换为原版按键号
    public static int glfwButton(int button) {
        if (atLeast263()) {
            if (button == 1) return 0;
            if (button == 2) return 2;
            if (button == 3) return 1;
        }
        return button;
    }

    // 转换为原始按键号
    public static int rawButton(int button) {
        if (atLeast263()) {
            if (button == 0) return 1;
            if (button == 1) return 3;
            if (button == 2) return 2;
        }
        return button;
    }

    // 构造点击事件
    public static Object click(double x, double y, int button) {
        Object mouseInput = newInstance("net.minecraft.client.input.MouseInput",
            new Class<?>[]{int.class, int.class}, new Object[]{rawButton(button), 0});
        if (mouseInput != null) {
            Object click = newInstance("net.minecraft.client.gui.Click",
                new Class<?>[]{double.class, double.class, findClass("net.minecraft.client.input.MouseInput")},
                new Object[]{x, y, mouseInput});
            if (click != null) return click;
        }
        Class<?> buttonInfo = findClass("net.minecraft.client.input.MouseButtonInfo");
        if (buttonInfo == null) return null;
        Object info = newInstance("net.minecraft.client.input.MouseButtonInfo",
            new Class<?>[]{int.class, int.class}, new Object[]{rawButton(button), 0});
        if (info == null) return null;
        return newInstance("net.minecraft.client.input.MouseButtonEvent",
            new Class<?>[]{double.class, double.class, buttonInfo}, new Object[]{x, y, info});
    }

    // 构造按键事件
    public static Object key(int keyCode, int scanCode, int modifiers) {
        boolean modern = atLeast263();
        int key = modern ? hidKey(keyCode) : keyCode;
        int shortcut = modern && scanCode == 0 ? keyCode : scanCode;
        Object event = newInstance("net.minecraft.client.input.KeyEvent",
            new Class<?>[]{int.class, int.class, int.class, boolean.class},
            new Object[]{key, shortcut, modifiers, false});
        if (event == null) {
            event = newInstance("net.minecraft.client.input.KeyEvent",
                new Class<?>[]{int.class, int.class, int.class},
                new Object[]{key, shortcut, modifiers});
        }
        if (event != null) return event;
        return newInstance("net.minecraft.client.input.KeyInput",
            new Class<?>[]{int.class, int.class, int.class},
            new Object[]{rawKey(keyCode), scanCode, modifiers});
    }

    // GLFW 键号转 26.3 的 HID 键值
    private static int hidKey(int keyCode) {
        return switch (keyCode) {
            case 256 -> 41;
            case 257, 335 -> 40;
            case 258 -> 43;
            case 259 -> 42;
            case 260 -> 73;
            case 261 -> 76;
            case 262 -> 79;
            case 263 -> 80;
            case 264 -> 81;
            case 265 -> 82;
            case 266 -> 75;
            case 267 -> 78;
            case 268 -> 74;
            case 269 -> 77;
            case 340 -> 225;
            case 341 -> 224;
            case 342 -> 226;
            case 343 -> 227;
            case 344 -> 229;
            case 345 -> 228;
            case 346 -> 230;
            case 347 -> 231;
            default -> keyCode;
        };
    }

    // 转发鼠标点击
    public static boolean mouseClicked(Object widget, double x, double y, int button) {
        if (widget == null) return false;
        Object click = click(x, y, button);
        if (click != null) {
            Object result = invokeMatching(widget, "mouseClicked", click, false);
            if (result instanceof Boolean ok) return ok;
        }
        Object result = invokeMatching(widget, "mouseClicked", x, y, button);
        return result instanceof Boolean ok && ok;
    }

    // 触发控件点击
    public static void onClick(Object widget, double x, double y) {
        if (widget == null) return;
        Object click = click(x, y, 0);
        if (click != null) invokeMatching(widget, "onClick", click, false);
        invokeMatching(widget, "onClick", x, y);
    }

    // 判断按键是否匹配
    public static boolean keyMatches(Object binding, int keyCode, int scanCode) {
        if (binding == null) return false;
        Object key = key(keyCode, scanCode, 0);
        if (key != null) {
            Object result = invokeMatching(binding, "matches", key);
            if (result instanceof Boolean ok) return ok;
        }
        Object result = invokeMatching(binding, "matches", rawKey(keyCode), scanCode);
        return result instanceof Boolean ok && ok;
    }

    // 转换按键为原版号
    public static int glfwKey(Object event) {
        if (event == null) return 0;
        if (Boolean.TRUE.equals(call(event, "isEscape"))) return 256;
        if (Boolean.TRUE.equals(call(event, "isConfirmation"))) return 257;
        Object value = call(event, "key");
        int k = value instanceof Number n ? n.intValue() : 0;
        int up = constant("KEY_UP", 265);
        int down = constant("KEY_DOWN", 264);
        int tab = constant("KEY_TAB", 258);
        int left = constant("KEY_LEFT", 263);
        int right = constant("KEY_RIGHT", 262);
        if (k == up) return 265;
        if (k == down) return 264;
        if (k == tab) return 258;
        if (k == left) return 263;
        if (k == right) return 262;
        if (k == 6) return 67;
        if (k == 25) return 86;
        return k;
    }

    // 取事件扫描码
    public static int eventScan(Object event) {
        Object value = call(event, "scancode");
        if (value == null) value = call(event, "keycode");
        return value instanceof Number n ? n.intValue() : 0;
    }

    // 取事件修饰键
    public static int eventModifiers(Object event) {
        Object value = call(event, "modifiers");
        return value instanceof Number n ? n.intValue() : 0;
    }

    // 取事件字符码点
    public static int eventCodepoint(Object event) {
        Object value = call(event, "codepoint");
        if (value instanceof Number n) return n.intValue();
        Object text = call(event, "codepointAsString");
        if (text instanceof String s && !s.isEmpty()) return s.codePointAt(0);
        return 0;
    }

    // 取事件横坐标
    public static double eventX(Object event) {
        Object value = call(event, "x");
        return value instanceof Number n ? n.doubleValue() : 0;
    }

    // 取事件纵坐标
    public static double eventY(Object event) {
        Object value = call(event, "y");
        return value instanceof Number n ? n.doubleValue() : 0;
    }

    // 取事件按钮
    public static int eventButton(Object event) {
        Object value = call(event, "button");
        return value instanceof Number n ? n.intValue() : 0;
    }

    // 转换原版为按键号
    public static int rawKey(int keyCode) {
        if (keyCode == 256) return constant("KEY_ESCAPE", 256);
        if (keyCode == 257) return 40;
        if (keyCode == 265) return constant("KEY_UP", 265);
        if (keyCode == 264) return constant("KEY_DOWN", 264);
        if (keyCode == 258) return constant("KEY_TAB", 258);
        return keyCode;
    }

    // 判断控制键按下
    public static boolean hasControl(int modifiers) {
        return atLeast263() ? (modifiers & 192) != 0 : (modifiers & 0x2) != 0;
    }

    // 鼠标左键是否按下（HUD 场景）
    public static boolean leftMouseDown() {
        Object mc = staticCall("net.minecraft.client.Minecraft", "getInstance");
        Object handler = field(mc, "mouseHandler");
        Object pressed = call(handler, "isLeftPressed");
        if (pressed instanceof Boolean down) return down;
        Object options = field(mc, "options");
        return Boolean.TRUE.equals(call(field(options, "keyAttack"), "isDown"));
    }

    // 鼠标 GUI 坐标
    public static double[] mousePosition() {
        Object mc = staticCall("net.minecraft.client.Minecraft", "getInstance");
        Object handler = field(mc, "mouseHandler");
        Object window = call(mc, "getWindow");
        Object scaledX = call(handler, "getScaledXPos", window);
        Object scaledY = call(handler, "getScaledYPos", window);
        if (scaledX instanceof Number x && scaledY instanceof Number y) {
            return new double[]{x.doubleValue(), y.doubleValue()};
        }
        double rawX = number(call(handler, "xpos"));
        double rawY = number(call(handler, "ypos"));
        double guiW = number(call(window, "getGuiScaledWidth"));
        double guiH = number(call(window, "getGuiScaledHeight"));
        double winW = number(call(window, "getWidth"));
        double winH = number(call(window, "getHeight"));
        if (winW <= 0 || winH <= 0) return new double[]{rawX, rawY};
        return new double[]{rawX * guiW / winW, rawY * guiH / winH};
    }

    // 数值转换
    private static double number(Object value) {
        return value instanceof Number n ? n.doubleValue() : 0;
    }

    // 判断上档键按下
    public static boolean hasShiftDown() {
        Object mc = staticCall("net.minecraft.client.Minecraft", "getInstance");
        Object options = field(mc, "options");
        Object keyShift = field(options, "keyShift");
        Object down = call(keyShift, "isDown");
        if (down instanceof Boolean value) return value;
        return false;
    }

    // 是否 26.3+
    private static boolean atLeast263() {
        return atLeast("26.3");
    }

    // 版本比较
    private static boolean atLeast(String baseline) {
        String version = versionName();
        if (version.isEmpty()) return false;
        return ordinal(version) >= ordinal(baseline);
    }

    // 版本序号
    private static int ordinal(String version) {
        String[] parts = version.split("\\.");
        int major = parseInt(parts, 0);
        int minor = parseInt(parts, 1);
        int patch = parseInt(parts, 2);
        return major * 10000 + minor * 100 + patch;
    }

    // 解析数字
    private static int parseInt(String[] parts, int index) {
        if (index >= parts.length) return 0;
        try {
            return Integer.parseInt(parts[index].replaceAll("[^0-9].*$", ""));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    // 当前版本名
    private static String versionName() {
        String cached = VERSION[0];
        if (cached != null) return cached;
        Object current = staticCall("net.minecraft.SharedConstants", "getCurrentVersion");
        Object name = call(current, "getName");
        if (name == null) name = call(current, "name");
        String value = name == null ? "" : name.toString();
        VERSION[0] = value;
        return value;
    }

    // 读取输入常量
    private static int constant(String name, int fallback) {
        try {
            Field field = Class.forName("com.mojang.blaze3d.platform.InputConstants").getField(name);
            return field.getInt(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    // 反射调用匹配参数的方法
    private static Object invokeMatching(Object target, String name, Object... args) {
        for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            if (!compatible(m.getParameterTypes(), args)) continue;
            try {
                m.setAccessible(true);
                return m.invoke(target, args);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 参数类型兼容判断
    private static boolean compatible(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Object arg = args[i];
            if (arg == null) {
                if (types[i].isPrimitive()) return false;
            } else if (!boxed(types[i]).isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    // 装箱类型
    private static Class<?> boxed(Class<?> type) {
        return Reflect.boxed(type);
    }

    // 反射调用单参方法
    private static Object call(Object target, String name, Object... args) {
        return invokeMatching(target, name, args);
    }

    // 反射调用静态方法
    private static Object staticCall(String className, String name) {
        try {
            return Class.forName(className).getMethod(name).invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 反射构造实例
    private static Object newInstance(String className, Class<?>[] types, Object[] values) {
        Class<?> target = findClass(className);
        if (target == null) return null;
        try {
            return target.getConstructor(types).newInstance(values);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 反射读取字段
    private static Object field(Object target, String name) {
        if (target == null) return null;
        Class<?> cur = target.getClass();
        while (cur != null) {
            try {
                Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (Throwable ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }

    // 按名称查找类
    private static Class<?> findClass(String name) {
        return Reflect.classOrNull(name);
    }
}
