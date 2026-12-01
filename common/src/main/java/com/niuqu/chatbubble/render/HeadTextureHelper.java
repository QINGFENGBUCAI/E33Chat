package com.niuqu.chatbubble.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.niuqu.chatbubble.service.Services;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

// 头像纹理合成工具
public final class HeadTextureHelper {
    private static final Set<String> BLENDED = ConcurrentHashMap.newKeySet();
    private static final MethodHandle GET_PIXEL = resolveGetter();
    private static final MethodHandle SET_PIXEL = resolveSetter();

    // 禁止实例化
    private HeadTextureHelper() {}

    // 提取合成头像
    public static NativeImage extractBlendedHead(NativeImage skin) {
        boolean legacy = skin.getWidth() / 2 == skin.getHeight();
        int xScale = skin.getWidth() / 64;
        int yScale = skin.getHeight() / (legacy ? 32 : 64);
        NativeImage head = new NativeImage(NativeImage.Format.RGBA, 8 * xScale, 8 * yScale, false);
        for (int y = 0; y < head.getHeight(); y++) {
            for (int x = 0; x < head.getWidth(); x++) {
                int faceColor = getPixel(skin, 8 * xScale + x, 8 * yScale + y);
                int hatColor = getPixel(skin, 40 * xScale + x, 8 * yScale + y);
                setPixel(head, x, y, blendColors(faceColor, hatColor));
            }
        }
        return head;
    }

    // 混合两层颜色
    public static int blendColors(int color1, int color2) {
        float a1 = ((color1 >> 24) & 0xFF) / 255f;
        float r1 = ((color1 >> 16) & 0xFF) / 255f;
        float g1 = ((color1 >> 8) & 0xFF) / 255f;
        float b1 = (color1 & 0xFF) / 255f;
        float a2 = ((color2 >> 24) & 0xFF) / 255f;
        float r2 = ((color2 >> 16) & 0xFF) / 255f;
        float g2 = ((color2 >> 8) & 0xFF) / 255f;
        float b2 = (color2 & 0xFF) / 255f;
        float a3 = a2 * a2 + (1 - a2) * a1;
        float r3 = a2 * r2 + (1 - a2) * r1;
        float g3 = a2 * g2 + (1 - a2) * g1;
        float b3 = a2 * b2 + (1 - a2) * b1;
        return (Math.min((int) (a3 * 255f), 255) << 24)
             | (Math.min((int) (r3 * 255f), 255) << 16)
             | (Math.min((int) (g3 * 255f), 255) << 8)
             | Math.min((int) (b3 * 255f), 255);
    }

    // 合成头像纹理键
    public static String blendedKey(String skinLocation) {
        int sep = skinLocation.indexOf(':');
        String path = sep < 0 ? skinLocation : skinLocation.substring(sep + 1);
        return "e33chat:" + path;
    }

    // 是否已注册
    public static boolean isBlended(String skinLocation) {
        return BLENDED.contains(skinLocation);
    }

    // 注册合成头像纹理
    public static void registerBlendedHead(String skinLocation, NativeImage skinImage) {
        if (skinLocation == null || skinImage == null) return;
        int sep = skinLocation.indexOf(':');
        String namespace = sep < 0 ? "minecraft" : skinLocation.substring(0, sep);
        String path = sep < 0 ? skinLocation : skinLocation.substring(sep + 1);
        if ("e33chat".equals(namespace)) return;
        if (!path.startsWith("skins/")) return;
        if (!BLENDED.add(skinLocation)) return;
        try {
            Services.registerTexture(blendedKey(skinLocation), extractBlendedHead(skinImage));
        } catch (RuntimeException ignored) {
        }
    }

    // 读取像素
    private static int getPixel(NativeImage image, int x, int y) {
        try {
            return (int) GET_PIXEL.invoke(image, x, y);
        } catch (Throwable t) {
            throw new IllegalStateException("NativeImage pixel reader unavailable", t);
        }
    }

    // 写入像素
    private static void setPixel(NativeImage image, int x, int y, int color) {
        try {
            SET_PIXEL.invoke(image, x, y, color);
        } catch (Throwable t) {
            throw new IllegalStateException("NativeImage pixel writer unavailable", t);
        }
    }

    // 解析像素读取句柄
    private static MethodHandle resolveGetter() {
        MethodType type = MethodType.methodType(int.class, int.class, int.class);
        for (String name : new String[]{"getPixel", "getPixelRGBA", "getColorArgb", "getPixelColor"}) {
            try {
                return MethodHandles.publicLookup().findVirtual(NativeImage.class, name, type);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    // 解析像素写入句柄
    private static MethodHandle resolveSetter() {
        MethodType type = MethodType.methodType(void.class, int.class, int.class, int.class);
        for (String name : new String[]{"setPixelABGR", "setPixelRGBA", "setColorArgb"}) {
            try {
                return MethodHandles.publicLookup().findVirtual(NativeImage.class, name, type);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }
}
