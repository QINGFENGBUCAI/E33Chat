package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.client.E33Screen;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHosts;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class PanelCropScreen extends E33Screen {
    private final PanelCropScreenCore core;

    public PanelCropScreen(Screen parent) {
        super(Component.empty());
        this.core = new PanelCropScreenCore(ScreenHosts.of(this), parent);
    }

    @Override
    protected ScreenCore core() {
        return core;
    }
}
