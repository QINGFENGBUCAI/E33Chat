package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.client.E33Screen;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHosts;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class PlayerProfileScreen extends E33Screen {
    private final PlayerProfileScreenCore core;

    public PlayerProfileScreen(Screen parent, String playerName) {
        super(Component.empty());
        this.core = new PlayerProfileScreenCore(ScreenHosts.of(this), parent, playerName);
    }

    @Override
    protected ScreenCore core() {
        return core;
    }
}
