package com.niuqu.chatbubble.config;

import com.niuqu.chatbubble.client.E33Screen;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHosts;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

// 服务端配置界面
public class ServerConfigScreen extends E33Screen {
    private final ServerConfigScreenCore core;

    public ServerConfigScreen(Screen parent, boolean useTpa, boolean history, boolean debug,
                              boolean mediaEnabled, boolean mediaAutoClean, boolean easyBotCompat,
                              boolean groupsEnabled, List<String> chat, List<String> whisper) {
        super(Component.translatable("e33chat.server.title"));
        this.core = new ServerConfigScreenCore(ScreenHosts.of(this), parent, useTpa, history, debug,
            mediaEnabled, mediaAutoClean, easyBotCompat, groupsEnabled, chat, whisper);
    }

    @Override
    protected ScreenCore core() {
        return core;
    }
}
