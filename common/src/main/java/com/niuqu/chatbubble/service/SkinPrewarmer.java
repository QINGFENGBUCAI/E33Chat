package com.niuqu.chatbubble.service;
import java.util.UUID;

// 皮肤预热（渲染层适配，默认空实现）
public interface SkinPrewarmer {
    // 空实现
    SkinPrewarmer NONE = (uuid, name) -> {};

    // 预热指定玩家皮肤
    void enqueue(UUID uuid, String name);
}
