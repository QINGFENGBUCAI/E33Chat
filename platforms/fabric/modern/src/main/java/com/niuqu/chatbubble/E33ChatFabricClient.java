package com.niuqu.chatbubble;

import com.niuqu.chatbubble.platform.FabricChatNetwork;
import com.niuqu.chatbubble.platform.FabricMediaNetwork;
import com.niuqu.chatbubble.service.ClientHudHooks;
import com.niuqu.chatbubble.service.CommonAdapters;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;

// Fabric 客户端入口（1.20.6 - 1.21.10）
public final class E33ChatFabricClient implements ClientModInitializer {
    // 客户端初始化
    @Override
    public void onInitializeClient() {
        CommonAdapters.installClient();
        FabricMediaNetwork.register();
        FabricChatNetwork.register();
        ClientHudHooks.init();
        ClientTickEvents.END_CLIENT_TICK.register(client -> ClientHudHooks.tick());
        HudRenderCallback.EVENT.register((g, tickDelta) -> ClientHudHooks.render(g));
    }
}
