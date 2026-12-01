package com.niuqu.chatbubble.client;

import com.niuqu.chatbubble.compat.InputCompat;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.service.ClientHudHooks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;
import java.util.List;

// 界面壳基类（26.x）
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
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        core().render(g, mouseX, mouseY, partialTick);
        ClientHudHooks.renderScreenBanner(g);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        return core().keyPressed(InputCompat.glfwKey(event),
            InputCompat.eventScan(event), InputCompat.eventModifiers(event)) || super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        return core().charTyped((char) InputCompat.eventCodepoint(event),
            InputCompat.eventModifiers(event)) || super.charTyped(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        return core().mouseClicked(event.x(), event.y(), InputCompat.glfwButton(event.button()))
            || super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        return core().mouseReleased(event.x(), event.y(), InputCompat.glfwButton(event.button()))
            || super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        return core().mouseDragged(event.x(), event.y(), InputCompat.glfwButton(event.button()), dragX, dragY)
            || super.mouseDragged(event, dragX, dragY);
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
