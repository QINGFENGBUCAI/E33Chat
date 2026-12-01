package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.config.ServerConfigDto;
import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

// 服务端配置界面包（1.20.1 / 1.20.4 原始通道）
public record ServerConfigScreenPayload(boolean useTpa, boolean historyEnabled, boolean templateDebug,
                                        boolean mediaEnabled, boolean mediaAutoClean, boolean easyBotCompat,
                                        boolean groupsEnabled,
                                        List<String> chatTemplates, List<String> whisperTemplates) {
    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "server_config_screen");

    // 读取包体
    public static ServerConfigScreenPayload read(FriendlyByteBuf buf) {
        ServerConfigDto d = ServerConfigDto.decode(buf);
        return new ServerConfigScreenPayload(d.useTpa(), d.historyEnabled(), d.templateDebug(),
            d.mediaEnabled(), d.mediaAutoClean(), d.easyBotCompat(), d.groupsEnabled(),
            d.chatTemplates(), d.whisperTemplates());
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        ServerConfigDto.encode(new ServerConfigDto(useTpa, historyEnabled, templateDebug, mediaEnabled,
            mediaAutoClean, easyBotCompat, groupsEnabled, chatTemplates, whisperTemplates), buf);
        return buf;
    }

    // 客户端打开配置界面
    public static void handleClient(ServerConfigScreenPayload payload) {
        ChatClientHandlers.onServerConfigScreen(payload.useTpa(), payload.historyEnabled(),
            payload.templateDebug(), payload.mediaEnabled(), payload.mediaAutoClean(),
            payload.easyBotCompat(), payload.groupsEnabled(),
            payload.chatTemplates(), payload.whisperTemplates());
    }
}
