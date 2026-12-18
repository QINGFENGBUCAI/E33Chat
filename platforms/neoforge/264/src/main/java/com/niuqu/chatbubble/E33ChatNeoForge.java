package com.niuqu.chatbubble;

import com.niuqu.chatbubble.platform.NeoForgeChatNetwork;
import com.niuqu.chatbubble.platform.NeoForgeMediaNetwork;
import com.niuqu.chatbubble.service.ClientHudHooks;
import com.niuqu.chatbubble.service.CommonAdapters;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

// NeoForge 入口（26.4）
@Mod("e33chat")
public final class E33ChatNeoForge {
    // 注册事件监听
    public E33ChatNeoForge(IEventBus modBus, Dist dist) {
        CommonAdapters.installCommon();
        modBus.addListener(NeoForgeMediaNetwork::register);
        modBus.addListener(NeoForgeChatNetwork::register);
        if (dist == Dist.CLIENT) {
            CommonAdapters.installClient();
            modBus.addListener(NeoForgeMediaNetwork::registerClient);
            modBus.addListener(NeoForgeChatNetwork::registerClient);
            ClientHudHooks.init();
            // 26.4 用 HUD 层注册替代 RenderGuiEvent
            modBus.addListener((RegisterHudLayersEvent e) ->
                e.registerAboveAll(Identifier.fromNamespaceAndPath("e33chat", "bubble_overlay"),
                    ClientHudHooks::render));
            NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> ClientHudHooks.tick());
            NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) ->
                ClientHudHooks.renderScreenBanner(e.getGuiGraphics()));
        }
        // C 层行为测试驱动
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) ->
            com.niuqu.chatbubble.service.DevTestBridge.onServerStarted(e.getServer()));
    }
}
