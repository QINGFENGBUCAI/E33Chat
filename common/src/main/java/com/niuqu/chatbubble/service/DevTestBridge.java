package com.niuqu.chatbubble.service;

// 行为测试反射桥
// 入参统一用 Object：服务端环境禁止解析客户端类型
public final class DevTestBridge {
    private static final String CLIENT_RUNNER = "com.niuqu.chatbubble.devtest.ClientTestRunner";
    private static final String SERVER_RUNNER = "com.niuqu.chatbubble.devtest.ServerTestRunner";

    private static volatile boolean clientChecked;
    private static volatile boolean clientEnabled;
    private static volatile boolean serverChecked;
    private static volatile boolean serverEnabled;

    // 禁止实例化
    private DevTestBridge() {}

    // 总开关
    public static boolean enabled() {
        return Boolean.getBoolean("e33.runTests");
    }

    // 客户端每帧回调
    public static void onClientTick(Object mc) {
        if (!clientChecked) {
            clientChecked = true;
            clientEnabled = enabled() && classExists(CLIENT_RUNNER);
        }
        if (!clientEnabled) return;
        try {
            Class.forName(CLIENT_RUNNER)
                .getMethod("onClientTick", Object.class)
                .invoke(null, mc);
        } catch (Throwable t) {
            System.err.println("[e33bridge] client driver failed: " + t);
            t.printStackTrace();
        }
    }

    // 服务端启动回调
    public static void onServerStarted(Object server) {
        if (!serverChecked) {
            serverChecked = true;
            serverEnabled = enabled() && classExists(SERVER_RUNNER);
        }
        if (!serverEnabled) return;
        try {
            Class.forName(SERVER_RUNNER)
                .getMethod("onServerStarted", Object.class)
                .invoke(null, server);
        } catch (Throwable t) {
            System.err.println("[e33bridge] server driver failed: " + t);
            t.printStackTrace();
        }
    }

    // 探测驱动类
    private static boolean classExists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (Throwable t) {
            System.err.println("[e33bridge] missing " + name + ": " + t);
            return false;
        }
    }
}
