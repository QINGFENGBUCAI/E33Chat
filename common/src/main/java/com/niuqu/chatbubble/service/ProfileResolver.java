package com.niuqu.chatbubble.service;
import com.mojang.authlib.GameProfile;
import java.util.UUID;

// 玩家档案解析（各版本 authlib API 差异由适配层实现）
public interface ProfileResolver {
    // 取玩家名称
    String name(GameProfile profile);

    // 取玩家标识
    UUID id(GameProfile profile);
}
