package com.niuqu.chatbubble.service;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;

// 纹理注册与渲染线程调度（由各版本适配层实现）
public interface TextureRegistrar {
    // 默认实现：不注册纹理，仅释放图像
    TextureRegistrar NONE = new TextureRegistrar() {
        @Override
        public void register(String key, NativeImage image) {
            if (image != null) image.close();
        }

        @Override
        public void release(String key) {}

        @Override
        public Object textureId(String key) { return null; }

        @Override
        public void execute(Runnable task) {
            Minecraft.getInstance().execute(task);
        }
    };

    // 在渲染线程注册纹理，实现接管图像所有权
    void register(String key, NativeImage image);

    // 释放纹理
    void release(String key);

    // 取渲染可用的纹理标识
    Object textureId(String key);

    // 调度到渲染线程
    void execute(Runnable task);
}
