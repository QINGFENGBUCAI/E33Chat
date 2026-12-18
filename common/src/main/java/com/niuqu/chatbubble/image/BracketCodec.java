package com.niuqu.chatbubble.image;
import com.niuqu.chatbubble.compat.StyleCompat;
import com.niuqu.chatbubble.service.Services;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;

// 图片占位符编解码
public final class BracketCodec {
    private static final Pattern BRACKET = Pattern.compile(
        "\\[\\[(ChatUpgrade|CICode|E33Emote),([^\\]]+)\\]\\]", Pattern.CASE_INSENSITIVE);

    public record ImageRef(String url, String name, boolean emote) {
        // 默认非表情构造
        public ImageRef(String url, String name) { this(url, name, false); }
    }

    public record ParseResult(Component textWithoutImages, List<ImageRef> images) {}

    // 禁止实例化
    private BracketCodec() {}

    // 解析文本内嵌图片
    public static ParseResult parse(Component text) {
        if (text == null) return new ParseResult(text, List.of());
        String plain = text.getString();
        Matcher m = BRACKET.matcher(plain);
        if (!m.find()) return new ParseResult(text, List.of());
        List<ImageRef> images = new ArrayList<>();
        MutableComponent out = Component.empty();
        boolean[] hasText = {false};
        int[] segIndex = {0};
        StyleCompat.visit(text, Style.EMPTY, (style, part) -> {
            int partStart = 0;
            Matcher local = BRACKET.matcher(part);
            while (local.find()) {
                if (local.start() > partStart) {
                    out.append(Component.literal(part.substring(partStart, local.start())).withStyle(style));
                    hasText[0] = true;
                    segIndex[0]++;
                }
                ImageRef ref = parseAttrs(local.group(2), local.group(1));
                if (ref != null) images.add(ref);
                partStart = local.end();
            }
            if (partStart < part.length()) {
                out.append(Component.literal(part.substring(partStart)).withStyle(style));
                hasText[0] = true;
                segIndex[0]++;
            }
        });
        if (images.isEmpty()) {
            return parseWholeString(plain, text, m);
        }
        return new ParseResult(out, images);
    }

    // 样式分段导致逐段解析失败时，退回整串匹配
    private static ParseResult parseWholeString(String plain, Component text, Matcher m) {
        List<ImageRef> images = new ArrayList<>();
        MutableComponent out = Component.empty();
        m.reset();
        int last = 0;
        while (m.find()) {
            if (m.start() > last) out.append(Component.literal(plain.substring(last, m.start())));
            ImageRef ref = parseAttrs(m.group(2), m.group(1));
            if (ref != null) images.add(ref);
            last = m.end();
        }
        if (last < plain.length()) out.append(Component.literal(plain.substring(last)));
        return new ParseResult(out.setStyle(text.getStyle()), images);
    }

    // 解析或提取悬浮图
    public static ParseResult parseOrExtract(Component text) {
        ParseResult r = parse(text);
        if (!r.images().isEmpty() || text == null) return r;
        List<ImageRef> refs = extractFromHover(text);
        if (refs.isEmpty()) refs = extractFromShowTextHover(text);
        if (refs.isEmpty()) return r;
        MutableComponent out = Component.empty();
        StyleCompat.visit(text, Style.EMPTY, (style, part) -> {
            net.minecraft.network.chat.HoverEvent hover = style.getHoverEvent();
            if (hover != null && (isChatImageHover(hover) || isEasyBotCICodeHover(hover))) {
                return;
            }
            out.append(Component.literal(part).withStyle(style));
        });
        return new ParseResult(out, refs);
    }

    // 转为占位文本
    public static Component toPlaceholderText(Component text) {
        if (text == null) return null;
        Matcher m = BRACKET.matcher(text.getString());
        if (!m.find()) return text;
        MutableComponent out = Component.empty();
        Component placeholder = Component.translatable("e33chat.image.placeholder")
            .withStyle(ChatFormatting.GREEN);
        StyleCompat.visit(text, Style.EMPTY, (style, part) -> {
            int partStart = 0;
            Matcher local = BRACKET.matcher(part);
            while (local.find()) {
                if (local.start() > partStart) {
                    out.append(Component.literal(part.substring(partStart, local.start())).withStyle(style));
                }
                out.append(placeholder.copy().withStyle(style));
                partStart = local.end();
            }
            if (partStart < part.length()) {
                out.append(Component.literal(part.substring(partStart)).withStyle(style));
            }
        });
        return out;
    }

    // 解析属性参数
    private static ImageRef parseAttrs(String attrs, String tag) {
        String url = null;
        String name = null;
        String type = null;
        for (String kv : attrs.split(",")) {
            int eq = kv.indexOf('=');
            if (eq <= 0) continue;
            String key = kv.substring(0, eq).trim().toLowerCase();
            String val = kv.substring(eq + 1).trim();
            if (val.isEmpty()) continue;
            switch (key) {
                case "url" -> url = val;
                case "name" -> name = val;
                case "type" -> type = val;
                default -> { }
            }
        }
        if (url == null || url.isBlank()) return null;
        if (type != null && !type.equalsIgnoreCase("image")) return null;
        return new ImageRef(url, name, tag.equalsIgnoreCase("E33Emote"));
    }

    // 从悬浮事件提取
    public static List<ImageRef> extractFromHover(Component text) {
        if (text == null) return List.of();
        List<ImageRef> out = new ArrayList<>();
        StyleCompat.visit(text, Style.EMPTY, (style, part) -> {
            net.minecraft.network.chat.HoverEvent hover = style.getHoverEvent();
            if (hover != null && isChatImageHover(hover)) {
                String url = readUrlFromHover(hover);
                if (url != null && !url.isBlank()) {
                    out.add(new ImageRef(url, null));
                }
            }
        });
        return out;
    }

    // 从悬停文本提取
    public static List<ImageRef> extractFromShowTextHover(Component text) {
        if (text == null) return List.of();
        List<ImageRef> out = new ArrayList<>();
        StyleCompat.visit(text, Style.EMPTY, (style, part) -> {
            net.minecraft.network.chat.HoverEvent hover = style.getHoverEvent();
            if (hover != null && isEasyBotCICodeHover(hover)) {
                String tooltip = hoverText(hover);
                if (tooltip != null) {
                    Matcher m = BRACKET.matcher(tooltip);
                    while (m.find()) {
                        ImageRef ref = parseAttrs(m.group(2), m.group(1));
                        if (ref != null) out.add(ref);
                    }
                }
            }
        });
        return out;
    }

    // 判断易Bot图片悬浮
    private static boolean isEasyBotCICodeHover(net.minecraft.network.chat.HoverEvent hover) {
        try {
            if (!"SHOW_TEXT".equals(Services.hoverActionName(hover))) return false;
            String tooltip = hoverText(hover);
            return tooltip != null && BRACKET.matcher(tooltip).find();
        } catch (Throwable t) {
            return false;
        }
    }

    // 读取悬浮提示文本
    private static String hoverText(net.minecraft.network.chat.HoverEvent hover) {
        try {
            Component show = Services.hoverShowText(hover);
            if (show != null) return show.getString();
            Object value = Services.hoverValue(hover);
            if (value instanceof Component c) return c.getString();
            if (value instanceof String s) return s;
        } catch (Throwable t) {
            return null;
        }
        return null;
    }

    // 判断聊天图片悬浮
    private static boolean isChatImageHover(net.minecraft.network.chat.HoverEvent hover) {
        try {
            if (String.valueOf(Services.hoverActionName(hover)).toLowerCase(java.util.Locale.ROOT).contains("chatimage")) return true;
            Object value = Services.hoverValue(hover);
            return value != null
                && value.getClass().getName().toLowerCase(java.util.Locale.ROOT).contains("chatimage");
        } catch (Throwable t) {
            return false;
        }
    }

    // 从悬浮事件读URL
    private static String readUrlFromHover(net.minecraft.network.chat.HoverEvent hover) {
        try {
            Object value = Services.hoverValue(hover);
            if (value instanceof com.google.gson.JsonElement je) {
                if (je.isJsonObject() && je.getAsJsonObject().has("url")
                        && je.getAsJsonObject().get("url").isJsonPrimitive()) {
                    return normalizeUrl(je.getAsJsonObject().get("url").getAsString());
                }
                if (je.isJsonPrimitive() && je.getAsJsonPrimitive().isString()) {
                    return normalizeUrl(je.getAsString());
                }
            } else if (value instanceof String s) {
                return normalizeUrl(s);
            } else if (value != null) {
                return normalizeUrl(String.valueOf(value));
            }
        } catch (Throwable t) {
            return null;
        }
        return null;
    }

    // 规范化图片地址
    static String normalizeUrl(String s) {
        if (s == null || s.isBlank()) return null;
        String fromCode = urlFromCodeText(s);
        if (fromCode != null) return fromCode;
        String trimmed = s.trim();
        String lower = trimmed.toLowerCase(java.util.Locale.ROOT);
        return (lower.startsWith("http://") || lower.startsWith("https://")) ? trimmed : null;
    }

    // 从代码文本取URL
    static String urlFromCodeText(String s) {
        if (s == null || s.isEmpty()) return null;
        Matcher m = BRACKET.matcher(s);
        while (m.find()) {
            ImageRef ref = parseAttrs(m.group(2), m.group(1));
            if (ref != null) return ref.url();
        }
        return null;
    }
}
