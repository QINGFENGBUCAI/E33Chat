package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.server.GroupManager;
import com.niuqu.chatbubble.service.Services;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

// 群组操作请求包（1.20.6 - 1.21.10 自定义负载）
public record GroupActionPayload(int action, String groupName) implements CustomPacketPayload {
    public static final int CREATE = 0;
    public static final int JOIN = 1;
    public static final int LEAVE = 2;
    public static final int DELETE = 3;

    private static final int MAX_NAME = 64;

    // 负载标识
    public static final CustomPacketPayload.Type<GroupActionPayload> TYPE =
        new CustomPacketPayload.Type<>(ResourceLocation.tryBuild("e33chat", "group_action"));

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, GroupActionPayload> CODEC =
        StreamCodec.ofMember(GroupActionPayload::write, GroupActionPayload::read);

    // 读取包体
    public static GroupActionPayload read(FriendlyByteBuf buf) {
        return new GroupActionPayload(buf.readVarInt(), buf.readUtf(MAX_NAME));
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeUtf(groupName, MAX_NAME);
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 发送群组操作
    public static void send(int action, String groupName) {
        Services.chatNetwork().sendGroupAction(action, groupName);
    }

    // 服务端处理
    public static void handleServer(ServerPlayer player, GroupActionPayload payload) {
        GroupManager.handleAction(player, payload.action(), payload.groupName());
    }
}
