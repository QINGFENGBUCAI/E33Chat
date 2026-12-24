package com.niuqu.chatbubble.service;

import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.compat.Reflect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

import java.lang.reflect.Method;

// 客户端动作门面
public final class ClientActions {
    private ClientActions() {}

    // 发送命令
    public static void sendCommand(String command) {
        if (command == null || command.isEmpty()) return;
        String cmd = command.startsWith("/") ? command.substring(1) : command;
        Object connection = connection();
        if (!invoke(connection, new String[]{"sendChatCommand", "sendCommand"}, cmd)) {
            E33Log.info("[e33chat] sendCommand unavailable: {}", cmd);
        }
    }

    // 发送聊天
    public static void sendChat(String text) {
        if (text == null || text.isEmpty()) return;
        Object connection = connection();
        if (!invoke(connection, new String[]{"sendChatMessage", "sendChat"}, text)) {
            E33Log.info("[e33chat] sendChat unavailable: {}", text);
        }
    }

    // 发送群组动作
    public static void sendGroupAction(String action, String group) {
        if (Services.chatNetwork() != ChatNetwork.NONE) {
            Services.chatNetwork().sendGroupAction(groupActionId(action), group);
            return;
        }
        Object payload = callStatic("com.niuqu.chatbubble.network.GroupActionPayload", "send",
            new Class<?>[]{String.class, String.class}, action, group);
        if (payload == null) {
            callStatic("com.niuqu.chatbubble.platform.GroupActionPayload", "send",
                new Class<?>[]{String.class, String.class}, action, group);
        }
    }

    // 群组动作名转编号
    private static int groupActionId(String action) {
        if (action == null) return ChatNetwork.GROUP_CREATE;
        switch (action) {
            case "join": return ChatNetwork.GROUP_JOIN;
            case "leave": return ChatNetwork.GROUP_LEAVE;
            case "delete": return ChatNetwork.GROUP_DELETE;
            case "createprivate": return ChatNetwork.GROUP_CREATE_PRIVATE;
            case "members": return ChatNetwork.GROUP_MEMBERS;
            default: return ChatNetwork.GROUP_CREATE;
        }
    }

    // 发送服务端配置
    public static void saveServerConfig(boolean useTpa, boolean history, boolean debug, boolean media,
                                        boolean autoClean, boolean easyBot, boolean groups,
                                        java.util.List<String> chat, java.util.List<String> whisper) {
        if (Services.chatNetwork() != ChatNetwork.NONE) {
            Services.chatNetwork().saveServerConfig(useTpa, history, debug, media,
                autoClean, easyBot, groups, chat, whisper);
            return;
        }
        try {
            Class<?> type = Class.forName("com.niuqu.chatbubble.network.ServerConfigSavePayload");
            Object payload = type.getConstructor(
                    boolean.class, boolean.class, boolean.class, boolean.class, boolean.class,
                    boolean.class, boolean.class, java.util.List.class, java.util.List.class)
                .newInstance(useTpa, history, debug, media, autoClean, easyBot, groups,
                    new java.util.ArrayList<>(chat), new java.util.ArrayList<>(whisper));
            Class<?> networking = Class.forName("net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking");
            for (Method m : networking.getMethods()) {
                if (!"send".equals(m.getName()) || m.getParameterCount() != 1) continue;
                if (m.getParameterTypes()[0].isInstance(payload)) {
                    m.invoke(null, payload);
                    return;
                }
            }
            callStatic("com.niuqu.chatbubble.network.ServerConfigSavePayload", "send",
                new Class<?>[]{boolean.class, boolean.class, boolean.class, boolean.class,
                    boolean.class, boolean.class, boolean.class, java.util.List.class, java.util.List.class},
                useTpa, history, debug, media, autoClean, easyBot, groups, chat, whisper);
        } catch (Throwable ignored) {
        }
    }

    // 发送引用消息
    public static void sendQuote(String sender, String content, String text) {
        if (Services.chatNetwork() != ChatNetwork.NONE) {
            Services.chatNetwork().sendQuote(sender, content, text);
            return;
        }
        try {
            Class<?> type = Class.forName("com.niuqu.chatbubble.network.QuoteSyncPayload");
            Object payload = type.getConstructor(String.class, String.class, String.class)
                .newInstance(sender, content, text);
            Class<?> networking = Class.forName("net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking");
            for (Method m : networking.getMethods()) {
                if (!"send".equals(m.getName()) || m.getParameterCount() != 1) continue;
                if (m.getParameterTypes()[0].isInstance(payload)) {
                    m.invoke(null, payload);
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    // 打开文件
    public static void openFile(java.io.File file) {
        if (file == null) return;
        Class<?> blaze = Reflect.classOrNull("com.mojang.blaze3d.Blaze3D");
        Method openPath = Reflect.publicMethod(blaze, "openPath", java.nio.file.Path.class);
        if (openPath != null) {
            try {
                openPath.invoke(null, file.toPath());
                return;
            } catch (Throwable ignored) {
            }
        }
        Method openUri = Reflect.publicMethod(blaze, "openUri", java.net.URI.class);
        if (openUri != null) {
            try {
                openUri.invoke(null, file.toURI());
                return;
            } catch (Throwable ignored) {
            }
        }
        for (String name : new String[]{"net.minecraft.util.Util", "net.minecraft.Util"}) {
            Class<?> util = Reflect.classOrNull(name);
            Method getPlatform = Reflect.publicMethod(util, "getPlatform");
            if (getPlatform == null) continue;
            try {
                Object platform = getPlatform.invoke(null);
                for (Method m : platform.getClass().getMethods()) {
                    if (!"openFile".equals(Reflect.name(m)) || m.getParameterCount() != 1) continue;
                    m.invoke(platform, file);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
        try {
            java.awt.Desktop.getDesktop().open(file);
        } catch (Throwable ignored) {
            E33Log.info("[e33chat] openFile unavailable: {}", file);
        }
    }

    // 打开网址
    public static void openUrl(String url) {
        Method openUri = Reflect.publicMethod(Reflect.classOrNull("com.mojang.blaze3d.Blaze3D"), "openUri", java.net.URI.class);
        if (openUri != null) {
            try {
                openUri.invoke(null, java.net.URI.create(url));
                return;
            } catch (Throwable ignored) {
            }
        }
        try {
            java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
        } catch (Throwable ignored) {
        }
    }

    // 取玩家连接
    private static Object connection() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player == null ? null : player.connection;
    }

    // 反射调用连接方法
    private static boolean invoke(Object target, String[] names, String arg) {
        if (target == null) return false;
        for (String name : names) {
            Method method = Reflect.publicMethod(target.getClass(), name, String.class);
            if (method == null) continue;
            try {
                method.invoke(target, arg);
                return true;
            } catch (Throwable ignored) {
            }
        }
        return false;
    }

    // 反射调用静态方法
    private static Object callStatic(String className, String method, Class<?>[] types, Object... args) {
        Method target = Reflect.publicMethod(Reflect.classOrNull(className), method, types);
        if (target == null) return null;
        try {
            return target.invoke(null, args);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
