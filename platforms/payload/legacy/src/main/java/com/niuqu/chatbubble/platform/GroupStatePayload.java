package com.niuqu.chatbubble.platform;

import com.niuqu.chatbubble.service.ChatClientHandlers;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

// 群组状态同步包（1.20.1 / 1.20.4 原始通道）
public record GroupStatePayload(List<String> groups, List<Boolean> inviteOnly,
                                List<Boolean> invited, List<String> roles) {
    private static final int MAX_GROUPS = 200;
    private static final int MAX_ROLE = 8;

    // 通道标识
    public static final ResourceLocation ID = new ResourceLocation("e33chat", "group_state");

    // 读取包体
    public static GroupStatePayload read(FriendlyByteBuf buf) {
        int n = Math.min(buf.readVarInt(), MAX_GROUPS);
        List<String> groups = new ArrayList<>(n);
        List<Boolean> inviteOnly = new ArrayList<>(n);
        List<Boolean> invited = new ArrayList<>(n);
        List<String> roles = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            groups.add(buf.readUtf(64));
            inviteOnly.add(buf.readBoolean());
            invited.add(buf.readBoolean());
            roles.add(buf.readUtf(MAX_ROLE));
        }
        return new GroupStatePayload(groups, inviteOnly, invited, roles);
    }

    // 写入包体
    public FriendlyByteBuf write(FriendlyByteBuf buf) {
        int n = Math.min(groups.size(), MAX_GROUPS);
        buf.writeVarInt(n);
        for (int i = 0; i < n; i++) {
            buf.writeUtf(groups.get(i), 64);
            buf.writeBoolean(i < inviteOnly.size() && Boolean.TRUE.equals(inviteOnly.get(i)));
            buf.writeBoolean(i < invited.size() && Boolean.TRUE.equals(invited.get(i)));
            String role = i < roles.size() && roles.get(i) != null ? roles.get(i) : "";
            buf.writeUtf(role, MAX_ROLE);
        }
        return buf;
    }

    // 客户端应用
    public static void handleClient(GroupStatePayload payload) {
        ChatClientHandlers.onGroupState(payload.groups(), payload.inviteOnly(),
            payload.invited(), payload.roles());
    }
}
