package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.image.MediaClient;
import com.niuqu.chatbubble.server.MediaServerState;
import com.niuqu.chatbubble.server.MediaService;
import com.niuqu.chatbubble.service.MediaNetwork;
import com.niuqu.chatbubble.service.MediaServerNetwork;
import com.niuqu.chatbubble.service.Services;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.level.ServerPlayer;

// Fabric 媒体传输适配（1.20.1 / 1.20.4 原始通道）
public final class FabricMediaNetwork implements MediaNetwork, MediaServerNetwork {
    private static final FabricMediaNetwork INSTANCE = new FabricMediaNetwork();

    // 禁止外部实例化
    private FabricMediaNetwork() {}

    // 注册服务端通道接收器（由公共入口调用）
    public static void registerTypes() {
        Services.setMediaServerNetwork(INSTANCE);
        ServerPlayNetworking.registerGlobalReceiver(MediaUploadPayload.ID, (server, player, handler, buf, sender) -> {
            MediaUploadPayload payload = MediaUploadPayload.read(buf);
            server.execute(() -> MediaService.handleUpload(player,
                payload.uploadId(), payload.index(), payload.totalChunks(),
                payload.totalBytes(), payload.contentType(), payload.chunk()));
        });
        ServerPlayNetworking.registerGlobalReceiver(MediaRequestPayload.ID, (server, player, handler, buf, sender) -> {
            MediaRequestPayload payload = MediaRequestPayload.read(buf);
            server.execute(() -> MediaService.handleRequest(player, payload.mediaId()));
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
            ServerPlayNetworking.send(handler.player, MediaCapPayload.ID,
                new MediaCapPayload(MediaServerState.config(server).media_enabled)
                    .write(PacketByteBufs.create())));
    }

    // 注册客户端接收器（由客户端入口调用）
    public static void register() {
        Services.setMediaNetwork(INSTANCE);
        ClientPlayNetworking.registerGlobalReceiver(MediaUploadAckPayload.ID, (client, handler, buf, sender) -> {
            MediaUploadAckPayload payload = MediaUploadAckPayload.read(buf);
            client.execute(() ->
                MediaClient.onUploadAck(payload.uploadId(), payload.mediaId(), payload.error()));
        });
        ClientPlayNetworking.registerGlobalReceiver(MediaResponsePayload.ID, (client, handler, buf, sender) -> {
            MediaResponsePayload payload = MediaResponsePayload.read(buf);
            client.execute(() ->
                MediaClient.onResponse(payload.mediaId(), payload.index(),
                    payload.totalChunks(), payload.chunk()));
        });
        ClientPlayNetworking.registerGlobalReceiver(MediaCapPayload.ID, (client, handler, buf, sender) -> {
            MediaCapPayload payload = MediaCapPayload.read(buf);
            client.execute(() -> MediaClient.setServerEnabled(payload.mediaEnabled()));
        });
    }

    // 是否可上传
    @Override
    public boolean canUpload() {
        return ClientPlayNetworking.canSend(MediaUploadPayload.ID);
    }

    // 是否可请求下载
    @Override
    public boolean canRequest() {
        return ClientPlayNetworking.canSend(MediaRequestPayload.ID);
    }

    // 发送上传分片
    @Override
    public void sendUpload(UploadChunk chunk) {
        ClientPlayNetworking.send(MediaUploadPayload.ID, new MediaUploadPayload(
            chunk.uploadId(), chunk.index(), chunk.totalChunks(), chunk.totalBytes(),
            chunk.contentType(), chunk.chunk()).write(PacketByteBufs.create()));
    }

    // 发送下载请求
    @Override
    public void sendRequest(String mediaId) {
        ClientPlayNetworking.send(MediaRequestPayload.ID,
            new MediaRequestPayload(mediaId).write(PacketByteBufs.create()));
    }

    // 发送分块响应
    @Override
    public void sendResponse(ServerPlayer player, String mediaId, int index,
                             int totalChunks, byte[] chunk) {
        ServerPlayNetworking.send(player, MediaResponsePayload.ID,
            new MediaResponsePayload(mediaId, index, totalChunks, chunk).write(PacketByteBufs.create()));
    }

    // 发送上传确认
    @Override
    public void sendAck(ServerPlayer player, long uploadId, String mediaId, String error) {
        ServerPlayNetworking.send(player, MediaUploadAckPayload.ID,
            new MediaUploadAckPayload(uploadId, mediaId, error).write(PacketByteBufs.create()));
    }
}
