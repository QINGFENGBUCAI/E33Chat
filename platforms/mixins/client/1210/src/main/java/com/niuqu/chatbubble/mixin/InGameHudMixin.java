package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.render.HudVisibility;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Gui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 半透明界面隐藏 HUD
@Mixin(Gui.class)
public class InGameHudMixin {
    // 隐藏 HUD
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void e33chat$hideHudForTranslucentScreens(GuiGraphics graphics, DeltaTracker deltaTracker, CallbackInfo ci) {
        if (HudVisibility.shouldHideHud()) ci.cancel();
    }
}
