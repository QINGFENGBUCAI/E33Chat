package com.niuqu.chatbubble.compat;

import com.mojang.blaze3d.platform.NativeImage;
import com.niuqu.chatbubble.service.TextureRegistrar;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

// 纹理注册与渲染线程调度适配实现（反射兼容各版本纹理 API 差异）
public final class TextureRegistrarImpl implements TextureRegistrar {
    // 单例
    public static final TextureRegistrarImpl INSTANCE = new TextureRegistrarImpl();

    // 资源标识类型：1.21.x 及以下为 ResourceLocation，26.x 为 Identifier
    private static final Class<?> LOCATION_TYPE = findClass("net.minecraft.resources.Identifier", "net.minecraft.resources.ResourceLocation");
    private static final Method LOCATION_PARSE = findMethod(LOCATION_TYPE, "parse", String.class);
    private static final Constructor<?> LOCATION_CONSTRUCTOR = findConstructor(LOCATION_TYPE, String.class);
    // 动态纹理构造：1.21.5+ 需要调试名称
    private static final Constructor<?> TEXTURE_CONSTRUCTOR = findTextureConstructor();
    // 旧版注册入口
    private static final Method REGISTER = findRegister();
    private static final Method RELEASE = findMethod(TextureManager.class, "release", LOCATION_TYPE);
    // 26.4 起纹理改为 GPU 资源，由图片直接创建
    private static final Method CREATE_IMAGE_TEXTURE = REGISTER == null
        ? findMethod(findClassOrNull("net.minecraft.client.renderer.texture.TextureResources"),
            "from2dImage", Supplier.class, NativeImage.class)
        : null;
    // GPU 纹理自建链路：原版 from2dImage 提交了上传指令却未提交编码器，需自行 submit
    private static final Method GET_DEVICE = findStaticMethod("com.mojang.blaze3d.systems.RenderSystem", "getDevice");
    private static final Method GET_SAMPLER_CACHE = findStaticMethod("com.mojang.blaze3d.systems.RenderSystem", "getSamplerCache");
    private static final Method GET_REPEAT_SAMPLER = findMethod(
        findClassOrNull("com.mojang.blaze3d.systems.SamplerCache"), "getRepeat",
        findClassOrNull("com.mojang.renderpearl.api.textures.FilterMode"));
    private static final Method CREATE_GPU_TEXTURE = findMethod(
        findClassOrNull("com.mojang.renderpearl.api.device.GpuDevice"), "createTexture",
        Supplier.class, int.class, findClassOrNull("com.mojang.renderpearl.api.GpuFormat"),
        int.class, int.class, int.class, int.class);
    private static final Method CREATE_GPU_VIEW = findMethod(
        findClassOrNull("com.mojang.renderpearl.api.device.GpuDevice"), "createTextureView",
        findClassOrNull("com.mojang.renderpearl.api.textures.GpuTexture"));
    private static final Method CREATE_ENCODER = findMethod(
        findClassOrNull("com.mojang.renderpearl.api.device.GpuDevice"), "createCommandEncoder");
    private static final Method WRITE_GPU_TEXTURE = findMethod(NativeImage.class, "writeToGpuTexture",
        findClassOrNull("com.mojang.renderpearl.api.commands.CommandEncoder"),
        findClassOrNull("com.mojang.renderpearl.api.textures.GpuTexture"));
    private static final Method SUBMIT_ENCODER = findMethod(
        findClassOrNull("com.mojang.renderpearl.api.commands.CommandEncoder"), "submit");
    private static final Constructor<?> GPU_HANDLE_CONSTRUCTOR = findConstructor(
        findClassOrNull("net.minecraft.client.renderer.texture.TextureResources"),
        findClassOrNull("com.mojang.renderpearl.api.textures.GpuTexture"),
        findClassOrNull("com.mojang.renderpearl.api.textures.GpuTextureView"),
        findClassOrNull("com.mojang.renderpearl.api.textures.GpuSampler"));
    private static final Object GPU_FORMAT_RGBA8 = findEnumConstant("com.mojang.renderpearl.api.GpuFormat", "RGBA8_UNORM");
    private static final Object FILTER_NEAREST = findEnumConstant("com.mojang.renderpearl.api.textures.FilterMode", "NEAREST");
    // 自建链路是否可用
    private static final boolean GPU_UPLOAD_READY = GET_DEVICE != null && GET_SAMPLER_CACHE != null
        && GET_REPEAT_SAMPLER != null && CREATE_GPU_TEXTURE != null && CREATE_GPU_VIEW != null
        && CREATE_ENCODER != null && WRITE_GPU_TEXTURE != null && SUBMIT_ENCODER != null
        && GPU_HANDLE_CONSTRUCTOR != null && GPU_FORMAT_RGBA8 != null && FILTER_NEAREST != null;

    // 已注册纹理（旧版存资源标识，26.4 存纹理句柄）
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
                Object handle;
                if (REGISTER != null) {
                    handle = location(key);
                    REGISTER.invoke(minecraft.getTextureManager(), handle, createDynamicTexture(key, image));
                } else if (GPU_UPLOAD_READY) {
                    handle = createGpuHandle(key, image);
                } else if (CREATE_IMAGE_TEXTURE != null) {
                    handle = CREATE_IMAGE_TEXTURE.invoke(null, (Supplier<String>) () -> key, image);
                } else {
                    image.close();
                    return;
                }
                textures.put(key, handle);
            } catch (Throwable t) {
                image.close();
                com.niuqu.chatbubble.E33Log.info("[e33chat] texture register failed for {}: {}", key, t.toString());
            }
        });
    }

    @Override
    public void release(String key) {
        if (key == null) return;
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.execute(() -> {
            Object handle = textures.remove(key);
            if (handle == null) return;
            try {
                if (RELEASE != null && LOCATION_TYPE.isInstance(handle)) {
                    RELEASE.invoke(minecraft.getTextureManager(), handle);
                    return;
                }
                Method close = findMethod(handle.getClass(), "close");
                if (close != null) close.invoke(handle);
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

    // 自建 GPU 纹理并提交上传指令
    private static Object createGpuHandle(String key, NativeImage image) throws Exception {
        Object device = GET_DEVICE.invoke(null);
        Object samplerCache = GET_SAMPLER_CACHE.invoke(null);
        Object sampler = GET_REPEAT_SAMPLER.invoke(samplerCache, FILTER_NEAREST);
        Object texture = CREATE_GPU_TEXTURE.invoke(device, (Supplier<String>) () -> key, 5,
            GPU_FORMAT_RGBA8, image.getWidth(), image.getHeight(), 1, 1);
        Object view = CREATE_GPU_VIEW.invoke(device, texture);
        Object encoder = CREATE_ENCODER.invoke(device);
        WRITE_GPU_TEXTURE.invoke(image, encoder, texture);
        SUBMIT_ENCODER.invoke(encoder);
        return GPU_HANDLE_CONSTRUCTOR.newInstance(texture, view, sampler);
    }

    // 创建动态纹理实例
    private static Object createDynamicTexture(String key, NativeImage image) throws Exception {
        if (TEXTURE_CONSTRUCTOR == null) throw new IllegalStateException("DynamicTexture is unavailable");
        if (TEXTURE_CONSTRUCTOR.getParameterCount() == 2) {
            return TEXTURE_CONSTRUCTOR.newInstance((Supplier<String>) () -> key, image);
        }
        return TEXTURE_CONSTRUCTOR.newInstance(image);
    }

    // 由纹理键生成资源标识
    private static Object location(String key) throws Exception {
        if (LOCATION_PARSE != null) return LOCATION_PARSE.invoke(null, key);
        return LOCATION_CONSTRUCTOR.newInstance(key);
    }

    // 查找旧版纹理注册入口
    private static Method findRegister() {
        Class<?> abstractTexture = findClassOrNull("net.minecraft.client.renderer.texture.AbstractTexture");
        if (abstractTexture != null) {
            Method direct = findMethod(TextureManager.class, "register", LOCATION_TYPE, abstractTexture);
            if (direct != null) return direct;
        }
        for (Method method : TextureManager.class.getMethods()) {
            Class<?>[] params = method.getParameterTypes();
            if (!"register".equals(method.getName()) || params.length != 2) continue;
            if (params[0].isAssignableFrom((Class<?>) LOCATION_TYPE)) return method;
        }
        return null;
    }

    private static Class<?> findClass(String... names) {
        Class<?> type = Reflect.classNamed(names);
        if (type == null) throw new IllegalStateException("No resource location class found");
        return type;
    }

    private static Class<?> findClassOrNull(String name) {
        return Reflect.classOrNull(name);
    }

    private static Method findMethod(Class<?> owner, String name, Class<?>... params) {
        return Reflect.publicMethod(owner, name, params);
    }

    // 查找静态方法
    private static Method findStaticMethod(String className, String name, Class<?>... params) {
        return findMethod(findClassOrNull(className), name, params);
    }

    // 读取枚举常量
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object findEnumConstant(String className, String constant) {
        Class<?> type = findClassOrNull(className);
        if (type == null || !type.isEnum()) return null;
        try {
            return Enum.valueOf((Class<Enum>) type, constant);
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
        Class<?> type = findClassOrNull("net.minecraft.client.renderer.texture.DynamicTexture");
        if (type == null) return null;
        Constructor<?> constructor = findConstructor(type, Supplier.class, NativeImage.class);
        if (constructor != null) return constructor;
        return findConstructor(type, NativeImage.class);
    }
}
