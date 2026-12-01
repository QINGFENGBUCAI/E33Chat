package com.niuqu.chatbubble.service;
import com.niuqu.chatbubble.config.ChatBubbleConfig;

// 客户端配置提供者（由各加载器适配层实现并注册）
public interface ConfigProvider {
    // 当前生效配置
    ChatBubbleConfig config();

    // 保存配置
    default void save(ChatBubbleConfig config) {}
}
