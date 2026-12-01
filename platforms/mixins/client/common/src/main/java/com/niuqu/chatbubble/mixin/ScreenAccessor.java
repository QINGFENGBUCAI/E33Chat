package com.niuqu.chatbubble.mixin;

import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// 屏幕控件操作访问器
@Mixin(Screen.class)
public interface ScreenAccessor {
    // 添加可绘制控件
    @Invoker("addRenderableWidget")
    <T extends GuiEventListener & Renderable & NarratableEntry> T e33chat$addDrawableChild(T widget);

    // 清空全部控件
    @Invoker("clearWidgets")
    void e33chat$clearChildren();
}
