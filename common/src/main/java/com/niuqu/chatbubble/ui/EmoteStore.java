package com.niuqu.chatbubble.ui;

import com.niuqu.chatbubble.E33Log;
import com.niuqu.chatbubble.compat.GamePaths;
import com.niuqu.chatbubble.image.RasterImageDecoder;
import com.niuqu.chatbubble.service.Services;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 表情文件存储
public final class EmoteStore {
    public static final int EMOTE_MAX = 32;
    private static final List<File> emotes = new ArrayList<>();
    private static final Map<File, Object> textures = new HashMap<>();
    private static int textureSeq;
    private static boolean scanned;

    private EmoteStore() {}

    // 获取表情目录
    public static File dir() {
        return GamePaths.gameDir().resolve("config/e33chat/emotes").toFile();
    }

    // 判断图片文件
    public static boolean isImageFile(File f) {
        if (f == null) return false;
        String n = f.getName().toLowerCase();
        return n.endsWith(".png") || n.endsWith(".jpg") || n.endsWith(".jpeg")
            || n.endsWith(".gif") || n.endsWith(".webp");
    }

    // 刷新表情列表
    public static void refresh() {
        scanned = true;
        emotes.clear();
        File[] files = dir().listFiles();
        if (files != null) {
            for (File f : files) {
                if (isImageFile(f)) emotes.add(f);
            }
            emotes.sort((a, b) -> a.getName().compareToIgnoreCase(b.getName()));
            while (emotes.size() > EMOTE_MAX) emotes.remove(emotes.size() - 1);
        }
        textures.keySet().removeIf(f -> !emotes.contains(f));
    }

    // 获取表情列表
    public static List<File> list() {
        if (!scanned) refresh();
        return emotes;
    }

    // 添加表情文件
    public static boolean add(File f) {
        if (!isImageFile(f)) return false;
        if (emotes.size() >= EMOTE_MAX) return false;
        try {
            File d = dir();
            if (!d.isDirectory() && !d.mkdirs()) return false;
            Files.copy(f.toPath(), new File(d, f.getName()).toPath(), StandardCopyOption.REPLACE_EXISTING);
            refresh();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    // 删除表情文件
    public static boolean remove(File f) {
        if (f.delete()) {
            refresh();
            return true;
        }
        return false;
    }

    // 写入表情图片
    public static boolean addBytes(byte[] png, String name) {
        if (png == null || png.length == 0) return false;
        if (emotes.size() >= EMOTE_MAX) return false;
        try {
            File d = dir();
            if (!d.isDirectory() && !d.mkdirs()) return false;
            String safe = name.replaceAll("[^A-Za-z0-9._-]", "_");
            if (!safe.endsWith(".png")) safe += ".png";
            Files.write(new File(d, safe).toPath(), png);
            refresh();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    // 判断存储已满
    public static boolean isFull() {
        return emotes.size() >= EMOTE_MAX;
    }

    // 获取表情纹理
    public static Object texture(File f) {
        Object id = textures.get(f);
        if (id != null) return id;
        try {
            RasterImageDecoder.DecodedImage dec = RasterImageDecoder.decode(Files.readAllBytes(f.toPath()));
            if (dec == null) {
                E33Log.warn("[e33chat] emote decode failed: {}", f.getName());
                return null;
            }
            String key = "e33chat:emote_" + (textureSeq++);
            Services.registerTexture(key, dec.image());
            Object tex = Services.textureId(key);
            textures.put(f, tex);
            return tex;
        } catch (IOException e) {
            E33Log.warn("[e33chat] emote read failed: {}", f.getName(), e);
            return null;
        }
    }
}
