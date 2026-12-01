package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.chat.TemplateMatcher;
import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.config.ServerConfigDto;
import com.niuqu.chatbubble.service.PlayerMessages;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

// 服务端配置保存包（1.20.6 - 1.21.10 自定义负载）
public record ServerConfigSavePayload(boolean useTpa, boolean historyEnabled, boolean templateDebug,
                                      boolean mediaEnabled, boolean mediaAutoClean, boolean easyBotCompat,
                                      boolean groupsEnabled,
                                      List<String> chatTemplates, List<String> whisperTemplates)
    implements CustomPacketPayload {
    // 负载标识
    public static final CustomPacketPayload.Type<ServerConfigSavePayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "server_config_save"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, ServerConfigSavePayload> CODEC =
        StreamCodec.ofMember(ServerConfigSavePayload::write, ServerConfigSavePayload::read);

    // 读取包体
    public static ServerConfigSavePayload read(FriendlyByteBuf buf) {
        ServerConfigDto d = ServerConfigDto.decode(buf);
        return new ServerConfigSavePayload(d.useTpa(), d.historyEnabled(), d.templateDebug(),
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

    // 处理配置保存
    public static void handleServer(ServerConfigSavePayload payload, ServerPlayer player,
                                    Consumer<ServerConfig> applyAndSave) {
        Component error = validateTemplates(true, payload.chatTemplates());
        if (error == null) error = validateTemplates(false, payload.whisperTemplates());
        if (error != null) {
            PlayerMessages.send(player, Component.translatable("e33chat.server.save_failed", error)
                .withStyle(ChatFormatting.RED));
            return;
        }
        ServerConfig cfg = new ServerConfig();
        cfg.use_tpa = payload.useTpa();
        cfg.history_enabled = payload.historyEnabled();
        cfg.template_debug = payload.templateDebug();
        cfg.media_enabled = payload.mediaEnabled();
        cfg.media_auto_clean = payload.mediaAutoClean();
        cfg.easy_bot_compat = payload.easyBotCompat();
        cfg.groups_enabled = payload.groupsEnabled();
        cfg.chat_templates = new ArrayList<>(payload.chatTemplates());
        cfg.whisper_templates = new ArrayList<>(payload.whisperTemplates());
        applyAndSave.accept(cfg);
        PlayerMessages.send(player, Component.translatable("e33chat.server.saved"));
    }

    // 校验模板列表
    private static Component validateTemplates(boolean chat, List<String> templates) {
        for (int i = 0; i < templates.size(); i++) {
            TemplateMatcher.CompileResult result = TemplateMatcher.compile(templates.get(i));
            if (result.template() == null) {
                return Component.translatable("e33chat.server.template_invalid",
                    Component.translatable(chat ? "e33chat.server.kind_chat" : "e33chat.server.kind_whisper"),
                    i + 1, result.error());
            }
        }
        return null;
    }
}
