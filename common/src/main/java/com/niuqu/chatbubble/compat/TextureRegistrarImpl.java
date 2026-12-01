package com.niuqu.chatbubble.compat;

import com.mojang.blaze3d.platform.NativeImage;
import com.niuqu.chatbubble.service.TextureRegistrar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

// 纹理注册与渲染线程调度适配实现（反射兼容 ResourceLocation/Identifier 与构造函数差异）
public final class TextureRegistrarImpl implements TextureRegistrar {
    // 单例
    public static final TextureRegistrarImpl INSTANCE = new TextureRegistrarImpl();

    // 资源标识类型：1.21.x 及以下为 ResourceLocation，26.x 为 Identifier
    private static final Class<?> LOCATION_TYPE = findClass("net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation");
    private static final Method LOCATION_PARSE = findMethod(LOCATION_TYPE, "parse", String.class);
    private static final Constructor<?> LOCATION_CONSTRUCTOR = findConstructor(LOCATION_TYPE, String.class);
    // 动态纹理构造：1.21.5+ 需要调试名称
    private static final Constructor<?> TEXTURE_CONSTRUCTOR = findTextureConstructor();
    private static final Method REGISTER = findMethod(TextureManager.class, "register", LOCATION_TYPE, AbstractTexture.class);
    private static final Method RELEASE = findMethod(TextureManager.class, "release", LOCATION_TYPE);

    // 已注册纹理标识（渲染层使用）
    private final Map<String, Object> textures = new ConcurrentHashMap<>();

    // 禁止外部实例化
    private TextureRegistrarImpl() {}

    @Override
    public void register(String key, NativeImage image) {
        if (key == null || image == null) {
            if (image != null) image.close();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            try {
                Object location = location(key);
                Object texture;
                if (TEXTURE_CONSTRUCTOR.getParameterCount() == 2) {
                    texture = TEXTURE_CONSTRUCTOR.newInstance((Supplier<String>) () -> key, image);
                } else {
                    texture = TEXTURE_CONSTRUCTOR.newInstance(image);
                }
                REGISTER.invoke(minecraft.getTextureManager(), location, texture);
                textures.put(key, location);
            } catch (Throwable t) {
                image.close();
            }
        });
    }

    @Override
    public void release(String key) {
        if (key == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            Object location = textures.remove(key);
            if (location == null) return;
            try {
                RELEASE.invoke(minecraft.getTextureManager(), location);
            } catch (Throwable ignored) {
            }
        });
    }

    @Override
    public Object textureId(String key) {
        return key == null ? null : textures.get(key);
    }

    @Override
    public void execute(Runnable task) {
        Minecraft.getInstance().execute(task);
    }

    // 由纹理键生成资源标识
    private static Object location(String key) throws Exception {
        if (LOCATION_PARSE != null) return LOCATION_PARSE.invoke(null, key);
        return LOCATION_CONSTRUCTOR.newInstance(key);
    }

    private static Class<?> findClass(String... names) {
        for (String name : names) {
            try {
                return Class.forName(name);
            } catch (Throwable ignored) {
            }
        }
        throw new IllegalStateException("No resource location class found");
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        if (owner == null) return null;
        try {
            return owner.getMethod(name, params);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Constructor<?> findConstructor(Class<?> owner, Class<?>... params) {
        if (owner == null) return null;
        try {
            return owner.getConstructor(params);
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Constructor<?> findTextureConstructor() {
        try {
            Class<?> type = Class.forName("net.minecraft.client.renderer.texture.DynamicTexture");
            Constructor<?> constructor = findConstructor(type, Supplier.class, NativeImage.class);
            if (constructor != null) return constructor;
            return findConstructor(type, NativeImage.class);
        } catch (Throwable t) {
            throw new IllegalStateException("DynamicTexture is unavailable", t);
        }
    }
}
