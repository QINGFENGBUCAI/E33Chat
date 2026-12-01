package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.image.MediaClient;
import com.niuqu.chatbubble.server.MediaServerState;
import com.niuqu.chatbubble.server.MediaService;
import com.niuqu.chatbubble.service.MediaNetwork;
import com.niuqu.chatbubble.service.MediaServerNetwork;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

// NeoForge 媒体传输适配（1.21.1）
public final class NeoForgeMediaNetwork implements MediaNetwork, MediaServerNetwork {
    private static final NeoForgeMediaNetwork INSTANCE = new NeoForgeMediaNetwork();

    // 禁止外部实例化
    private NeoForgeMediaNetwork() {}

    // 注册负载类型与接收器（由模组入口调用）
    public static void register(RegisterPayloadHandlersEvent event) {
        Services.setMediaNetwork(INSTANCE);
        Services.setMediaServerNetwork(INSTANCE);
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(MediaUploadAckPayload.TYPE, MediaUploadAckPayload.CODEC,
            (payload, context) -> context.enqueueWork(() ->
                MediaClient.onUploadAck(payload.uploadId(), payload.mediaId(), payload.error())));
        registrar.playToClient(MediaResponsePayload.TYPE, MediaResponsePayload.CODEC,
            (payload, context) -> context.enqueueWork(() ->
                MediaClient.onResponse(payload.mediaId(), payload.index(),
                    payload.totalChunks(), payload.chunk())));
        registrar.playToClient(MediaCapPayload.TYPE, MediaCapPayload.CODEC,
            (payload, context) -> context.enqueueWork(() ->
                MediaClient.setServerEnabled(payload.mediaEnabled())));
        registrar.playToServer(MediaUploadPayload.TYPE, MediaUploadPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> MediaService.handleUpload(player,
                payload.uploadId(), payload.index(), payload.totalChunks(),
                payload.totalBytes(), payload.contentType(), payload.chunk()));
        });
        registrar.playToServer(MediaRequestPayload.TYPE, MediaRequestPayload.CODEC, (payload, context) -> {
            ServerPlayer player = (ServerPlayer) context.player();
            context.enqueueWork(() -> MediaService.handleRequest(player, payload.mediaId()));
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent login) -> {
            if (login.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player,
                    new MediaCapPayload(MediaServerState.config(player.getServer()).media_enabled));
            }
        });
    }

    // 是否可上传
    @Override
    public boolean canUpload() {
        return Minecraft.getInstance().getConnection() != null;
    }

    // 是否可请求下载
    @Override
    public boolean canRequest() {
        return Minecraft.getInstance().getConnection() != null;
    }

    // 发送上传分片
    @Override
    public void sendUpload(UploadChunk chunk) {
        PacketDistributor.sendToServer(new MediaUploadPayload(
            chunk.uploadId(), chunk.index(), chunk.totalChunks(), chunk.totalBytes(),
            chunk.contentType(), chunk.chunk()));
    }

    // 发送下载请求
    @Override
    public void sendRequest(String mediaId) {
        PacketDistributor.sendToServer(new MediaRequestPayload(mediaId));
    }

    // 发送分块响应
    @Override
    public void sendResponse(ServerPlayer player, String mediaId, int index,
                             int totalChunks, byte[] chunk) {
        PacketDistributor.sendToPlayer(player, new MediaResponsePayload(mediaId, index, totalChunks, chunk));
    }

    // 发送上传确认
    @Override
    public void sendAck(ServerPlayer player, long uploadId, String mediaId, String error) {
        PacketDistributor.sendToPlayer(player, new MediaUploadAckPayload(uploadId, mediaId, error));
    }
}
