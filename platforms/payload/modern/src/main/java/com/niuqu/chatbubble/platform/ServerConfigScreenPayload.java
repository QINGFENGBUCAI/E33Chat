package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.config.ServerConfigDto;
import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

// 服务端配置界面包（1.20.6 - 1.21.10 自定义负载）
public record ServerConfigScreenPayload(boolean useTpa, boolean historyEnabled, boolean templateDebug,
                                        boolean mediaEnabled, boolean mediaAutoClean, boolean easyBotCompat,
                                        boolean groupsEnabled,
                                        List<String> chatTemplates, List<String> whisperTemplates)
    implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<ServerConfigScreenPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "server_config_screen"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, ServerConfigScreenPayload> CODEC =
        StreamCodec.ofMember(ServerConfigScreenPayload::write, ServerConfigScreenPayload::read);

    // 读取包体
    public static ServerConfigScreenPayload read(FriendlyByteBuf buf) {
        ServerConfigDto d = ServerConfigDto.decode(buf);
        return new ServerConfigScreenPayload(d.useTpa(), d.historyEnabled(), d.templateDebug(),
            d.mediaEnabled(), d.mediaAutoClean(), d.easyBotCompat(), d.groupsEnabled(),
            d.chatTemplates(), d.whisperTemplates());
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        ServerConfigDto.encode(new ServerConfigDto(useTpa, historyEnabled, templateDebug, mediaEnabled,
            mediaAutoClean, easyBotCompat, groupsEnabled, chatTemplates, whisperTemplates), buf);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端打开配置界面
    public static void handleClient(ServerConfigScreenPayload payload) {
        ChatClientHandlers.onServerConfigScreen(payload.useTpa(), payload.historyEnabled(),
            payload.templateDebug(), payload.mediaEnabled(), payload.mediaAutoClean(),
            payload.easyBotCompat(), payload.groupsEnabled(),
            payload.chatTemplates(), payload.whisperTemplates());
    }
}
