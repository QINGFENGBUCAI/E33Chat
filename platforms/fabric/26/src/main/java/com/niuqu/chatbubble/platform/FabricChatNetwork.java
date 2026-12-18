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
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Fabric 聊天传输适配（26.x 自定义负载）
public final class FabricChatNetwork implements ChatNetwork {
    private static final FabricChatNetwork INSTANCE = new FabricChatNetwork();

    // 禁止外部实例化
    private FabricChatNetwork() {}

    // 注册负载类型与服务端处理器（由公共入口调用）
    public static void registerTypes() {
        Services.setChatNetwork(INSTANCE);
        PayloadTypeRegistry.serverboundPlay().register(ClientHelloPayload.TYPE, ClientHelloPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(QuoteSyncPayload.TYPE, QuoteSyncPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(GroupActionPayload.TYPE, GroupActionPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(ServerConfigSavePayload.TYPE, ServerConfigSavePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ChatMetaPayload.TYPE, ChatMetaPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HistoryPayload.TYPE, HistoryPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ConfigSyncPayload.TYPE, ConfigSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ConfigSyncV2Payload.TYPE, ConfigSyncV2Payload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EasyBotConfigPayload.TYPE, EasyBotConfigPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GroupChatPayload.TYPE, GroupChatPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GroupListPayload.TYPE, GroupListPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GroupStatePayload.TYPE, GroupStatePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(GroupMembersPayload.TYPE, GroupMembersPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ServerConfigScreenPayload.TYPE, ServerConfigScreenPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ClientHelloPayload.TYPE, (payload, context) ->
            context.server().execute(() -> ClientHelloPayload.handleServer(context.player())));
        ServerPlayNetworking.registerGlobalReceiver(QuoteSyncPayload.TYPE, (payload, context) ->
            context.server().execute(() -> QuoteSyncPayload.handleServer(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(GroupActionPayload.TYPE, (payload, context) ->
            context.server().execute(() -> GroupActionPayload.handleServer(context.player(), payload)));
        ServerPlayNetworking.registerGlobalReceiver(ServerConfigSavePayload.TYPE, (payload, context) ->
            context.server().execute(() -> {
                ServerPlayer player = context.player();
                if (!Permissions.isOp(player)) return;
                ServerConfigSavePayload.handleServer(payload, player, cfg -> {
                    ServerConfigManager.save(ServerChatState.configPath(context.server()), cfg);
                    ServerChatState.loadConfig(cfg);
                    ServerChatState.broadcastServerConfig(context.server());
                });
            }));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> ServerChatState.onJoin(handler.player));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) ->
            ServerChatState.onPlayerLoggedOut(handler.player.getUUID()));
        ServerLifecycleEvents.SERVER_STOPPING.register(ServerChatState::onServerStopping);
        ServerMessageEvents.CHAT_MESSAGE.register((message, sender, params) ->
            ServerChatState.onServerChat(sender, ServerChatState.rawChatText(message)));
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
            E33ChatCommands.register(dispatcher));
    }

    // 注册客户端接收器（由客户端入口调用）
    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ChatClientHandlers.onJoin());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ChatClientHandlers.onDisconnect());
        ClientPlayNetworking.registerGlobalReceiver(ChatMetaPayload.TYPE, (payload, context) ->
            context.client().execute(() -> ChatMetaPayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(HistoryPayload.TYPE, (payload, context) ->
            context.client().execute(() -> HistoryPayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncPayload.TYPE, (payload, context) ->
            context.client().execute(() -> ConfigSyncPayload.handle(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncV2Payload.TYPE, (payload, context) ->
            context.client().execute(() -> ConfigSyncV2Payload.handle(payload)));
        ClientPlayNetworking.registerGlobalReceiver(EasyBotConfigPayload.TYPE, (payload, context) ->
            context.client().execute(() -> EasyBotConfigPayload.handle(payload)));
        ClientPlayNetworking.registerGlobalReceiver(GroupChatPayload.TYPE, (payload, context) ->
            context.client().execute(() -> GroupChatPayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(GroupListPayload.TYPE, (payload, context) ->
            context.client().execute(() -> GroupListPayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(GroupStatePayload.TYPE, (payload, context) ->
            context.client().execute(() -> GroupStatePayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(GroupMembersPayload.TYPE, (payload, context) ->
            context.client().execute(() -> GroupMembersPayload.handleClient(payload)));
        ClientPlayNetworking.registerGlobalReceiver(ServerConfigScreenPayload.TYPE, (payload, context) ->
            context.client().execute(() -> ServerConfigScreenPayload.handleClient(payload)));
    }

    // 服务端发送
    @Override
    public void sendChatMeta(ServerPlayer player, ChatMeta meta) {
        ServerPlayNetworking.send(player, new ChatMetaPayload(meta.senderUUID(), meta.senderName(),
            meta.messageHash(), meta.quoteSender(), meta.quoteContent(), meta.mentionTargets()));
    }

    @Override
    public void sendHistory(ServerPlayer player, List<? extends HistoryEntryView> entries) {
        ServerPlayNetworking.send(player, new HistoryPayload(toEntries(entries)));
    }

    @Override
    public void sendConfig(ServerPlayer player, boolean useTpa) {
        ServerPlayNetworking.send(player, new ConfigSyncPayload(useTpa));
    }

    @Override
    public void sendConfigV2(ServerPlayer player, boolean useTpa, List<String> chat,
                             List<String> whisper, boolean debug) {
        ServerPlayNetworking.send(player, new ConfigSyncV2Payload(useTpa, chat, whisper, debug));
    }

    @Override
    public void sendEasyBot(ServerPlayer player, boolean enabled) {
        ServerPlayNetworking.send(player, new EasyBotConfigPayload(enabled));
    }

    @Override
    public void sendMediaCap(ServerPlayer player, boolean enabled) {
        ServerPlayNetworking.send(player, new MediaCapPayload(enabled));
    }

    @Override
    public void sendGroupChat(ServerPlayer player, UUID sender, String senderName, String group,
                              String content, String quoteSender, String quoteContent) {
        ServerPlayNetworking.send(player,
            new GroupChatPayload(sender, senderName, group, content, quoteSender, quoteContent));
    }

    @Override
    public void sendGroupList(ServerPlayer player, boolean enabled, List<String> names,
                              List<Integer> counts, List<String> myGroups) {
        ServerPlayNetworking.send(player, new GroupListPayload(enabled, names, counts, myGroups));
    }

    @Override
    public void sendGroupState(ServerPlayer player, List<String> groups, List<Boolean> inviteOnly,
                               List<Boolean> invited, List<String> roles) {
        ServerPlayNetworking.send(player, new GroupStatePayload(groups, inviteOnly, invited, roles));
    }

    @Override
    public void sendGroupMembers(ServerPlayer player, String group, int total,
                                 List<String> names, List<String> roles) {
        ServerPlayNetworking.send(player, new GroupMembersPayload(group, total, names, roles));
    }

    @Override
    public void sendServerConfigScreen(ServerPlayer player, ServerConfig config) {
        ServerConfigDto d = ServerConfigDto.of(config);
        ServerPlayNetworking.send(player, new ServerConfigScreenPayload(d.useTpa(), d.historyEnabled(),
            d.templateDebug(), d.mediaEnabled(), d.mediaAutoClean(), d.easyBotCompat(), d.groupsEnabled(),
            d.chatTemplates(), d.whisperTemplates()));
    }

    // 客户端发送
    @Override
    public void sendClientHello() {
        try {
            boolean can = ClientPlayNetworking.canSend(ClientHelloPayload.TYPE);
            com.niuqu.chatbubble.E33Log.info("[e33chat] send hello canSend={}", can);
            if (!can) return;
            ClientPlayNetworking.send(new ClientHelloPayload());
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void sendGroupAction(int action, String groupName) {
        try {
            boolean can = ClientPlayNetworking.canSend(GroupActionPayload.TYPE);
            com.niuqu.chatbubble.E33Log.info("[e33chat] group action {} '{}' canSend={}", action, groupName, can);
            if (!can) return;
            ClientPlayNetworking.send(new GroupActionPayload(action, groupName));
        } catch (RuntimeException e) {
            com.niuqu.chatbubble.E33Log.warn("[e33chat] group action failed: {}", e.toString());
        }
    }

    @Override
    public void saveServerConfig(boolean useTpa, boolean history, boolean debug, boolean media,
                                 boolean autoClean, boolean easyBot, boolean groups,
                                 List<String> chat, List<String> whisper) {
        try {
            ClientPlayNetworking.send(new ServerConfigSavePayload(useTpa, history, debug, media,
                autoClean, easyBot, groups, chat, whisper));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void sendQuote(String quotedSender, String quotedContent, String messageHash) {
        try {
            ClientPlayNetworking.send(new QuoteSyncPayload(quotedSender, quotedContent, messageHash));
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
