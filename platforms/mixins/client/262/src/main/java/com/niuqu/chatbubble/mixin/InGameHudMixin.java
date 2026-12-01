package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.render.HudVisibility;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 半透明界面隐藏 HUD
@Mixin(Hud.class)
public class InGameHudMixin {
    // 隐藏 HUD
    @Inject(method = "extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;Lnet/minecraft/client/DeltaTracker;)V",
        at = @At("HEAD"), cancellable = true)
    private void e33chat$hideHudForTranslucentScreens(CallbackInfo ci) {
        if (HudVisibility.shouldHideHud()) ci.cancel();
    }
}
