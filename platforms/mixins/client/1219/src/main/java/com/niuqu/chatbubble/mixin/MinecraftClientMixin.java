package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.ChatBubbleScreen;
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

import java.lang.reflect.Field;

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
        try {
            Field f = ChatScreen.class.getDeclaredField("initial");
            f.setAccessible(true);
            String val = (String) f.get(chatScreen);
            return val != null ? val : "";
        } catch (Exception ignored) {}
        for (Field f : ChatScreen.class.getDeclaredFields()) {
            if (f.getType() == String.class) {
                f.setAccessible(true);
                try {
                    String val = (String) f.get(chatScreen);
                    if (val != null && !val.isEmpty()) return val;
                } catch (Exception ignored) {}
            }
        }
        return "";
    }
}
