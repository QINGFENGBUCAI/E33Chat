package com.niuqu.chatbubble;

import com.niuqu.chatbubble.platform.FabricChatNetwork;
import com.niuqu.chatbubble.platform.FabricMediaNetwork;
import com.niuqu.chatbubble.service.ClientHudHooks;
import com.niuqu.chatbubble.service.CommonAdapters;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.resources.Identifier;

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
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("e33chat", "bubble_overlay"),
            (g, tickDelta) -> ClientHudHooks.render(g));
    }
}
