package com.niuqu.chatbubble.render;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

// GUI 绘制跨版本门面
public final class GuiApi {
    private static final int MODE_PIPELINE = 1;
    private static final int MODE_FUNCTION = 2;
    private static final int MODE_SIMPLE = 3;
    private static final int MODE_UV = 4;
    private static final int MODE_PIPELINE_REGION = 5;

    private static final Map<Class<?>, Method> FILLS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> BLURS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Blit> BLITS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Method> HANDLE_BLITS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, java.util.Optional<Method>> TEXTURE_VIEWS = new ConcurrentHashMap<>();
    private static final Map<Class<?>, java.util.Optional<Method>> TEXTURE_SAMPLERS = new ConcurrentHashMap<>();

    private static final Method SET_SHADER_COLOR = findStatic("com.mojang.blaze3d.systems.RenderSystem", "setShaderColor",
            float.class, float.class, float.class, float.class);
    private static final Object GUI_TEXTURED = staticField("net.minecraft.client.renderer.RenderPipelines", "GUI_TEXTURED");
    // 26.4 起 GUI 管线迁移到 GuiPipeline
    private static final Object GUI_TEXTURED_NEW =
        GUI_TEXTURED == null ? staticField("net.minecraft.client.gui.GuiPipeline", "TEXTURED") : null;
    private static final Method GUI_TEXTURED_RENDER_TYPE = findGuiTextured();

    // 禁止实例化
    private GuiApi() {}

    // 填充矩形
    public static void fill(Object g, int x1, int y1, int x2, int y2, int argb) {
        if (g == null) return;
        Method method = FILLS.computeIfAbsent(g.getClass(), GuiApi::findFill);
        invoke(method, g, x1, y1, x2, y2, argb);
    }

    // 绘制纹理区域
    public static void blit(Object g, Object texture, int x, int y, int w, int h,
                            float u, float v, int rw, int rh, int texW, int texH, int argb) {
        if (g == null || texture == null || w <= 0 || h <= 0 || texW <= 0 || texH <= 0) return;
        if (textureView(texture.getClass()) != null) {
            blitHandle(g, texture, x, y, w, h, u, v, rw, rh, texW, texH);
            return;
        }
        Blit blit = BLITS.computeIfAbsent(g.getClass(), GuiApi::resolveBlit);
        if (blit == null) {
            if (LOGGED.putIfAbsent("noblit:" + g.getClass().getName(), Boolean.TRUE) == null) {
                com.niuqu.chatbubble.E33Log.info("[e33chat] no blit method on {}", g.getClass().getName());
            }
            return;
        }
        switch (blit.mode) {
            case MODE_PIPELINE_REGION -> invoke(blit.method, g, blit.first, texture, x, y, u, v, w, h, rw, rh, texW, texH, argb);
            case MODE_PIPELINE, MODE_FUNCTION -> invoke(blit.method, g, blit.first, texture, x, y, u, v, w, h, texW, texH, argb);
            case MODE_SIMPLE -> {
                float a = ((argb >>> 24) & 0xFF) / 255f;
                float r = ((argb >> 16) & 0xFF) / 255f;
                float gg = ((argb >> 8) & 0xFF) / 255f;
                float b = (argb & 0xFF) / 255f;
                boolean tinted = argb != 0xFFFFFFFF && SET_SHADER_COLOR != null;
                if (tinted) invoke(SET_SHADER_COLOR, null, r, gg, b, a);
                try {
                    invoke(blit.method, g, texture, x, y, w, h, u, v, rw, rh, texW, texH);
                } finally {
                    if (tinted) invoke(SET_SHADER_COLOR, null, 1f, 1f, 1f, 1f);
                }
            }
            case MODE_UV -> invoke(blit.method, g, texture, x, y, w, h,
                    u / texW, v / texH, (u + rw) / texW, (v + rh) / texH);
            default -> {
            }
        }
    }

    // 面板模糊，返回是否由上下文直接处理
    public static boolean panelBlur(Object g, int x, int y, int w, int h) {
        if (g == null) return false;
        Method method = BLURS.computeIfAbsent(g.getClass(), GuiApi::findBlur);
        if (method == null) return false;
        try {
            method.invoke(g);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    // 绘制纹理句柄（26.4 起纹理以 GPU 视图提供）
    private static void blitHandle(Object g, Object texture, int x, int y, int w, int h,
                                   float u, float v, int rw, int rh, int texW, int texH) {
        Method blit = HANDLE_BLITS.computeIfAbsent(g.getClass(), GuiApi::findHandleBlit);
        if (blit == null) {
            if (LOGGED.putIfAbsent("nohandleblit:" + g.getClass().getName(), Boolean.TRUE) == null) {
                com.niuqu.chatbubble.E33Log.info("[e33chat] no handle blit on {}", g.getClass().getName());
            }
            return;
        }
        try {
            Object view = textureView(texture.getClass()).invoke(texture);
            Object sampler = textureSampler(texture.getClass()).invoke(texture);
            // 26.4 该重载坐标为 x0,y0,x1,y1，UV 顺序为 u0,u1,v0,v1
            invoke(blit, g, view, sampler, x, y, x + w, y + h,
                u / texW, (u + rw) / texW, v / texH, (v + rh) / texH);
        } catch (Throwable t) {
            if (LOGGED.putIfAbsent("handleblit:" + texture.getClass().getName(), Boolean.TRUE) == null) {
                com.niuqu.chatbubble.E33Log.info("[e33chat] handle blit failed: {}", t.toString());
            }
        }
    }

    // 查找纹理视图访问器
    private static Method textureView(Class<?> type) {
        return TEXTURE_VIEWS.computeIfAbsent(type, t -> java.util.Optional.ofNullable(findNoArg(t, "textureView")))
            .orElse(null);
    }

    // 查找纹理采样器访问器
    private static Method textureSampler(Class<?> type) {
        return TEXTURE_SAMPLERS.computeIfAbsent(type, t -> java.util.Optional.ofNullable(findNoArg(t, "sampler")))
            .orElse(null);
    }

    // 查找纹理句柄绘制方法
    private static Method findHandleBlit(Class<?> type) {
        for (Method m : type.getMethods()) {
            if (!"blit".equals(m.getName())) continue;
            Class<?>[] p = m.getParameterTypes();
            if (p.length != 10) continue;
            if (!"GpuTextureView".equals(p[0].getSimpleName()) || !"GpuSampler".equals(p[1].getSimpleName())) continue;
            if (p[2] == int.class && p[3] == int.class && p[4] == int.class && p[5] == int.class
                && p[6] == float.class && p[7] == float.class && p[8] == float.class && p[9] == float.class) {
                return m;
            }
        }
        return null;
    }

    // 查找无参方法
    private static Method findNoArg(Class<?> type, String name) {
        try {
            return type.getMethod(name);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 查找填充方法
    private static Method findFill(Class<?> type) {
        try {
            return type.getMethod("fill", int.class, int.class, int.class, int.class, int.class);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 查找模糊方法
    private static Method findBlur(Class<?> type) {
        for (String name : new String[]{"blurBeforeThisStratum", "applyBlur"}) {
            try {
                Method method = type.getMethod(name);
                if (method.getParameterCount() == 0) return method;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    // 解析纹理绘制方式
    private static Blit resolveBlit(Class<?> type) {
        Method pipelineRegion = null;
        Method pipeline = null;
        Method function = null;
        Method simple = null;
        Method uv = null;
        for (Method m : type.getMethods()) {
            if (!"blit".equals(m.getName())) continue;
            Class<?>[] p = m.getParameterTypes();
            if (p.length == 13 && isPipeline(p[0]) && isId(p[1]) && isFloatIntBlit(p, 2)) {
                pipelineRegion = m;
            } else if (p.length == 11 && isPipeline(p[0]) && isId(p[1]) && isFloatIntBlit(p, 2)) {
                pipeline = m;
            } else if (p.length == 11 && p[0] == Function.class && isId(p[1]) && isFloatIntBlit(p, 2)) {
                function = m;
            } else if (p.length == 11 && isId(p[0]) && isIntFloatBlit(p, 1)) {
                simple = m;
            } else if (p.length == 9 && isId(p[0]) && isUvBlit(p, 1)) {
                uv = m;
            }
        }
        Object guiPipeline = GUI_TEXTURED != null ? GUI_TEXTURED : GUI_TEXTURED_NEW;
        if (pipelineRegion != null && guiPipeline != null)
            return new Blit(pipelineRegion, MODE_PIPELINE_REGION, guiPipeline);
        if (pipeline != null && guiPipeline != null) return new Blit(pipeline, MODE_PIPELINE, guiPipeline);
        if (function != null && GUI_TEXTURED_RENDER_TYPE != null) {
            return new Blit(function, MODE_FUNCTION, (Function<Object, Object>) GuiApi::guiTextured);
        }
        if (simple != null) return new Blit(simple, MODE_SIMPLE, null);
        if (uv != null) return new Blit(uv, MODE_UV, null);
        return null;
    }

    // (x,y,u,v,w,h,tw,th,color) 参数模式
    private static boolean isFloatIntBlit(Class<?>[] p, int i) {
        return p[i] == int.class && p[i + 1] == int.class && p[i + 2] == float.class && p[i + 3] == float.class
                && p[i + 4] == int.class && p[i + 5] == int.class && p[i + 6] == int.class && p[i + 7] == int.class
                && p[i + 8] == int.class;
    }

    // (x,y,w,h,u,v,rw,rh,tw,th) 参数模式
    private static boolean isIntFloatBlit(Class<?>[] p, int i) {
        return p[i] == int.class && p[i + 1] == int.class && p[i + 2] == int.class && p[i + 3] == int.class
                && p[i + 4] == float.class && p[i + 5] == float.class && p[i + 6] == int.class && p[i + 7] == int.class
                && p[i + 8] == int.class && p[i + 9] == int.class;
    }

    // (x,y,w,h,u0,v0,u1,v1) 参数模式
    private static boolean isUvBlit(Class<?>[] p, int i) {
        return p[i] == int.class && p[i + 1] == int.class && p[i + 2] == int.class && p[i + 3] == int.class
                && p[i + 4] == float.class && p[i + 5] == float.class && p[i + 6] == float.class && p[i + 7] == float.class;
    }

    // 是否管线类型
    private static boolean isPipeline(Class<?> type) {
        String name = type.getSimpleName();
        return name.equals("RenderPipeline") || name.equals("GuiPipeline");
    }

    // 是否资源标识类型
    private static boolean isId(Class<?> type) {
        String name = type.getSimpleName();
        return name.equals("ResourceLocation") || name.equals("Identifier");
    }

    // 渲染类型工厂
    private static Object guiTextured(Object id) {
        return invoke(GUI_TEXTURED_RENDER_TYPE, null, id);
    }

    // 查找渲染类型工厂
    private static Method findGuiTextured() {
        try {
            return Class.forName("net.minecraft.client.renderer.RenderType")
                    .getMethod("guiTextured", Class.forName("net.minecraft.resources.ResourceLocation"));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static final Map<String, Boolean> LOGGED = new ConcurrentHashMap<>();

    // 反射调用
    private static <T> T invoke(Method method, Object target, Object... args) {
        if (method == null) return null;
        try {
            return (T) method.invoke(target, args);
        } catch (Throwable t) {
            if (LOGGED.putIfAbsent(method.toGenericString(), Boolean.TRUE) == null) {
                Throwable cause = t.getCause() != null ? t.getCause() : t;
                com.niuqu.chatbubble.E33Log.info("[e33chat] invoke failed: {} -> {}", method.toGenericString(), cause.toString());
            }
            return null;
        }
    }

    // 查找静态方法
    private static Method findStatic(String className, String name, Class<?>... params) {
        try {
            return Class.forName(className).getMethod(name, params);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 读取静态字段
    private static Object staticField(String className, String name) {
        try {
            Field field = Class.forName(className).getField(name);
            return field.get(null);
        } catch (Throwable ignored) {
            return null;
        }
    }

    // 纹理绘制方案
    private record Blit(Method method, int mode, Object first) {}
}
