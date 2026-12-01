package com.niuqu.chatbubble.mixin;

import com.mojang.brigadier.ParseResults;
import com.niuqu.chatbubble.server.QuoteService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 命令执行钩子（1.20.1 返回 int）
@Mixin(Commands.class)
public class CommandManagerMixin {
    // 消费私聊引用
    @Inject(method = "performCommand", at = @At("HEAD"))
    private void e33chat$onCommandExecuted(ParseResults<CommandSourceStack> parseResults,
                                           String command, CallbackInfoReturnable<Integer> cir) {
        QuoteService.consumePrivateMessageQuote(parseResults, command);
    }
}
