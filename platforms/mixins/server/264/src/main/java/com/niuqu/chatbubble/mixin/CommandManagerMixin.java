package com.niuqu.chatbubble.mixin;

import com.niuqu.chatbubble.server.QuoteService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 命令执行钩子（26.4 起 performCommand 改为静态且参数变更，改挂执行入口）
@Mixin(Commands.class)
public class CommandManagerMixin {
    // 消费私聊引用
    @Inject(method = "performPrefixedCommand", at = @At("HEAD"))
    private void e33chat$onCommandExecuted(CommandSourceStack source, String command, CallbackInfo ci) {
        QuoteService.consumePrivateMessageQuote(source, command);
    }
}
