package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.config.ChatBubbleConfig;
import com.niuqu.chatbubble.config.ConfigManager;
import com.niuqu.chatbubble.service.ConfigProvider;
import net.minecraft.client.Minecraft;
import java.nio.file.Files;
import java.nio.file.Path;

// 客户端配置适配实现（配置目录与加载器无关，统一使用游戏目录）
public final class ConfigProviderImpl implements ConfigProvider {
    // 单例
    public static final ConfigProviderImpl INSTANCE = new ConfigProviderImpl();

    // 配置缓存与路径缓存
    private volatile ChatBubbleConfig cached;
    private volatile Path resolvedPath;

    // 禁止外部实例化
    private ConfigProviderImpl() {}

    @Override
    public ChatBubbleConfig config() {
        ChatBubbleConfig config = cached;
        if (config == null) {
            synchronized (this) {
                config = cached;
                if (config == null) {
                    config = ConfigManager.load(configPath());
                    cached = config;
                }
            }
        }
        return config;
    }

    // 保存配置并更新缓存
    public void save(ChatBubbleConfig config) {
        ConfigManager.save(configPath(), config);
        cached = config;
    }

    // 使缓存失效（下次访问重新读盘）
    public void reload() {
        cached = null;
    }

    // 配置文件路径（含历史位置迁移）
    public Path configPath() {
        Path path = resolvedPath;
        if (path != null) return path;
        synchronized (this) {
            if (resolvedPath == null) resolvedPath = resolve();
            return resolvedPath;
        }
    }

    // 解析并迁移配置文件
    private static Path resolve() {
        Path configRoot = Minecraft.getInstance().gameDirectory.toPath().resolve("config");
        Path dir = configRoot.resolve("e33chat");
        Path target = dir.resolve("e33chat-client.json");
        Path recent = dir.resolve("client.json");
        Path legacy = configRoot.resolve("e33chat-client.json");
        Path oldFlat = configRoot.resolve("e33chat.json");
        try {
            if (!Files.exists(target)) {
                if (Files.exists(recent)) {
                    Files.move(recent, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } else if (Files.exists(legacy)) {
                    Files.createDirectories(dir);
                    Files.move(legacy, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } else if (Files.exists(oldFlat)) {
                    ChatBubbleConfig migrated = ConfigManager.load(oldFlat);
                    ConfigManager.save(target, migrated);
                    Files.delete(oldFlat);
                }
            }
        } catch (Exception e) {
            E33Log.warn("[e33chat] Config migration failed", e);
        }
        return target;
    }
}
