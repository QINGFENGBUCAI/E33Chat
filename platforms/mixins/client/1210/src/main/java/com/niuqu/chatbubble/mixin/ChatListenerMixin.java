package com.niuqu.chatbubble.mixin;

import com.mojang.authlib.GameProfile;
import com.niuqu.chatbubble.chat.capture.ChatListenerRouter;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 捕获并路由聊天消息
@Mixin(value = ChatListener.class, priority = 500)
public class ChatListenerMixin {
    // 处理玩家聊天
    @Inject(method = "handlePlayerChatMessage", at = @At("HEAD"))
    private void e33chat$onPlayerChat(PlayerChatMessage message, GameProfile gameProfile,
                                       ChatType.Bound params, CallbackInfo ci) {
        Component raw = message.decoratedContent();
        Component decorated = params.decorate(raw);
        int kind = ChatListenerRouter.KIND_NORMAL;
        String outgoingPartner = null;
        if (params.chatType().equals(ChatType.MSG_COMMAND_INCOMING)) {
            kind = ChatListenerRouter.KIND_INCOMING;
        } else if (params.chatType().equals(ChatType.MSG_COMMAND_OUTGOING)) {
            kind = ChatListenerRouter.KIND_OUTGOING;
            outgoingPartner = params.targetName().map(Component::getString).orElse(null);
        }
        ChatListenerRouter.onPlayerChat(raw, gameProfile.getId(), gameProfile.getName(), decorated,
            params.name(), kind, outgoingPartner);
    }

    // 处理伪装聊天
    @Inject(method = "handleDisguisedChatMessage", at = @At("HEAD"))
    private void e33chat$onDisguisedChat(Component message, ChatType.Bound params, CallbackInfo ci) {
        int kind = ChatListenerRouter.KIND_NORMAL;
        String outgoingPartner = null;
        if (params.chatType().equals(ChatType.MSG_COMMAND_INCOMING)) {
            kind = ChatListenerRouter.KIND_INCOMING;
        } else if (params.chatType().equals(ChatType.MSG_COMMAND_OUTGOING)) {
            kind = ChatListenerRouter.KIND_OUTGOING;
            outgoingPartner = params.targetName().map(Component::getString).orElse(null);
        }
        ChatListenerRouter.onProfileless(message, params.decorate(message), params.name(),
            kind, outgoingPartner);
    }

    // 处理系统消息
    @Inject(method = "handleSystemMessage", at = @At("HEAD"))
    private void e33chat$onSystemChat(Component message, boolean overlay, CallbackInfo ci) {
        if (overlay) return;
        ChatListenerRouter.onSystem(message);
    }
}
