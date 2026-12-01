package com.niuqu.chatbubble.image;
import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.server.DiskMediaStore;
import com.niuqu.chatbubble.service.MediaNetwork;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.Minecraft;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

// 服务端媒体传输客户端
public final class MediaClient {
    private static final long TIMEOUT_SECONDS = 30;

    private static volatile boolean serverEnabled;
    private static final Map<Long, CompletableFuture<String>> UPLOADS = new ConcurrentHashMap<>();
    private static final Map<String, CompletableFuture<byte[]>> FETCHES = new ConcurrentHashMap<>();
    private static final Map<String, byte[][]> FETCH_BUFFERS = new ConcurrentHashMap<>();
    private static final Map<String, Integer> FETCH_COUNTS = new ConcurrentHashMap<>();

    private static final int OWN_UPLOAD_CACHE_ENTRIES = 24;
    private static final Map<String, byte[]> OWN_UPLOADS = new ConcurrentHashMap<>();
    private static final java.util.Deque<String> OWN_UPLOAD_ORDER = new java.util.ArrayDeque<>();

    // 记录自传媒体缓存
    private static void rememberOwnUpload(String mediaId, byte[] bytes) {
        if (mediaId == null || bytes == null || bytes.length == 0) return;
        synchronized (OWN_UPLOAD_ORDER) {
            OWN_UPLOADS.put(mediaId, bytes);
            OWN_UPLOAD_ORDER.remove(mediaId);
            OWN_UPLOAD_ORDER.addLast(mediaId);
            while (OWN_UPLOAD_ORDER.size() > OWN_UPLOAD_CACHE_ENTRIES) {
                OWN_UPLOADS.remove(OWN_UPLOAD_ORDER.removeFirst());
            }
        }
    }

    // 禁止实例化
    private MediaClient() {}

    // 设置服务端开关
    public static void setServerEnabled(boolean b) { serverEnabled = b; }
    // 查询服务端开关
    public static boolean serverEnabled() { return serverEnabled; }

    // 处理上传确认（由适配层网络接收器调用）
    public static void onUploadAck(long uploadId, String mediaId, String error) {
        CompletableFuture<String> f = UPLOADS.remove(uploadId);
        if (f != null) {
            f.complete(error == null ? mediaId : null);
        }
    }

    // 终止失败的下载
    private static void failFetch(String id, String message) {
        FETCH_BUFFERS.remove(id);
        FETCH_COUNTS.remove(id);
        CompletableFuture<byte[]> f = FETCHES.remove(id);
        if (f != null) f.completeExceptionally(new RuntimeException(message));
    }

    // 处理媒体响应分片（由适配层网络接收器调用）
    public static void onResponse(String mediaId, int index, int totalChunks, byte[] chunk) {
        if (totalChunks == 1 && chunk != null && chunk.length == 0) {
            failFetch(mediaId, "media not found: " + mediaId);
            return;
        }
        if (!DiskMediaStore.isValidChunkCount(totalChunks)) {
            failFetch(mediaId, "media chunk count out of range: " + mediaId);
            return;
        }
        byte[][] buf = FETCH_BUFFERS.computeIfAbsent(mediaId, k -> new byte[totalChunks][]);
        if (index < 0 || index >= buf.length || chunk == null) return;
        buf[index] = chunk;
        int got = FETCH_COUNTS.merge(mediaId, 1, Integer::sum);
        if (got == totalChunks) {
            FETCH_BUFFERS.remove(mediaId);
            FETCH_COUNTS.remove(mediaId);
            CompletableFuture<byte[]> f = FETCHES.remove(mediaId);
            if (f != null) {
                int total = 0;
                boolean complete = true;
                for (byte[] c : buf) {
                    if (c == null) { complete = false; break; }
                    total += c.length;
                }
                if (!complete) {
                    f.completeExceptionally(new RuntimeException("media chunk missing: " + mediaId));
                } else if (total > DiskMediaStore.MAX_SINGLE_BYTES) {
                    f.completeExceptionally(new RuntimeException("media too large: " + mediaId));
                } else {
                    byte[] all = new byte[total];
                    int off = 0;
                    for (byte[] c : buf) {
                        System.arraycopy(c, 0, all, off, c.length);
                        off += c.length;
                    }
                    f.complete(all);
                }
            }
        }
    }

    // 上传媒体到服务端
    public static String upload(byte[] bytes, String contentType) {
        MediaNetwork net = Services.media();
        if (!serverEnabled || bytes == null || bytes.length == 0) return null;
        if (!net.canUpload()) return null;
        long uploadId = UUID.randomUUID().getMostSignificantBits() & Long.MAX_VALUE;
        int totalChunks = DiskMediaStore.totalChunksFor(bytes.length);
        CompletableFuture<String> done = new CompletableFuture<>();
        UPLOADS.put(uploadId, done);
        for (int i = 0; i < totalChunks; i++) {
            int from = i * DiskMediaStore.CHUNK_BYTES;
            int len = Math.min(DiskMediaStore.CHUNK_BYTES, bytes.length - from);
            byte[] chunk = new byte[len];
            System.arraycopy(bytes, from, chunk, 0, len);
            final int idx = i;
            Minecraft.getInstance().execute(() -> {
                try {
                    net.sendUpload(new MediaNetwork.UploadChunk(
                        uploadId, idx, totalChunks, bytes.length, contentType, chunk));
                } catch (Throwable t) {
                    UPLOADS.remove(uploadId);
                    done.complete(null);
                }
            });
        }
        try {
            String mediaId = done.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (mediaId != null) rememberOwnUpload(mediaId, bytes);
            return mediaId != null ? "e33chat://media/" + mediaId : null;
        } catch (Exception e) {
            UPLOADS.remove(uploadId);
            E33Log.info("[e33chat] server media upload timed out after {}s", TIMEOUT_SECONDS);
            return null;
        }
    }

    // 从服务端下载媒体
    public static byte[] fetch(String mediaId) {
        MediaNetwork net = Services.media();
        if (!DiskMediaStore.isValidMediaId(mediaId)) return null;
        if (!net.canRequest()) return null;
        byte[] own = OWN_UPLOADS.get(mediaId);
        if (own != null) return own;
        CompletableFuture<byte[]> done = FETCHES.computeIfAbsent(mediaId, id -> {
            CompletableFuture<byte[]> fresh = new CompletableFuture<>();
            Minecraft.getInstance().execute(() -> {
                try {
                    net.sendRequest(id);
                } catch (Throwable t) {
                    FETCHES.remove(id, fresh);
                    fresh.completeExceptionally(t);
                }
            });
            return fresh;
        });
        try {
            return done.get(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (java.util.concurrent.TimeoutException e) {
            FETCHES.remove(mediaId, done);
            FETCH_BUFFERS.remove(mediaId);
            FETCH_COUNTS.remove(mediaId);
            E33Log.info("[e33chat] server media fetch {} timed out after {}s", mediaId, TIMEOUT_SECONDS);
            return null;
        } catch (Exception e) {
            FETCHES.remove(mediaId, done);
            FETCH_BUFFERS.remove(mediaId);
            FETCH_COUNTS.remove(mediaId);
            E33Log.info("[e33chat] server media fetch {} refused: {} (most likely the per-player "
                + "transfer rate limit)", mediaId, e.getMessage());
            return null;
        }
    }
}
