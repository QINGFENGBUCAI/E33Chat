package com.niuqu.chatbubble.mixin;

import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 候选窗口区域访问器
@Mixin(CommandSuggestions.SuggestionsList.class)
public interface SuggestionWindowAccessor {
    // 获取候选区域
    @Accessor("rect")
    Rect2i getArea();
}
