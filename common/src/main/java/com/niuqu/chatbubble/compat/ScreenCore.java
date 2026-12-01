package com.niuqu.chatbubble.compat;

import java.nio.file.Path;
import java.util.List;

// 界面核心接口
public interface ScreenCore {
    default void init() {}
    default void tick() {}
    default void removed() {}
    default void render(Object g, int mouseX, int mouseY, float partialTick) {}
    default void renderBackground(Object g, int mouseX, int mouseY, float partialTick) {}
    default boolean keyPressed(int keyCode, int scanCode, int modifiers) { return false; }
    default boolean charTyped(char codePoint, int modifiers) { return false; }
    default boolean mouseClicked(double mouseX, double mouseY, int button) { return false; }
    default boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) { return false; }
    default boolean mouseReleased(double mouseX, double mouseY, int button) { return false; }
    default boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) { return false; }
    default void filesDragged(List<Path> paths) {}
    default boolean shouldPause() { return false; }
    default void resize(int width, int height) {}
    default void onClose() {}
}
