package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.chat.capture.ChatCaptureRouter;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 接管聊天渲染与捕获
@Mixin(value = ChatComponent.class, priority = 500)
public class ChatComponentMixin {
    // 气泡界面拦截渲染
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void e33chat$onRender(CallbackInfo ci) {
        var cfg = Services.config();
        if (cfg == null || !cfg.enabled()) return;
        if (isBubbleScreen()) ci.cancel();
    }

    // 捕获客户端系统消息
    @Inject(method = "addClientSystemMessage(Lnet/minecraft/network/chat/Component;)V",
        at = @At("HEAD"), cancellable = true)
    private void e33chat$onClientSystemMessage(Component message, CallbackInfo ci) {
        ChatCaptureRouter.capture(message, new ChatCaptureRouter.Sink() {
            @Override public void cancel() { ci.cancel(); }
            @Override public void addToVanilla(Component line) { e33chat$addToVanilla(line); }
        });
    }

    // 捕获服务端系统消息
    @Inject(method = "addServerSystemMessage(Lnet/minecraft/network/chat/Component;)V",
        at = @At("HEAD"), cancellable = true)
    private void e33chat$onServerSystemMessage(Component message, CallbackInfo ci) {
        ChatCaptureRouter.capture(message, new ChatCaptureRouter.Sink() {
            @Override public void cancel() { ci.cancel(); }
            @Override public void addToVanilla(Component line) { e33chat$addToVanilla(line); }
        });
    }

    // 捕获玩家消息
    @Inject(method = "addPlayerMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)V",
        at = @At("HEAD"), cancellable = true)
    private void e33chat$onPlayerMessage(Component message, MessageSignature signature,
                                         GuiMessageTag tag, CallbackInfo ci) {
        ChatCaptureRouter.capture(message, new ChatCaptureRouter.Sink() {
            @Override public void cancel() { ci.cancel(); }
            @Override public void addToVanilla(Component line) { e33chat$addToVanilla(line); }
        });
    }

    // 写入原版聊天
    private void e33chat$addToVanilla(Component line) {
        ((ChatComponent) (Object) this).addClientSystemMessage(line);
    }

    // 当前是否为气泡界面
    private static boolean isBubbleScreen() {
        Object screen = ScreenCompat.currentScreen();
        return screen != null && "ChatBubbleScreen".equals(screen.getClass().getSimpleName());
    }
}
