package com.niuqu.chatbubble.service;

// 服务端媒体网络传输（由各加载器适配层实现）
public interface MediaNetwork {
    // 默认实现：不具备传输能力
    MediaNetwork NONE = new MediaNetwork() {
        @Override
        public boolean canUpload() { return false; }

        @Override
        public boolean canRequest() { return false; }

        @Override
        public void sendUpload(UploadChunk chunk) {}

        @Override
        public void sendRequest(String mediaId) {}
    };

    // 上传分片
    record UploadChunk(long uploadId, int index, int totalChunks, int totalBytes,
                       String contentType, byte[] chunk) {}

    // 是否可上传
    boolean canUpload();

    // 是否可请求下载
    boolean canRequest();

    // 发送上传分片
    void sendUpload(UploadChunk chunk);

    // 发送下载请求
    void sendRequest(String mediaId);
}
