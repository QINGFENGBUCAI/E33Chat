package com.niuqu.chatbubble.compat;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;

// 界面宿主能力
public interface ScreenHost {
    int width();
    int height();
    Font font();
    Screen screen();
    void addChild(GuiEventListener child);
    void focus(GuiEventListener child);
    void openScreen(Screen screen);
    void renderChildren(Object g, int mouseX, int mouseY, float partialTick);
    void openConfigScreen();
    void openPlayerProfile(String name);
    void openPanelCrop();
}
