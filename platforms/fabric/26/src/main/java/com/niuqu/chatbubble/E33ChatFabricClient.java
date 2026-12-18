package com.niuqu.chatbubble;

import com.niuqu.chatbubble.platform.FabricChatNetwork;
import com.niuqu.chatbubble.platform.FabricMediaNetwork;
import com.niuqu.chatbubble.service.ClientHudHooks;
import com.niuqu.chatbubble.service.CommonAdapters;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.resources.Identifier;
import java.lang.reflect.Proxy;

// Fabric 客户端入口（26.x）
public final class E33ChatFabricClient implements ClientModInitializer {
    // 客户端初始化
    @Override
    public void onInitializeClient() {
        CommonAdapters.installClient();
        FabricMediaNetwork.register();
        FabricChatNetwork.register();
        ClientHudHooks.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientHudHooks.tick());
        registerBubbleOverlay();
    }

    // 注册气泡 HUD（26.4 起回调改为单参数，用代理兼容两种签名）
    private static void registerBubbleOverlay() {
        try {
            Class<?> elementType = Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement");
            Object element = Proxy.newProxyInstance(elementType.getClassLoader(), new Class<?>[]{elementType},
                (proxy, method, args) -> {
                    if (method.getDeclaringClass() == Object.class) {
                        return switch (method.getName()) {
                            case "equals" -> proxy == args[0];
                            case "hashCode" -> System.identityHashCode(proxy);
                            case "toString" -> "e33chat:bubble_overlay";
                            default -> null;
                        };
                    }
                    if ("extractRenderState".equals(method.getName()) && args != null && args.length > 0) {
                        ClientHudHooks.render(args[0]);
                    }
                    return null;
                });
            Class.forName("net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry")
                .getMethod("addLast", Identifier.class, elementType)
                .invoke(null, Identifier.fromNamespaceAndPath("e33chat", "bubble_overlay"), element);
        } catch (Throwable ignored) {
        }
    }
}
