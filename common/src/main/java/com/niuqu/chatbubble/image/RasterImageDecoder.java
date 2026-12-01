package com.niuqu.chatbubble.image;
import com.niuqu.chatbubble.E33Log;
import com.mojang.blaze3d.platform.NativeImage;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

// 位图解码工具
public final class RasterImageDecoder {
    public static final int MAX_DIMENSION = 4096;

    // 像素写入句柄，兼容 setPixelABGR / setPixelRGBA
    private static final MethodHandle SET_PIXEL = resolveSetter();

    public record DecodedImage(NativeImage image, int width, int height) {}

    // 禁止实例化
    private RasterImageDecoder() {}

    // 解析像素写入方法
    private static MethodHandle resolveSetter() {
        MethodType type = MethodType.methodType(void.class, int.class, int.class, int.class);
        for (String name : new String[]{"setPixelABGR", "setPixelRGBA", "setPixel"}) {
            try {
                return MethodHandles.publicLookup().findVirtual(NativeImage.class, name, type);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    // 写入单个像素
    private static void setPixel(NativeImage image, int x, int y, int color) {
        try {
            SET_PIXEL.invokeExact(image, x, y, color);
        } catch (Throwable t) {
            throw new IllegalStateException("NativeImage pixel writer unavailable", t);
        }
    }

    // 解码为原生图像
    public static DecodedImage decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        try {
            if (bytes.length > 8 && (bytes[0] & 0xFF) == 0x89 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
                NativeImage img = NativeImage.read(new ByteArrayInputStream(bytes));
                if (img == null) return null;
                return new DecodedImage(img, img.getWidth(), img.getHeight());
            }
            DecodedImage viaImageIo = decodeWithImageIo(bytes);
            if (viaImageIo != null) return viaImageIo;
            DecodedImage viaStb = decodeWithStb(bytes);
            if (viaStb != null) return viaStb;
            ensureWebpReader();
            return decodeWithImageIo(bytes);
        } catch (Throwable t) {
            E33Log.debug("[e33chat] image decode failed: {}", t.toString());
            return null;
        }
    }

    // 使用 ImageIO 解码
    private static DecodedImage decodeWithImageIo(byte[] bytes) {
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) return null;
            ImageReader reader = readers.next();
            try {
                reader.setInput(in, true, true);
                int w = reader.getWidth(0);
                int h = reader.getHeight(0);
                if (w <= 0 || h <= 0 || w > MAX_DIMENSION || h > MAX_DIMENSION) return null;
                BufferedImage bi;
                try {
                    bi = reader.read(0);
                } catch (Throwable t) {
                    return null;
                }
                if (bi == null) return null;
                return new DecodedImage(fromBufferedImage(bi), bi.getWidth(), bi.getHeight());
            } finally {
                reader.dispose();
            }
        } catch (Throwable t) {
            return null;
        }
    }

    // 使用 stb_image 解码其余格式（如 WebP）
    private static DecodedImage decodeWithStb(byte[] bytes) {
        Object buffer = null;
        Object pixels = null;
        try {
            Class<?> stb = Class.forName("org.lwjgl.stb.STBImage");
            Class<?> mem = Class.forName("org.lwjgl.system.MemoryUtil");
            buffer = mem.getMethod("memAlloc", int.class).invoke(null, bytes.length);
            ((java.nio.ByteBuffer) buffer).put(bytes).flip();
            int[] w = {0}, h = {0}, comp = {0};
            pixels = stb.getMethod("stbi_load_from_memory", java.nio.ByteBuffer.class,
                int[].class, int[].class, int[].class, int.class)
                .invoke(null, buffer, w, h, comp, 4);
            if (pixels == null || w[0] <= 0 || h[0] <= 0) {
                return null;
            }
            if (w[0] > MAX_DIMENSION || h[0] > MAX_DIMENSION) return null;
            java.nio.ByteBuffer px = (java.nio.ByteBuffer) pixels;
            NativeImage out = new NativeImage(NativeImage.Format.RGBA, w[0], h[0], false);
            for (int y = 0; y < h[0]; y++) {
                for (int x = 0; x < w[0]; x++) {
                    int i = (y * w[0] + x) * 4;
                    int r = px.get(i) & 0xFF;
                    int g = px.get(i + 1) & 0xFF;
                    int b = px.get(i + 2) & 0xFF;
                    int a = px.get(i + 3) & 0xFF;
                    setPixel(out, x, y, (a << 24) | (b << 16) | (g << 8) | r);
                }
            }
            return new DecodedImage(out, w[0], h[0]);
        } catch (Throwable t) {
            E33Log.debug("[e33chat] stb decode failed: {}", t.toString());
            return null;
        } finally {
            try {
                if (pixels != null) {
                    Class.forName("org.lwjgl.stb.STBImage").getMethod("stbi_image_free",
                        java.nio.ByteBuffer.class).invoke(null, pixels);
                }
            } catch (Throwable ignored) {
            }
            try {
                if (buffer != null) {
                    Class.forName("org.lwjgl.system.MemoryUtil").getMethod("memFree",
                        java.nio.ByteBuffer.class).invoke(null, buffer);
                }
            } catch (Throwable ignored) {
            }
        }
    }

    // 注册 TwelveMonkeys WebP 读取器（仅首次）
    private static boolean webpReaderTried;

    private static synchronized void ensureWebpReader() {
        if (webpReaderTried) return;
        webpReaderTried = true;
        try {
            Class<?> spiType = Class.forName("com.twelvemonkeys.imageio.plugins.webp.WebPImageReaderSpi");
            Object spi = spiType.getDeclaredConstructor().newInstance();
            Class<?> registryType = Class.forName("javax.imageio.spi.IIORegistry");
            Object registry = registryType.getMethod("getDefaultInstance").invoke(null);
            for (java.lang.reflect.Method m : registryType.getMethods()) {
                if (!"registerServiceProvider".equals(m.getName()) || m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isInstance(spi)) continue;
                m.invoke(registry, spi);
                return;
            }
        } catch (Throwable t) {
            E33Log.debug("[e33chat] webp reader unavailable: {}", t.toString());
        }
    }

    // 转为原生图像
    public static NativeImage fromBufferedImage(BufferedImage bi) {
        int w = bi.getWidth();
        int h = bi.getHeight();
        NativeImage out = new NativeImage(NativeImage.Format.RGBA, w, h, false);
        int[] argb = bi.getRGB(0, 0, w, h, null, 0, w);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int c = argb[y * w + x];
                int abgr = (c & 0xFF00FF00) | ((c & 0x00FF0000) >> 16) | ((c & 0x000000FF) << 16);
                setPixel(out, x, y, abgr);
            }
        }
        return out;
    }
}
