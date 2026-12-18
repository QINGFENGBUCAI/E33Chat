package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.ChatBubbleScreen;
import com.niuqu.chatbubble.compat.Reflect;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.ui.BedScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.InBedChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 屏幕切换接管
@Mixin(Minecraft.class)
public class MinecraftClientMixin {
    // 接管聊天与睡眠界面
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void e33chat$onSetScreen(Screen screen, CallbackInfo ci) {
        var cfg = Services.config();
        if (cfg == null || !cfg.enabled()) return;
        if (screen instanceof InBedChatScreen) {
            ci.cancel();
            BedScreen.setScreenBeforeSleep((Screen) ScreenCompat.currentScreen());
            ScreenCompat.setScreen(new BedScreen());
        } else if (screen instanceof ChatScreen chatScreen
                && !ChatBubbleScreen.class.isInstance(chatScreen)) {
            ci.cancel();
            ScreenCompat.setScreen(new ChatBubbleScreen(getChatInitialText(chatScreen)));
        }
    }

    // 读取聊天初始文本
    private static String getChatInitialText(ChatScreen chatScreen) {
        String text = Reflect.stringField(chatScreen, "initial");
        return text != null ? text : "";
    }
}
