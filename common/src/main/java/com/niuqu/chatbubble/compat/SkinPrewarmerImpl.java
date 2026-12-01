package com.niuqu.chatbubble.compat;

import com.niuqu.chatbubble.service.SkinPrewarmer;
import net.minecraft.client.Minecraft;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

// 皮肤预热适配实现（预取玩家列表条目，触发皮肤缓存）
public final class SkinPrewarmerImpl implements SkinPrewarmer {
    // 单例
    public static final SkinPrewarmerImpl INSTANCE = new SkinPrewarmerImpl();

    // 待预热玩家
    private final Queue<UUID> queue = new ConcurrentLinkedQueue<>();

    // 禁止外部实例化
    private SkinPrewarmerImpl() {}

    @Override
    public void enqueue(UUID uuid, String name) {
        if (uuid == null) return;
        queue.offer(uuid);
        Minecraft.getInstance().execute(this::drainOne);
    }

    // 每次在主线程处理一名玩家
    private void drainOne() {
        UUID uuid = queue.poll();
        if (uuid == null) return;
        if (Minecraft.getInstance().getConnection() != null) {
            Minecraft.getInstance().getConnection().getPlayerInfo(uuid);
        }
    }
}
