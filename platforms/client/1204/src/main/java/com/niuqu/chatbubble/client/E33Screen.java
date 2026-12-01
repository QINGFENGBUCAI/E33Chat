package com.niuqu.chatbubble.client;

import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.service.ClientHudHooks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

// 界面壳基类（1.20.2–1.20.6）
public abstract class E33Screen extends Screen {
    protected E33Screen(Component title) {
        super(title);
    }

    // 界面核心
    protected abstract ScreenCore core();

    @Override
    protected void init() {
        core().init();
    }

    @Override
    public void tick() {
        core().tick();
    }

    @Override
    public void removed() {
        core().removed();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        core().render(g, mouseX, mouseY, partialTick);
        ClientHudHooks.renderScreenBanner(g);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return core().keyPressed(keyCode, scanCode, modifiers) || super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        return core().charTyped(codePoint, modifiers) || super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return core().mouseClicked(mouseX, mouseY, button) || super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return core().mouseReleased(mouseX, mouseY, button) || super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return core().mouseDragged(mouseX, mouseY, button, dragX, dragY) || super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        return core().mouseScrolled(mouseX, mouseY, scrollX, scrollY) || super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onFilesDrop(List<Path> paths) {
        core().filesDragged(paths);
    }

    @Override
    public void onClose() {
        core().onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return core().shouldPause();
    }
}
