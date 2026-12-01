package com.niuqu.chatbubble.mixin;

import net.minecraft.client.gui.components.CommandSuggestions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

// 候选窗口读取访问器
@Mixin(CommandSuggestions.class)
public interface ChatInputSuggestorAccessor {
    // 获取候选窗口
    @Accessor("suggestions")
    CommandSuggestions.SuggestionsList getWindow();
}
