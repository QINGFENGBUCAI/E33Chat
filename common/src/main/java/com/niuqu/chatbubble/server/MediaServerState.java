package com.niuqu.chatbubble.server;

import com.niuqu.chatbubble.config.ServerConfig;
import com.niuqu.chatbubble.config.ServerConfigManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.nio.file.Path;

// 服务端媒体状态（配置与磁盘存储按需初始化）
public final class MediaServerState {
    private static volatile ServerConfig config;
    private static volatile DiskMediaStore store;

    // 禁止实例化
    private MediaServerState() {}

    // 取服务端配置（首次访问时读取 serverconfig/e33chat-server.json）
    public static ServerConfig config(MinecraftServer server) {
        ServerConfig current = config;
        if (current == null) {
            synchronized (MediaServerState.class) {
                current = config;
                if (current == null) {
                    current = ServerConfigManager.load(configPath(server));
                    config = current;
                    if (!Boolean.FALSE.equals(current.media_auto_clean)) {
                        store(server).cleanupExpired();
                    }
                }
            }
        }
        return current;
    }

    // 配置变更后失效缓存
    public static void invalidateConfig() {
        config = null;
    }

    // 取媒体存储
    public static DiskMediaStore store(MinecraftServer server) {
        DiskMediaStore current = store;
        if (current == null) {
            synchronized (MediaServerState.class) {
                current = store;
                if (current == null) {
                    current = new DiskMediaStore(
                        configPath(server).getParent().resolve("e33chat-media"));
                    store = current;
                }
            }
        }
        return current;
    }

    // 配置目录：<世界存档>/serverconfig
    private static Path configPath(MinecraftServer server) {
        return server.getWorldPath(LevelResource.ROOT)
            .resolve("serverconfig").resolve("e33chat-server.json");
    }
}
