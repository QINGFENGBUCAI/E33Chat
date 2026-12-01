package com.niuqu.chatbubble.service;

import net.minecraft.server.level.ServerPlayer;

// 服务端媒体回包发送（由各加载器适配层实现）
public interface MediaServerNetwork {
    // 默认实现：不具备发送能力
    MediaServerNetwork NONE = new MediaServerNetwork() {
        @Override
        public void sendResponse(ServerPlayer player, String mediaId, int index,
                                 int totalChunks, byte[] chunk) {}

        @Override
        public void sendAck(ServerPlayer player, long uploadId, String mediaId, String error) {}
    };

    // 发送分块响应
    void sendResponse(ServerPlayer player, String mediaId, int index, int totalChunks, byte[] chunk);

    // 发送上传确认
    void sendAck(ServerPlayer player, long uploadId, String mediaId, String error);
}
