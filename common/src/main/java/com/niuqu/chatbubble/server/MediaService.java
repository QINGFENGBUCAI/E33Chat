package com.niuqu.chatbubble.server;

import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.lang.reflect.Method;

// 媒体传输服务（加载器无关）
public final class MediaService {
    // 禁止实例化
    private MediaService() {}

    // 处理媒体分块请求
    public static void handleRequest(ServerPlayer sender, String mediaId) {
        DiskMediaStore store = MediaServerState.store(serverOf(sender));
        if (!store.allowTransfer(playerName(sender))) {
            sendNotFound(sender, mediaId);
            return;
        }
        long size = store.sizeOf(mediaId);
        if (size < 0) {
            sendNotFound(sender, mediaId);
            return;
        }
        int total = DiskMediaStore.totalChunksFor(size);
        for (int i = 0; i < total; i++) {
            byte[] chunk = store.readChunk(mediaId, i, total);
            if (chunk == null) {
                sendNotFound(sender, mediaId);
                return;
            }
            Services.mediaServer().sendResponse(sender, mediaId, i, total, chunk);
        }
    }

    // 回复未找到
    private static void sendNotFound(ServerPlayer sender, String mediaId) {
        Services.mediaServer().sendResponse(sender, mediaId, 0, 1, new byte[0]);
    }

    // 处理媒体分块上传
    public static void handleUpload(ServerPlayer sender, long uploadId, int index, int totalChunks,
                                    int totalBytes, String contentType, byte[] chunk) {
        ServerConfig config = MediaServerState.config(serverOf(sender));
        DiskMediaStore store = MediaServerState.store(serverOf(sender));
        if (!config.media_enabled) {
            Services.mediaServer().sendAck(sender, uploadId, null, "disabled");
            return;
        }
        String name = playerName(sender);
        String result;
        if (index == 0) {
            if (!store.allowTransfer(name)) {
                Services.mediaServer().sendAck(sender, uploadId, null, "rate limited");
                return;
            }
            result = store.beginUpload(uploadId, name, totalChunks, totalBytes, contentType);
            if (result == null) {
                result = store.acceptChunk(uploadId, index, chunk);
            }
        } else {
            result = store.acceptChunk(uploadId, index, chunk);
        }
        if (result == null) return;
        store.discardUpload(uploadId);
        boolean autoClean = !Boolean.FALSE.equals(config.media_auto_clean);
        if (DiskMediaStore.isValidMediaId(result) && autoClean) {
            store.cleanupExpiredThrottled();
        }
        if (DiskMediaStore.isValidMediaId(result)) {
            Services.mediaServer().sendAck(sender, uploadId, result, null);
        } else {
            Services.mediaServer().sendAck(sender, uploadId, null, result);
        }
    }

    // 取玩家名
    private static String playerName(ServerPlayer player) {
        return Services.profileName(player.getGameProfile());
    }

    // 取玩家所在服务器（兼容 serverLevel()/level() 访问器变更）
    private static MinecraftServer serverOf(ServerPlayer player) {
        for (String accessor : new String[]{"serverLevel", "level"}) {
            try {
                Method levelAccessor = com.niuqu.chatbubble.compat.Reflect.publicMethod(player.getClass(), accessor);
                if (levelAccessor == null) continue;
                Object level = levelAccessor.invoke(player);
                if (level == null) continue;
                Method serverAccessor = com.niuqu.chatbubble.compat.Reflect.publicMethod(level.getClass(), "getServer");
                Object server = serverAccessor == null ? null : serverAccessor.invoke(level);
                if (server instanceof MinecraftServer found) return found;
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }
}
