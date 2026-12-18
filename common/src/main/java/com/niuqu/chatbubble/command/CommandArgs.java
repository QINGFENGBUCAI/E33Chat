package com.niuqu.chatbubble.command;

import com.mojang.brigadier.arguments.ArgumentType;

import java.lang.reflect.Method;

// 命令参数类型兼容（26.4 起改用可序列化参数）
public final class CommandArgs {
    private static final Method GREEDY_STRING = find("net.minecraft.commands.arguments.StringArgument", "greedyString");
    private static final Method INTEGER = find("net.minecraft.commands.arguments.IntegerArgument", "integer", int.class);

    // 禁止实例化
    private CommandArgs() {}

    // 贪心字符串参数
    @SuppressWarnings("unchecked")
    public static ArgumentType<String> greedyString() {
        if (GREEDY_STRING != null) {
            try {
                return (ArgumentType<String>) GREEDY_STRING.invoke(null);
            } catch (Throwable ignored) {
            }
        }
        return com.mojang.brigadier.arguments.StringArgumentType.greedyString();
    }

    // 最小整型参数
    @SuppressWarnings("unchecked")
    public static ArgumentType<Integer> integer(int min) {
        if (INTEGER != null) {
            try {
                return (ArgumentType<Integer>) INTEGER.invoke(null, min);
            } catch (Throwable ignored) {
            }
        }
        return com.mojang.brigadier.arguments.IntegerArgumentType.integer(min);
    }

    // 查找静态工厂
    private static Method find(String owner, String name, Class<?>... params) {
        try {
            return Class.forName(owner).getMethod(name, params);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
