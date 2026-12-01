package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.ui.ChatUiShared;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.renderer.Rect2i;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 候选窗跟随气泡布局
@Mixin(value = CommandSuggestions.class, priority = 500)
public class ChatInputSuggestorMixin {
    // 渲染时重定位候选窗
    @Inject(method = "extractSuggestions", at = @At("HEAD"))
    private void e33chat$onRenderMessages(GuiGraphicsExtractor g, int x, int y, CallbackInfoReturnable<Boolean> cir) {
        e33chat$reposition();
    }

    // 显示后重定位
    @Inject(method = "showSuggestions", at = @At("TAIL"))
    private void e33chat$afterShow(CallbackInfo ci) {
        e33chat$reposition();
    }

    // 重定位候选窗口
    private void e33chat$reposition() {
        Object screen = ScreenCompat.currentScreen();
        if (screen == null || !"ChatBubbleScreen".equals(screen.getClass().getSimpleName())) return;
        CommandSuggestions.SuggestionsList window = ((ChatInputSuggestorAccessor) this).getWindow();
        if (window == null) return;
        Rect2i area = ((SuggestionWindowAccessor) window).getArea();
        if (area == null) return;
        int newY = ChatUiShared.inputY() - area.getHeight() - 4;
        if (area.getY() != newY) area.setY(newY);
        if (area.getX() < ChatUiShared.inputX()) area.setX(ChatUiShared.inputX());
    }
}
