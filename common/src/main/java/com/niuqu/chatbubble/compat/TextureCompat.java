package com.niuqu.chatbubble.compat;

import com.mojang.blaze3d.platform.NativeImage;

import java.lang.reflect.Constructor;
import java.util.function.Supplier;

// 纹理创建版本适配
public final class TextureCompat {
    // 禁止外部实例化
    private TextureCompat() {}

    // 创建纹理对象
    public static Object create(String name, NativeImage image) {
        try {
            Class<?> type = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
            try {
                Constructor<?> ctor = type.getConstructor(Supplier.class, NativeImage.class);
                return ctor.newInstance((Supplier<String>) () -> name, image);
            } catch (NoSuchMethodException ignored) {
            }
            Constructor<?> ctor = type.getConstructor(NativeImage.class);
            return ctor.newInstance(image);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
