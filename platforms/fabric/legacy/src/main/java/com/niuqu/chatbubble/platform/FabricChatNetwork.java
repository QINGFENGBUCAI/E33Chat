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
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

// Fabric 聊天传输适配（1.20.1 / 1.20.4 原始通道）
public final class FabricChatNetwork implements ChatNetwork {
    private static final FabricChatNetwork INSTANCE = new FabricChatNetwork();

    // 禁止外部实例化
    private FabricChatNetwork() {}

    // 注册服务端通道与事件（由公共入口调用）
    public static void registerTypes() {
        Services.setChatNetwork(INSTANCE);
        ServerPlayNetworking.registerGlobalReceiver(ClientHelloPayload.ID, (server, player, handler, buf, sender) -> {
            ClientHelloPayload payload = ClientHelloPayload.read(buf);
            server.execute(() -> ClientHelloPayload.handleServer(player));
        });
        ServerPlayNetworking.registerGlobalReceiver(QuoteSyncPayload.ID, (server, player, handler, buf, sender) -> {
            QuoteSyncPayload payload = QuoteSyncPayload.read(buf);
            server.execute(() -> QuoteSyncPayload.handleServer(player, payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(GroupActionPayload.ID, (server, player, handler, buf, sender) -> {
            GroupActionPayload payload = GroupActionPayload.read(buf);
            server.execute(() -> GroupActionPayload.handleServer(player, payload));
        });
        ServerPlayNetworking.registerGlobalReceiver(ServerConfigSavePayload.ID, (server, player, handler, buf, sender) -> {
            ServerConfigSavePayload payload = ServerConfigSavePayload.read(buf);
            server.execute(() -> {
                if (!Permissions.isOp(player)) return;
                ServerConfigSavePayload.handleServer(payload, player, cfg -> {
                    ServerConfigManager.save(ServerChatState.configPath(server), cfg);
                    ServerChatState.loadConfig(cfg);
                    ServerChatState.broadcastServerConfig(server);
                });
            });
        });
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
        ClientPlayNetworking.registerGlobalReceiver(ChatMetaPayload.ID, (client, handler, buf, sender) -> {
            ChatMetaPayload payload = ChatMetaPayload.read(buf);
            client.execute(() -> ChatMetaPayload.handleClient(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(HistoryPayload.ID, (client, handler, buf, sender) -> {
            HistoryPayload payload = HistoryPayload.read(buf);
            client.execute(() -> HistoryPayload.handleClient(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncPayload.ID, (client, handler, buf, sender) -> {
            ConfigSyncPayload payload = ConfigSyncPayload.read(buf);
            client.execute(() -> ConfigSyncPayload.handle(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(ConfigSyncV2Payload.ID, (client, handler, buf, sender) -> {
            ConfigSyncV2Payload payload = ConfigSyncV2Payload.read(buf);
            client.execute(() -> ConfigSyncV2Payload.handle(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(EasyBotConfigPayload.ID, (client, handler, buf, sender) -> {
            EasyBotConfigPayload payload = EasyBotConfigPayload.read(buf);
            client.execute(() -> EasyBotConfigPayload.handle(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(GroupChatPayload.ID, (client, handler, buf, sender) -> {
            GroupChatPayload payload = GroupChatPayload.read(buf);
            client.execute(() -> GroupChatPayload.handleClient(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(GroupListPayload.ID, (client, handler, buf, sender) -> {
            GroupListPayload payload = GroupListPayload.read(buf);
            client.execute(() -> GroupListPayload.handleClient(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(GroupStatePayload.ID, (client, handler, buf, sender) -> {
            GroupStatePayload payload = GroupStatePayload.read(buf);
            client.execute(() -> GroupStatePayload.handleClient(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(GroupMembersPayload.ID, (client, handler, buf, sender) -> {
            GroupMembersPayload payload = GroupMembersPayload.read(buf);
            client.execute(() -> GroupMembersPayload.handleClient(payload));
        });
        ClientPlayNetworking.registerGlobalReceiver(ServerConfigScreenPayload.ID, (client, handler, buf, sender) -> {
            ServerConfigScreenPayload payload = ServerConfigScreenPayload.read(buf);
            client.execute(() -> ServerConfigScreenPayload.handleClient(payload));
        });
    }

    // 服务端发送
    @Override
    public void sendChatMeta(ServerPlayer player, ChatMeta meta) {
        ServerPlayNetworking.send(player, ChatMetaPayload.ID,
            new ChatMetaPayload(meta.senderUUID(), meta.senderName(), meta.messageHash(),
                meta.quoteSender(), meta.quoteContent(), meta.mentionTargets()).write(PacketByteBufs.create()));
    }

    @Override
    public void sendHistory(ServerPlayer player, List<? extends HistoryEntryView> entries) {
        ServerPlayNetworking.send(player, HistoryPayload.ID,
            new HistoryPayload(toEntries(entries)).write(PacketByteBufs.create()));
    }

    @Override
    public void sendConfig(ServerPlayer player, boolean useTpa) {
        ServerPlayNetworking.send(player, ConfigSyncPayload.ID,
            new ConfigSyncPayload(useTpa).write(PacketByteBufs.create()));
    }

    @Override
    public void sendConfigV2(ServerPlayer player, boolean useTpa, List<String> chat,
                             List<String> whisper, boolean debug) {
        ServerPlayNetworking.send(player, ConfigSyncV2Payload.ID,
            new ConfigSyncV2Payload(useTpa, chat, whisper, debug).write(PacketByteBufs.create()));
    }

    @Override
    public void sendEasyBot(ServerPlayer player, boolean enabled) {
        ServerPlayNetworking.send(player, EasyBotConfigPayload.ID,
            new EasyBotConfigPayload(enabled).write(PacketByteBufs.create()));
    }

    @Override
    public void sendMediaCap(ServerPlayer player, boolean enabled) {
        ServerPlayNetworking.send(player, MediaCapPayload.ID,
            new MediaCapPayload(enabled).write(PacketByteBufs.create()));
    }

    @Override
    public void sendGroupChat(ServerPlayer player, UUID sender, String senderName, String group,
                              String content, String quoteSender, String quoteContent) {
        ServerPlayNetworking.send(player, GroupChatPayload.ID,
            new GroupChatPayload(sender, senderName, group, content, quoteSender, quoteContent)
                .write(PacketByteBufs.create()));
    }

    @Override
    public void sendGroupList(ServerPlayer player, boolean enabled, List<String> names,
                              List<Integer> counts, List<String> myGroups) {
        ServerPlayNetworking.send(player, GroupListPayload.ID,
            new GroupListPayload(enabled, names, counts, myGroups).write(PacketByteBufs.create()));
    }

    @Override
    public void sendGroupState(ServerPlayer player, List<String> groups, List<Boolean> inviteOnly,
                               List<Boolean> invited, List<String> roles) {
        ServerPlayNetworking.send(player, GroupStatePayload.ID,
            new GroupStatePayload(groups, inviteOnly, invited, roles).write(PacketByteBufs.create()));
    }

    @Override
    public void sendGroupMembers(ServerPlayer player, String group, int total,
                                 List<String> names, List<String> roles) {
        ServerPlayNetworking.send(player, GroupMembersPayload.ID,
            new GroupMembersPayload(group, total, names, roles).write(PacketByteBufs.create()));
    }

    @Override
    public void sendServerConfigScreen(ServerPlayer player, ServerConfig config) {
        ServerConfigDto d = ServerConfigDto.of(config);
        ServerPlayNetworking.send(player, ServerConfigScreenPayload.ID,
            new ServerConfigScreenPayload(d.useTpa(), d.historyEnabled(), d.templateDebug(),
                d.mediaEnabled(), d.mediaAutoClean(), d.easyBotCompat(), d.groupsEnabled(),
                d.chatTemplates(), d.whisperTemplates()).write(PacketByteBufs.create()));
    }

    // 客户端发送
    @Override
    public void sendClientHello() {
        try {
            if (!ClientPlayNetworking.canSend(ClientHelloPayload.ID)) return;
            ClientPlayNetworking.send(ClientHelloPayload.ID, new ClientHelloPayload().write(PacketByteBufs.create()));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void sendGroupAction(int action, String groupName) {
        try {
            ClientPlayNetworking.send(GroupActionPayload.ID,
                new GroupActionPayload(action, groupName).write(PacketByteBufs.create()));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void saveServerConfig(boolean useTpa, boolean history, boolean debug, boolean media,
                                 boolean autoClean, boolean easyBot, boolean groups,
                                 List<String> chat, List<String> whisper) {
        try {
            ClientPlayNetworking.send(ServerConfigSavePayload.ID,
                new ServerConfigSavePayload(useTpa, history, debug, media, autoClean, easyBot, groups,
                    chat, whisper).write(PacketByteBufs.create()));
        } catch (RuntimeException ignored) {
        }
    }

    @Override
    public void sendQuote(String quotedSender, String quotedContent, String messageHash) {
        try {
            ClientPlayNetworking.send(QuoteSyncPayload.ID,
                new QuoteSyncPayload(quotedSender, quotedContent, messageHash).write(PacketByteBufs.create()));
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
