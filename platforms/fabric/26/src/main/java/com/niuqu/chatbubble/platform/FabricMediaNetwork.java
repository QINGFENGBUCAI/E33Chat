package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.image.MediaClient;
import com.niuqu.chatbubble.server.MediaServerState;
import com.niuqu.chatbubble.server.MediaService;
import com.niuqu.chatbubble.service.MediaNetwork;
import com.niuqu.chatbubble.service.MediaServerNetwork;
import com.niuqu.chatbubble.service.Services;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

// Fabric 媒体传输适配（26.x 自定义负载）
public final class FabricMediaNetwork implements MediaNetwork, MediaServerNetwork {
    private static final FabricMediaNetwork INSTANCE = new FabricMediaNetwork();

    // 禁止外部实例化
    private FabricMediaNetwork() {}

    // 注册负载类型与服务端处理器（由公共入口调用）
    public static void registerTypes() {
        Services.setMediaServerNetwork(INSTANCE);
        PayloadTypeRegistry.serverboundPlay().register(MediaUploadPayload.TYPE, MediaUploadPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(MediaRequestPayload.TYPE, MediaRequestPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MediaUploadAckPayload.TYPE, MediaUploadAckPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MediaResponsePayload.TYPE, MediaResponsePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(MediaCapPayload.TYPE, MediaCapPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(MediaUploadPayload.TYPE, (payload, context) ->
            context.server().execute(() -> MediaService.handleUpload(context.player(),
                payload.uploadId(), payload.index(), payload.totalChunks(),
                payload.totalBytes(), payload.contentType(), payload.chunk())));
        ServerPlayNetworking.registerGlobalReceiver(MediaRequestPayload.TYPE, (payload, context) ->
            context.server().execute(() ->
                MediaService.handleRequest(context.player(), payload.mediaId())));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            ServerPlayNetworking.send(handler.player,
                new MediaCapPayload(MediaServerState.config(server).media_enabled)));
    }

    // 注册客户端接收器（由客户端入口调用）
    public static void register() {
        Services.setMediaNetwork(INSTANCE);
        ClientPlayNetworking.registerGlobalReceiver(MediaUploadAckPayload.TYPE, (payload, context) ->
            context.client().execute(() ->
                MediaClient.onUploadAck(payload.uploadId(), payload.mediaId(), payload.error())));
        ClientPlayNetworking.registerGlobalReceiver(MediaResponsePayload.TYPE, (payload, context) ->
            context.client().execute(() ->
                MediaClient.onResponse(payload.mediaId(), payload.index(),
                    payload.totalChunks(), payload.chunk())));
        ClientPlayNetworking.registerGlobalReceiver(MediaCapPayload.TYPE, (payload, context) ->
            context.client().execute(() -> MediaClient.setServerEnabled(payload.mediaEnabled())));
    }

    // 是否可上传
    @Override
    public boolean canUpload() {
        return ClientPlayNetworking.canSend(MediaUploadPayload.TYPE);
    }

    // 是否可请求下载
    @Override
    public boolean canRequest() {
        return ClientPlayNetworking.canSend(MediaRequestPayload.TYPE);
    }

    // 发送上传分片
    @Override
    public void sendUpload(UploadChunk chunk) {
        ClientPlayNetworking.send(new MediaUploadPayload(
            chunk.uploadId(), chunk.index(), chunk.totalChunks(), chunk.totalBytes(),
            chunk.contentType(), chunk.chunk()));
    }

    // 发送下载请求
    @Override
    public void sendRequest(String mediaId) {
        ClientPlayNetworking.send(new MediaRequestPayload(mediaId));
    }

    // 发送分块响应
    @Override
    public void sendResponse(ServerPlayer player, String mediaId, int index,
                             int totalChunks, byte[] chunk) {
        ServerPlayNetworking.send(player, new MediaResponsePayload(mediaId, index, totalChunks, chunk));
    }

    // 发送上传确认
    @Override
    public void sendAck(ServerPlayer player, long uploadId, String mediaId, String error) {
        ServerPlayNetworking.send(player, new MediaUploadAckPayload(uploadId, mediaId, error));
    }
}
