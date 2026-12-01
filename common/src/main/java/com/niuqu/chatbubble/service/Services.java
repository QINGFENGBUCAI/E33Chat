package com.niuqu.chatbubble.service;
import com.mojang.authlib.GameProfile;
import com.niuqu.chatbubble.config.ChatBubbleConfig;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import java.util.UUID;

// 公共逻辑访问加载器能力的统一入口
public final class Services {
    private static volatile ConfigProvider configProvider = ChatBubbleConfig::defaults;
    private static volatile ProfileResolver profileResolver = new ReflectiveProfileResolver();
    private static volatile TextCodec textCodec = TextCodec.NONE;
    private static volatile ClickValueReader clickValueReader = ClickValueReader.REFLECTIVE;
    private static volatile SkinPrewarmer skinPrewarmer = SkinPrewarmer.NONE;
    private static volatile TextureRegistrar textureRegistrar = TextureRegistrar.NONE;
    private static volatile HoverReader hoverReader = HoverReader.REFLECTIVE;
    private static volatile MediaNetwork mediaNetwork = MediaNetwork.NONE;
    private static volatile MediaServerNetwork mediaServerNetwork = MediaServerNetwork.NONE;
    private static volatile QuoteNetwork quoteNetwork = QuoteNetwork.NONE;
    private static volatile ChatNetwork chatNetwork = ChatNetwork.NONE;

    // 禁止实例化
    private Services() {}

    // 取当前配置
    public static ChatBubbleConfig config() {
        return configProvider.config();
    }

    // 注册配置提供者
    public static void setConfigProvider(ConfigProvider provider) {
        if (provider != null) configProvider = provider;
    }

    // 保存配置
    public static void saveConfig(ChatBubbleConfig config) {
        configProvider.save(config);
    }

    // 取玩家名称
    public static String profileName(GameProfile profile) {
        return profileResolver.name(profile);
    }

    // 取玩家标识
    public static UUID profileId(GameProfile profile) {
        return profileResolver.id(profile);
    }

    // 注册玩家档案解析器
    public static void setProfileResolver(ProfileResolver resolver) {
        if (resolver != null) profileResolver = resolver;
    }

    // 序列化文本组件
    public static String toJson(Component text) {
        return textCodec.toJson(text);
    }

    // 反序列化文本组件
    public static Component fromJson(String json) {
        return textCodec.fromJson(json);
    }

    // 注册文本序列化实现
    public static void setTextCodec(TextCodec codec) {
        if (codec != null) textCodec = codec;
    }

    // 取点击事件的字符串值
    public static String clickValue(ClickEvent click) {
        return clickValueReader.clickValue(click);
    }

    // 是否为建议命令点击事件
    public static boolean isSuggestClick(ClickEvent click) {
        return ClickValueReader.isSuggestCommand(click);
    }

    // 取点击行为名
    public static String clickAction(ClickEvent click) {
        return ClickValueReader.actionName(click);
    }

    // 注册点击事件取值实现
    public static void setClickValueReader(ClickValueReader reader) {
        if (reader != null) clickValueReader = reader;
    }

    // 预热玩家皮肤
    public static void enqueueSkinPrewarm(UUID uuid, String name) {
        skinPrewarmer.enqueue(uuid, name);
    }

    // 注册皮肤预热实现
    public static void setSkinPrewarmer(SkinPrewarmer prewarmer) {
        if (prewarmer != null) skinPrewarmer = prewarmer;
    }

    // 注册纹理（实现接管图像所有权）
    public static void registerTexture(String key, com.mojang.blaze3d.platform.NativeImage image) {
        textureRegistrar.register(key, image);
    }

    // 释放纹理
    public static void releaseTexture(String key) {
        textureRegistrar.release(key);
    }

    // 取渲染可用的纹理标识
    public static Object textureId(String key) {
        return textureRegistrar.textureId(key);
    }

    // 调度到渲染线程
    public static void executeOnRenderThread(Runnable task) {
        textureRegistrar.execute(task);
    }

    // 注册纹理管理器
    public static void setTextureRegistrar(TextureRegistrar registrar) {
        if (registrar != null) textureRegistrar = registrar;
    }

    // 取悬停行为名
    public static String hoverActionName(HoverEvent hover) {
        return hoverReader.actionName(hover);
    }

    // 取悬停show_text内容
    public static Component hoverShowText(HoverEvent hover) {
        return hoverReader.showText(hover);
    }

    // 取悬停原始值
    public static Object hoverValue(HoverEvent hover) {
        return hoverReader.value(hover);
    }

    // 注册悬停读取实现
    public static void setHoverReader(HoverReader reader) {
        if (reader != null) hoverReader = reader;
    }

    // 取媒体网络实现
    public static MediaNetwork media() {
        return mediaNetwork;
    }

    // 注册媒体网络实现
    public static void setMediaNetwork(MediaNetwork network) {
        if (network != null) mediaNetwork = network;
    }

    // 取服务端媒体回包实现
    public static MediaServerNetwork mediaServer() {
        return mediaServerNetwork;
    }

    // 注册服务端媒体回包实现
    public static void setMediaServerNetwork(MediaServerNetwork network) {
        if (network != null) mediaServerNetwork = network;
    }

    // 取引用消息网络实现
    public static QuoteNetwork quoteNetwork() {
        return quoteNetwork;
    }

    // 注册引用消息网络实现
    public static void setQuoteNetwork(QuoteNetwork network) {
        if (network != null) quoteNetwork = network;
    }

    // 取聊天网络实现
    public static ChatNetwork chatNetwork() {
        return chatNetwork;
    }

    // 注册聊天网络实现
    public static void setChatNetwork(ChatNetwork network) {
        if (network != null) chatNetwork = network;
    }
}
