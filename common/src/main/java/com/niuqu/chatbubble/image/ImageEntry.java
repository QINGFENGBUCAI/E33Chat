package com.niuqu.chatbubble.image;
import com.niuqu.chatbubble.service.Services;

// 图片加载状态条目
public final class ImageEntry {
    public enum State { LOADING, LOADED, FAILED }

    private final String url;
    private volatile State state = State.LOADING;
    private volatile String textureKey;
    private volatile int width;
    private volatile int height;
    private volatile String failure;
    private volatile long failedAtMillis;

    // 构造条目
    ImageEntry(String url) {
        this.url = url;
    }

    // 取图片地址
    public String url() { return url; }
    // 取加载状态
    public State state() { return state; }
    // 取纹理键
    public String textureKey() { return textureKey; }
    // 取渲染可用的纹理标识
    public Object textureId() { return textureKey == null ? null : Services.textureId(textureKey); }
    // 取图片宽度
    public int width() { return width; }
    // 取图片高度
    public int height() { return height; }
    // 取失败原因
    public String failure() { return failure; }
    // 取失败时间
    public long failedAtMillis() { return failedAtMillis; }

    // 标记加载完成
    synchronized void markLoaded(String key, int width, int height) {
        this.textureKey = key;
        this.width = width;
        this.height = height;
        this.state = State.LOADED;
        ImageLoader.VERSION.incrementAndGet();
    }

    // 标记加载失败
    synchronized void markFailed(String reason) {
        this.failure = reason;
        this.state = State.FAILED;
        this.failedAtMillis = System.currentTimeMillis();
        ImageLoader.VERSION.incrementAndGet();
    }
}
