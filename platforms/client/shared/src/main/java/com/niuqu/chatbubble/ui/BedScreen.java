package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.client.E33Screen;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHosts;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class BedScreen extends E33Screen {
    private final BedScreenCore core;

    public BedScreen() {
        super(Component.empty());
        this.core = new BedScreenCore(ScreenHosts.of(this));
    }

    public static void setScreenBeforeSleep(Screen screen) {
        BedScreenCore.setScreenBeforeSleep(screen);
    }

    @Override
    protected ScreenCore core() {
        return core;
    }
}
