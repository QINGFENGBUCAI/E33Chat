package com.niuqu.chatbubble;

import com.niuqu.chatbubble.platform.FabricChatNetwork;
import com.niuqu.chatbubble.platform.FabricMediaNetwork;
import com.niuqu.chatbubble.service.CommonAdapters;
import net.fabricmc.api.ModInitializer;

// Fabric 公共入口（1.20.6 - 1.21.10）
public final class E33ChatFabric implements ModInitializer {
    // 双端初始化
    @Override
    public void onInitialize() {
        CommonAdapters.installCommon();
        FabricMediaNetwork.registerTypes();
        FabricChatNetwork.registerTypes();
        // C 层行为测试驱动
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(
            srv -> com.niuqu.chatbubble.service.DevTestBridge.onServerStarted(srv));
    }
}
