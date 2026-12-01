package com.niuqu.chatbubble.texture;

import com.niuqu.chatbubble.render.GuiApi;

// 彩色纹理绘制工具
public final class ColoredTextureRenderer {
    // 禁止实例化
    private ColoredTextureRenderer() {}

    // 按透明度绘制纹理
    public static void drawWithAlpha(Object g, Object tex,
                                     int x, int y, int w, int h, float alpha) {
        if (w <= 0 || h <= 0 || alpha <= 0.003f) return;
        GuiApi.blit(g, tex, x, y, w, h, 0f, 0f, 1, 1, 1, 1, pack(1f, 1f, 1f, alpha));
    }

    // 按颜色绘制纹理
    public static void drawTinted(Object g, Object tex,
                                  int x, int y, int w, int h, int argb) {
        if (w <= 0 || h <= 0) return;
        GuiApi.blit(g, tex, x, y, w, h, 0f, 0f, 1, 1, 1, 1, argb);
    }

    // 按区域绘制纹理
    public static void drawWithAlpha(Object g, Object tex,
                                     int x, int y, int w, int h,
                                     float u, float v, int regionW, int regionH,
                                     int texW, int texH, float alpha) {
        drawWithAlphaTinted(g, tex, x, y, w, h, u, v, regionW, regionH, texW, texH, alpha, 1f, 1f, 1f);
    }

    // 灰度透明度绘制
    public static void drawWithAlphaGrayscale(Object g, Object tex,
                                              int x, int y, int w, int h,
                                              float u, float v, int regionW, int regionH,
                                              int texW, int texH, float alpha, float grayLevel) {
        drawWithAlphaTinted(g, tex, x, y, w, h, u, v, regionW, regionH, texW, texH, alpha, grayLevel, grayLevel, grayLevel);
    }

    // 混合色绘制纹理
    private static void drawWithAlphaTinted(Object g, Object tex,
                                            int x, int y, int w, int h,
                                            float u, float v, int regionW, int regionH,
                                            int texW, int texH, float alpha,
                                            float r, float gr, float b) {
        if (w <= 0 || h <= 0 || alpha <= 0.003f) return;
        GuiApi.blit(g, tex, x, y, w, h, u, v, regionW, regionH, texW, texH, pack(r, gr, b, alpha));
    }

    // 打包颜色为ARGB
    private static int pack(float r, float g, float b, float a) {
        int ai = Math.round(Math.max(0f, Math.min(1f, a)) * 255f);
        int ri = Math.round(Math.max(0f, Math.min(1f, r)) * 255f);
        int gi = Math.round(Math.max(0f, Math.min(1f, g)) * 255f);
        int bi = Math.round(Math.max(0f, Math.min(1f, b)) * 255f);
        return (ai << 24) | (ri << 16) | (gi << 8) | bi;
    }
}
