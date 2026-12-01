package com.niuqu.chatbubble.render;

import com.mojang.authlib.GameProfile;
import com.niuqu.chatbubble.service.Identifiers;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// 玩家皮肤解析
public final class SkinResolver {
    // 私有构造
    private SkinResolver() {}

    private static final int CACHE_CAP = 1024;
    private static final UUID NIL_UUID = new UUID(0, 0);

    private static final float OFFLINE_LEVEL = 0.45f;
    private static final float OFFLINE_ALPHA = 0.8f;

    private static final float FACE_U = 8f;
    private static final float FACE_V = 8f;
    private static final float HAT_U = 40f;
    private static final float HAT_V = 8f;
    private static final int HEAD_PX = 8;
    private static final int SKIN_PX = 64;

    private static final Map<UUID, Object> byUuid = newLru();
    private static final Map<String, Object> byName = newLru();
    private static final Map<String, String> NAME_KEY_CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    // 预加载任务记录
    private record Prewarm(UUID uuid, String name) {}
    private static final java.util.Queue<Prewarm> PREWARM_QUEUE =
        new java.util.concurrent.ConcurrentLinkedQueue<>();

    // 入队预加载皮肤
    public static void enqueuePrewarm(UUID uuid, String name) {
        if (uuid == null || uuid.equals(NIL_UUID) || name == null || name.isEmpty()) return;
        PREWARM_QUEUE.offer(new Prewarm(uuid, name));
    }

    // 逐帧处理预加载
    public static void tickPrewarm() {
        if (PREWARM_QUEUE.isEmpty()) return;
        Object connection = connection();
        int budget = 200;
        Prewarm p;
        while ((p = PREWARM_QUEUE.poll()) != null) {
            if (--budget < 0) { PREWARM_QUEUE.offer(p); return; }
            if (cached(p.uuid(), p.name()) != null) continue;
            if (connection == null) continue;
            Object info = playerInfo(connection, p.uuid(), p.name());
            if (info == null) continue;
            Object tex = entrySkin(info);
            remember(p.uuid(), p.name(), tex);
            if (isPlaceholder(tex)) PREWARM_QUEUE.offer(p);
        }
    }

    // 创建 LRU 缓存
    private static <K> Map<K, Object> newLru() {
        return new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Object> eldest) {
                return size() > CACHE_CAP;
            }
        };
    }

    private static final java.util.regex.Pattern SECTION_CODE =
        java.util.regex.Pattern.compile("§.");

    // 生成名称缓存键
    private static String nameKey(String name) {
        if (name == null) return null;
        String hit = NAME_KEY_CACHE.get(name);
        if (hit != null) return hit.isEmpty() ? null : hit;
        String key = SECTION_CODE.matcher(name).replaceAll("").trim().toLowerCase(Locale.ROOT);
        if (NAME_KEY_CACHE.size() < CACHE_CAP) NAME_KEY_CACHE.put(name, key);
        return key.isEmpty() ? null : key;
    }

    // 是否占位纹理
    private static boolean isPlaceholder(Object tex) {
        if (tex == null) return true;
        String namespace = Identifiers.namespace(tex);
        String path = Identifiers.path(tex);
        return "minecraft".equals(namespace) && path != null && path.startsWith("textures/entity/");
    }

    // 写入皮肤缓存
    private static void remember(UUID uuid, String name, Object tex) {
        if (isPlaceholder(tex)) return;
        if (uuid != null && !uuid.equals(NIL_UUID)) byUuid.put(uuid, tex);
        String key = nameKey(name);
        if (key != null) byName.put(key, tex);
    }

    // 查询皮肤缓存
    private static Object cached(UUID uuid, String name) {
        if (uuid != null && !uuid.equals(NIL_UUID)) {
            Object hit = byUuid.get(uuid);
            if (hit != null) return hit;
        }
        String key = nameKey(name);
        return key != null ? byName.get(key) : null;
    }

    // 判断玩家离线
    public static boolean isOffline(UUID uuid, String name) {
        Object mc = minecraft();
        Object connection = connection();
        if (BlurRenderer.isDisconnecting() || field(mc, "level") == null || connection == null) {
            return false;
        }
        if (uuid != null && !uuid.equals(NIL_UUID)) {
            return playerInfo(connection, uuid, null) == null;
        }
        if (name != null && !name.isEmpty()) {
            Object direct = call(connection, "getPlayerInfo", name);
            if (direct != null) return false;
            Object players = call(connection, "getOnlinePlayers");
            if (players instanceof Iterable<?> iterable) {
                for (Object entry : iterable) {
                    Object profile = call(entry, "getProfile");
                    Object profileName = profile == null ? null : call(profile, "getName");
                    if (profileName == null) profileName = call(profile, "name");
                    if (name.equals(profileName)) return false;
                }
            }
            return true;
        }
        return false;
    }

    // 获取玩家皮肤
    public static Object getSkin(UUID uuid, String name) {
        Object connection = connection();
        if (connection != null && uuid != null && !uuid.equals(NIL_UUID)) {
            Object info = playerInfo(connection, uuid, null);
            if (info != null) {
                Object tex = entrySkin(info);
                if (!isPlaceholder(tex)) {
                    if (!tex.equals(byUuid.get(uuid))) remember(uuid, name, tex);
                    return tex;
                }
                Object hit = cached(uuid, name);
                return hit != null ? hit : tex;
            }
        }
        Object hit = cached(uuid, name);
        if (hit != null) return hit;
        Object resolved = resolveSkin(uuid, name);
        remember(uuid, name, resolved);
        return resolved;
    }

    // 绘制玩家头像
    public static void drawAvatar(Object g, UUID uuid, String name,
                                  int x, int y, int baseSize, int hatSize,
                                  float alpha, boolean offline) {
        if (g == null || alpha <= 0.003f) return;
        Object skin = getSkin(uuid, name);
        if (skin == null) return;
        float level = offline ? OFFLINE_LEVEL : 1f;
        float a = offline ? alpha * OFFLINE_ALPHA : alpha;
        ColoredTextureRenderer.drawWithAlphaGrayscale(g, skin, x, y, baseSize, baseSize,
            FACE_U, FACE_V, HEAD_PX, HEAD_PX, SKIN_PX, SKIN_PX, a, level);
        int hatOff = (hatSize - baseSize) / 2;
        ColoredTextureRenderer.drawWithAlphaGrayscale(g, skin, x - hatOff, y - hatOff, hatSize, hatSize,
            HAT_U, HAT_V, HEAD_PX, HEAD_PX, SKIN_PX, SKIN_PX, a, level);
    }

    // 提取条目皮肤
    private static Object entrySkin(Object info) {
        Object tex = skinTexture(call(info, "getSkin"));
        if (tex != null) return tex;
        tex = skinTexture(call(info, "getSkinTextures"));
        if (tex != null) return tex;
        return call(info, "getSkinTexture");
    }

    // 提取皮肤纹理标识
    private static Object skinTexture(Object skin) {
        if (skin == null) return null;
        String typeName = skin.getClass().getSimpleName();
        if (typeName.contains("ResourceLocation") || typeName.contains("Identifier")) return skin;
        Object body = call(skin, "body");
        if (body != null) {
            Object tex = call(body, "texturePath");
            if (tex != null) return tex;
        }
        Object tex = call(skin, "texturePath");
        if (tex == null) tex = call(skin, "texture");
        return tex;
    }

    private static final java.util.Map<String, Long> RESOLVE_INFLIGHT =
        new java.util.concurrent.ConcurrentHashMap<>();
    private static final long RESOLVE_RETRY_MS = 1_000L;

    // 在线解析皮肤
    private static Object resolveSkin(UUID uuid, String name) {
        Object mc = minecraft();
        UUID id = uuid != null && !uuid.equals(NIL_UUID) ? uuid : NIL_UUID;
        GameProfile profile = newProfile(id, name);
        if (profile != null && name != null && !name.isEmpty()) {
            String key = id + "|" + name;
            Long startedAt = RESOLVE_INFLIGHT.get(key);
            long now = System.currentTimeMillis();
            if (startedAt != null && now - startedAt < RESOLVE_RETRY_MS) {
                return defaultSkin(id, name);
            }
            RESOLVE_INFLIGHT.put(key, now);
            try {
                Object manager = call(mc, "getSkinManager");
                Object loaded = call(manager, "getOrLoad", profile);
                if (loaded instanceof java.util.concurrent.CompletableFuture<?> future) {
                    Object skin = future.get();
                    Object tex = skinTexture(skin);
                    RESOLVE_INFLIGHT.remove(key);
                    if (tex != null) return tex;
                } else {
                    Object insecure = call(manager, "getInsecureSkinLocation", profile);
                    RESOLVE_INFLIGHT.remove(key);
                    if (insecure != null) return insecure;
                }
            } catch (Throwable ignored) {
                RESOLVE_INFLIGHT.remove(key);
            }
        }
        return defaultSkin(id, name);
    }

    // 获取默认皮肤
    private static Object defaultSkin(UUID uuid, String name) {
        Class<?> helper = findClass("net.minecraft.client.resources.DefaultPlayerSkin",
            "net.minecraft.client.util.DefaultSkinHelper");
        if (helper == null) return null;
        GameProfile profile = newProfile(uuid, name);
        if (profile != null) {
            for (Method m : helper.getMethods()) {
                if (!m.getName().equals("get") || m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isInstance(profile)) continue;
                try {
                    Object tex = skinTexture(m.invoke(null, profile));
                    if (tex != null) return tex;
                } catch (Throwable ignored) {
                }
            }
        }
        for (String methodName : new String[]{"getDefaultSkin", "getTexture"}) {
            try {
                Object tex = skinTexture(helper.getMethod(methodName, UUID.class).invoke(null, uuid));
                if (tex != null) return tex;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 构造玩家档案
    private static GameProfile newProfile(UUID uuid, String name) {
        try {
            Constructor<GameProfile> ctor = GameProfile.class.getConstructor(UUID.class, String.class);
            return ctor.newInstance(uuid, name != null ? name : "");
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 取玩家列表条目
    private static Object playerInfo(Object connection, UUID uuid, String name) {
        Object info = uuid == null ? null : call(connection, "getPlayerInfo", uuid);
        if (info == null && name != null) info = call(connection, "getPlayerInfo", name);
        return info;
    }

    // 取网络连接
    private static Object connection() {
        Object mc = minecraft();
        Object connection = call(mc, "getConnection");
        if (connection == null) connection = call(mc, "getNetworkHandler");
        return connection;
    }

    // 取客户端实例
    private static Object minecraft() {
        try {
            return Class.forName("net.minecraft.client.Minecraft").getMethod("getInstance").invoke(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 反射调用无歧义方法
    private static Object call(Object target, String name, Object... args) {
        if (target == null) return null;
        for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            if (!compatible(m.getParameterTypes(), args)) continue;
            try {
                m.setAccessible(true);
                return m.invoke(target, args);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 参数类型兼容判断
    private static boolean compatible(Class<?>[] types, Object[] args) {
        for (int i = 0; i < types.length; i++) {
            Object arg = args[i];
            if (arg == null) {
                if (types[i].isPrimitive()) return false;
            } else if (!boxed(types[i]).isInstance(arg)) {
                return false;
            }
        }
        return true;
    }

    // 装箱类型
    private static Class<?> boxed(Class<?> type) {
        if (!type.isPrimitive()) return type;
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == float.class) return Float.class;
        if (type == double.class) return Double.class;
        if (type == boolean.class) return Boolean.class;
        if (type == short.class) return Short.class;
        if (type == byte.class) return Byte.class;
        if (type == char.class) return Character.class;
        return type;
    }

    // 反射读取字段
    private static Object field(Object target, String name) {
        if (target == null) return null;
        Class<?> cur = target.getClass();
        while (cur != null) {
            try {
                Field f = cur.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (Throwable ignored) {
                cur = cur.getSuperclass();
            }
        }
        return null;
    }

    // 按名称查找类
    private static Class<?> findClass(String... names) {
        for (String name : names) {
            try {
                return Class.forName(name);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
