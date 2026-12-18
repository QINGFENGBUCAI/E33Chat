package com.niuqu.chatbubble.config;

import com.niuqu.chatbubble.client.E33Screen;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHosts;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

// 客户端配置界面
public class ChatBubbleConfigScreen extends E33Screen {
    private final ChatBubbleConfigScreenCore core;

    public ChatBubbleConfigScreen(Screen parent) {
        super(Component.empty());
        this.core = new ChatBubbleConfigScreenCore(ScreenHosts.of(this), parent);
    }

    @Override
    protected ScreenCore core() {
        return core;
    }
}
