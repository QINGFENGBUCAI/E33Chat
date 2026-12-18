package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.server.GroupManager;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// 群组操作请求包（1.20.1 / 1.20.4 原始通道）
public record GroupActionPayload(int action, String groupName) {
    public static final int CREATE = 0;
    public static final int JOIN = 1;
    public static final int LEAVE = 2;
    public static final int DELETE = 3;
    public static final int MEMBERS = 5;

    private static final int MAX_NAME = 64;

    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "group_action");

    // 读取包体
    public static GroupActionPayload read(FriendlyByteBuf buf) {
        return new GroupActionPayload(buf.readVarInt(), buf.readUtf(MAX_NAME));
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeUtf(groupName, MAX_NAME);
        return buf;
    }

    // 发送群组操作
    public static void send(int action, String groupName) {
        Services.chatNetwork().sendGroupAction(action, groupName);
    }

    // 服务端处理
    public static void handleServer(ServerPlayer player, GroupActionPayload payload) {
        GroupManager.handleAction(player, payload.action(), payload.groupName());
    }
}
