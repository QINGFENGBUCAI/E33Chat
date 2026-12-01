package com.niuqu.chatbubble.chat.notification;

import com.niuqu.chatbubble.service.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

// 通知提示音
public final class NotificationSounds {
    // 私有构造
    private NotificationSounds() {}

    // 播放消息音效
    public static void playChime() {
        play(SoundEvents.NOTE_BLOCK_CHIME, 0.6f, 1.0f);
    }

    // 播放提及音效
    public static void playMention() {
        play(SoundEvents.EXPERIENCE_ORB_PICKUP, 0.25f, 0.25f);
    }

    // 播放指定音效
    private static void play(Object soundRef, float baseVolume, float pitch) {
        NotificationSoundGate.tryPlay(() -> {
            try {
                LocalPlayer player = Minecraft.getInstance().player;
                if (player == null) return;
                SoundEvent sound = resolve(soundRef);
                if (sound == null) return;
                float volume = baseVolume * Services.config().soundVolume() / 100f;
                player.playSound(sound, volume, pitch);
            } catch (Throwable ignored) {
            }
        });
    }

    // 解析音效引用
    private static SoundEvent resolve(Object ref) {
        if (ref instanceof SoundEvent sound) return sound;
        if (ref instanceof Holder<?> holder && holder.value() instanceof SoundEvent sound) return sound;
        return null;
    }
}
