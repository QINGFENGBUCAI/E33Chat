package com.niuqu.chatbubble.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.compat.GamePaths;
import com.niuqu.chatbubble.image.ImageLoader;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;

import java.io.File;
import java.io.FileInputStream;
import java.nio.file.Path;

// 面板背景图片管理
public final class PanelBackground {
    private static final String KEY = "e33chat:panel_bg_custom";

    private static final Object LOCK = new Object();
    private static String loadedKey = null;
    private static boolean registered;
    private static boolean failed;
    private static boolean warnedPath;
    private static boolean missingLogged;
    private static int texW, texH;

    // 私有构造
    private PanelBackground() {}

    // 是否可用
    public static boolean available() {
        return registered && !failed && texW > 0 && texH > 0;
    }

    // 是否加载中
    public static boolean loading() {
        synchronized (LOCK) {
            return loadedKey != null && !loadedKey.isEmpty() && !registered && !failed;
        }
    }

    // 是否加载失败
    public static boolean failed() {
        synchronized (LOCK) {
            return failed;
        }
    }

    // 按需加载背景
    public static void ensureLoaded() {
        String raw = Services.config().panelBgImage();
        String key = raw == null ? "" : raw.trim();
        synchronized (LOCK) {
            if (key.equals(loadedKey)) return;
            unloadLocked();
            loadedKey = key;
            failed = false;
            warnedPath = false;
            if (key.isEmpty()) return;
        }
        File file = resolve(key);
        if (file == null || !file.isFile()) {
            synchronized (LOCK) {
                failed = true;
                if (!warnedPath) {
                    warnedPath = true;
                    E33Log.info("[e33chat] panel background not found: {}", key);
                }
            }
            return;
        }
        final String forKey = key;
        ImageLoader.executor().execute(() -> {
            NativeImage img = null;
            try (FileInputStream in = new FileInputStream(file)) {
                com.niuqu.chatbubble.image.RasterImageDecoder.DecodedImage decoded =
                    com.niuqu.chatbubble.image.RasterImageDecoder.decode(in.readAllBytes());
                if (decoded == null || decoded.image() == null
                    || decoded.width() <= 0 || decoded.height() <= 0) {
                    throw new IllegalStateException("unsupported image");
                }
                img = decoded.image();
                final NativeImage ready = img;
                img = null;
                Services.executeOnRenderThread(() -> apply(forKey, ready));
            } catch (Throwable t) {
                if (img != null) img.close();
                synchronized (LOCK) {
                    failed = true;
                    if (!warnedPath) {
                        warnedPath = true;
                        E33Log.info("[e33chat] panel background load failed: {} -> {}", forKey, t.toString());
                    }
                }
            }
        });
    }

    // 应用背景纹理
    private static void apply(String forKey, NativeImage decoded) {
        synchronized (LOCK) {
            if (!forKey.equals(loadedKey)) {
                decoded.close();
                return;
            }
            try {
                int width = decoded.getWidth();
                int height = decoded.getHeight();
                Services.registerTexture(KEY, decoded);
                texW = width;
                texH = height;
                registered = true;
                failed = false;
                missingLogged = false;
                E33Log.info("[e33chat] panel background ready: {}x{}", width, height);
            } catch (Throwable t) {
                decoded.close();
                failed = true;
                E33Log.info("[e33chat] panel background upload failed: {}", t.toString());
            }
        }
    }

    // 卸载已注册纹理
    private static void unloadLocked() {
        if (registered) {
            try {
                Services.releaseTexture(KEY);
            } catch (Throwable ignored) {
            }
        }
        registered = false;
        texW = 0;
        texH = 0;
    }

    // 解析图片路径
    private static File resolve(String path) {
        try {
            Path p = Path.of(path);
            if (!p.isAbsolute()) {
                p = GamePaths.gameDir().resolve(path);
            }
            return p.toFile();
        } catch (Throwable t) {
            return null;
        }
    }

    // 裁切参数记录
    public record Crop(float centerX, float centerY, float zoom) {
        public static final Crop DEFAULT = new Crop(0.5f, 0.5f, 1f);
    }

    // 解析裁切参数
    public static Crop parseCrop(String raw) {
        if (raw == null || raw.isBlank()) return Crop.DEFAULT;
        String[] parts = raw.trim().split(",");
        if (parts.length != 3) return Crop.DEFAULT;
        try {
            float cx = Float.parseFloat(parts[0].trim());
            float cy = Float.parseFloat(parts[1].trim());
            float zoom = Float.parseFloat(parts[2].trim());
            if (!Float.isFinite(cx) || !Float.isFinite(cy) || !Float.isFinite(zoom)) return Crop.DEFAULT;
            return new Crop(clamp01(cx), clamp01(cy), Math.max(1f, zoom));
        } catch (NumberFormatException e) {
            return Crop.DEFAULT;
        }
    }

    // 格式化裁切参数
    public static String formatCrop(Crop crop) {
        return String.format(java.util.Locale.ROOT, "%.4f,%.4f,%.4f",
            crop.centerX(), crop.centerY(), crop.zoom());
    }

    // 数值归一到零一
    private static float clamp01(float v) {
        return v < 0f ? 0f : (v > 1f ? 1f : v);
    }

    // 计算采样区域
    public static int[] sourceRect(int texW, int texH, int targetW, int targetH, Crop crop) {
        if (texW <= 0 || texH <= 0 || targetW <= 0 || targetH <= 0) return new int[]{0, 0, 1, 1};
        float targetAspect = (float) targetW / targetH;
        float srcW = texW, srcH = texH;
        if ((float) texW / texH > targetAspect) {
            srcW = texH * targetAspect;
        } else {
            srcH = texW / targetAspect;
        }
        float zoom = Math.max(1f, crop.zoom());
        srcW /= zoom;
        srcH /= zoom;
        float minZoom = Math.max(srcW / texW, srcH / texH);
        if (minZoom > 1f) {
            srcW /= minZoom;
            srcH /= minZoom;
        }
        int w = Math.max(1, Math.round(srcW));
        int h = Math.max(1, Math.round(srcH));
        int u = Math.round(crop.centerX() * texW - w / 2f);
        int v = Math.round(crop.centerY() * texH - h / 2f);
        u = Math.max(0, Math.min(u, texW - w));
        v = Math.max(0, Math.min(v, texH - h));
        return new int[]{u, v, w, h};
    }

    // 背景图片宽度
    public static int imageWidth() { return texW; }
    // 背景图片高度
    public static int imageHeight() { return texH; }

    // 背景纹理标识
    public static Object textureId() { return available() ? Services.textureId(KEY) : null; }

    private static volatile float lastAspect = 0.4f;
    // 上次目标宽高比
    public static float lastTargetAspect() { return lastAspect; }

    // 绘制面板背景
    public static void draw(Object g, int x, int y, int w, int h, float alpha) {
        if (w > 0 && h > 0) lastAspect = (float) w / h;
        if (!available() || w <= 0 || h <= 0 || alpha <= 0.003f) return;
        Object id = textureId();
        if (id == null) {
            if (!missingLogged) {
                missingLogged = true;
                E33Log.info("[e33chat] panel background texture missing ({})", KEY);
            }
            return;
        }
        int[] src = cachedSourceRect(texW, texH, w, h, Services.config().panelBgCrop());
        ColoredTextureRenderer.drawWithAlpha(
            g, id, x, y, w, h, src[0], src[1], src[2], src[3], texW, texH, alpha);
    }

    private static String lastCropRaw;
    private static int lastSrcW, lastSrcH, lastSrcTexW, lastSrcTexH;
    private static int[] lastSrcRect = {0, 0, 1, 1};

    // 获取缓存采样区域
    private static int[] cachedSourceRect(int texWidth, int texHeight, int w, int h, String rawCrop) {
        String crop = rawCrop == null ? "" : rawCrop;
        if (lastSrcRect != null && crop.equals(lastCropRaw)
                && w == lastSrcW && h == lastSrcH
                && texWidth == lastSrcTexW && texHeight == lastSrcTexH) {
            return lastSrcRect;
        }
        int[] src = sourceRect(texWidth, texHeight, w, h, parseCrop(crop));
        lastCropRaw = crop;
        lastSrcW = w;
        lastSrcH = h;
        lastSrcTexW = texWidth;
        lastSrcTexH = texHeight;
        lastSrcRect = src;
        return src;
    }
}
