package com.niuqu.chatbubble.server;

import com.mojang.brigadier.ParseResults;
import com.niuqu.chatbubble.service.QuoteNetwork;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

// 私聊引用服务
public final class QuoteService {
    // 禁止实例化
    private QuoteService() {}

    // 消费私聊引用
    public static void consumePrivateMessageQuote(ParseResults<CommandSourceStack> parseResults, String command) {
        consumePrivateMessageQuote(parseResults.getContext().getSource(), command);
    }

    // 按命令来源消费私聊引用（26.4+ 命令入口不再暴露解析结果）
    public static void consumePrivateMessageQuote(CommandSourceStack source, String command) {
        String[] parts = command.split(" ");
        if (parts.length < 3) return;
        String label = parts[0];
        if (label.startsWith("/")) label = label.substring(1);
        if (!label.equals("msg") && !label.equals("tell") && !label.equals("w") && !label.equals("whisper")) return;
        Entity entity = source.getEntity();
        if (!(entity instanceof ServerPlayer sender)) return;
        PendingQuoteStore.PendingQuote quote = PendingQuoteStore.take(sender.getUUID());
        if (quote == null) return;
        MinecraftServer server = source.getServer();
        if (server == null) return;
        QuoteNetwork.QuoteMeta meta = new QuoteNetwork.QuoteMeta(sender.getUUID(), sender.getName().getString(),
            quote.messageHash(), quote.quotedSenderName(), quote.quotedContent());
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Services.quoteNetwork().send(player, meta);
        }
    }
}
