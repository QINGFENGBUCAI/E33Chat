package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.chat.HistoryEntryView;
import com.niuqu.chatbubble.command.E33ChatCommands;
import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.config.ServerConfigDto;
import com.niuqu.chatbubble.config.ServerConfigManager;
import com.niuqu.chatbubble.server.ServerChatState;
import com.niuqu.chatbubble.service.ChatClientHandlers;
import com.niuqu.chatbubble.service.ChatNetwork;
import com.niuqu.chatbubble.service.Permissions;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// NeoForge 聊天传输适配（1.21.1）
public final class NeoForgeChatNetwork implements ChatNetwork {
    private static final NeoForgeChatNetwork INSTANCE = new NeoForgeChatNetwork();

    // 禁止外部实例化
    private NeoForgeChatNetwork() {}

    // 注册负载与事件（由模组入口调用）
    public static void register(RegisterPayloadHandlersEvent event) {
        Services.setChatNetwork(INSTANCE);
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(ClientHelloPayload.TYPE, ClientHelloPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> ClientHelloPayload.handleServer(player));
        });
        registrar.playToServer(QuoteSyncPayload.TYPE, QuoteSyncPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> QuoteSyncPayload.handleServer(player, payload));
        });
        registrar.playToServer(GroupActionPayload.TYPE, GroupActionPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> GroupActionPayload.handleServer(player, payload));
        });
        registrar.playToServer(ServerConfigSavePayload.TYPE, ServerConfigSavePayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> {
                if (!Permissions.isOp(player)) return;
                ServerConfigSavePayload.handleServer(payload, player, cfg -> {
                    var server = player.level().getServer();
                    if (server == null) return;
                    ServerConfigManager.save(ServerChatState.configPath(server), cfg);
                    ServerChatState.loadConfig(cfg);
                    ServerChatState.broadcastServerConfig(server);
                });
            });
        });
        registrar.playToClient(ChatMetaPayload.TYPE, ChatMetaPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> ChatMetaPayload.handleClient(payload)));
        registrar.playToClient(HistoryPayload.TYPE, HistoryPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> HistoryPayload.handleClient(payload)));
        registrar.playToClient(ConfigSyncPayload.TYPE, ConfigSyncPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> ConfigSyncPayload.handle(payload)));
        registrar.playToClient(ConfigSyncV2Payload.TYPE, ConfigSyncV2Payload.CODEC,
            (payload, context) -> context.enqueueWork(() -> ConfigSyncV2Payload.handle(payload)));
        registrar.playToClient(EasyBotConfigPayload.TYPE, EasyBotConfigPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> EasyBotConfigPayload.handle(payload)));
        registrar.playToClient(GroupChatPayload.TYPE, GroupChatPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> GroupChatPayload.handleClient(payload)));
        registrar.playToClient(GroupListPayload.TYPE, GroupListPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> GroupListPayload.handleClient(payload)));
        registrar.playToClient(GroupStatePayload.TYPE, GroupStatePayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> GroupStatePayload.handleClient(payload)));
        registrar.playToClient(GroupMembersPayload.TYPE, GroupMembersPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> GroupMembersPayload.handleClient(payload)));
        registrar.playToClient(ServerConfigScreenPayload.TYPE, ServerConfigScreenPayload.CODEC,
            (payload, context) -> context.enqueueWork(() -> ServerConfigScreenPayload.handleClient(payload)));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent login) -> {
            if (login.getEntity() instanceof ServerPlayer player) ServerChatState.onJoin(player);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent logout) -> {
            if (logout.getEntity() instanceof ServerPlayer player) {
                ServerChatState.onPlayerLoggedOut(player.getUUID());
            }
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> ServerChatState.onServerStopping(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerChatEvent e) ->
            ServerChatState.onServerChat(e.getPlayer(), ServerChatState.rawChatText(e)));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> E33ChatCommands.register(e.getDispatcher()));
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingIn e) -> ChatClientHandlers.onJoin());
            NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ChatClientHandlers.onDisconnect());
        }
    }

    // 服务端发送
    @Override
    public void sendChatMeta(ServerPlayer player, ChatMeta meta) {
        PacketDistributor.sendToPlayer(player, new ChatMetaPayload(meta.senderUUID(), meta.senderName(),
            meta.messageHash(), meta.quoteSender(), meta.quoteContent(), meta.mentionTargets()));
    }

    @Override
    public void sendHistory(ServerPlayer player, List<? extends HistoryEntryView> entries) {
        PacketDistributor.sendToPlayer(player, new HistoryPayload(toEntries(entries)));
    }

    @Override
    public void sendConfig(ServerPlayer player, boolean useTpa) {
        PacketDistributor.sendToPlayer(player, new ConfigSyncPayload(useTpa));
    }

    @Override
    public void sendConfigV2(ServerPlayer player, boolean useTpa, List<String> chat,
                             List<String> whisper, boolean debug) {
        PacketDistributor.sendToPlayer(player, new ConfigSyncV2Payload(useTpa, chat, whisper, debug));
    }

    @Override
    public void sendEasyBot(ServerPlayer player, boolean enabled) {
        PacketDistributor.sendToPlayer(player, new EasyBotConfigPayload(enabled));
    }

    @Override
    public void sendMediaCap(ServerPlayer player, boolean enabled) {
        PacketDistributor.sendToPlayer(player, new MediaCapPayload(enabled));
    }

    @Override
    public void sendGroupChat(ServerPlayer player, UUID sender, String senderName, String group,
                              String content, String quoteSender, String quoteContent) {
        PacketDistributor.sendToPlayer(player,
            new GroupChatPayload(sender, senderName, group, content, quoteSender, quoteContent));
    }

    @Override
    public void sendGroupList(ServerPlayer player, boolean enabled, List<String> names,
                              List<Integer> counts, List<String> myGroups) {
        PacketDistributor.sendToPlayer(player, new GroupListPayload(enabled, names, counts, myGroups));
    }

    @Override
    public void sendGroupState(ServerPlayer player, List<String> groups, List<Boolean> inviteOnly,
                               List<Boolean> invited, List<String> roles) {
        PacketDistributor.sendToPlayer(player, new GroupStatePayload(groups, inviteOnly, invited, roles));
    }

    @Override
    public void sendGroupMembers(ServerPlayer player, String group, int total,
                                 List<String> names, List<String> roles) {
        PacketDistributor.sendToPlayer(player, new GroupMembersPayload(group, total, names, roles));
    }

    @Override
    public void sendServerConfigScreen(ServerPlayer player, ServerConfig config) {
        ServerConfigDto d = ServerConfigDto.of(config);
        PacketDistributor.sendToPlayer(player, new ServerConfigScreenPayload(d.useTpa(), d.historyEnabled(),
            d.templateDebug(), d.mediaEnabled(), d.mediaAutoClean(), d.easyBotCompat(), d.groupsEnabled(),
            d.chatTemplates(), d.whisperTemplates()));
    }

    // 客户端发送
    @Override
    public void sendClientHello() {
        try {
            PacketDistributor.sendToServer(new ClientHelloPayload());
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void sendGroupAction(int action, String groupName) {
        try {
            PacketDistributor.sendToServer(new GroupActionPayload(action, groupName));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void saveServerConfig(boolean useTpa, boolean history, boolean debug, boolean media,
                                 boolean autoClean, boolean easyBot, boolean groups,
                                 List<String> chat, List<String> whisper) {
        try {
            PacketDistributor.sendToServer(new ServerConfigSavePayload(useTpa, history, debug, media,
                autoClean, easyBot, groups, chat, whisper));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void sendQuote(String quotedSender, String quotedContent, String messageHash) {
        try {
            PacketDistributor.sendToServer(new QuoteSyncPayload(quotedSender, quotedContent, messageHash));
        } catch (RuntimeException ignored) {
        }
    }

    // 历史条目转换
    private static List<HistoryPayload.HistoryEntry> toEntries(List<? extends HistoryEntryView> entries) {
        List<HistoryPayload.HistoryEntry> out = new ArrayList<>();
        if (entries == null) return out;
        for (HistoryEntryView e : entries) {
            if (e == null) continue;
            out.add(new HistoryPayload.HistoryEntry(e.senderUUID(), e.senderName(), e.content(), e.time(),
                e.isSystem(), e.replyContent(), e.replySender(), e.group()));
        }
        return out;
    }
}
