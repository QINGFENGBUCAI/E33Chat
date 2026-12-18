package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import com.niuqu.chatbubble.compat.PayloadId;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.ArrayList;
import java.util.List;

// 群组成员列表包（1.20.6 - 26.4 自定义负载）
public record GroupMembersPayload(String group, int total, List<String> names, List<String> roles)
    implements CustomPacketPayload {
    private static final int MAX_MEMBERS = 100;
    private static final int MAX_ROLE = 8;

    // 负载标识
    public static final CustomPacketPayload.Type<GroupMembersPayload> TYPE =
        PayloadId.of("group_members");

    // 负载编解码器
    public static final StreamCodec<FriendlyByteBuf, GroupMembersPayload> CODEC =
        StreamCodec.ofMember(GroupMembersPayload::write, GroupMembersPayload::read);

    // 读取包体
    public static GroupMembersPayload read(FriendlyByteBuf buf) {
        String group = buf.readUtf(64);
        int total = buf.readVarInt();
        int n = Math.min(buf.readVarInt(), MAX_MEMBERS);
        List<String> names = new ArrayList<>(n);
        List<String> roles = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            names.add(buf.readUtf(32));
            roles.add(buf.readUtf(MAX_ROLE));
        }
        return new GroupMembersPayload(group, total, names, roles);
    }

    // 写入包体
    public void write(FriendlyByteBuf buf) {
        buf.writeUtf(group != null ? group : "", 64);
        buf.writeVarInt(total);
        int n = Math.min(names.size(), MAX_MEMBERS);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(names.get(i), 32);
            String role = i < roles.size() && roles.get(i) != null ? roles.get(i) : "";
            buf.writeUtf(role, MAX_ROLE);
        }
    }

    // 获取包标识
    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() { return TYPE; }

    // 客户端应用
    public static void handleClient(GroupMembersPayload payload) {
        ChatClientHandlers.onGroupMembers(payload.group(), payload.total(), payload.names(), payload.roles());
    }
}
