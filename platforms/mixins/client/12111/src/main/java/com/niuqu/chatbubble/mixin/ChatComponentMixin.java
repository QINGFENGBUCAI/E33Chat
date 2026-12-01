package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.chat.capture.ChatCaptureRouter;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 接管聊天渲染与捕获
@Mixin(value = ChatComponent.class, priority = 500)
public class ChatComponentMixin {
    private boolean e33chat$shifted;

    // 气泡界面拦截渲染
    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void e33chat$onRender(GuiGraphics g, Font font, int tickDelta, int mouseX, int mouseY,
                                  boolean focused, boolean unread, CallbackInfo ci) {
        e33chat$shifted = false;
        var cfg = Services.config();
        if (cfg == null || !cfg.enabled()) return;
        if (isBubbleScreen()) {
            ci.cancel();
            return;
        }
        g.pose().pushMatrix();
        g.pose().translate(0, -8);
        e33chat$shifted = true;
    }

    // 恢复渲染位移
    @Inject(method = "render", at = @At("RETURN"))
    private void e33chat$onRenderReturn(GuiGraphics g, Font font, int tickDelta, int mouseX, int mouseY,
                                        boolean focused, boolean unread, CallbackInfo ci) {
        if (e33chat$shifted) {
            g.pose().popMatrix();
        }
    }

    // 捕获新增消息
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;)V",
        at = @At("HEAD"), cancellable = true)
    private void e33chat$onAddMessage(Component message, CallbackInfo ci) {
        ChatCaptureRouter.capture(message, new ChatCaptureRouter.Sink() {
            @Override public void cancel() { ci.cancel(); }
            @Override public void addToVanilla(Component line) { e33chat$addToVanilla(line); }
        });
    }

    // 捕获新增消息
    @Inject(method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
        at = @At("HEAD"), cancellable = true)
    private void e33chat$onAddMessageFull(Component message, MessageSignature signature,
                                          GuiMessageTag tag, CallbackInfo ci) {
        ChatCaptureRouter.capture(message, new ChatCaptureRouter.Sink() {
            @Override public void cancel() { ci.cancel(); }
            @Override public void addToVanilla(Component line) { e33chat$addToVanilla(line); }
        });
    }

    // 写入原版聊天
    private void e33chat$addToVanilla(Component line) {
        ((ChatComponent) (Object) this).addMessage(line, null, null);
    }

    // 当前是否为气泡界面
    private static boolean isBubbleScreen() {
        Object screen = ScreenCompat.currentScreen();
        return screen != null && "ChatBubbleScreen".equals(screen.getClass().getSimpleName());
    }
}
