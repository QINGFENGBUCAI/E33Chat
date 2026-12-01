package com.niuqu.chatbubble;

import com.niuqu.chatbubble.config.ChatBubbleConfig;
import com.niuqu.chatbubble.render.GuiTextApi;
import com.niuqu.chatbubble.compat.IMBlockerCompat;
import com.niuqu.chatbubble.compat.InputCompat;
import com.niuqu.chatbubble.compat.ModernUIEmojiCompat;
import com.niuqu.chatbubble.compat.NativeFileDialog;
import com.niuqu.chatbubble.compat.ScreenCompat;
import com.niuqu.chatbubble.compat.ScreenCore;
import com.niuqu.chatbubble.compat.ScreenHost;
import com.niuqu.chatbubble.compat.StyleCompat;
import com.niuqu.chatbubble.compat.SuggestorCompat;
import com.niuqu.chatbubble.image.BracketCodec;
import com.niuqu.chatbubble.image.ImageEntry;
import com.niuqu.chatbubble.image.ImageLoader;
import com.niuqu.chatbubble.image.LocalImageSource;
import com.niuqu.chatbubble.render.Animation;
import com.niuqu.chatbubble.render.AnimationStyle;
import com.niuqu.chatbubble.render.Appearance;
import com.niuqu.chatbubble.render.BlurRenderer;
import com.niuqu.chatbubble.render.ChatBubbleTheme;
import com.niuqu.chatbubble.render.ChatTextSelection;
import com.niuqu.chatbubble.render.GuiApi;
import com.niuqu.chatbubble.render.MatrixApi;
import com.niuqu.chatbubble.render.MessageGrouping;
import com.niuqu.chatbubble.render.RoundRectRenderer;
import com.niuqu.chatbubble.render.SkinResolver;
import com.niuqu.chatbubble.render.TextSpan;
import com.niuqu.chatbubble.render.UiLayout;
import com.niuqu.chatbubble.render.UiTokens;
import com.niuqu.chatbubble.service.ClientActions;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.BlockList;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.texture.ColoredTextureRenderer;
import com.niuqu.chatbubble.texture.UiElement;
import com.niuqu.chatbubble.texture.UiTextureManager;
import com.niuqu.chatbubble.ui.ChatEmojiPanel;
import com.niuqu.chatbubble.ui.ChatQuickChatPanel;
import com.niuqu.chatbubble.ui.ChatSearchPanel;
import com.niuqu.chatbubble.ui.ChatSettingsMenu;
import com.niuqu.chatbubble.ui.ChatUiShared;
import com.niuqu.chatbubble.ui.EmoteStore;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

// 聊天界面主屏
public final class ChatBubbleScreenCore implements ScreenCore {
    private final ScreenHost host;
    private Font font;
    private final String initialText;
    private EditBox chatField;
    private int width, height;
    private int inputX, inputY;
    private static final int BAR_H = ChatUiShared.BAR_H;
    private int panelX, panelW;
    private static final int TITLE_H = 24;
    private int titleY, msgTop, msgBottom, barTop;
    private static final int PAD = UiTokens.PAD;
    private static final int BUBBLE_PAD_X = UiTokens.BUBBLE_PAD_X;
    private static final int BUBBLE_PAD_Y = UiTokens.BUBBLE_PAD_Y;
    private static final int NAME_H = 10;
    private static final int TIME_SEP_H = 14;
    private static final int SIDEBAR_W = 90;

    private static final double MAX_WINDOW_FRACTION = 0.40;
    private static final int SIDEBAR_ITEM_H = 22;
    private static final int SIDEBAR_ICON_S = 20;

    // 获取主题配色
    private ChatBubbleTheme.Colors c() {
        return Appearance.snapshot();
    }

    // 获取当前主题
    private ChatBubbleTheme theme() {
        return "light".equalsIgnoreCase(Services.config().theme())
            ? ChatBubbleTheme.LIGHT : ChatBubbleTheme.DARK;
    }

    private static final int INPUT_H = 14;
    private static final int ICON_S = 14;

    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    private long clockStamp = -1;
    private String clockText = "";

    // 生成时间缓存键
    private static String timeKey(long t) {
        return ChatMessageStore.timeKey(t, Services.config().timeSeparatorMinutes());
    }

    // 生成时间分组数值
    private static long timeKeyValue(long t) {
        int interval = Services.config().timeSeparatorMinutes();
        return interval <= 0 ? 0L : t / (interval * 60_000L);
    }

    private Object commandSuggestions;
    private boolean hudHidden;
    private String historyBuffer = "";
    private int historyPos = -1;
    private int scrollOffset;
    private int maxScroll;
    private boolean scrollToBottom = true;
    private boolean firstRender = true;
    private static String savedInput = "";
    private boolean emojiReplacing;

    final ChatEmojiPanel emojiPanel = new ChatEmojiPanel();
    final ChatSettingsMenu settingsMenu = new ChatSettingsMenu();
    final ChatSearchPanel searchPanel = new ChatSearchPanel();
    final com.niuqu.chatbubble.ui.GroupBrowserPanel groupBrowser = new com.niuqu.chatbubble.ui.GroupBrowserPanel();
    EditBox groupCreateInput;
    private EditBox searchInput;
    private final List<Integer> searchMatches = new ArrayList<>();
    private int searchMatchIdx;
    private int searchHighlightIndex = -1;
    final ChatQuickChatPanel quickChatPanel = new ChatQuickChatPanel();
    private EditBox quickChatInput;
    private static final int QUICK_CHAT_W = 140;
    private static boolean sidebarOpen;

    // 判断浮层是否打开
    private boolean overlayOpen() {
        return emojiPanel.visible || settingsMenu.visible || searchPanel.visible || groupBrowser.visible || quickChatPanel.visible;
    }

    private long settingsAnimStart, emojiAnimStart, quickAnimStart, searchAnimStart, groupAnimStart;

    private long settingsCloseStart, emojiCloseStart, quickCloseStart, searchCloseStart, groupCloseStart;
    private String whisperPartner;
    private int sidebarScrollOffset;
    private int sidebarMaxScroll;
    private EditBox sidebarSearchBox;

    private EditBox inputDragTarget;
    private int inputDragAnchor = -1;
    private boolean suppressInputChange;

    private long sidebarAnimStart;
    private boolean sidebarTargetOpen;
    private boolean sidebarAnimating;

    private static final int SCROLLBAR_WIDTH = 6;
    private static final int MIN_THUMB_H = 8;
    private boolean scrollbarDragging;
    private int scrollbarDragStartY;
    private int scrollbarDragStartOffset;
    private int messageTotalH;
    private boolean scrollbarHovered;
    private float scrollbarAlpha;
    private static final int SCROLLBAR_HOVER_ZONE = 20;
    private boolean scrollAnimActive;
    private long scrollAnimStart;
    private float scrollAnimFrom;
    private float scrollAnimTo;
    private int scrollAnimDuration;
    private long lastScrollTime;

    private boolean showMentions;
    private boolean mentionNavigated;
    private final List<String> mentionCandidates = new ArrayList<>();
    private int mentionIdx;
    private String mentionFilter = "";

    private int contextMsgIndex = -1;
    private int contextX, contextY;
    private static final int CTX_W = 80;
    private static final int CTX_ITEM_H = 18;
    private int contextAvatarIndex = -1;
    private int contextAvatarX, contextAvatarY;

    private final Map<ChatMessageStore.ChatMessage, Integer> msgHeightCache =
        new IdentityHashMap<>();

    private final Map<ChatMessageStore.ChatMessage, Integer> msgMaxLineWCache =
        new IdentityHashMap<>();

    private final Map<ChatMessageStore.ChatMessage, BracketCodec.ParseResult> imageParseCache =
        new IdentityHashMap<>();

    private final Map<ChatMessageStore.ChatMessage, Map<Integer, List<FormattedCharSequence>>> msgLinesCache =
        new IdentityHashMap<>();
    private long lastLayoutEpoch = -1;
    private int lastStoreSize = -1;
    private long msgLayoutKey = Long.MIN_VALUE;
    private int[] msgOffsets = new int[0];
    private boolean[] msgGrouped = new boolean[0];
    private boolean[] msgSepBefore = new boolean[0];
    private int[] msgFullIndex = new int[0];
    private int msgLayoutTotalH;

    // 获取布局版本号
    private long layoutEpoch() {
        long e = panelW;
        e = e * 1000003L + font.lineHeight;
        e = e * 1000003L + Appearance.avatarSize();
        e = e * 1000003L + Appearance.bubbleSizePx();
        e = e * 1000003L + com.niuqu.chatbubble.image.ImageLoader.version();
        return e;
    }

    // 确保消息布局缓存
    private void ensureMessageLayout(List<ChatMessageStore.ChatMessage> list, long key) {
        if (key == msgLayoutKey && msgOffsets.length == list.size()) return;
        int n = list.size();
        msgOffsets = new int[n];
        msgGrouped = new boolean[n];
        msgSepBefore = new boolean[n];
        msgFullIndex = new int[n];
        boolean hideAvatars = Services.config().hideRepeatedAvatars() != null
            && Services.config().hideRepeatedAvatars();
        int gap = Appearance.messageGap();
        ChatMessageStore.ChatMessage prev = null;
        long lastKey = 0L;
        boolean hasKey = false;
        int totalH = 0;
        List<ChatMessageStore.ChatMessage> fullList = ChatMessageStore.getMessages();
        int fullIdx = 0;
        for (int i = 0; i < n; i++) {
            ChatMessageStore.ChatMessage msg = list.get(i);
            while (fullIdx < fullList.size() && fullList.get(fullIdx) != msg) fullIdx++;
            msgFullIndex[i] = fullIdx;
            if (!msg.isSystem()) {
                long groupKey = timeKeyValue(msg.time());
                if (!hasKey || groupKey != lastKey) {
                    hasKey = true;
                    lastKey = groupKey;
                    totalH += TIME_SEP_H + gap;
                    prev = null;
                    msgSepBefore[i] = true;
                }
            }
            boolean grouped = hideAvatars && MessageGrouping.isSameGroup(prev, msg);
            msgGrouped[i] = grouped;
            if (prev != null) totalH += grouped ? MessageGrouping.groupedGap(gap) : gap;
            msgOffsets[i] = totalH;
            totalH += getMsgHeight(msg) - (grouped ? NAME_H : 0);
            prev = msg;
        }
        msgLayoutTotalH = totalH + gap;
        msgLayoutKey = key;
    }

    // 查找首个可见消息
    private int firstVisibleIndex(List<ChatMessageStore.ChatMessage> list, int scrollTop) {
        int lo = 0;
        int hi = list.size();
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (msgOffsets[mid] > scrollTop) hi = mid; else lo = mid + 1;
        }
        int idx = lo;
        while (idx > 0) {
            int prev = idx - 1;
            int ph = getMsgHeight(list.get(prev)) - (msgGrouped[prev] ? NAME_H : 0);
            if (msgOffsets[prev] + ph > scrollTop) idx = prev; else break;
        }
        return idx;
    }
    private int uploadToastTicks = 0;

    private int uploadBusyTicks = 0;

    private final com.niuqu.chatbubble.image.UploadQueue uploadQueue =
        new com.niuqu.chatbubble.image.UploadQueue(new com.niuqu.chatbubble.image.UploadQueue.Callbacks() {
            @Override public void onBusyStart() { uploadBusyTicks = 60; }
            @Override public void onIdle() { uploadBusyTicks = 0; }
            @Override public void onFailure() { uploadBusyTicks = 0; uploadToastTicks = 60; }
            @Override public void onRejected(com.niuqu.chatbubble.image.AnimatedImageLoader.OverBudget reason) {
                uploadBusyTicks = 0;
                showToast(switch (reason) {
                    case TOO_MANY_FRAMES -> "e33chat.toast.anim_frames";
                    case TOO_LARGE_DIMENSION -> "e33chat.toast.anim_size";
                    case TOO_LARGE_BYTES -> "e33chat.toast.anim_bytes";
                });
            }
            @Override public void onEmoteSent(String url) { sendMessageText(url); }
            @Override public void onSendText(String text) { sendMessageText(text); }
            @Override public void onInputImage(String code) {
                String cur = chatField.getValue();
                if (cur.contains("[[CICode,url=file://")) {
                    cur = cur.replaceFirst("\\[\\[CICode,url=file://[^]]*]]", code);
                } else {
                    cur = cur.isEmpty() ? code : cur + " " + code;
                }
                chatField.setValue(cur);
                chatField.setCursorPosition(chatField.getValue().length());
            }
            @Override public void onRestoreInput(String text) { chatField.setValue(text); }
        });
    private static final int EMOTE_MAX_SIZE = 32;

    private final List<int[]> bubbleRects = new ArrayList<>();
    private final List<ClickableSpan> clickableSpans = new ArrayList<>();
    private final List<TextSpan> textSpans = new ArrayList<>();
    private final ChatTextSelection textSelection = new ChatTextSelection();

    private double selectionStartX;
    private double selectionStartY;

    private int replyTargetIndex = -1;
    private int copyToastTicks;

    private String toastText;

    private long animStart;
    private boolean closing;
    private static final int ANIM_MS = 150;
    private static final int NOTIF_H = 14;
    private int newMessageCount;
    private boolean hasNewMentionOrQuote;
    private int latestMentionIndex = -1;
    private int lastSeenMessageCount;
    private int notifCountLeft, notifCountRight;
    private int notifMentionLeft = -1, notifMentionRight = -1;
    private int notifBarTextY;

    // 创建聊天界面
    public ChatBubbleScreenCore(ScreenHost host) {
        this(host, "");
    }

    public ChatBubbleScreenCore(ScreenHost host, String initialText) {
        this.host = host;
        this.initialText = initialText;
    }

    // 初始化界面
    public void init() {
        font = host.font();
        width = host.width();
        height = host.height();
        if (!hudHidden) {
            com.niuqu.chatbubble.render.HudVisibility.push();
            hudHidden = true;
        }
        historyPos = chatHud().getRecentChat().size();
        ChatMessageStore.setScreenOpen(true);
        historyPos = chatHud().getRecentChat().size();
        animStart = ScreenCompat.now();
        closing = false;
        firstRender = true;
        int physicalW = Services.config().panelWidth();
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        if (sidebarOpen) {
            panelX = SIDEBAR_W;
            sidebarAnimating = false;
        } else {
            panelX = 0;
            sidebarAnimating = false;
            sidebarTargetOpen = false;
        }
        panelW = computePanelWidth(physicalW, guiScale, host.width(), panelX, Services.config().panelFullscreen());
        titleY = 0;
        msgTop = titleY + TITLE_H + 1;
        barTop = host.height() - ChatUiShared.BAR_H;
        msgBottom = Math.max(0, barTop - 1);
        int ibY = barTop + (ChatUiShared.BAR_H - INPUT_H) / 2;
        inputY = ibY;
        inputX = panelX + 4 + ICON_S + 3;
        ChatUiShared.setInputPosition(inputX, ibY);
        int sendX = panelX + panelW - PAD - ICON_S + 2;
        int inputW = sendX - ICON_S - 8 - inputX;
        chatField = new EditBox(font, inputX, ibY + 3, inputW, INPUT_H, Component.empty());
        chatField.setMaxLength(256);
        chatField.setBordered(false);
        int editColor = theme() == ChatBubbleTheme.LIGHT ? c().textSecondary() : c().textPrimary();
        chatField.setTextColor(editColor);
        chatField.setValue(initialText.isEmpty() && Services.config().preserveInput() && !savedInput.isEmpty() ? savedInput : initialText);
        chatField.setResponder(this::onInputEdited);
        host.addChild(chatField);
        int cmdBgAlpha = theme() == ChatBubbleTheme.LIGHT ? 0x99 : 0xDD;
        commandSuggestions = SuggestorCompat.create(host.screen(), chatField, font,
            0, 8, ChatBubbleTheme.alphaBlend(c().panelBg(), cmdBgAlpha));
        SuggestorCompat.setCanLeave(commandSuggestions, false);
        SuggestorCompat.setWindowActive(commandSuggestions, true);
        SuggestorCompat.refresh(commandSuggestions);
        sidebarSearchBox = new EditBox(font, 2, 5, SIDEBAR_W - 5, SIDEBAR_SEARCH_H, Component.literal(""));
        sidebarSearchBox.setMaxLength(20);
        sidebarSearchBox.setBordered(false);
        sidebarSearchBox.setTextColor(editColor);
        ScreenCompat.setTextColors(sidebarSearchBox, editColor, editColor);
        sidebarSearchBox.setVisible(sidebarOpen);
        sidebarSearchBox.setResponder(s -> sidebarScrollOffset = 0);
        ScreenCompat.setCanLoseFocus(sidebarSearchBox, true);
        if (sidebarOpen) sidebarSearchBox.setX(2);
        host.addChild(sidebarSearchBox);
        quickChatInput = new EditBox(font, 0, 0, QUICK_CHAT_W - 8, 12, Component.translatable("e33chat.menu.quick_chat"));
        quickChatInput.setMaxLength(256);
        quickChatInput.setBordered(false);
        quickChatInput.setTextColor(editColor);
        ScreenCompat.setTextColors(quickChatInput, editColor, c().textMuted());
        quickChatInput.setVisible(false);
        ScreenCompat.setCanLoseFocus(quickChatInput, true);
        host.addChild(quickChatInput);
        searchInput = new EditBox(font, 0, 0, 160, 12, Component.translatable("e33chat.menu.search"));
        searchInput.setMaxLength(128);
        searchInput.setBordered(false);
        searchInput.setTextColor(editColor);
        ScreenCompat.setTextColors(searchInput, editColor, c().textMuted());
        searchInput.setVisible(false);
        searchInput.setResponder(this::onSearchEdited);
        ScreenCompat.setCanLoseFocus(searchInput, true);
        host.addChild(searchInput);
        groupCreateInput = new EditBox(font, 0, 0, 120, 12, Component.translatable("e33chat.group.create_placeholder"));
        groupCreateInput.setMaxLength(12);
        groupCreateInput.setBordered(false);
        groupCreateInput.setTextColor(editColor);
        ScreenCompat.setTextColors(groupCreateInput, editColor, c().textMuted());
        groupCreateInput.setVisible(false);
        ScreenCompat.setCanLoseFocus(groupCreateInput, true);
        host.addChild(groupCreateInput);
        host.focus(chatField);
        onInputEdited(chatField.getValue());
        settingsMenu.closeRequest = () -> beginPopupClose(s -> settingsCloseStart = s,
            () -> settingsMenu.visible = false);
        settingsMenu.hasHistory = ChatMessageStore::hasHistoryToClear;
        emojiPanel.closeRequest = () -> beginPopupClose(s -> emojiCloseStart = s,
            () -> emojiPanel.visible = false);
        quickChatPanel.closeRequest = () -> beginPopupClose(s -> quickCloseStart = s, () -> {
            quickChatPanel.visible = false;
            quickChatInput.setVisible(false);
        });
    }

    // 计算面板宽度
    static int computePanelWidth(int physicalW, double guiScale, int width, int panelX, boolean fullscreen) {
        if (fullscreen) {
            return Math.max(100, width - panelX);
        }
        double s = guiScale > 0.01 ? guiScale : 1.0;
        int w = (int) Math.round(physicalW / s);
        w = Math.min(w, (int) (width * MAX_WINDOW_FRACTION));
        return Math.max(100, Math.min(w, width - panelX));
    }

    // 重建界面布局
    private void rebuildLayout() {
        int physicalW = Services.config().panelWidth();
        double guiScale = Minecraft.getInstance().getWindow().getGuiScale();
        panelW = computePanelWidth(physicalW, guiScale, width, panelX, Services.config().panelFullscreen());
        titleY = 0;
        msgTop = titleY + TITLE_H + 1;
        barTop = height - BAR_H;
        msgBottom = Math.max(0, barTop - 1);
        int ibY = barTop + (BAR_H - INPUT_H) / 2;
        inputY = ibY;
        inputX = panelX + 4 + ICON_S + 3;
        int sendX = panelX + panelW - PAD - ICON_S + 2;
        int inputW = sendX - ICON_S - 8 - inputX;
        if (chatField != null) {
            chatField.setX(inputX);
            chatField.setWidth(inputW);
            chatField.setY(ibY + 3);
        }
    }

    // 取图标纹理
    private static Object iconTex(String name) {
        return ChatUiShared.iconTex(name);
    }

    // 获取显示标题
    private String getDisplayTitle() {
        if (whisperPartner != null) return whisperPartner;
        return Component.translatable("e33chat.sidebar.public").getString();
    }

    // 获取侧栏动画进度
    private float getSidebarAnimProgress() {
        if (!Services.config().animationEnabled()) return sidebarOpen ? 1f : 0f;
        AnimationStyle style = AnimationStyle.parse(Services.config().panelAnimStyle());
        if (sidebarAnimating) {
            long elapsed = ScreenCompat.now() - sidebarAnimStart;
            float t = Mth.clamp((float) elapsed / ANIM_MS, 0f, 1f);
            float progress = Animation.styleCurve(AnimationStyle.SLIDE, t);
            return sidebarTargetOpen ? progress : 1.0f - progress;
        }
        if (style == AnimationStyle.FADE || style == AnimationStyle.NONE) return sidebarOpen ? 1f : 0f;
        if (!sidebarOpen) return 0f;
        return getAnimProgress();
    }

    // 获取侧栏屏幕坐标
    private int getSidebarScreenX() {
        return (int) ((getSidebarAnimProgress() - 1.0f) * SIDEBAR_W);
    }

    // 更新侧栏动画
    private void tickSidebarAnimation() {
        if (!sidebarAnimating) return;
        long elapsed = ScreenCompat.now() - sidebarAnimStart;
        float t = Mth.clamp((float) elapsed / ANIM_MS, 0f, 1f);
        if (t >= 1f) {
            sidebarAnimating = false;
            sidebarOpen = sidebarTargetOpen;
            panelX = sidebarOpen ? SIDEBAR_W : 0;
            sidebarSearchBox.setX(2);
            sidebarSearchBox.setVisible(sidebarOpen);
            if (!sidebarOpen && sidebarSearchBox.isFocused()) ScreenCompat.setFocused(host.screen(), chatField);
            rebuildLayout();
            return;
        }
        float progress = getSidebarAnimProgress();
        panelX = (int) (SIDEBAR_W * progress);
        sidebarSearchBox.setX(2 + getSidebarScreenX());
        sidebarSearchBox.setVisible(progress > 0.01f);
        rebuildLayout();
    }

    private static final int SIDEBAR_SEARCH_H = 14;

    // 绘制侧栏
    private void renderSidebar(Object g, int mouseX, int mouseY, float alpha) {
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.SIDEBAR_BG), 0, 0, SIDEBAR_W, height, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), SIDEBAR_W - 1, 0, 1, height, alpha);
        int y = 2;
        int itemH = SIDEBAR_ITEM_H;
        int sbx = 2;
        int sby = 2;
        int sbw = SIDEBAR_W - 5;
        int sbh = SIDEBAR_SEARCH_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.INPUT_BG), sbx - 1, sby, sbw + 1, sbh, alpha);
        boolean hoverSearch = mouseX >= sbx - 1 && mouseX <= sbx + sbw && mouseY >= sby && mouseY <= sby + sbh;
        if (hoverSearch || sidebarSearchBox.isFocused())
            GuiTextApi.border(g, sbx - 1, sby, sbw + 1, sbh, c().textMuted());
        if (sidebarSearchBox.getValue().isEmpty() && !sidebarSearchBox.isFocused()) {
            GuiTextApi.drawString(g, font, Component.translatable("e33chat.sidebar.search").getString(), sbx, sby + 3, c().textMuted(), false);
        }
        y = sby + sbh + 3;
        boolean isPublic = whisperPartner == null;
        boolean hoverTab = mouseX >= 0 && mouseX <= SIDEBAR_W && mouseY >= y && mouseY <= y + itemH;
        if (isPublic)
            ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.SIDEBAR_SELECTED), 0, y, SIDEBAR_W, itemH, alpha);
        else if (hoverTab)
            ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.SIDEBAR_HOVER), 0, y, SIDEBAR_W, itemH, alpha);
        drawTextureIconAlpha(g, iconTex("public_icon"), 2, y + 1, SIDEBAR_ICON_S, alpha);
        int nameX = 2 + SIDEBAR_ICON_S + 3;
        String publicLabel = Component.translatable("e33chat.sidebar.public").getString();
        GuiTextApi.drawString(g, font, publicLabel, nameX, y + 1, c().textPrimary(), false);
        ChatMessageStore.ChatMessage latestPub = ChatMessageStore.getLatestPublicMessage();
        if (latestPub != null) {
            int previewMaxW = SIDEBAR_W - nameX - 4;
            String preview = ChatMessageStore.singleLine(latestPub.content().getString());
            String previewDisplay = font.plainSubstrByWidth(preview, previewMaxW - font.width("..."));
            if (!previewDisplay.equals(preview)) previewDisplay += "...";
            GuiTextApi.drawString(g, font, previewDisplay, nameX, y + 1 + font.lineHeight, c().textMuted(), false);
        }
        y += itemH + 2;
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.connection != null) {
            var players = new ArrayList<>(Minecraft.getInstance().player.connection.getOnlinePlayers());
            String selfName = Minecraft.getInstance().player.getName().getString();
            String filter = sidebarSearchBox.getValue().toLowerCase().trim();
            int startY = y;
            int visibleBottom = msgBottom > 0 ? msgBottom : height - BAR_H;
            int totalH = 0;
            for (var info : players) {
                String name = Services.profileName(info.getProfile());
                if (name.equals(selfName)) continue;
                if (!filter.isEmpty() && !name.toLowerCase().contains(filter)) continue;
                if (Services.config().isSidebarHidden(name)) continue;
                totalH += itemH + 2;
            }
            if (totalH == 0) {
                int iconS = 32;
                drawTextureIconAlpha(g, iconTex("no_online"), (SIDEBAR_W - iconS) / 2, startY + 8, iconS, alpha);
                String noPlayers = Component.translatable("e33chat.sidebar.no_players").getString();
                int textW = font.width(noPlayers);
                GuiTextApi.drawString(g, font, noPlayers,
                    (SIDEBAR_W - textW) / 2, startY + 8 + iconS + 4, c().textMuted(), false);
            } else {
                int maxSideScroll = Math.max(0, totalH - (visibleBottom - startY));
                sidebarMaxScroll = maxSideScroll;
                if (sidebarScrollOffset > maxSideScroll) sidebarScrollOffset = maxSideScroll;
                GuiTextApi.scissorOn(g, 0, startY, SIDEBAR_W, visibleBottom);
                int scrollY = startY - sidebarScrollOffset;
                for (var info : players) {
                    String name = Services.profileName(info.getProfile());
                    if (name.equals(selfName)) continue;
                    if (!filter.isEmpty() && !name.toLowerCase().contains(filter)) continue;
                    if (Services.config().isSidebarHidden(name)) continue;
                    if (scrollY + itemH > startY && scrollY < visibleBottom) {
                        boolean sel = name.equals(whisperPartner);
                        boolean hoverRow = mouseX >= 0 && mouseX <= SIDEBAR_W && mouseY >= scrollY && mouseY <= scrollY + itemH;
                        if (sel)
                            ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.SIDEBAR_SELECTED), 0, scrollY, SIDEBAR_W, itemH, alpha);
                        else if (hoverRow)
                            ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.SIDEBAR_HOVER), 0, scrollY, SIDEBAR_W, itemH, alpha);
                        SkinResolver.drawAvatar(g, Services.profileId(info.getProfile()), Services.profileName(info.getProfile()),
                            4, scrollY + 3, 16, 18, alpha, false);
                        int tipW = ChatMessageStore.hasUnreadWhisper(name) ? 16 : 0;
                        int maxNameW = SIDEBAR_W - nameX - 4 - tipW - 2;
                        String displayName = font.plainSubstrByWidth(name, maxNameW - font.width("..."));
                        if (!displayName.equals(name)) displayName += "...";
                        GuiTextApi.drawString(g, font, displayName, nameX, scrollY + 1, c().textPrimary(), false);
                        ChatMessageStore.ChatMessage latest = ChatMessageStore.getLatestWhisperWith(name);
                        if (latest != null) {
                            String preview = ChatMessageStore.singleLine(latest.content().getString());
                            String previewDisplay = font.plainSubstrByWidth(preview, maxNameW - font.width("..."));
                            if (!previewDisplay.equals(preview)) previewDisplay += "...";
                            GuiTextApi.drawString(g, font, previewDisplay, nameX, scrollY + 1 + font.lineHeight, c().textMuted(), false);
                        }
                        if (ChatMessageStore.hasUnreadWhisper(name)) {
                            int tipX = SIDEBAR_W - 16 - 2;
                            int tipY = scrollY + 3 + (int) (Math.abs(Math.sin(System.currentTimeMillis() / 300.0)) * 3);
                            drawTextureIconAlpha(g, iconTex("private_tip"), tipX, tipY, 16, alpha);
                        }
                    }
                    scrollY += itemH + 2;
                }
                GuiTextApi.scissorOff(g);
            }
        }
    }

    // 插入提及称呼
    private void insertMention(String name) {
        String text = chatField.getValue();
        int atIdx = text.lastIndexOf('@');
        chatField.setValue(text.substring(0, atIdx) + "@" + name + " ");
        chatField.setCursorPosition(chatField.getValue().length());
        showMentions = false;
        mentionNavigated = false;
    }

    // 输入框变更回调
    private void onInputEdited(String text) {
        if (suppressInputChange) return;
        if (!emojiReplacing && ModernUIEmojiCompat.isEnabled() && !text.startsWith("/")) {
            emojiReplacing = true;
            try {
                if (ModernUIEmojiCompat.replaceIn(chatField)) {
                    return;
                }
            } finally {
                emojiReplacing = false;
            }
        }
        showMentions = false;
        mentionNavigated = false;
        int atIdx = text.lastIndexOf('@');
        if (atIdx >= 0 && !text.startsWith("/") && Minecraft.getInstance().player != null && Minecraft.getInstance().player.connection != null) {
            String after = text.substring(atIdx + 1);
            if (!after.contains(" ")) {
                mentionFilter = after.toLowerCase();
                mentionCandidates.clear();
                for (var info : Minecraft.getInstance().player.connection.getOnlinePlayers()) {
                    String name = Services.profileName(info.getProfile());
                    if (name.toLowerCase().contains(mentionFilter))
                        mentionCandidates.add(name);
                }
                mentionCandidates.sort(String::compareToIgnoreCase);
                mentionIdx = 0;
                showMentions = !mentionCandidates.isEmpty();
            }
        }
        if (commandSuggestions != null) {
            SuggestorCompat.setWindowActive(commandSuggestions, true);
            SuggestorCompat.refresh(commandSuggestions);
        }
        IMBlockerCompat.setCommandMode(chatField, text.startsWith("/"));
    }

    // 搜索框变更回调
    private void onSearchEdited(String text) {
        if (suppressInputChange) return;
        searchMatches.clear();
        searchMatchIdx = -1;
        searchHighlightIndex = -1;
        if (text.isEmpty()) return;
        String lower = text.toLowerCase();
        var msgs = ChatMessageStore.getMessages();
        for (int i = 0; i < msgs.size(); i++) {
            var msg = msgs.get(i);
            if (msg == null) continue;
            if (msg.content().getString().toLowerCase().contains(lower)
                || (msg.senderName() != null && msg.senderName().getString().toLowerCase().contains(lower)))
                searchMatches.add(i);
        }
        if (!searchMatches.isEmpty()) {
            searchMatchIdx = 0;
            searchHighlightIndex = searchMatches.get(0);
            jumpToMessage(searchHighlightIndex);
        }
    }

    // 每帧更新
    public void tick() {
        if (copyToastTicks > 0) copyToastTicks--;
        if (copyToastTicks <= 0) toastText = null;
        settingsMenu.maybeExpire(ScreenCompat.now());
        if (uploadToastTicks > 0) uploadToastTicks--;
        finishPopupClose(settingsCloseStart, () -> { settingsCloseStart = 0; settingsMenu.visible = false; });
        finishPopupClose(emojiCloseStart, () -> { emojiCloseStart = 0; emojiPanel.visible = false; });
        finishPopupClose(quickCloseStart, () -> {
            quickCloseStart = 0;
            quickChatPanel.visible = false;
            quickChatInput.setVisible(false);
        });
        finishPopupClose(searchCloseStart, () -> {
            searchCloseStart = 0;
            searchPanel.visible = false;
            searchInput.setVisible(false);
        });
        finishPopupClose(groupCloseStart, this::hideGroupBrowser);
        if (closing && ScreenCompat.now() - animStart >= ANIM_MS)
            ScreenCompat.setScreen(null);
    }

    // 绘制背景
    public void renderBackground(Object g, int mouseX, int mouseY, float delta) {
    }

    // 获取窗口动画进度
    private float getAnimProgress() {
        if (!Services.config().animationEnabled()) return 1.0f;
        AnimationStyle style = AnimationStyle.parse(Services.config().panelAnimStyle());
        if (style == AnimationStyle.NONE) return 1.0f;
        long elapsed = ScreenCompat.now() - animStart;
        float t = Mth.clamp((float) elapsed / ANIM_MS, 0f, 1f);
        if (closing) return 1.0f - (t * t);
        return Animation.styleCurve(style, t);
    }

    // 获取底栏透明度
    private float getBarAlpha() {
        if (!Services.config().animationEnabled()) return 1.0f;
        AnimationStyle style = AnimationStyle.parse(Services.config().panelAnimStyle());
        if (style == AnimationStyle.NONE) return 1.0f;
        long elapsed = ScreenCompat.now() - animStart;
        float t = Mth.clamp((float) elapsed / ANIM_MS, 0f, 1f);
        if (closing) return 1.0f - t;
        return t;
    }

    // 带动画绘制弹窗
    private void renderPopupWithAnim(Object g, long openStartMs, long closeStartMs,
                                     java.util.function.Function<Float, Runnable> renderer) {
        AnimationStyle style = AnimationStyle.parse(Services.config().popupAnimStyle());
        float alpha;
        boolean animating;
        if (closeStartMs > 0 && closeStartMs > openStartMs) {
            float tc = Mth.clamp((float) (ScreenCompat.now() - closeStartMs) / UiTokens.POPUP_CLOSE_MS, 0f, 1f);
            alpha = Animation.styleCurve(style, 1f - tc);
            animating = tc < 1f;
        } else if (Services.config().animationEnabled() && style != AnimationStyle.NONE) {
            float t = Mth.clamp((float) (ScreenCompat.now() - openStartMs) / UiTokens.POPUP_OPEN_MS, 0f, 1f);
            alpha = Animation.styleCurve(style, t);
            animating = t < 1f;
        } else {
            alpha = 1f;
            animating = false;
        }
        if (alpha <= 0.02f) return;
        Runnable render = renderer.apply(alpha);
        if (!animating) { render.run(); return; }
        if (style == AnimationStyle.ZOOM) {
            MatrixApi.push(g);
            float s = 0.85f + 0.15f * Animation.easeOutBack(alpha);
            MatrixApi.translate(g, width / 2f, height / 2f, 0);
            MatrixApi.scale(g, s, s, 1f);
            MatrixApi.translate(g, -width / 2f, -height / 2f, 0);
            render.run();
            MatrixApi.pop(g);
        } else if (style == AnimationStyle.SLIDE) {
            MatrixApi.push(g);
            MatrixApi.translate(g, 0, (1f - alpha) * 10f, 0);
            render.run();
            MatrixApi.pop(g);
        } else {
            render.run();
        }
    }

    // 开始关闭弹窗
    private void beginPopupClose(java.util.function.LongConsumer setCloseStart, Runnable hide) {
        if (!Services.config().animationEnabled()
                || AnimationStyle.parse(Services.config().popupAnimStyle()) == AnimationStyle.NONE) {
            setCloseStart.accept(0);
            hide.run();
            return;
        }
        setCloseStart.accept(ScreenCompat.now());
    }

    // 结束关闭弹窗
    private void finishPopupClose(long closeStart, Runnable hide) {
        if (closeStart > 0 && ScreenCompat.now() - closeStart >= UiTokens.POPUP_CLOSE_MS) {
            hide.run();
        }
    }

    // 处理按键输入
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 67 && com.niuqu.chatbubble.compat.InputCompat.hasControl(modifiers)
            && textSelection.hasSelection()) {
            String copied = textSelection.copyText(textSpans);
            if (!copied.isEmpty()) {
                Minecraft.getInstance().keyboardHandler.setClipboard(copied);
                showToast("e33chat.toast.copied");
            }
            return true;
        }
        if (keyCode == 86 && com.niuqu.chatbubble.compat.InputCompat.hasControl(modifiers)) {
            boolean hasText = Minecraft.getInstance().keyboardHandler.getClipboard() != null
                && !Minecraft.getInstance().keyboardHandler.getClipboard().isEmpty();
            if (!hasText && emojiPanel.visible && emojiPanel.tab == 2) {
                addClipboardEmote();
            } else if (!hasText) {
                startUploadFromClipboard();
            }
        }
        if (settingsMenu.visible && keyCode == 256) {
            settingsMenu.resetClearArmed();
            beginPopupClose(s -> settingsCloseStart = s, () -> settingsMenu.visible = false);
            return true;
        }
        if (emojiPanel.visible && keyCode == 256) {
            beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
            return true;
        }
        if (quickChatPanel.visible && keyCode == 256) {
            beginPopupClose(s -> quickCloseStart = s, () -> {
                quickChatPanel.visible = false;
                quickChatInput.setVisible(false);
            });
            host.focus(chatField);
            return true;
        }
        if (searchPanel.visible && keyCode == 256) { closeSearchPanel(); return true; }
        if (groupBrowser.visible && keyCode == 256) { closeGroupBrowser(); return true; }
        if (searchPanel.visible && !searchMatches.isEmpty()) {
            if (keyCode == 265) {
                searchMatchIdx = searchMatchIdx > 0 ? searchMatchIdx - 1 : searchMatches.size() - 1;
                searchHighlightIndex = searchMatches.get(searchMatchIdx);
                jumpToMessage(searchHighlightIndex); return true;
            }
            if (keyCode == 264) {
                searchMatchIdx = searchMatchIdx < searchMatches.size() - 1 ? searchMatchIdx + 1 : 0;
                searchHighlightIndex = searchMatches.get(searchMatchIdx);
                jumpToMessage(searchHighlightIndex); return true;
            }
            if (keyCode == 257 || keyCode == 335) { closeSearchPanel(); return true; }
        }
        if (sidebarSearchBox.isFocused()) {
            if (keyCode == 256 || keyCode == 257 || keyCode == 335) {
                sidebarSearchBox.setFocused(false); ScreenCompat.setFocused(host.screen(), chatField); return true;
            }
        }
        if (showMentions) {
            if (keyCode == 258) { insertMention(mentionCandidates.get(mentionIdx)); return true; }
            if (keyCode == 256) { showMentions = false; mentionNavigated = false; return true; }
            if (keyCode == 265) { mentionIdx = mentionIdx > 0 ? mentionIdx - 1 : mentionCandidates.size() - 1; mentionNavigated = true; return true; }
            if (keyCode == 264) { mentionIdx = mentionIdx < mentionCandidates.size() - 1 ? mentionIdx + 1 : 0; mentionNavigated = true; return true; }
            if (keyCode == 257 || keyCode == 335) {
                if (mentionNavigated) { insertMention(mentionCandidates.get(mentionIdx)); return true; }
            }
        }
        if (commandSuggestions != null) {
            if (SuggestorCompat.keyPressed(commandSuggestions, keyCode, scanCode, modifiers))
                return true;
        }
        if (keyCode == 256) { onClose(); return true; }
        if (groupCreateInput != null && groupCreateInput.isFocused() && (keyCode == 257 || keyCode == 335)) {
            String name = groupCreateInput.getValue().trim();
            if (!name.isEmpty()) {
                groupCreateInput.setValue("");
                com.niuqu.chatbubble.service.ClientActions.sendGroupAction("create", name);
                com.niuqu.chatbubble.chat.GroupChannelState.setActive(name);
                closeGroupBrowser();
            }
            return true;
        }
        if (quickChatInput.isFocused() && (keyCode == 257 || keyCode == 335)) {
            String text = quickChatInput.getValue().trim();
            if (!text.isEmpty()) {
                var phrases = new ArrayList<>(Services.config().quickChatPhrases());
                phrases.add(text);
                Services.saveConfig(Services.config().withQuickChatPhrases(phrases));
                quickChatInput.setValue("");
            }
            return true;
        }
        if (keyCode == 257 || keyCode == 335) {
            sendMessage(); return true;
        }
        if (keyCode == 265 && host.screen().getFocused() == chatField) { setChatFromHistory(-1); return true; }
        if (keyCode == 264 && host.screen().getFocused() == chatField) { setChatFromHistory(1); return true; }
        if (host.screen().getFocused() != null) {
            if (ScreenCompat.keyPressed(host.screen().getFocused(), keyCode, scanCode, modifiers))
                return true;
        }
        return false;
    }

    // 处理滚轮滚动
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0 && textSelection.hasSelection()) {
            textSelection.clear();
        }
        if (emojiPanel.visible) { emojiPanel.handleScroll(scrollY); return true; }
        if (quickChatPanel.visible) { quickChatPanel.handleScroll(scrollY); return true; }
        if (searchPanel.visible && !searchMatches.isEmpty()) {
            searchMatchIdx = Mth.clamp(searchMatchIdx - (int) scrollY, 0, searchMatches.size() - 1);
            searchHighlightIndex = searchMatches.get(searchMatchIdx);
            jumpToMessage(searchHighlightIndex); return true;
        }
        if (showMentions && !mentionCandidates.isEmpty()) {
            mentionIdx = Mth.clamp(mentionIdx - (int) scrollY, 0, mentionCandidates.size() - 1);
            mentionNavigated = true;
            return true;
        }
        int sidebarX = getSidebarScreenX();
        if ((sidebarOpen || sidebarAnimating) && mouseX >= sidebarX && mouseX <= sidebarX + SIDEBAR_W) {
            sidebarScrollOffset = Mth.clamp(sidebarScrollOffset - (int) (scrollY * 20), 0, sidebarMaxScroll);
            return true;
        }
        if (!overlayOpen() && commandSuggestions != null && SuggestorCompat.mouseScrolled(commandSuggestions, scrollY)) return true;
        scrollToBottom = false;
        lastScrollTime = ScreenCompat.now();
        float newTarget = Mth.clamp(scrollOffset - (int) (scrollY * 40), 0, maxScroll);
        scrollAnimFrom = scrollOffset;
        scrollAnimTo = newTarget;
        scrollAnimStart = ScreenCompat.now();
        if (!scrollAnimActive) { scrollAnimDuration = 120; scrollAnimActive = true; }
        return true;
    }

    // 处理鼠标点击
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double origX = mouseX;
        if (isPanelSliding()) mouseX -= currentPanelOffset();
        if (showMentions && button == 0) {
            int popupX = chatField.getX();
            int popupH = Math.min(mentionCandidates.size(), 8) * font.lineHeight + 4;
            int popupY = chatField.getY() - popupH - 2;
            if (popupY < msgTop) popupY = chatField.getY() + chatField.getHeight() + 2;
            int maxW = 60;
            for (String name : mentionCandidates) maxW = Math.max(maxW, font.width(name));
            int popupW = maxW + 12;
            if (mouseX >= popupX && mouseX <= popupX + popupW && mouseY >= popupY && mouseY <= popupY + popupH) {
                int relY = (int) mouseY - popupY - 2;
                int idx = relY / font.lineHeight;
                int startIdx = Math.max(0, mentionIdx - Math.min(mentionCandidates.size(), 8) + 1);
                idx += startIdx;
                if (idx >= 0 && idx < mentionCandidates.size()) {
                    insertMention(mentionCandidates.get(idx)); return true;
                }
            }
        }
        int sidebarX = getSidebarScreenX();
        if ((sidebarOpen || sidebarAnimating) && button == 0 && origX >= sidebarX && origX <= sidebarX + SIDEBAR_W) {
            int searchY = 2;
            int searchH = SIDEBAR_SEARCH_H;
            if (mouseY >= searchY && mouseY <= searchY + searchH) {
                boolean handled = InputCompat.mouseClicked(sidebarSearchBox, origX, mouseY, button);
                host.focus(sidebarSearchBox); chatField.setFocused(false);
                if (handled && button == 0) {
                    setDraggingRemoved();
                    inputDragTarget = sidebarSearchBox;
                    inputDragAnchor = inputDragTarget.getCursorPosition();
                }
                return true;
            }
            if (sidebarSearchBox.isFocused()) ScreenCompat.setFocused(host.screen(), chatField);
            int y2 = searchY + searchH + 3;
            if (mouseY >= y2 && mouseY <= y2 + SIDEBAR_ITEM_H) {
                whisperPartner = null; sidebarSearchBox.setValue(""); ScreenCompat.setFocused(host.screen(), chatField); scrollToBottom = true; return true;
            }
            y2 += SIDEBAR_ITEM_H + 2;
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.connection != null) {
                var players = new ArrayList<>(Minecraft.getInstance().player.connection.getOnlinePlayers());
                String selfName = Minecraft.getInstance().player.getName().getString();
                String filter = sidebarSearchBox.getValue().toLowerCase().trim();
                int scrollY = y2 - sidebarScrollOffset;
                for (var info : players) {
                    String name = Services.profileName(info.getProfile());
                    if (name.equals(selfName)) continue;
                    if (!filter.isEmpty() && !name.toLowerCase().contains(filter)) continue;
                    if (mouseY >= scrollY && mouseY <= scrollY + SIDEBAR_ITEM_H) {
                        whisperPartner = name;
                        ChatMessageStore.clearUnreadWhisper(name);
                        sidebarSearchBox.setValue(""); ScreenCompat.setFocused(host.screen(), chatField); scrollToBottom = true; return true;
                    }
                    scrollY += SIDEBAR_ITEM_H + 2;
                }
            }
        }
        if (button == 0 && contextAvatarIndex >= 0) { handleAvatarContextClick((int) mouseX, (int) mouseY); return true; }
        if (contextAvatarIndex >= 0) { contextAvatarIndex = -1; return true; }
        if (button == 0 && contextMsgIndex >= 0) { handleContextClick((int) mouseX, (int) mouseY); return true; }
        if (contextMsgIndex >= 0) { contextMsgIndex = -1; return true; }
        if (button == 0 && newMessageCount > 0) {
            if (mouseX >= notifCountLeft && mouseX <= notifCountRight
                && mouseY >= notifBarTextY && mouseY <= notifBarTextY + font.lineHeight) {
                scrollToBottom = true; newMessageCount = 0; hasNewMentionOrQuote = false;
                latestMentionIndex = -1; lastSeenMessageCount = ChatMessageStore.getMessages().size(); return true;
            }
            if (hasNewMentionOrQuote && notifMentionLeft >= 0
                && mouseX >= notifMentionLeft && mouseX <= notifMentionRight
                && mouseY >= notifBarTextY && mouseY <= notifBarTextY + font.lineHeight) {
                jumpToMessage(latestMentionIndex); return true;
            }
        }
        if (button == 0 && replyTargetIndex >= 0 && isMouseOverReplyCancel(mouseX, mouseY)) {
            replyTargetIndex = -1; return true;
        }
        if (button == 0 && maxScroll > 0) {
            if (textSelection.hasSelection()) textSelection.clear();
            int trackX = panelX + panelW - SCROLLBAR_WIDTH;
            int effBottom = newMessageCount > 0 ? barTop - NOTIF_H - 1 : msgBottom;
            if (mouseX >= trackX && mouseX < trackX + SCROLLBAR_WIDTH
                && mouseY >= msgTop && mouseY < effBottom) {
                int trackH = effBottom - msgTop;
                int thumbH = Math.max(MIN_THUMB_H, (int) ((long) trackH * trackH / messageTotalH));
                thumbH = Math.min(thumbH, trackH);
                int travelRange = trackH - thumbH;
                int thumbY = msgTop + (int) ((long) scrollOffset * travelRange / maxScroll);
                if (mouseY < thumbY) { scrollOffset = Math.max(0, scrollOffset - trackH); }
                else if (mouseY > thumbY + thumbH) { scrollOffset = Math.min(maxScroll, scrollOffset + trackH); }
                else { scrollbarDragging = true; scrollbarDragStartY = (int) mouseY; scrollbarDragStartOffset = scrollOffset; }
                scrollToBottom = false; return true;
            }
        }
        if (!overlayOpen() && commandSuggestions != null
            && SuggestorCompat.mouseClicked(commandSuggestions, (int) mouseX, (int) mouseY, button))
            return true;
        if (button == 0) {
            if (isMouseOverHamburger(mouseX, mouseY)) {
                if (!Services.config().animationEnabled()) {
                    sidebarOpen = !sidebarOpen; sidebarAnimating = false;
                    panelX = sidebarOpen ? SIDEBAR_W : 0;
                    sidebarSearchBox.setX(2); sidebarSearchBox.setVisible(sidebarOpen);
                    if (!sidebarOpen && sidebarSearchBox.isFocused()) ScreenCompat.setFocused(host.screen(), chatField);
                    rebuildLayout();
                } else if (sidebarAnimating) {
                    sidebarTargetOpen = !sidebarTargetOpen;
                    long elapsed = ScreenCompat.now() - sidebarAnimStart;
                    float currentT = Mth.clamp((float) elapsed / ANIM_MS, 0f, 1f);
                    sidebarAnimStart = ScreenCompat.now() - (long) ((1.0f - currentT) * ANIM_MS);
                } else {
                    sidebarTargetOpen = !sidebarOpen; sidebarAnimating = true;
                    sidebarAnimStart = ScreenCompat.now();
                }
                return true;
            }
            if (mouseX >= panelX + panelW - 18 && mouseX <= panelX + panelW - 6
                && mouseY >= titleY + 6 && mouseY <= titleY + 18) { onClose(); return true; }
            if (settingsMenu.visible) {
                int action = settingsMenu.handleClick((int) mouseX, (int) mouseY, panelX, panelW, barTop, ICON_S);
                if (action == ChatSettingsMenu.ACTION_CLEAR_EMPTY) {
                    showToast("e33chat.toast.history_empty");
                } else if (action >= 0) {
                    executeMenuAction(action);
                }
                return true;
            }
            if (emojiPanel.visible) {
                String emojiText = emojiPanel.handleClick((int) mouseX, (int) mouseY, font, c(), panelX, panelW, barTop, ICON_S, PAD);
                if (emojiText != null && !emojiText.isEmpty()) {
                    if (emojiText.startsWith("@EMOTE:")) {
                        java.io.File f = new java.io.File(emojiText.substring(7));
                        if (f.isFile()) {
                            beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
                            uploadQueue.enqueue(new com.niuqu.chatbubble.image.UploadQueue.UploadJob(f, null, null, true, null));
                        }
                    } else if (emojiText.startsWith("@EMOTE_DEL:")) {
                        java.io.File f = new java.io.File(emojiText.substring(11));
                        if (f.isFile()) EmoteStore.remove(f);
                    } else if (emojiText.equals("@EMOTE_ADD")) {
                        NativeFileDialog.pickImage(f -> {
                            if (f == null || !f.isFile()) return;
                            if (EmoteStore.isFull()) return;
                            EmoteStore.add(f);
                        });
                    } else {
                        chatField.insertText(emojiText);
                    }
                }
                return true;
            }
            if (quickChatPanel.visible) {
                if (ChatQuickChatPanel.isInsideInput((int) mouseX, (int) mouseY, panelX, panelW, barTop,
                        Services.config().quickChatPhrases().size())) {
                    quickChatInput.setVisible(true);
                    host.focus(quickChatInput);
                    chatField.setFocused(false);
                    boolean handled = InputCompat.mouseClicked(quickChatInput, mouseX, mouseY, button);
                    if (handled && button == 0) {
                        setDraggingRemoved();
                        inputDragTarget = quickChatInput;
                        inputDragAnchor = inputDragTarget.getCursorPosition();
                    }
                    return true;
                }
                int result = quickChatPanel.handleClick((int) mouseX, (int) mouseY, font, c(), panelX, panelW, barTop, quickChatInput);
                if (result >= 0) {
                    chatField.setValue(Services.config().quickChatPhrases().get(result));
                    host.focus(chatField);
                } else if (result == -2) {
                    host.focus(quickChatInput);
                }
                return true;
            }
            if (searchPanel.visible) {
                if (searchPanel.isClickOnPanel((int) mouseX, (int) mouseY, panelX, panelW, barTop)) {
                    boolean handled = InputCompat.mouseClicked(searchInput, mouseX, mouseY, button);
                    host.focus(searchInput);
                    if (handled && button == 0) {
                        setDraggingRemoved();
                        inputDragTarget = searchInput;
                        inputDragAnchor = inputDragTarget.getCursorPosition();
                    }
                    return true;
                }
                closeSearchPanel(); return true;
            }
            if (groupBrowser.visible) {
                if (groupBrowser.isClickOnPanel(mouseX, mouseY)) {
                    int act = groupBrowser.handleClick(mouseX, mouseY, font, panelX, panelW, barTop, groupCreateInput);
                    if (act == com.niuqu.chatbubble.ui.GroupBrowserPanel.ACT_JOIN) {
                        com.niuqu.chatbubble.service.ClientActions.sendGroupAction("join", groupBrowser.actionGroup);
                        com.niuqu.chatbubble.chat.GroupChannelState.setActive(groupBrowser.actionGroup);
                        closeGroupBrowser();
                    } else if (act == com.niuqu.chatbubble.ui.GroupBrowserPanel.ACT_LEAVE) {
                        com.niuqu.chatbubble.service.ClientActions.sendGroupAction("leave", groupBrowser.actionGroup);
                    } else if (act == com.niuqu.chatbubble.ui.GroupBrowserPanel.ACT_CREATE) {
                        com.niuqu.chatbubble.service.ClientActions.sendGroupAction("create", groupBrowser.actionGroup);
                        com.niuqu.chatbubble.chat.GroupChannelState.setActive(groupBrowser.actionGroup);
                        closeGroupBrowser();
                    }
                    return true;
                }
                closeGroupBrowser(); return true;
            }
            if (mouseY >= barTop) {
                if (handleIconClick((int) mouseX, (int) mouseY)) return true;
            }
        }
        if (button == 0) {
            Style clickStyle = getHoveredStyle(mouseX, mouseY);
            if (clickStyle != null && clickStyle.getClickEvent() != null) {
                executeClickAction(mouseX, mouseY);
                return true;
            }
            TextSpan hit = findTextSpanAt(mouseX, mouseY);
            if (hit != null) {
                if (textSelection.hasSelection()) textSelection.clear();
                textSelection.begin(hit.messageIndex(), hit.lineIndex(), hit.kind(),
                    charAt(hit, mouseX));
                selectionStartX = mouseX;
                selectionStartY = mouseY;
                return true;
            }
            if (textSelection.hasSelection() || textSelection.isDragActive()) {
                textSelection.clear();
            }
        }
        if (button == 0 && !groupBrowser.visible) {
            String hitTab = hitTestTabStrip(mouseX, mouseY);
            if (hitTab != null) {
                if (hitTab.equals("+")) {
                    if (settingsMenu.visible) beginPopupClose(s -> settingsCloseStart = s, () -> settingsMenu.visible = false);
                    if (emojiPanel.visible) beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
                    if (searchPanel.visible) closeSearchPanel();
                    groupCloseStart = 0;
                    groupBrowser.visible = true;
                    groupAnimStart = ScreenCompat.now();
                    groupCreateInput.setValue("");
                    host.focus(groupCreateInput);
                } else {
                    com.niuqu.chatbubble.chat.GroupChannelState.setActive(hitTab);
                }
                return true;
            }
        }
        if (button == 0) {
            for (int[] r : bubbleRects) {
                ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(r[4]);
                if (msg == null || msg.isSystem() || !avatarVisibleAt(r[4])) continue;
                int avatarX = msg.isOwn() ? r[0] + r[2] + 4 : r[0] - Appearance.avatarSize() - 4;
                int avatarY = msg.replyContent() != null ? r[1] - font.lineHeight - 2 : r[1] - NAME_H;
                if (mouseX >= avatarX && mouseX <= avatarX + Appearance.avatarSize()
                    && mouseY >= avatarY && mouseY <= avatarY + Appearance.avatarSize()) {
                    String mentionName = (msg.rawPlayerName() != null && !msg.rawPlayerName().isEmpty())
                        ? msg.rawPlayerName() : msg.senderName().getString();
                    chatField.setValue(chatField.getValue() + "@" + mentionName + " ");
                    chatField.setCursorPosition(chatField.getValue().length());
                    return true;
                }
            }
        }
        if (button == 1) {
            for (int[] r : bubbleRects) {
                ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(r[4]);
                if (msg == null || msg.isSystem() || msg.isOwn()) continue;
                if (msg.rawPlayerName() == null || msg.rawPlayerName().isEmpty()) continue;
                if (!avatarVisibleAt(r[4])) continue;
                int avatarX = r[0] - Appearance.avatarSize() - 4;
                int avatarY = msg.replyContent() != null ? r[1] - font.lineHeight - 2 : r[1] - NAME_H;
                if (mouseX >= avatarX && mouseX <= avatarX + Appearance.avatarSize()
                    && mouseY >= avatarY && mouseY <= avatarY + Appearance.avatarSize()) {
                    contextAvatarIndex = r[4]; contextAvatarX = (int) mouseX; contextAvatarY = (int) mouseY;
                    return true;
                }
            }
        }
        if (button == 1) {
            for (int[] r : bubbleRects) {
                if (mouseX >= r[0] && mouseX <= r[0] + r[2]
                    && mouseY >= r[1] && mouseY <= r[1] + r[3]) {
                    contextMsgIndex = r[4]; contextX = (int) mouseX; contextY = (int) mouseY;
                    return true;
                }
            }
        }
        boolean chatHandled = InputCompat.mouseClicked(chatField, origX, mouseY, button);
        if (chatHandled) {
            host.focus(chatField);
            if (button == 0) {
                setDraggingRemoved();
                inputDragTarget = chatField;
                inputDragAnchor = inputDragTarget.getCursorPosition();
            }
        }
        return chatHandled;
    }

    // 处理鼠标拖拽
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (textSelection.isDragActive()) {
            double mx = mouseX;
            if (isPanelSliding()) mx -= currentPanelOffset();
            TextSpan hit = findTextSpanAt(mx, mouseY);
            if (hit == null) {
                textSelection.markMoved();
                hit = findNearestTextSpan(mx, mouseY);
            } else if (Math.abs(mx - selectionStartX) + Math.abs(mouseY - selectionStartY) > 3.0) {
                textSelection.markMoved();
            }
            if (hit != null) {
                textSelection.update(hit.messageIndex(), hit.lineIndex(), hit.kind(), charAt(hit, mx));
            }
            autoScrollSelection(mouseY);
            return true;
        }
        if (scrollbarDragging && maxScroll > 0) {
            if (textSelection.hasSelection()) textSelection.clear();
            lastScrollTime = ScreenCompat.now();
            int effBottom = newMessageCount > 0 ? barTop - NOTIF_H - 1 : msgBottom;
            int trackH = effBottom - msgTop;
            int thumbH = Math.max(MIN_THUMB_H, (int) ((long) trackH * trackH / messageTotalH));
            thumbH = Math.min(thumbH, trackH);
            int travelRange = trackH - thumbH;
            if (travelRange > 0) {
                int dy = (int) mouseY - scrollbarDragStartY;
                float newTarget = Mth.clamp(scrollbarDragStartOffset + (int) ((long) dy * maxScroll / travelRange), 0, maxScroll);
                scrollAnimFrom = scrollOffset; scrollAnimTo = newTarget;
                scrollAnimStart = ScreenCompat.now();
                if (!scrollAnimActive) { scrollAnimDuration = 80; scrollAnimActive = true; }
            }
            return true;
        }
        if (inputDragTarget != null && button == 0) {
            double mx = mouseX;
            if ((inputDragTarget == quickChatInput || inputDragTarget == searchInput)
                && isPanelSliding()) {
                mx -= currentPanelOffset();
            }
            suppressInputChange = true;
            try {
                InputCompat.onClick(inputDragTarget, mx, mouseY);
                inputDragTarget.setHighlightPos(inputDragAnchor);
            } finally {
                suppressInputChange = false;
            }
            return true;
        }
        return false;
    }

    // 处理鼠标释放
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (textSelection.isDragActive()) {
            textSelection.endDrag();
            if (!textSelection.didMove()) {
                double mx = mouseX;
                if (isPanelSliding()) mx -= currentPanelOffset();
                executeClickAction(mx, mouseY);
                textSelection.clear();
            }
            return true;
        }
        if (inputDragTarget != null) {
            inputDragTarget = null;
            inputDragAnchor = -1;
        }
        if (scrollbarDragging) { scrollbarDragging = false; return true; }
        return false;
    }

    // 处理图标点击
    private boolean handleIconClick(int mx, int my) {
        int iconY = barTop + (BAR_H - ICON_S) / 2;
        int gearX = panelX + 4;
        if (mx >= gearX && mx <= gearX + ICON_S && my >= iconY && my <= iconY + ICON_S) {
            if (emojiPanel.visible) beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
            if (searchPanel.visible) closeSearchPanel();
            boolean opening = !settingsMenu.visible;
            if (opening) {
                settingsMenu.visible = true;
                settingsAnimStart = ScreenCompat.now();
            } else {
                beginPopupClose(s -> settingsCloseStart = s, () -> settingsMenu.visible = false);
            }
            return true;
        }
        int sendX = panelX + panelW - PAD - ICON_S + 2;
        int emojiX = sendX - ICON_S - 6;
        if (mx >= emojiX && mx <= emojiX + ICON_S && my >= iconY && my <= iconY + ICON_S) {
            if (settingsMenu.visible) beginPopupClose(s -> settingsCloseStart = s, () -> settingsMenu.visible = false);
            if (searchPanel.visible) closeSearchPanel();
            boolean opening = !emojiPanel.visible;
            if (opening) {
                emojiPanel.visible = true;
                EmoteStore.refresh();
                emojiAnimStart = ScreenCompat.now();
                showMentions = false;
                emojiPanel.scroll = 0;
            } else {
                beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
            }
            return true;
        }
        if (mx >= sendX && mx <= sendX + ICON_S && my >= iconY && my <= iconY + ICON_S) {
            sendMessage(); return true;
        }
        return false;
    }

    // 处理拖入文件
    public void filesDragged(List<java.nio.file.Path> paths) {
        E33Log.info("[e33chat] filesDrop {} paths | emojiTab={}",
            paths.size(), emojiPanel.visible && emojiPanel.tab == 2);
        if (emojiPanel.visible && emojiPanel.tab == 2) {
            for (java.nio.file.Path p : paths) {
                java.io.File f = p.toFile();
                if (f.isFile() && EmoteStore.isImageFile(f)) {
                    EmoteStore.add(f);
                    break;
                }
            }
            return;
        }
        for (java.nio.file.Path p : paths) {
            String l = p.getFileName().toString().toLowerCase();
            if (l.endsWith(".png") || l.endsWith(".jpg") || l.endsWith(".jpeg")
                    || l.endsWith(".gif") || l.endsWith(".bmp")) {
                uploadQueue.enqueue(new com.niuqu.chatbubble.image.UploadQueue.UploadJob(p.toFile(), null, null, false, null));
                Minecraft.getInstance().execute(() -> ScreenCompat.setFocused(host.screen(), chatField));
                return;
            }
        }
    }

    // 添加剪贴板表情
    private void addClipboardEmote() {
        ImageLoader.executor().execute(() -> {
            LocalImageSource.PreparedImage prep = readClipboard();
            if (prep == null) return;
            Minecraft.getInstance().execute(() -> EmoteStore.addBytes(prep.bytes(), "paste_" + System.currentTimeMillis() + ".png"));
        });
    }

    // 从剪贴板上传
    private void startUploadFromClipboard() {
        ImageLoader.executor().execute(() -> {
            LocalImageSource.PreparedImage prep = readClipboard();
            if (prep == null) return;
            Minecraft.getInstance().execute(() -> uploadQueue.enqueue(new com.niuqu.chatbubble.image.UploadQueue.UploadJob(null, prep.bytes(), "clipboard", false, null)));
        });
    }

    // 读取剪贴板图片
    private static LocalImageSource.PreparedImage readClipboard() {
        try {
            return LocalImageSource.fromClipboard();
        } catch (Throwable t) {
            return null;
        }
    }

    // 处理消息右键
    private void handleContextClick(int mx, int my) {
        int menuH = CTX_ITEM_H * 2 + 2;
        int menuX = Math.min(contextX, panelX + panelW - CTX_W - 2);
        int menuY = contextY - menuH;
        if (menuY < msgTop) menuY = contextY + 4;
        if (mx >= menuX && mx <= menuX + CTX_W) {
            if (my >= menuY && my <= menuY + CTX_ITEM_H) {
                ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(contextMsgIndex);
                if (msg != null) { Minecraft.getInstance().keyboardHandler.setClipboard(msg.content().getString()); showToast("e33chat.toast.copied"); }
            } else if (my >= menuY + CTX_ITEM_H + 1 && my <= menuY + CTX_ITEM_H * 2 + 1) {
                replyTargetIndex = contextMsgIndex;
            }
        }
        contextMsgIndex = -1;
    }

    // 处理头像右键
    private void handleAvatarContextClick(int mx, int my) {
        int menuH = CTX_ITEM_H * 4 + 6;
        int menuX = Math.min(contextAvatarX, panelX + panelW - CTX_W - 2);
        int menuY = contextAvatarY - menuH;
        if (menuY < msgTop) menuY = contextAvatarY + 4;
        if (mx >= menuX && mx <= menuX + CTX_W) {
            ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(contextAvatarIndex);
            String name = msg != null ? msg.rawPlayerName() : null;
            if (name == null || name.isEmpty()) { contextAvatarIndex = -1; return; }
            if (my >= menuY && my <= menuY + CTX_ITEM_H) {
                ClientActions.sendCommand((ChatMessageStore.useTpa() ? "tpa " : "tp ") + name);
            } else if (my >= menuY + CTX_ITEM_H + 2 && my <= menuY + CTX_ITEM_H * 2 + 2) {
                whisperPartner = name;
                ChatMessageStore.clearUnreadWhisper(name);
                if (sidebarSearchBox != null) sidebarSearchBox.setValue("");
                host.focus(chatField); scrollToBottom = true;
            } else if (my >= menuY + CTX_ITEM_H * 2 + 4 && my <= menuY + CTX_ITEM_H * 3 + 4) {
                toggleBlockedPlayer();
            } else if (my >= menuY + CTX_ITEM_H * 3 + 6 && my <= menuY + menuH) {
                host.openPlayerProfile(name);
            }
        }
        contextAvatarIndex = -1;
    }

    // 切换玩家屏蔽
    private void toggleBlockedPlayer() {
        ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(contextAvatarIndex);
        if (msg == null) return;
        String name = msg.rawPlayerName();
        if (name == null || name.isEmpty()) {
            name = msg.senderName() != null ? msg.senderName().getString() : null;
        }
        if (name == null || name.isEmpty()) return;
        final String target = name;
        List<String> blocked = new ArrayList<>(Services.config().blockedPlayers());
        boolean nowBlocked = BlockList.isPlayerBlocked(
            msg.rawPlayerName(), msg.senderName(), blocked);
        if (nowBlocked) {
            blocked.removeIf(b -> b != null && b.trim().equalsIgnoreCase(target));
        } else {
            blocked.add(target.trim());
        }
        Services.saveConfig(Services.config().withBlockedPlayers(blocked));
        ChatMessageStore.purgeBlocked(blocked);
        ChatMessageStore.debugLog(() -> "[e33chat] Block list updated | name='" + target + "' | blocked=" + nowBlocked);
    }

    // 绘制主界面
    public void render(Object g, int mouseX, int mouseY, float delta) {
        tickSidebarAnimation();
        float anim = getAnimProgress();
        AnimationStyle pstyle = AnimationStyle.parse(Services.config().panelAnimStyle());
        int panelOffset = (pstyle == AnimationStyle.SLIDE) ? currentPanelOffset() : 0;
        boolean zoom = (pstyle == AnimationStyle.ZOOM) && anim < 1f;
        float panelScale = 1f;
        if (zoom) panelScale = 0.8f + 0.2f * Animation.easeOutBack(anim);
        MatrixApi.push(g);
        MatrixApi.translate(g, panelOffset, 0, 0);
        if (zoom) {
            float cx = panelX + panelW / 2f;
            MatrixApi.translate(g, cx, height / 2f, 0);
            MatrixApi.scale(g, panelScale, panelScale, 1f);
            MatrixApi.translate(g, -cx, -height / 2f, 0);
        }
        float panelOpacity = Services.config().panelOpacity() / 100f * anim;
        int fillLeft = (!sidebarAnimating && sidebarOpen && pstyle == AnimationStyle.SLIDE)
            ? (int)(anim * SIDEBAR_W) : panelX;
        if (Services.config().blurEnabled() && panelOpacity < 0.999f && !zoom) {
            BlurRenderer.blurPanel(g, panelOffset + fillLeft, 0, panelX + panelW - fillLeft, height);
        }
        com.niuqu.chatbubble.render.PanelBackground.ensureLoaded();
        if (com.niuqu.chatbubble.render.PanelBackground.available()) {
            com.niuqu.chatbubble.render.PanelBackground.draw(g, fillLeft, 0,
                panelX + panelW - fillLeft, height,
                panelOpacity * Services.config().panelBgOpacity() / 100f);
        } else {
            ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.PANEL_BG),
                fillLeft, 0, panelX + panelW - fillLeft, height, panelOpacity);
        }
        renderTitleBar(g, mouseX, mouseY, getBarAlpha());
        renderMessages(g, mouseX, mouseY);
        Style hovered = getHoveredStyle(mouseX, mouseY);
        HoverEvent hoverEvent = hovered == null ? null : hovered.getHoverEvent();
        if (hoverEvent != null) {
            String hoverAction = Services.hoverActionName(hoverEvent);
            if ("show_text".equalsIgnoreCase(hoverAction)) {
                Component hoverText = Services.hoverShowText(hoverEvent);
                if (hoverText != null) GuiTextApi.tooltip(g, font, hoverText, mouseX, mouseY);
            }
        }
        MatrixApi.translate(g, 0, 0, 50);
        renderNotificationBar(g, mouseX, mouseY);
        renderReplyBar(g, mouseX, mouseY);
        renderContextMenu(g, mouseX, mouseY);
        renderAvatarContextMenu(g, mouseX, mouseY);
        renderToast(g);
        renderBottomBar(g, mouseX, mouseY, getBarAlpha());
        renderMentionPopup(g, mouseX, mouseY);
        if (!overlayOpen() && commandSuggestions != null) {
            GuiTextApi.scissorOn(g, panelX, 0, panelX + panelW, height);
            SuggestorCompat.render(commandSuggestions, g, mouseX, mouseY);
            GuiTextApi.scissorOff(g);
        }
        MatrixApi.push(g);
        MatrixApi.translate(g, 0, 0, 100);
        renderPopupWithAnim(g, settingsAnimStart, settingsCloseStart, a -> () -> settingsMenu.render(g, mouseX, mouseY, font, c(), panelX, panelW, barTop, ChatUiShared::iconTex, a));
        renderPopupWithAnim(g, emojiAnimStart, emojiCloseStart, a -> () -> emojiPanel.render(g, mouseX, mouseY, font, c(), panelX, panelW, barTop, ICON_S, PAD, a));
        renderPopupWithAnim(g, quickAnimStart, quickCloseStart, a -> () -> quickChatPanel.render(g, mouseX, mouseY, font, c(), panelX, panelW, barTop, quickChatInput, a));
        renderPopupWithAnim(g, searchAnimStart, searchCloseStart, a -> () -> searchPanel.render(g, mouseX, mouseY, font, c(), panelX, panelW, barTop, searchInput, searchMatches, searchMatchIdx, a));
        renderPopupWithAnim(g, groupAnimStart, groupCloseStart, a -> () -> groupBrowser.render(g, mouseX, mouseY, font, c(), panelX, panelW, barTop, groupCreateInput, a));
        if (quickChatPanel.visible && quickChatInput != null) host.renderChildren(g, mouseX, mouseY, delta);
        MatrixApi.pop(g);
        MatrixApi.pop(g);
        if (sidebarOpen || sidebarAnimating) {
            MatrixApi.push(g);
            if (zoom) {
                float cx = panelX + panelW / 2f;
                MatrixApi.translate(g, cx, height / 2f, 0);
                MatrixApi.scale(g, panelScale, panelScale, 1f);
                MatrixApi.translate(g, -cx, -height / 2f, 0);
            }
            boolean fadeSidebar = !sidebarAnimating && (pstyle == AnimationStyle.FADE || zoom);
            int sidebarOffset = (closing && !fadeSidebar)
                ? (int) ((getAnimProgress() - 1.0f) * SIDEBAR_W)
                : (fadeSidebar ? 0 : getSidebarScreenX());
            MatrixApi.translate(g, sidebarOffset, 0, 50);
            renderSidebar(g, mouseX - sidebarOffset, mouseY, fadeSidebar ? getAnimProgress() : 1f);
            MatrixApi.pop(g);
            if (closing) sidebarSearchBox.setX(2 + sidebarOffset);
        }
        MatrixApi.push(g);
        MatrixApi.translate(g, 0, 0, 50);
        chatField.setX(inputX + panelOffset);
        host.renderChildren(g, mouseX, mouseY, delta);
        MatrixApi.pop(g);
    }

    // 绘制标题栏
    private void renderTitleBar(Object g, int mouseX, int mouseY, float panelAlpha) {
        int ty = titleY;
        int a255 = (int) (255 * panelAlpha);
        int c255 = (int) (255 * getAnimProgress());
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.TITLE_BAR), panelX, ty, panelW, TITLE_H, panelAlpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), panelX, ty + TITLE_H, panelW, 1, panelAlpha);
        int menuX = panelX + 3;
        int menuY = ty + (TITLE_H - ICON_S) / 2;
        boolean hoverMenu = mouseX >= menuX && mouseX <= menuX + ICON_S && mouseY >= menuY && mouseY <= menuY + ICON_S;
        if (hoverMenu) ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.HOVER_BG), menuX - 1, menuY - 1, ICON_S + 2, ICON_S + 2, panelAlpha);
        drawTextureIconAlpha(g, iconTex("menu"), menuX, menuY, ICON_S, getAnimProgress());
        String title = getDisplayTitle();
        int titleW = font.width(title);
        int titleX = UiLayout.centerX(panelX, panelW, titleW);
        int titleTextY = ty + (TITLE_H - font.lineHeight) / 2;
        GuiTextApi.drawString(g, font, title, titleX, titleTextY, ChatBubbleTheme.alphaBlend(c().textPrimary(), c255), false);
        long clockSec = System.currentTimeMillis() / 1000L;
        if (clockSec != clockStamp) {
            clockStamp = clockSec;
            clockText = LocalTime.now().format(TIME_FMT);
        }
        String time = clockText;
        int timeW = font.width(time);
        GuiTextApi.drawString(g, font, time,
            panelX + panelW - PAD - 20 - timeW, ty + (TITLE_H - font.lineHeight) / 2, ChatBubbleTheme.alphaBlend(c().timeColor(), c255), false);
        int closeX = panelX + panelW - 18;
        int closeY = ty + 6;
        boolean hoverClose = mouseX >= closeX && mouseX <= closeX + 12 && mouseY >= closeY && mouseY <= closeY + 12;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverClose ? UiElement.CLOSE_HOVER : UiElement.CLOSE_BG),
            closeX, closeY, 12, 12, panelAlpha);
        GuiTextApi.drawString(g, font, "✕", closeX + 6 - font.width("✕") / 2, closeY + 2, ChatBubbleTheme.alphaBlend(c().closeText(), c255), false);
    }

    // 判断悬停菜单按钮
    private boolean isMouseOverHamburger(double mx, double my) {
        int menuX = panelX + 3;
        int menuY = titleY + (TITLE_H - ICON_S) / 2;
        return mx >= menuX && mx <= menuX + ICON_S && my >= menuY && my <= menuY + ICON_S;
    }

    private static final int TAB_H = 16;

    // 判断标签栏可见
    private boolean tabsVisible() {
        return whisperPartner == null
            && com.niuqu.chatbubble.chat.GroupChannelState.supported()
            && Minecraft.getInstance().getCurrentServer() == null;
    }

    private java.util.List<Object[]> tabLayoutCache;
    private int tabLayoutFontHeight = -1;
    private int tabLayoutGroupStamp = -1;

    // 生成群组标签戳
    private int groupTabStamp() {
        int s = com.niuqu.chatbubble.chat.GroupChannelState.myGroups.size();
        for (String g : com.niuqu.chatbubble.chat.GroupChannelState.myGroups) s = s * 31 + g.hashCode();
        return s;
    }

    // 计算标签布局
    private java.util.List<Object[]> tabLayout() {
        int stamp = groupTabStamp();
        if (tabLayoutCache != null
                && tabLayoutFontHeight == font.lineHeight
                && stamp == tabLayoutGroupStamp) {
            return tabLayoutCache;
        }
        java.util.List<Object[]> tabs = new java.util.ArrayList<>();
        java.util.function.BiConsumer<String, String> add = (label, tab) -> {
            int w = font.width(label) + 12;
            tabs.add(new Object[]{w, tab, label});
        };
        add.accept(Component.translatable("e33chat.group.tab_all").getString(),
            com.niuqu.chatbubble.chat.GroupChannelState.TAB_ALL);
        add.accept(Component.translatable("e33chat.group.tab_world").getString(),
            com.niuqu.chatbubble.chat.GroupChannelState.TAB_WORLD);
        add.accept(Component.translatable("e33chat.group.tab_system").getString(),
            com.niuqu.chatbubble.chat.GroupChannelState.TAB_SYSTEM);
        for (String g : com.niuqu.chatbubble.chat.GroupChannelState.myGroups) add.accept(g, g);
        tabs.add(new Object[]{TAB_H - 2, "+", "+"});
        tabLayoutCache = tabs;
        tabLayoutFontHeight = font.lineHeight;
        tabLayoutGroupStamp = stamp;
        return tabs;
    }

    // 绘制标签栏
    private void renderTabStrip(Object g, int mouseX, int mouseY, int tabY) {
        String active = com.niuqu.chatbubble.chat.GroupChannelState.active();
        float alpha = getAnimProgress();
        int cx = panelX + 4;
        for (Object[] t : tabLayout()) {
            int tw = (Integer) t[0];
            String tab = (String) t[1], label = (String) t[2];
            int tx = cx;
            cx += tw + 4;
            boolean sel = label.equals("+") ? groupBrowser.visible : tab.equals(active);
            boolean hov = mouseX >= tx && mouseX <= tx + tw && mouseY >= tabY && mouseY <= tabY + TAB_H;
            int bg = sel ? c().sidebarItemSelected()
                : hov ? c().sidebarItemHover() : c().popupBg();
            GuiApi.fill(g, tx, tabY, tx + tw, tabY + TAB_H,
                ChatBubbleTheme.alphaBlend(bg, (int) (255 * alpha)));
            int textY = tabY + (TAB_H - font.lineHeight) / 2 + 1;
            int color = ChatBubbleTheme.alphaBlend(
                sel ? c().textPrimary() : c().textSecondary(), (int) (255 * alpha));
            if (label.equals("+")) {
                int cx2 = tx + tw / 2 - font.width("+") / 2;
                GuiTextApi.drawString(g, font, "+", cx2, textY, color, false);
            } else {
                GuiTextApi.drawString(g, font, label, tx + 6, textY, color, false);
            }
        }
    }

    // 检测标签栏点击
    private String hitTestTabStrip(double mouseX, double mouseY) {
        if (!tabsVisible()) return null;
        int tabY = msgTop;
        if (mouseY < tabY || mouseY > tabY + TAB_H) return null;
        int cx = panelX + 4;
        for (Object[] t : tabLayout()) {
            int tw = (Integer) t[0];
            if (mouseX >= cx && mouseX <= cx + tw) return (String) t[1];
            cx += tw + 4;
        }
        return null;
    }

    // 关闭群组浏览
    private void closeGroupBrowser() {
        beginPopupClose(s -> groupCloseStart = s, this::hideGroupBrowser);
        host.focus(chatField);
    }

    // 隐藏群组浏览
    private void hideGroupBrowser() {
        groupCloseStart = 0;
        groupBrowser.visible = false;
        if (groupCreateInput != null) groupCreateInput.setVisible(false);
    }

    // 绘制消息列表
    private void renderMessages(Object g, int mouseX, int mouseY) {
        long epoch = layoutEpoch();
        int storeSize = ChatMessageStore.getMessages().size();
        boolean storeShrank = storeSize < lastStoreSize;
        lastStoreSize = storeSize;
        if (epoch != lastLayoutEpoch || storeShrank) {
            lastLayoutEpoch = epoch;
            msgHeightCache.clear();
            msgMaxLineWCache.clear();
            msgLinesCache.clear();
            imageParseCache.clear();
        }
        bubbleRects.clear();
        clickableSpans.clear();
        textSpans.clear();
        List<ChatMessageStore.ChatMessage> messages;
        if (whisperPartner != null) {
            messages = ChatMessageStore.getWhisperMessages(whisperPartner);
        } else {
            messages = com.niuqu.chatbubble.chat.GroupChannelState.filterMessages(
                ChatMessageStore.getPublicMessages(),
                com.niuqu.chatbubble.chat.GroupChannelState.active());
        }
        int tabStripH = 0;
        if (tabsVisible()) {
            tabStripH = TAB_H + 2;
            renderTabStrip(g, mouseX, mouseY, msgTop);
        }
        if (messages.isEmpty()) return;
        int indicatorH = 0;
        if (whisperPartner != null) {
            indicatorH = 14;
            int indY = msgTop;
            ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.WHISPER_BAR), panelX, indY, panelW, indicatorH, getAnimProgress());
            String modeText = Component.translatable("e33chat.whisper.mode").getString() + ": " + whisperPartner;
            int modeTW = font.width(modeText);
            GuiTextApi.drawString(g, font, modeText, panelX + (panelW - modeTW) / 2, indY + 2, c().textPrimary(), false);
        }
        int effectiveMsgTop = msgTop + indicatorH + tabStripH;
        int effectiveMsgBottom = newMessageCount > 0 ? barTop - NOTIF_H - 1 : msgBottom;
        int areaH = effectiveMsgBottom - effectiveMsgTop;
        long layoutKey = epoch;
        layoutKey = layoutKey * 31 + ChatMessageStore.listVersion();
        layoutKey = layoutKey * 31 + storeSize;
        layoutKey = layoutKey * 31 + (whisperPartner != null ? whisperPartner.hashCode() : 0);
        String activeTab = com.niuqu.chatbubble.chat.GroupChannelState.active();
        layoutKey = layoutKey * 31 + (activeTab != null ? activeTab.hashCode() : 0);
        boolean hideAvatars = Services.config().hideRepeatedAvatars() != null
            && Services.config().hideRepeatedAvatars();
        layoutKey = layoutKey * 31 + Boolean.hashCode(hideAvatars);
        layoutKey = layoutKey * 31 + Appearance.messageGap();
        layoutKey = layoutKey * 31 + Services.config().timeSeparatorMinutes();
        ensureMessageLayout(messages, layoutKey);
        int totalH = msgLayoutTotalH;
        int prevMaxScroll = maxScroll;
        maxScroll = Math.max(0, totalH - areaH);
        this.messageTotalH = totalH;
        boolean wasAtBottom = scrollOffset >= prevMaxScroll - 2;
        String playerName = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getName().getString() : "";
        int currentMsgCount = messages.size();
        if (wasAtBottom) {
            newMessageCount = 0; hasNewMentionOrQuote = false;
            latestMentionIndex = -1; lastSeenMessageCount = currentMsgCount;
        } else if (currentMsgCount > lastSeenMessageCount) {
            for (int i = lastSeenMessageCount; i < currentMsgCount; i++) {
                var msg = messages.get(i);
                if (msg == null) continue;
                newMessageCount++;
                if (msg.content().getString().contains("@" + playerName)) {
                    hasNewMentionOrQuote = true; latestMentionIndex = i;
                }
                if (msg.replySender() != null && msg.replySender().equals(playerName)) {
                    hasNewMentionOrQuote = true;
                    if (i > latestMentionIndex) latestMentionIndex = i;
                }
            }
            lastSeenMessageCount = currentMsgCount;
        }
        if (firstRender) {
            scrollOffset = maxScroll; scrollToBottom = false; firstRender = false; scrollAnimActive = false;
        } else if (scrollAnimActive) {
            float t = Animation.progress(scrollAnimStart, scrollAnimDuration, false);
            scrollOffset = Math.round(scrollAnimFrom + (scrollAnimTo - scrollAnimFrom) * t);
            if (t >= 1.0f) { scrollOffset = Math.round(scrollAnimTo); scrollAnimActive = false; }
        } else if (scrollToBottom || wasAtBottom) {
            float newTarget = maxScroll;
            if (Math.abs(scrollOffset - newTarget) <= 3) {
                scrollOffset = Math.round(newTarget); scrollToBottom = false;
            } else {
                lastScrollTime = ScreenCompat.now();
                scrollAnimFrom = scrollOffset; scrollAnimTo = newTarget;
                scrollAnimStart = ScreenCompat.now(); scrollAnimDuration = 150; scrollAnimActive = true;
            }
        }
        scrollOffset = Mth.clamp(scrollOffset, 0, maxScroll);
        GuiTextApi.scissorOn(g, panelX, effectiveMsgTop, panelX + panelW, effectiveMsgBottom);
        int gap = Appearance.messageGap();
        int startIdx = firstVisibleIndex(messages, scrollOffset);
        for (int i = startIdx; i < messages.size(); i++) {
            var msg = messages.get(i);
            boolean grouped = msgGrouped[i];
            int h = getMsgHeight(msg) - (grouped ? NAME_H : 0);
            int screenY = effectiveMsgTop + msgOffsets[i] - scrollOffset;
            if (screenY >= effectiveMsgBottom) break;
            if (msgSepBefore[i]) {
                int ssy = effectiveMsgTop + msgOffsets[i] - (TIME_SEP_H + gap) - scrollOffset;
                if (ssy + TIME_SEP_H > effectiveMsgTop && ssy < effectiveMsgBottom)
                    renderTimeSeparator(g, msg.time(), ssy);
            }
            if (screenY + h <= effectiveMsgTop) continue;
            boolean showAvatar = !grouped;
            float mAlpha = 1f;
            int mDx = 0;
            int mDy = 0;
            float mScale = 1f;
            if (Services.config().animationEnabled()) {
                AnimationStyle mstyle = AnimationStyle.parse(Services.config().messageAnimStyle());
                if (mstyle != AnimationStyle.NONE) {
                    int tailIdx = messages.size() - 1 - i;
                    float raw = (float) (System.currentTimeMillis() - msg.time() - tailIdx * 40L) / 250f;
                    if (raw < 1f) {
                        float curve = Animation.styleCurve(mstyle, raw);
                        mAlpha = curve;
                        switch (mstyle) {
                            case SLIDE -> mDx = Math.round((1f - curve) * 40f) * (msg.isOwn() ? 1 : -1);
                            case FADE -> {   }
                            case ZOOM -> mScale = 0.8f + 0.2f * Animation.easeOutBack(curve);
                            default -> { }
                        }
                    }
                }
            }
            MatrixApi.push(g);
            MatrixApi.translate(g, mDx, mDy, 0);
            if (mScale != 1f) {
                float bs = Appearance.bubbleScale(font.lineHeight);
                int zMaxW = panelW - Appearance.avatarSize() - PAD * 2 - BUBBLE_PAD_X * 2 - 16;
                Integer cachedZW = msgMaxLineWCache.get(msg);
                if (cachedZW == null) {
                    int zW = 0;
                    for (var zl : wrapContent(msg.content(), Appearance.bubbleWrapWidth(zMaxW, font.lineHeight)))
                        zW = Math.max(zW, font.width(zl));
                    cachedZW = zW;
                    msgMaxLineWCache.put(msg, cachedZW);
                }
                int zBubbleW = (int)((cachedZW + BUBBLE_PAD_X * 2) * bs);
                int zBubbleX = msg.isOwn()
                    ? panelX + panelW - PAD - Appearance.avatarSize() - 4 - zBubbleW
                    : panelX + PAD + Appearance.avatarSize() + 4;
                int zBubbleY = screenY + (grouped ? 0 : NAME_H);
                MatrixApi.translate(g, zBubbleX + zBubbleW / 2f, zBubbleY, 0);
                MatrixApi.scale(g, mScale, mScale, 1f);
                MatrixApi.translate(g, -(zBubbleX + zBubbleW / 2f), -zBubbleY, 0);
            }
            renderBubble(g, msg, msgFullIndex[i], screenY, mouseX, mouseY, mAlpha, showAvatar);
            MatrixApi.pop(g);
        }
        renderScrollbar(g, mouseX, mouseY, effectiveMsgBottom);
        GuiTextApi.scissorOff(g);
    }

    // 绘制滚动条
    private void renderScrollbar(Object g, int mouseX, int mouseY, int effectiveMsgBottom) {
        if (maxScroll <= 0) return;
        boolean inZone = mouseX >= panelX + panelW - SCROLLBAR_HOVER_ZONE
            && mouseX <= panelX + panelW && mouseY >= msgTop && mouseY < effectiveMsgBottom;
        boolean recentlyScrolled = ScreenCompat.now() - lastScrollTime < 1000;
        float target = (inZone || scrollbarDragging || recentlyScrolled) ? 1f : 0f;
        scrollbarAlpha = Animation.lerpTo(scrollbarAlpha, target, 0.15f, 0.005f);
        if (scrollbarAlpha <= 0.005f && !scrollbarDragging) return;
        int trackX = panelX + panelW - SCROLLBAR_WIDTH;
        int trackTop = msgTop;
        int trackBottom = effectiveMsgBottom;
        int trackH = trackBottom - trackTop;
        GuiApi.fill(g, trackX, trackTop, trackX + SCROLLBAR_WIDTH, trackBottom,
            ChatBubbleTheme.alphaBlend(c().scrollbar(), (int) (0x1A * scrollbarAlpha)));
        int thumbH = Math.max(MIN_THUMB_H, (int) ((long) trackH * trackH / messageTotalH));
        thumbH = Math.min(thumbH, trackH);
        int travelRange = trackH - thumbH;
        int thumbY = trackTop + (int) ((long) scrollOffset * travelRange / maxScroll);
        boolean hovering = !scrollbarDragging
            && mouseX >= trackX && mouseX < trackX + SCROLLBAR_WIDTH
            && mouseY >= thumbY && mouseY < thumbY + thumbH;
        scrollbarHovered = hovering || scrollbarDragging;
        float thumbBase = scrollbarDragging ? 0xAA : scrollbarHovered ? 0x88 : 0x66;
        GuiApi.fill(g, trackX, thumbY, trackX + SCROLLBAR_WIDTH, thumbY + thumbH,
            ChatBubbleTheme.alphaBlend(c().scrollbar(), (int) (thumbBase * scrollbarAlpha)));
    }

    // 绘制时间分隔
    private void renderTimeSeparator(Object g, long timeMillis, int y) {
        String text = ChatMessageStore.formatTime(timeMillis);
        int tw = font.width(text);
        int tx = UiLayout.centerX(panelX, panelW, tw);
        GuiApi.fill(g, tx - 6, y + 2, tx + tw + 6, y + TIME_SEP_H - 2, ChatBubbleTheme.alphaBlend(c().toastBg(), 0x44));
        GuiTextApi.drawString(g, font, text, tx, y + 3, c().timeColor(), false);
    }

    // 换行排版文本
    private List<FormattedCharSequence> wrapContent(Component c, int width) {
        List<Component> paras = new ArrayList<>();
        MutableComponent[] cur = { Component.empty() };
        c.visit((style, text) -> {
            int start = 0;
            for (int i = 0; i < text.length(); i++) {
                if (text.charAt(i) == '\n') {
                    if (i > start) cur[0].append(Component.literal(text.substring(start, i)).withStyle(style));
                    paras.add(cur[0]);
                    cur[0] = Component.empty();
                    start = i + 1;
                }
            }
            if (start < text.length()) cur[0].append(Component.literal(text.substring(start)).withStyle(style));
            return Optional.empty();
        }, Style.EMPTY);
        paras.add(cur[0]);
        while (!paras.isEmpty() && paras.get(0).getString().isEmpty()) paras.remove(0);
        while (!paras.isEmpty() && paras.get(paras.size() - 1).getString().isEmpty()) paras.remove(paras.size() - 1);
        List<FormattedCharSequence> out = new ArrayList<>();
        for (Component p : paras) out.addAll(font.split(p, width));
        if (out.isEmpty()) out.addAll(font.split(c, width));
        return out;
    }

    // 缓存换行结果
    private List<FormattedCharSequence> wrapContentCached(ChatMessageStore.ChatMessage msg, Component c, int width) {
        if (msgLinesCache.size() > 512) msgLinesCache.clear();
        var byWidth = msgLinesCache.computeIfAbsent(msg, k -> new java.util.HashMap<>());
        List<FormattedCharSequence> hit = byWidth.get(width);
        if (hit != null) return hit;
        List<FormattedCharSequence> lines = wrapContent(c, width);
        byWidth.put(width, lines);
        return lines;
    }

    // 查找命中文本片段
    private TextSpan findTextSpanAt(double mouseX, double mouseY) {
        for (int i = textSpans.size() - 1; i >= 0; i--) {
            TextSpan s = textSpans.get(i);
            if (mouseX >= s.x() && mouseX <= s.x() + s.w()
                && mouseY >= s.y() && mouseY <= s.y() + s.h()) {
                return s;
            }
        }
        return null;
    }

    // 查找最近文本片段
    private TextSpan findNearestTextSpan(double mouseX, double mouseY) {
        TextSpan best = null;
        double bestDist = Double.MAX_VALUE;
        for (TextSpan s : textSpans) {
            double cx = Math.max(s.x(), Math.min(mouseX, s.x() + s.w()));
            double cy = Math.max(s.y(), Math.min(mouseY, s.y() + s.h()));
            double dx = mouseX - cx;
            double dy = mouseY - cy;
            double dist = dx * dx + dy * dy;
            if (dist < bestDist) {
                bestDist = dist;
                best = s;
            }
        }
        return best;
    }

    // 选区自动滚动
    private void autoScrollSelection(double mouseY) {
        boolean changed = false;
        if (mouseY < msgTop + 16 && scrollOffset > 0) {
            scrollOffset = Math.max(0, scrollOffset - 4);
            changed = true;
        } else if (mouseY > msgBottom - 16 && scrollOffset < maxScroll) {
            scrollOffset = Math.min(maxScroll, scrollOffset + 4);
            changed = true;
        }
        if (changed) {
            textSelection.markMoved();
            scrollToBottom = false;
            scrollAnimActive = false;
            lastScrollTime = ScreenCompat.now();
        }
    }

    // 计算字符位置
    private int charAt(TextSpan span, double mouseX) {
        String text = span.text();
        if (text.isEmpty()) return 0;
        double localX = (mouseX - span.x()) / span.scale();
        int lo = 0;
        int hi = text.codePointCount(0, text.length());
        Object visual = span.visualLine();
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            double w;
            if (visual instanceof FormattedCharSequence ot) {
                w = prefixWidth(ot, mid);
            } else {
                w = font.width(text.substring(0, text.offsetByCodePoints(0, mid)));
            }
            if (w <= localX) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    // 执行点击动作
    private void executeClickAction(double mouseX, double mouseY) {
        Style style = getHoveredStyle(mouseX, mouseY);
        if (style != null && style.getClickEvent() != null) {
            ClickEvent click = style.getClickEvent();
            String action = Services.clickAction(click);
            if ("SUGGEST_COMMAND".equals(action)) {
                chatField.setValue(StyleCompat.clickValue(click));
            } else if ("OPEN_FILE".equals(action)) {
                ClientActions.openFile(new java.io.File(StyleCompat.clickValue(click)));
            } else if ("OPEN_URL".equals(action)) {
                String clickUrl = StyleCompat.clickValue(click);
                if (clickUrl != null && (clickUrl.startsWith("http://") || clickUrl.startsWith("https://"))) {
                    ClientActions.openUrl(clickUrl);
                }
            } else if ("RUN_COMMAND".equals(action)) {
                String command = StyleCompat.clickValue(click);
                if (command != null) ClientActions.sendCommand(command);
            } else if ("COPY_TO_CLIPBOARD".equals(action)) {
                String value = StyleCompat.clickValue(click);
                if (value != null) Minecraft.getInstance().keyboardHandler.setClipboard(value);
            }
        }
    }

    // 判断面板滑动中
    private boolean isPanelSliding() {
        return Services.config().animationEnabled() && getAnimProgress() < 1.0f;
    }

    // 计算面板偏移
    private int currentPanelOffset() {
        if (AnimationStyle.parse(Services.config().panelAnimStyle()) != AnimationStyle.SLIDE)
            return 0;
        float anim = getAnimProgress();
        int moveDist;
        if (sidebarOpen) {
            moveDist = closing ? panelW : SIDEBAR_W;
        } else {
            moveDist = panelW;
        }
        return (int) ((anim - 1.0f) * moveDist);
    }

    // 判断是否显示头像
    private boolean avatarVisibleAt(int index) {
        var cfg = Services.config();
        if (!(cfg.hideRepeatedAvatars() != null && cfg.hideRepeatedAvatars())) return true;
        ChatMessageStore.ChatMessage msg = ChatMessageStore.getMessageAt(index);
        ChatMessageStore.ChatMessage prev = ChatMessageStore.getMessageAt(index - 1);
        return !MessageGrouping.isSameGroup(prev, msg);
    }

    // 判断系统发送者
    private static boolean isSystemSender(ChatMessageStore.ChatMessage msg) {
        if (msg.isSystem() || !"\u7cfb\u7edf".equals(msg.senderName().getString())) return false;
        UUID id = msg.senderUUID();
        return id == null || (id.getMostSignificantBits() == 0L && id.getLeastSignificantBits() == 0L);
    }

    // 获取消息高度
    private int getMsgHeight(ChatMessageStore.ChatMessage msg) {
        Integer cached = msgHeightCache.get(msg);
        if (cached != null) return cached;
        int h;
        if (msg.isSystem()) {
            List<FormattedCharSequence> lines = wrapContent(msg.content(), panelW - PAD * 2 - 20);
            h = lines.size() * font.lineHeight + 4;
        } else {
            int bubbleMaxW = panelW - Appearance.avatarSize() - PAD * 2 - BUBBLE_PAD_X * 2 - 16;
            BracketCodec.ParseResult parsed = parseImages(msg);
            if (!parsed.images().isEmpty()
                    && parsed.images().stream().allMatch(BracketCodec.ImageRef::emote)
                    && parsed.textWithoutImages().getString().isBlank()) {
                h = NAME_H + font.lineHeight + 2 + EMOTE_MAX_SIZE + 2;
                msgHeightCache.put(msg, h);
                return h;
            }
            if (!parsed.images().isEmpty()) {
                List<FormattedCharSequence> imgLines = wrapContent(parsed.textWithoutImages(), bubbleMaxW);
                int textH = imgLines.size() * font.lineHeight;
                int imgH = 0;
                for (var ref : parsed.images()) imgH += imageEdgeHeight(ref.url()) + 2;
                h = NAME_H + textH + imgH;
                if (msg.replyContent() != null) h += font.lineHeight + 7;
                msgHeightCache.put(msg, h);
                return h;
            }
            float s = Appearance.bubbleScale(font.lineHeight);
            List<FormattedCharSequence> lines = wrapContent(parsed.textWithoutImages(), Appearance.bubbleWrapWidth(bubbleMaxW, font.lineHeight));
            double contentH = lines.size() * font.lineHeight + BUBBLE_PAD_Y * 2;
            if (msg.replyContent() != null) contentH += font.lineHeight + 7;
            h = NAME_H + (int) (contentH * s);
        }
        msgHeightCache.put(msg, h);
        return h;
    }

    // 解析消息图片
    private BracketCodec.ParseResult parseImages(ChatMessageStore.ChatMessage msg) {
        if (!Services.config().receiveImages()) {
            return new BracketCodec.ParseResult(
                BracketCodec.toPlaceholderText(msg.content()), java.util.List.of());
        }
        BracketCodec.ParseResult cached = imageParseCache.get(msg);
        if (cached != null) return cached;
        cached = BracketCodec.parseOrExtract(msg.content());
        imageParseCache.put(msg, cached);
        return cached;
    }

    // 获取动图条目
    private com.niuqu.chatbubble.image.AnimatedImageLoader.Entry animatedEntry(String url) {
        var entry = com.niuqu.chatbubble.image.AnimatedImageLoader.getOrLoad(url, null);
        if (entry != null) return entry;
        return url != null && url.startsWith("e33chat://media/")
            ? com.niuqu.chatbubble.image.AnimatedImageLoader.getOrLoadAny(url, null)
            : null;
    }

    // 判断动图加载中
    private static boolean animatedPending(
            com.niuqu.chatbubble.image.AnimatedImageLoader.Entry animated) {
        return animated != null && !animated.ready() && !animated.failed() && !animated.staticImage();
    }

    // 获取动图纹理
    private static com.niuqu.chatbubble.image.AnimatedImageLoader.FrameTex animatedTex(
            com.niuqu.chatbubble.image.AnimatedImageLoader.Entry animated) {
        if (animated == null || !animated.ready()) return null;
        var tex = animated.texture();
        return tex == null ? null
            : new com.niuqu.chatbubble.image.AnimatedImageLoader.FrameTex(tex, animated.width(), animated.height());
    }

    // 计算图片显示高度
    private int imageEdgeHeight(String url) {
        int maxW = Math.max(80, panelW - Appearance.avatarSize() - PAD * 2 - 16);
        var animated = animatedEntry(url);
        if (animated != null && animated.ready() && animated.width() > 0 && animated.height() > 0) {
            float ratio = Math.min((float) maxW / animated.width(),
                (float) maxW / animated.height());
            ratio = Math.min(1f, ratio);
            return Math.max(1, (int) (animated.height() * ratio));
        }
        ImageEntry entry = animatedPending(animated) ? null : ImageLoader.getOrLoad(url);
        if (entry != null && entry.state() == ImageEntry.State.LOADED
                && entry.width() > 0 && entry.height() > 0) {
            float ratio = Math.min((float) maxW / entry.width(),
                (float) maxW / entry.height());
            ratio = Math.min(1f, ratio);
            return Math.max(1, (int) (entry.height() * ratio));
        }
        return maxW;
    }

    // 私聊发送者显示名
    private static Component displaySenderName(ChatMessageStore.ChatMessage msg) {
        if (msg.whisper() && !msg.isOwn() && msg.rawPlayerName() != null
            && !msg.rawPlayerName().isEmpty()) {
            Component cached = ChatMessageStore.decoratedNameFor(msg.rawPlayerName());
            if (cached != null && cached.getString().contains(msg.rawPlayerName())) return cached;
        }
        return msg.senderName();
    }

    // 绘制消息气泡
    private void renderBubble(Object g, ChatMessageStore.ChatMessage msg, int index, int baseY, int mouseX, int mouseY, float alpha, boolean showAvatar) {
        if (msg.isSystem()) {
            List<FormattedCharSequence> lines = wrapContentCached(msg, msg.content(), panelW - PAD * 2 - 20);
            int yy = baseY + 2;
            Style fb = findRootClickStyle(msg.content());
            int sysColor = ChatBubbleTheme.alphaBlend(c().textMuted(), (int)(255 * alpha));
            for (int li = 0; li < lines.size(); li++) {
                FormattedCharSequence line = lines.get(li);
                int lw = font.width(line);
                renderLineWithClicks(g, line, panelX + (panelW - lw) / 2, yy, sysColor, fb,
                    index, li, TextSpan.KIND_CONTENT, 1f, c().panelBg(), textSelection);
                yy += font.lineHeight;
            }
            return;
        }
        boolean own = msg.isOwn();
        int bubbleMaxW = panelW - Appearance.avatarSize() - PAD * 2 - BUBBLE_PAD_X * 2 - 16;
        BracketCodec.ParseResult parsed = parseImages(msg);
        if (!parsed.images().isEmpty()
                && parsed.images().stream().allMatch(BracketCodec.ImageRef::emote)
                && parsed.textWithoutImages().getString().isBlank()) {
            renderEmoteMessage(g, msg, index, baseY, own, alpha, showAvatar);
            return;
        }
        List<FormattedCharSequence> lines = wrapContentCached(msg, parsed.textWithoutImages(), bubbleMaxW);
        if (!parsed.images().isEmpty()) {
            renderNoBubbleMessage(g, msg, index, baseY, own, alpha, parsed, lines, showAvatar);
            return;
        }
        float s = Appearance.bubbleScale(font.lineHeight);
        lines = wrapContentCached(msg, parsed.textWithoutImages(), Appearance.bubbleWrapWidth(bubbleMaxW, font.lineHeight));
        Integer cachedTextW = msgMaxLineWCache.get(msg);
        int textW;
        if (cachedTextW != null) {
            textW = cachedTextW;
        } else {
            textW = 0;
            for (var line : lines) textW = Math.max(textW, font.width(line));
            if (msgMaxLineWCache.size() < 512) msgMaxLineWCache.put(msg, textW);
        }
        int bubbleW = (int) ((textW + BUBBLE_PAD_X * 2) * s);
        int bubbleH = (int) ((lines.size() * font.lineHeight + BUBBLE_PAD_Y * 2) * s);
        int avatarX, bubbleX;
        if (own) {
            avatarX = panelX + panelW - PAD - Appearance.avatarSize();
            bubbleX = avatarX - UiTokens.AVATAR_GAP - bubbleW;
        } else {
            avatarX = panelX + PAD;
            bubbleX = avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP;
        }
        int nameY = baseY;
        if (showAvatar && !isSystemSender(msg) && !msg.senderName().getString().isEmpty()) {
            int maxNameW = panelW - Appearance.avatarSize() - PAD * 2 - 20;
            Component sn = displaySenderName(msg);
            FormattedCharSequence nameSeq;
            if (font.width(sn) > maxNameW) {
                String cut = font.plainSubstrByWidth(sn.getString(), maxNameW - font.width("..."));
                nameSeq = Component.literal(cut + "...").getVisualOrderText();
            } else {
                nameSeq = sn.getVisualOrderText();
            }
            int nameW = font.width(nameSeq);
            int startX = own ? (bubbleX + bubbleW - nameW) : bubbleX;
            renderLineWithClicks(g, nameSeq, startX, nameY,
                ChatBubbleTheme.alphaBlend(c().nameColor(), (int) (255 * alpha)), null,
                index, 0, TextSpan.KIND_NAME, 1f, c().panelBg(), textSelection, false);
        }
        int bubbleY = baseY + (showAvatar ? NAME_H : 0);
        int avatarY = baseY;
        int bg = own
            ? ChatBubbleConfig.parseHexColor(Services.config().ownBubbleColor(), 0xFF1E90FF)
            : ChatBubbleConfig.parseHexColor(Services.config().otherBubbleColor(), c().contextHover());
        int fg = own
            ? ChatBubbleConfig.parseHexColor(Services.config().ownTextColor(), 0xFFFFFFFF)
            : ChatBubbleConfig.parseHexColor(Services.config().otherTextColor(), c().textPrimary());
        RoundRectRenderer.fill(g, bubbleX, bubbleY, bubbleX + bubbleW, bubbleY + bubbleH,
            Services.config().bubbleCornerRadius() * s, ChatBubbleTheme.alphaBlend(bg, (int)(255 * alpha)));
        Style fbP = findRootClickStyle(msg.content());
        int fgA = ChatBubbleTheme.alphaBlend(fg, (int)(255 * alpha));
        for (int li = 0; li < lines.size(); li++) {
            int textSX = bubbleX + (int)(BUBBLE_PAD_X * s);
            int textSY = bubbleY + (int)(BUBBLE_PAD_Y * s) + (int)(li * font.lineHeight * s);
            int beforeText = textSpans.size();
            int beforeLine = clickableSpans.size();
            MatrixApi.push(g);
            MatrixApi.translate(g, textSX, textSY, 0);
            if (s != 1f) MatrixApi.scale(g, s, s, 1f);
            renderLineWithClicks(g, lines.get(li), 0, 0, fgA, fbP,
                index, li, TextSpan.KIND_CONTENT, s, bg, textSelection);
            MatrixApi.pop(g);
            for (int i = beforeLine; i < clickableSpans.size(); i++) {
                ClickableSpan sp = clickableSpans.get(i);
                clickableSpans.set(i, new ClickableSpan(
                    textSX + (int)(sp.x * s),
                    textSY + (int)(sp.y * s),
                    Math.max(1, (int)(sp.w * s)),
                    Math.max(1, (int)(sp.h * s)),
                    sp.style));
            }
            for (int i = beforeText; i < textSpans.size(); i++) {
                TextSpan sp = textSpans.get(i);
                textSpans.set(i, sp.withPosition(
                    textSX + (int)(sp.x() * s),
                    textSY + (int)(sp.y() * s),
                    Math.max(1, (int)(sp.w() * s)),
                    Math.max(1, (int)(sp.h() * s))));
            }
        }
        String skinName = (msg.rawPlayerName() != null && !msg.rawPlayerName().isEmpty())
            ? msg.rawPlayerName() : msg.senderName().getString();
        if (showAvatar && !isSystemSender(msg)) {
            boolean offline = !msg.isOwn() && !msg.isSystem()
                && SkinResolver.isOffline(msg.senderUUID(), skinName);
            SkinResolver.drawAvatar(g, msg.senderUUID(), skinName,
                avatarX, avatarY, Appearance.avatarSize(), Appearance.avatarSize() + 2, alpha, offline);
        }
        if (msg.duplicateCount() > 1) {
            String label = "x" + msg.duplicateCount();
            int labelW = (int)(font.width(label) * s);
            int labelX, labelY = bubbleY + (bubbleH - (int)(font.lineHeight * s)) / 2;
            if (own) { labelX = bubbleX - labelW - 3; } else { labelX = bubbleX + bubbleW + 3; }
            MatrixApi.push(g);
            MatrixApi.translate(g, labelX, labelY, 0);
            if (s != 1f) MatrixApi.scale(g, s, s, 1f);
            GuiTextApi.drawString(g, font, label, 0, 0, ChatBubbleTheme.alphaBlend(c().duplicateLabel(), (int)(255 * alpha)), false);
            MatrixApi.pop(g);
        }
        if (msg.replyContent() != null) {
            int quoteMaxW = panelW - PAD * 2 - Appearance.avatarSize() - 24;
            String quoteText = "↳ " + msg.replySender() + ": " + msg.replyContent();
            String quoteDisplay = font.plainSubstrByWidth(quoteText, Math.max(8, (int)((quoteMaxW - 10) / s)));
            if (!quoteDisplay.equals(quoteText)) quoteDisplay += "...";
            int quoteTextW = (int)(font.width(quoteDisplay) * s);
            int quoteW = Math.min(quoteTextW + (int)(8 * s), quoteMaxW);
            int quoteH = Math.max(1, (int)((font.lineHeight + 4) * s));
            int quoteY = bubbleY + bubbleH + 3;
            int quoteX;
            if (own) { quoteX = bubbleX + bubbleW - quoteW; } else { quoteX = bubbleX; }
            if (quoteX < panelX + PAD) quoteX = panelX + PAD;
            if (quoteX + quoteW > panelX + panelW - PAD) quoteW = panelX + panelW - PAD - quoteX;
            RoundRectRenderer.fill(g, quoteX, quoteY, quoteX + quoteW, quoteY + quoteH, Services.config().bubbleCornerRadius() * s, ChatBubbleTheme.alphaBlend(c().contextHover(), (int)(255 * alpha)));
            int beforeText = textSpans.size();
            MatrixApi.push(g);
            MatrixApi.translate(g, quoteX + (int)(4 * s), quoteY + (int)(2 * s), 0);
            if (s != 1f) MatrixApi.scale(g, s, s, 1f);
            renderLineWithClicks(g, Component.literal(quoteDisplay).getVisualOrderText(), 0, 0,
                ChatBubbleTheme.alphaBlend(c().textSecondary(), (int) (255 * alpha)), null,
                index, 0, TextSpan.KIND_QUOTE, s, c().contextHover(), textSelection);
            MatrixApi.pop(g);
            for (int i = beforeText; i < textSpans.size(); i++) {
                TextSpan sp = textSpans.get(i);
                textSpans.set(i, sp.withPosition(
                    quoteX + (int)(4 * s) + (int)(sp.x() * s),
                    quoteY + (int)(2 * s) + (int)(sp.y() * s),
                    Math.max(1, (int)(sp.w() * s)),
                    Math.max(1, (int)(sp.h() * s))));
            }
        }
        bubbleRects.add(new int[]{bubbleX, bubbleY, bubbleW, bubbleH, index});
        if (index == searchHighlightIndex)
            GuiTextApi.border(g, bubbleX - 1, bubbleY - 1, bubbleW + 2, bubbleH + 2, ChatSearchPanel.HIGHLIGHT);
    }

    // 绘制无气泡消息
    private void renderNoBubbleMessage(Object g, ChatMessageStore.ChatMessage msg, int index, int baseY,
            boolean own, float alpha, BracketCodec.ParseResult parsed, List<FormattedCharSequence> lines, boolean showAvatar) {
        int avatarX = own ? panelX + panelW - PAD - Appearance.avatarSize() : panelX + PAD;
        if (showAvatar && !isSystemSender(msg) && !msg.senderName().getString().isEmpty()) {            int maxNameW = panelW - Appearance.avatarSize() - PAD * 2 - 20;
            Component sn = displaySenderName(msg);
            FormattedCharSequence nameSeq;
            if (font.width(sn) > maxNameW) {
                String cut = font.plainSubstrByWidth(sn.getString(), maxNameW - font.width("..."));
                nameSeq = Component.literal(cut + "...").getVisualOrderText();
            } else {
                nameSeq = sn.getVisualOrderText();
            }
            int nameW = font.width(nameSeq);
            int startX = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - nameW) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP);
            int nameY = baseY;
            renderLineWithClicks(g, nameSeq, startX, nameY,
                ChatBubbleTheme.alphaBlend(c().nameColor(), (int) (255 * alpha)), null,
                index, 0, TextSpan.KIND_NAME, 1f, c().panelBg(), textSelection, false);
        }
        boolean offline = !msg.isOwn() && !msg.isSystem()
            && SkinResolver.isOffline(msg.senderUUID(), msg.rawPlayerName());
        if (showAvatar && !isSystemSender(msg)) {
            SkinResolver.drawAvatar(g, msg.senderUUID(), msg.rawPlayerName(),
                avatarX, baseY, Appearance.avatarSize(), Appearance.avatarSize() + 2, alpha, offline);
        }
        int maxTextW = 0;
        for (var line : lines) maxTextW = Math.max(maxTextW, font.width(line));
        int textX = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - maxTextW) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP);
        int y = baseY + (showAvatar ? NAME_H : 0);
        if (!lines.isEmpty()) {
            int fg = own
                ? ChatBubbleConfig.parseHexColor(Services.config().ownTextColor(), 0xFFFFFFFF)
                : ChatBubbleConfig.parseHexColor(Services.config().otherTextColor(), c().textPrimary());
            Style fb = findRootClickStyle(msg.content());
            int fgA = ChatBubbleTheme.alphaBlend(fg, (int) (255 * alpha));
            for (int li = 0; li < lines.size(); li++)
                renderLineWithClicks(g, lines.get(li), textX, y + li * font.lineHeight, fgA, fb,
                    index, li, TextSpan.KIND_CONTENT, 1f, c().panelBg(), textSelection);
            y += lines.size() * font.lineHeight;
        }
        int maxImgW = Math.max(80, panelW - Appearance.avatarSize() - PAD * 2 - 16);
        for (var ref : parsed.images()) {
            int w = maxImgW, h = maxImgW;
            var animated = animatedEntry(ref.url());
            var animatedFrame = animatedTex(animated);
            if (animatedFrame != null && animatedFrame.width() > 0 && animatedFrame.height() > 0) {
                float ratio = Math.min((float) maxImgW / animatedFrame.width(),
                    (float) maxImgW / animatedFrame.height());
                ratio = Math.min(1f, ratio);
                w = Math.max(1, (int) (animatedFrame.width() * ratio));
                h = Math.max(1, (int) (animatedFrame.height() * ratio));
            } else {
                ImageEntry entry = animatedPending(animated) ? null : ImageLoader.getOrLoad(ref.url());
                if (entry != null && entry.state() == ImageEntry.State.LOADED
                        && entry.width() > 0 && entry.height() > 0) {
                    float ratio = Math.min((float) maxImgW / entry.width(),
                        (float) maxImgW / entry.height());
                    ratio = Math.min(1f, ratio);
                    w = Math.max(1, (int) (entry.width() * ratio));
                    h = Math.max(1, (int) (entry.height() * ratio));
                }
            }
            int imgX = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - w) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP);
            if (animatedFrame != null) {
                GuiApi.blit(g, animatedFrame.texture(), imgX, y, w, h,
                    0f, 0f, animatedFrame.width(), animatedFrame.height(), animatedFrame.width(), animatedFrame.height(), 0xFFFFFFFF);
            } else {
                ImageEntry entry = animatedPending(animated) ? null : ImageLoader.getOrLoad(ref.url());
                if (entry != null && entry.state() == ImageEntry.State.LOADED && entry.textureId() != null) {
                    GuiApi.blit(g, entry.textureId(), imgX, y, w, h,
                        0f, 0f, entry.width(), entry.height(), entry.width(), entry.height(), 0xFFFFFFFF);
                } else {
                    boolean limited = entry != null && entry.state() == ImageEntry.State.FAILED
                        && entry.failure() != null && entry.failure().contains("rate limited");
                    String txt = limited
                        ? Component.translatable("e33chat.image.ratelimited").getString()
                        : entry != null && entry.state() == ImageEntry.State.FAILED
                            ? Component.translatable("e33chat.image.failed").getString()
                            : Component.translatable("e33chat.image.loading").getString();
                    GuiTextApi.drawString(g, font, txt, imgX, y,
                        ChatBubbleTheme.alphaBlend(limited ? 0xFFFF5555 : c().textSecondary(), (int) (255 * alpha)), false);
                }
            }
            Style st = Style.EMPTY
                .withClickEvent(StyleCompat.openUrl(ref.url()))
                .withHoverEvent(StyleCompat.showText(Component.literal(ref.url())));
            clickableSpans.add(new ClickableSpan(imgX, y, w, h, st));
            y += h + 2;
        }
        if (msg.duplicateCount() > 1) {
            String label = "x" + msg.duplicateCount();
            int lx = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - font.width(label) - 3) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP + 3);
            GuiTextApi.drawString(g, font, label, lx, baseY + (showAvatar ? NAME_H + 2 : 2),
                ChatBubbleTheme.alphaBlend(c().duplicateLabel(), (int) (255 * alpha)), false);
        }
        if (msg.replyContent() != null) {
            int quoteMaxW = panelW - PAD * 2 - Appearance.avatarSize() - 24;
            String quoteText = "↳ " + msg.replySender() + ": " + msg.replyContent();
            String quoteDisplay = font.plainSubstrByWidth(quoteText, quoteMaxW - 10);
            if (!quoteDisplay.equals(quoteText)) quoteDisplay += "...";
            int quoteW = Math.min(font.width(quoteDisplay) + 8, quoteMaxW);
            int quoteX = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - quoteW) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP);
            if (quoteX < panelX + PAD) quoteX = panelX + PAD;
            if (quoteX + quoteW > panelX + panelW - PAD) quoteW = panelX + panelW - PAD - quoteX;
            RoundRectRenderer.fill(g, quoteX, y, quoteX + quoteW, y + font.lineHeight + 4, Services.config().bubbleCornerRadius(),
                ChatBubbleTheme.alphaBlend(c().contextHover(), (int) (255 * alpha)));
            renderLineWithClicks(g, Component.literal(quoteDisplay).getVisualOrderText(),
                quoteX + 4, y + 2, ChatBubbleTheme.alphaBlend(c().textSecondary(), (int) (255 * alpha)),
                null, index, 0, TextSpan.KIND_QUOTE, 1f, c().contextHover(), textSelection);
        }
        bubbleRects.add(new int[]{own ? avatarX - 8 - maxTextW : avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP,
            baseY, Math.max(maxTextW, maxImgW), y - baseY, index});
    }

    // 绘制表情消息
    private void renderEmoteMessage(Object g, ChatMessageStore.ChatMessage msg, int index, int baseY, boolean own, float alpha, boolean showAvatar) {
        BracketCodec.ParseResult parsed = parseImages(msg);
        if (parsed.images().isEmpty()) return;
        BracketCodec.ImageRef ref = parsed.images().get(0);
        int avatarX = own ? panelX + panelW - PAD - Appearance.avatarSize() : panelX + PAD;
        int nameY = baseY;
        if (showAvatar && !isSystemSender(msg) && !msg.senderName().getString().isEmpty()) {            int maxNameW = panelW - Appearance.avatarSize() - PAD * 2 - 20;
            Component sn = displaySenderName(msg);
            FormattedCharSequence nameSeq;
            if (font.width(sn) > maxNameW) {
                String cut = font.plainSubstrByWidth(sn.getString(), maxNameW - font.width("..."));
                nameSeq = Component.literal(cut + "...").getVisualOrderText();
            } else {
                nameSeq = sn.getVisualOrderText();
            }
            int nameW = font.width(nameSeq);
            int startX = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - nameW) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP);
            renderLineWithClicks(g, nameSeq, startX, nameY,
                ChatBubbleTheme.alphaBlend(c().nameColor(), (int) (255 * alpha)), null,
                index, 0, TextSpan.KIND_NAME, 1f, c().panelBg(), textSelection, false);
        }
        boolean offline = !msg.isOwn() && !msg.isSystem()
            && SkinResolver.isOffline(msg.senderUUID(), msg.rawPlayerName());
        if (showAvatar && !isSystemSender(msg)) {
            SkinResolver.drawAvatar(g, msg.senderUUID(), msg.rawPlayerName(),
                avatarX, baseY, Appearance.avatarSize(), Appearance.avatarSize() + 2, alpha, offline);
        }
        int emoteY = baseY + (showAvatar ? NAME_H + 2 : 2);
        int maxE = Math.max(16, Math.min(EMOTE_MAX_SIZE, panelW - Appearance.avatarSize() - PAD * 2 - 16));
        int w = maxE, h = maxE;
        var animated = animatedEntry(ref.url());
        var animatedFrame = animatedTex(animated);
        if (animatedFrame != null && animatedFrame.width() > 0 && animatedFrame.height() > 0) {
            float ratio = Math.min((float) maxE / animatedFrame.width(), (float) maxE / animatedFrame.height());
            ratio = Math.min(1f, ratio);
            w = Math.max(1, (int) (animatedFrame.width() * ratio));
            h = Math.max(1, (int) (animatedFrame.height() * ratio));
        } else {
            ImageEntry entry = animatedPending(animated) ? null : ImageLoader.getOrLoad(ref.url());
            if (entry != null && entry.state() == ImageEntry.State.LOADED
                    && entry.width() > 0 && entry.height() > 0) {
                float ratio = Math.min((float) maxE / entry.width(),
                    (float) maxE / entry.height());
                ratio = Math.min(1f, ratio);
                w = Math.max(1, (int) (entry.width() * ratio));
                h = Math.max(1, (int) (entry.height() * ratio));
            }
        }
        int emoteX = own ? (avatarX - UiTokens.AVATAR_NAME_GAP - w) : (avatarX + Appearance.avatarSize() + UiTokens.AVATAR_GAP);
        if (animatedFrame != null) {
            GuiApi.blit(g, animatedFrame.texture(), emoteX, emoteY, w, h,
                0f, 0f, animatedFrame.width(), animatedFrame.height(), animatedFrame.width(), animatedFrame.height(), 0xFFFFFFFF);
        } else {
            ImageEntry entry = animatedPending(animated) ? null : ImageLoader.getOrLoad(ref.url());
            if (entry != null && entry.state() == ImageEntry.State.LOADED && entry.textureId() != null) {
                GuiApi.blit(g, entry.textureId(), emoteX, emoteY, w, h,
                    0f, 0f, entry.width(), entry.height(), entry.width(), entry.height(), 0xFFFFFFFF);
            } else {
                boolean limited = entry != null && entry.state() == ImageEntry.State.FAILED
                    && entry.failure() != null && entry.failure().contains("rate limited");
                String txt = limited
                    ? Component.translatable("e33chat.image.ratelimited").getString()
                    : entry != null && entry.state() == ImageEntry.State.FAILED
                        ? Component.translatable("e33chat.image.failed").getString()
                        : Component.translatable("e33chat.image.loading").getString();
                GuiTextApi.drawString(g, font, txt, emoteX, emoteY,
                    ChatBubbleTheme.alphaBlend(limited ? 0xFFFF5555 : c().textSecondary(), (int) (255 * alpha)), false);
            }
        }
    }

    // 绘制可点击文本
    private void renderLineWithClicks(Object g, FormattedCharSequence line, int x, int y, int color) {
        renderLineWithClicks(g, line, x, y, color, null);
    }

    // 绘制可点击文本简版
    private void renderLineWithClicks(Object g, FormattedCharSequence line, int x, int y, int color, Style fallback) {
        renderLineWithClicks(g, line, x, y, color, fallback, -1, -1,
            TextSpan.KIND_CONTENT, 1f, 0, null);
    }

    // 绘制可点击文本带选区
    private void renderLineWithClicks(Object g, FormattedCharSequence line, int x, int y, int color,
                                      Style fallback, int messageIndex, int lineIndex,
                                      int kind, float scale, int backgroundRgb,
                                      ChatTextSelection selection) {
        renderLineWithClicks(g, line, x, y, color, fallback, messageIndex, lineIndex,
            kind, scale, backgroundRgb, selection, true);
    }

    // 绘制可点击文本完整版
    private void renderLineWithClicks(Object g, FormattedCharSequence line, int x, int y, int color,
                                      Style fallback, int messageIndex, int lineIndex,
                                      int kind, float scale, int backgroundRgb,
                                      ChatTextSelection selection, boolean clickable) {
        final List<Style> styles = new ArrayList<>();
        StringBuilder textBuilder = new StringBuilder();
        line.accept((i, st, cp) -> {
            styles.add(st);
            textBuilder.appendCodePoint(cp);
            return true;
        });
        String text = textBuilder.toString();
        int[] range = null;
        int selBg = 0;
        int selFg = 0;
        if (textSpans != null && messageIndex >= 0) {
            int w = font.width(line);
            selBg = ChatTextSelection.selectionBg();
            selFg = ChatTextSelection.selectionFg();
            textSpans.add(new TextSpan(messageIndex, lineIndex, kind,
                x, y, w, font.lineHeight, text, scale, line));
            if (selection != null) {
                range = selection.rangeFor(textSpans.get(textSpans.size() - 1));
                if (range != null) {
                    int hx = x + prefixWidth(line, range[0]);
                    int hw = Math.max(1, prefixWidth(line, range[1]) - prefixWidth(line, range[0]));
                    GuiApi.fill(g, hx, y, hx + hw, y + font.lineHeight, selBg);
                }
            }
        }
        if (!clickable) {
            if (range == null) {
                GuiTextApi.drawOrdered(g, font, line, x, y, color, false);
                return;
            }
            int[] idxPlain = {0};
            int[] plainRange = range;
            final int plainFg = selFg;
            FormattedCharSequence recolored = sink -> line.accept((i, st, cp) -> {
                int pos = idxPlain[0]++;
                Style out = pos >= plainRange[0] && pos < plainRange[1]
                    ? st.withColor(plainFg) : st;
                return sink.accept(i, out, cp);
            });
            GuiTextApi.drawOrdered(g, font, recolored, x, y, color, false);
            return;
        }
        final int beforeCount = clickableSpans.size();
        int runStart = -1;
        Style runStyle = null;
        List<int[]> clickableCharRanges = new ArrayList<>();
        for (int idx = 0; idx <= styles.size(); idx++) {
            Style st = idx < styles.size() ? styles.get(idx) : null;
            boolean runClickable = st != null && (st.getClickEvent() != null || st.getHoverEvent() != null);
            if (runStyle == null) {
                if (runClickable) { runStart = idx; runStyle = st; }
            } else if (!runClickable || !st.equals(runStyle)) {
                int x0 = prefixWidth(line, runStart);
                int x1 = prefixWidth(line, idx);
                clickableSpans.add(new ClickableSpan(x + x0, y, x1 - x0, font.lineHeight, runStyle));
                clickableCharRanges.add(new int[]{runStart, idx});
                runStart = runClickable ? idx : -1;
                runStyle = runClickable ? st : null;
            }
        }
        if (fallback != null && fallback.getClickEvent() != null) {
            if (clickableSpans.size() == beforeCount) {
                clickableSpans.add(new ClickableSpan(x, y, font.width(line), font.lineHeight,
                    fallback.applyFormat(ChatFormatting.UNDERLINE)));
                clickableCharRanges.add(new int[]{0, styles.size()});
            } else {
                for (int i = beforeCount; i < clickableSpans.size(); i++) {
                    ClickableSpan s = clickableSpans.get(i);
                    if (s.style.getClickEvent() == null) {
                        clickableSpans.set(i, new ClickableSpan(s.x, s.y, s.w, s.h,
                            s.style.withClickEvent(fallback.getClickEvent())));
                    }
                }
            }
        }
        int styleLen = styles.size();
        boolean[] hasClickEvent = new boolean[styleLen];
        for (int ri = 0; ri < clickableCharRanges.size(); ri++) {
            int spanIdx = beforeCount + ri;
            if (spanIdx < clickableSpans.size()
                && clickableSpans.get(spanIdx).style.getClickEvent() != null) {
                int[] r = clickableCharRanges.get(ri);
                for (int i = r[0]; i < r[1]; i++) hasClickEvent[i] = true;
            }
        }
        int[] idx = {0};
        int[] selectionRange = range;
        int selectionFg = selFg;
        FormattedCharSequence decorated = sink -> line.accept((i, st, cp) -> {
            int pos = Math.min(idx[0]++, styleLen);
            boolean underline = pos < styleLen ? hasClickEvent[pos] : st.getClickEvent() != null;
            Style out = underline && !st.isUnderlined() ? st.applyFormat(ChatFormatting.UNDERLINE) : st;
            if (selectionRange != null && pos >= selectionRange[0] && pos < selectionRange[1]) {
                out = out.withColor(selectionFg);
            }
            return sink.accept(i, out, cp);
        });
        GuiTextApi.drawOrdered(g, font, decorated, x, y, color, false);
    }

    // 计算前缀宽度
    private int prefixWidth(FormattedCharSequence line, int count) {
        if (count <= 0) return 0;
        return font.width((FormattedCharSequence) sink -> {
            int[] left = {count};
            line.accept((i, st, cp) -> left[0]-- > 0 && sink.accept(i, st, cp));
            return true;
        });
    }

    // 获取根点击样式
    private Style findRootClickStyle(Component c) {
        Style s = c.getStyle();
        return s != null && s.getClickEvent() != null ? s : null;
    }

    // 获取悬停样式
    private Style getHoveredStyle(double mouseX, double mouseY) {
        for (ClickableSpan s : clickableSpans) {
            if (mouseX >= s.x && mouseX <= s.x + s.w
                && mouseY >= s.y && mouseY <= s.y + s.h)
                return s.style;
        }
        return null;
    }

    // 绘制新消息提示
    private void renderNotificationBar(Object g, int mouseX, int mouseY) {
        if (newMessageCount <= 0) return;
        int notifY = barTop - NOTIF_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), panelX, notifY - 1, panelW, 1, getAnimProgress());
        int yellow = c().notificationText();
        int textY = notifY + (NOTIF_H - font.lineHeight) / 2;
        String ct = Component.translatable("e33chat.notif.new_messages", newMessageCount).getString() + " ▽";
        notifCountLeft = panelX + PAD;
        notifCountRight = notifCountLeft + font.width(ct);
        notifBarTextY = textY;
        boolean h = mouseX >= notifCountLeft && mouseX <= notifCountRight
            && mouseY >= textY && mouseY <= textY + font.lineHeight;
        GuiTextApi.drawString(g, font, ct, notifCountLeft, textY, h ? c().notificationText() : yellow, false);
        if (hasNewMentionOrQuote) {
            String mt = Component.translatable("e33chat.notif.mention").getString() + " ▽";
            notifMentionLeft = panelX + panelW - PAD - font.width(mt);
            notifMentionRight = notifMentionLeft + font.width(mt);
            h = mouseX >= notifMentionLeft && mouseX <= notifMentionRight
                && mouseY >= textY && mouseY <= textY + font.lineHeight;
            GuiTextApi.drawString(g, font, mt, notifMentionLeft, textY, h ? c().notificationText() : yellow, false);
        } else {
            notifMentionLeft = -1; notifMentionRight = -1;
        }
    }

    // 绘制消息菜单
    private void renderContextMenu(Object g, int mouseX, int mouseY) {
        if (contextMsgIndex < 0) return;
        int menuH = CTX_ITEM_H * 2 + 2;
        int menuX = Math.min(contextX, panelX + panelW - CTX_W - 2);
        int menuY = contextY - menuH;
        if (menuY < msgTop) menuY = contextY + 4;
        float alpha = getAnimProgress();
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTEXT_MENU_BG), menuX, menuY, CTX_W, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY + menuH - 1, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, 1, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX + CTX_W - 1, menuY, 1, menuH, alpha);
        boolean hoverCopy = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY && mouseY <= menuY + CTX_ITEM_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverCopy ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + 1, CTX_W - 2, CTX_ITEM_H - 1, alpha);
        drawTextureIconAlpha(g, iconTex("copy"), menuX + 5, menuY + 3, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.copy").getString(), menuX + 22, menuY + 4, c().textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H, menuX + CTX_W - 4, menuY + CTX_ITEM_H + 1, c().closeHoverBg());
        boolean hoverQuote = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H + 1 && mouseY <= menuY + menuH;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverQuote ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H + 1, CTX_W - 2, CTX_ITEM_H, alpha);
        drawTextureIconAlpha(g, iconTex("quote"), menuX + 5, menuY + CTX_ITEM_H + 3, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.quote").getString(), menuX + 22, menuY + CTX_ITEM_H + 5, c().textPrimary(), false);
    }

    // 绘制头像菜单
    private void renderAvatarContextMenu(Object g, int mouseX, int mouseY) {
        if (contextAvatarIndex < 0) return;
        int menuH = CTX_ITEM_H * 4 + 6;
        int menuX = Math.min(contextAvatarX, panelX + panelW - CTX_W - 2);
        int menuY = contextAvatarY - menuH;
        if (menuY < msgTop) menuY = contextAvatarY + 4;
        float alpha = getAnimProgress();
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.CONTEXT_MENU_BG), menuX, menuY, CTX_W, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY + menuH - 1, CTX_W, 1, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX, menuY, 1, menuH, alpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), menuX + CTX_W - 1, menuY, 1, menuH, alpha);
        boolean hoverTp = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY && mouseY <= menuY + CTX_ITEM_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverTp ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + 1, CTX_W - 2, CTX_ITEM_H - 1, alpha);
        drawTextureIconAlpha(g, iconTex("tp"), menuX + 5, menuY + 3, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable(ChatMessageStore.useTpa() ? "e33chat.context.tpa" : "e33chat.context.tp").getString(), menuX + 22, menuY + 4, c().textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H + 1, menuX + CTX_W - 4, menuY + CTX_ITEM_H + 2, c().closeHoverBg());
        boolean hoverWhisper = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H + 2 && mouseY <= menuY + CTX_ITEM_H * 2 + 2;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverWhisper ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H + 2, CTX_W - 2, CTX_ITEM_H, alpha);
        drawTextureIconAlpha(g, iconTex("whisper"), menuX + 5, menuY + CTX_ITEM_H + 4, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.whisper").getString(), menuX + 22, menuY + CTX_ITEM_H + 6, c().textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H * 2 + 3, menuX + CTX_W - 4, menuY + CTX_ITEM_H * 2 + 4, c().closeHoverBg());
        boolean hoverBlock = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H * 2 + 4 && mouseY <= menuY + CTX_ITEM_H * 3 + 4;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverBlock ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H * 2 + 4, CTX_W - 2, CTX_ITEM_H, alpha);
        drawTextureIconAlpha(g, iconTex("block"), menuX + 5, menuY + CTX_ITEM_H * 2 + 6, 12, alpha);
        ChatMessageStore.ChatMessage avaMsg = ChatMessageStore.getMessageAt(contextAvatarIndex);
        boolean isBlocked = avaMsg != null
            && BlockList.isPlayerBlocked(avaMsg.rawPlayerName(), avaMsg.senderName(),
                Services.config().blockedPlayers());
        GuiTextApi.drawString(g, font, Component.translatable(isBlocked ? "e33chat.context.unblock" : "e33chat.context.block").getString(),
            menuX + 22, menuY + CTX_ITEM_H * 2 + 8, c().textPrimary(), false);
        GuiApi.fill(g, menuX + 4, menuY + CTX_ITEM_H * 3 + 5, menuX + CTX_W - 4, menuY + CTX_ITEM_H * 3 + 6, c().closeHoverBg());
        boolean hoverProfile = mouseX >= menuX && mouseX <= menuX + CTX_W
            && mouseY >= menuY + CTX_ITEM_H * 3 + 6 && mouseY <= menuY + menuH;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverProfile ? UiElement.CONTEXT_HOVER : UiElement.SIDEBAR_SELECTED),
            menuX + 1, menuY + CTX_ITEM_H * 3 + 6, CTX_W - 2, CTX_ITEM_H, alpha);
        drawTextureIconAlpha(g, iconTex("profile"), menuX + 5, menuY + CTX_ITEM_H * 3 + 8, 12, alpha);
        GuiTextApi.drawString(g, font, Component.translatable("e33chat.context.profile").getString(),
            menuX + 22, menuY + CTX_ITEM_H * 3 + 10, c().textPrimary(), false);
    }

    private static final int REPLY_BAR_H = 18;

    // 绘制回复栏
    private void renderReplyBar(Object g, int mouseX, int mouseY) {
        if (replyTargetIndex < 0) return;
        ChatMessageStore.ChatMessage target = ChatMessageStore.getMessageAt(replyTargetIndex);
        if (target == null) { replyTargetIndex = -1; return; }
        int notifOffset = (newMessageCount > 0) ? NOTIF_H : 0;
        int gearX = panelX + 4;
        int sendX = panelX + panelW - PAD - ICON_S + 2;
        int barX = gearX + ICON_S + 4;
        int barW = sendX - 6 - barX;
        int barY = barTop - REPLY_BAR_H - notifOffset;
        float panelBgAlpha = (c().panelBg() >>> 24) / 255f;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.PANEL_BG),
            barX, barY, barW, barTop - notifOffset - barY, panelBgAlpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), barX, barTop - notifOffset - 1, barW, 1, getAnimProgress());
        String sender = target.senderName().getString();
        if (sender.isEmpty()) sender = Component.translatable("e33chat.sender.system").getString();
        String preview = sender + ": " + target.content().getString();
        int maxW = barW - 24;
        String display = font.plainSubstrByWidth(preview, maxW - font.width("..."));
        if (!display.equals(preview)) display += "...";
        GuiTextApi.drawString(g, font, display, barX + 6, barY + 4, c().textSecondary(), false);
        int cx = barX + barW - 16;
        int cy = barY + 3;
        boolean hoverX = mouseX >= cx && mouseX <= cx + 12 && mouseY >= cy && mouseY <= cy + 12;
        int xBg = hoverX ? c().closeHoverBg() : c().sidebarItemSelected();
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(hoverX ? UiElement.CLOSE_HOVER : UiElement.SIDEBAR_SELECTED),
            cx, cy, 12, 12, getAnimProgress());
        GuiTextApi.drawString(g, font, "✕", cx + 6 - font.width("✕") / 2, cy + 2, c().closeText(), false);
    }

    // 判断悬停回复关闭
    private boolean isMouseOverReplyCancel(double mx, double my) {
        if (replyTargetIndex < 0) return false;
        int notifOffset = (newMessageCount > 0) ? NOTIF_H : 0;
        int gearX = panelX + 4;
        int sendX = panelX + panelW - PAD - ICON_S + 2;
        int barX = gearX + ICON_S + 4;
        int barW = sendX - 6 - barX;
        int barY = barTop - REPLY_BAR_H - notifOffset;
        int cx = barX + barW - 16;
        int cy = barY + 3;
        return mx >= cx && mx <= cx + 12 && my >= cy && my <= cy + 12;
    }

    // 绘制提及弹窗
    private void renderMentionPopup(Object g, int mouseX, int mouseY) {
        if (!showMentions || mentionCandidates.isEmpty()) return;
        int maxW = 60;
        for (String name : mentionCandidates) maxW = Math.max(maxW, font.width(name));
        int popupW = maxW + 12;
        int visible = Math.min(mentionCandidates.size(), 8);
        int popupH = visible * font.lineHeight + 4;
        int popupX = chatField.getX();
        int popupY = chatField.getY() - popupH - 2;
        if (popupY < msgTop) popupY = chatField.getY() + chatField.getHeight() + 2;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.POPUP_BG), popupX, popupY, popupW, popupH, getAnimProgress());
        GuiTextApi.border(g, popupX, popupY, popupW, popupH, ChatBubbleTheme.alphaBlend(c().divider(), (int) (255 * getAnimProgress())));
        int startIdx = Math.max(0, mentionIdx - visible + 1);
        int endIdx = Math.min(mentionCandidates.size(), startIdx + visible);
        if (endIdx - startIdx < visible) startIdx = Math.max(0, endIdx - visible);
        for (int i = startIdx; i < endIdx; i++) {
            int ly = popupY + 2 + (i - startIdx) * font.lineHeight;
            if (i == mentionIdx)
                GuiApi.fill(g, popupX + 1, ly, popupX + popupW - 1, ly + font.lineHeight, c().popupHover());
            GuiTextApi.drawString(g, font, mentionCandidates.get(i), popupX + 4, ly, c().textPrimary(), false);
        }
    }

    // 绘制提示条
    private void renderToast(Object g) {
        int alpha;
        String text;
        int color;
        if (uploadToastTicks > 0) {
            alpha = Animation.fadeInOut(uploadToastTicks, 5, 20, 5);
            color = (alpha << 24) | 0x00FF5555;
            text = Component.translatable("e33chat.upload.failed").getString();
        } else if (uploadBusyTicks > 0) {
            alpha = 200;
            color = (alpha << 24) | (c().toastText() & 0x00FFFFFF);
            text = Component.translatable("e33chat.upload.start").getString();
        } else {
            if (copyToastTicks <= 0) return;
            alpha = Animation.fadeInOut(copyToastTicks, 5, 20, 5);
            color = (alpha << 24) | (c().toastText() & 0x00FFFFFF);
            text = Component.translatable(toastText != null ? toastText : "e33chat.toast.copied").getString();
        }
        int tw = font.width(text);
        int tx = UiLayout.centerX(panelX, panelW, tw);
        int ty = msgBottom - 24;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.TOAST_BG),
            tx - 6, ty - 2, tw + 12, font.lineHeight + 4, (alpha / 2) / 255f);
        GuiTextApi.drawString(g, font, text, tx, ty, color, false);
    }

    // 显示提示
    private void showToast(String key) {
        toastText = key;
        copyToastTicks = 30;
    }

    // 清空后重置状态
    private void resetChatStateAfterClear() {
        scrollOffset = 0;
        maxScroll = 0;
        messageTotalH = 0;
        scrollToBottom = true;
        scrollAnimActive = false;
        scrollbarDragging = false;
        newMessageCount = 0;
        hasNewMentionOrQuote = false;
        latestMentionIndex = -1;
        lastSeenMessageCount = 0;
        notifMentionLeft = -1;
        notifMentionRight = -1;
        searchMatches.clear();
        searchMatchIdx = -1;
        searchHighlightIndex = -1;
        replyTargetIndex = -1;
        contextMsgIndex = -1;
        contextAvatarIndex = -1;
        showMentions = false;
        mentionCandidates.clear();
        mentionIdx = 0;
        mentionFilter = "";
        textSelection.clear();
        sidebarScrollOffset = 0;
        sidebarMaxScroll = 0;
    }

    // 执行菜单动作
    private void executeMenuAction(int action) {
        switch (action) {
            case 0:
                if (quickChatPanel.visible) beginPopupClose(s -> quickCloseStart = s, () -> {
                    quickChatPanel.visible = false;
                    quickChatInput.setVisible(false);
                });
                if (emojiPanel.visible) beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
                searchPanel.visible = true;
                searchAnimStart = ScreenCompat.now();
                searchInput.setValue("");
                searchMatches.clear(); searchMatchIdx = -1; searchHighlightIndex = -1;
                host.focus(searchInput);
                break;
            case 1:
                if (searchPanel.visible) closeSearchPanel();
                if (emojiPanel.visible) beginPopupClose(s -> emojiCloseStart = s, () -> emojiPanel.visible = false);
                quickChatPanel.visible = true;
                quickAnimStart = ScreenCompat.now();
                quickChatPanel.scrollOffset = 0;
                quickChatInput.setValue("");
                host.focus(chatField);
                break;
            case 2: {
                ChatBubbleTheme next = theme() == ChatBubbleTheme.DARK ? ChatBubbleTheme.LIGHT : ChatBubbleTheme.DARK;
                Services.saveConfig(Services.config().withTheme(next.name().toLowerCase()));
                        int editColor = next == ChatBubbleTheme.LIGHT ? c().textSecondary() : c().textPrimary();
                ScreenCompat.setTextColors(chatField, editColor, c().textMuted());
                ScreenCompat.setTextColors(sidebarSearchBox, editColor, editColor);
                ScreenCompat.setTextColors(quickChatInput, editColor, c().textMuted());
                ScreenCompat.setTextColors(searchInput, editColor, c().textMuted());
                int cmdAlpha = next == ChatBubbleTheme.LIGHT ? 0x99 : 0xDD;
                commandSuggestions = SuggestorCompat.create(host.screen(), chatField, font,
                    0, 8, ChatBubbleTheme.alphaBlend(c().panelBg(), cmdAlpha));
                SuggestorCompat.setCanLeave(commandSuggestions, false);
                SuggestorCompat.setWindowActive(commandSuggestions, true);
                break;
            }
            case 3:
                host.openConfigScreen();
                break;
            case 4:
                ChatMessageStore.clearCurrentWorldHistory();
                resetChatStateAfterClear();
                showToast("e33chat.toast.history_cleared");
                break;
        }
    }

    // 关闭搜索面板
    private void closeSearchPanel() {
        beginPopupClose(s -> searchCloseStart = s, () -> {
            searchPanel.visible = false;
            searchInput.setVisible(false);
        });
        searchInput.setVisible(false);
        searchMatches.clear(); searchMatchIdx = -1; searchHighlightIndex = -1;
        host.focus(chatField);
    }

    // 拖拽状态占位
    private void setDraggingRemoved() {}

    // 绘制底部栏
    private void renderBottomBar(Object g, int mouseX, int mouseY, float panelAlpha) {
        int a255 = (int) (255 * panelAlpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.BOTTOM_BAR), panelX, barTop, panelW, height - barTop, panelAlpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), panelX, barTop, panelW, 1, panelAlpha);
        int iconY = barTop + (BAR_H - ICON_S) / 2;
        int ibX = inputX;
        int ibY = inputY;
        int ibW = chatField.getWidth();
        int ibH = INPUT_H;
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.DIVIDER), ibX - 1, ibY - 1, ibW + 1, 1, panelAlpha);
        ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.INPUT_BG), ibX - 1, ibY, ibW + 1, ibH, panelAlpha);
        boolean hoverInput = mouseX >= ibX - 1 && mouseX <= ibX + ibW && mouseY >= ibY && mouseY <= ibY + ibH;
        if (hoverInput || chatField.isFocused())
            GuiTextApi.border(g, ibX - 1, ibY, ibW + 1, ibH, ChatBubbleTheme.alphaBlend(c().textMuted(), a255));
        int gearX = panelX + 4;
        int sendX = panelX + panelW - PAD - ICON_S + 2;
        int emojiX = sendX - ICON_S - 6;
        boolean hoverGear = mouseX >= gearX && mouseX <= gearX + ICON_S
            && mouseY >= iconY && mouseY <= iconY + ICON_S;
        if (hoverGear) ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.HOVER_BG), gearX - 1, iconY - 1, ICON_S + 2, ICON_S + 2, panelAlpha);
        drawTextureIconAlpha(g, iconTex("settings"), gearX, iconY, ICON_S, getAnimProgress());
        boolean hoverEmoji = mouseX >= emojiX && mouseX <= emojiX + ICON_S
            && mouseY >= iconY && mouseY <= iconY + ICON_S;
        if (hoverEmoji || emojiPanel.visible) ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.HOVER_BG), emojiX - 1, iconY - 1, ICON_S + 2, ICON_S + 2, panelAlpha);
        drawTextureIconAlpha(g, iconTex("emoji"), emojiX, iconY, ICON_S, getAnimProgress());
        boolean hoverSend = mouseX >= sendX && mouseX <= sendX + ICON_S
            && mouseY >= iconY && mouseY <= iconY + ICON_S;
        if (hoverSend) ColoredTextureRenderer.drawWithAlpha(g, UiTextureManager.id(UiElement.HOVER_BG), sendX - 1, iconY - 1, ICON_S + 2, ICON_S + 2, panelAlpha);
        drawTextureIconAlpha(g, iconTex("send"), sendX, iconY, ICON_S, getAnimProgress());
    }

    // 绘制图标
    // 绘制图标
    static void drawTextureIcon(Object g, Object tex, int x, int y, int size) {
        if (size < 16) {
            GuiApi.blit(g, tex, x, y, size, size, 1f, 1f, 14, 14, 16, 16, 0xFFFFFFFF);
        } else {
            GuiApi.blit(g, tex, x, y, size, size, 0f, 0f, size, size, size, size, 0xFFFFFFFF);
        }
    }

    // 绘制透明图标
    public static void drawTextureIconAlpha(Object g, Object tex, int x, int y, int size, float alpha) {
        ChatUiShared.drawTextureIconAlpha(g, tex, x, y, size, alpha);
    }

    // 跳转到消息
    private void jumpToMessage(int msgIndex) {
        var msgs = ChatMessageStore.getMessages();
        if (msgIndex < 0 || msgIndex >= msgs.size()) return;
        int cy = 0;
        String lk = null;
        ChatMessageStore.ChatMessage prevMsg = null;
        for (int i = 0; i < msgIndex && i < msgs.size(); i++) {
            var m = msgs.get(i);
            if (!m.isSystem()) {
                String k = timeKey(m.time());
                if (lk == null || !k.equals(lk)) { lk = k; cy += TIME_SEP_H + Appearance.messageGap(); prevMsg = null; }
            }
            boolean grouped = Services.config().hideRepeatedAvatars() != null
                && Services.config().hideRepeatedAvatars()
                && MessageGrouping.isSameGroup(prevMsg, m);
            if (prevMsg != null) cy += grouped ? MessageGrouping.groupedGap(Appearance.messageGap()) : Appearance.messageGap();
            cy += getMsgHeight(m) - (grouped ? NAME_H : 0);
            prevMsg = m;
        }
        scrollOffset = Math.max(0, cy - 20);
        newMessageCount = 0; hasNewMentionOrQuote = false;
        latestMentionIndex = -1; lastSeenMessageCount = msgs.size();
    }

    // 解析颜色代码
    private static Component parseColorCodes(String s) {
        if (s.indexOf('&') < 0) return Component.literal(s);
        MutableComponent out = Component.empty();
        Style style = Style.EMPTY;
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '&' && i + 1 < s.length() && isFormatCode(s.charAt(i + 1))) {
                if (run.length() > 0) {
                    out.append(Component.literal(run.toString()).withStyle(style));
                    run.setLength(0);
                }
                style = applyCode(style, s.charAt(i + 1));
                i++;
            } else {
                run.append(c);
            }
        }
        if (run.length() > 0) out.append(Component.literal(run.toString()).withStyle(style));
        return out;
    }

    // 应用颜色代码
    private static Style applyCode(Style st, char c) {
        switch (Character.toLowerCase(c)) {
            case '0': return st.applyFormat(ChatFormatting.BLACK);
            case '1': return st.applyFormat(ChatFormatting.DARK_BLUE);
            case '2': return st.applyFormat(ChatFormatting.DARK_GREEN);
            case '3': return st.applyFormat(ChatFormatting.DARK_AQUA);
            case '4': return st.applyFormat(ChatFormatting.DARK_RED);
            case '5': return st.applyFormat(ChatFormatting.DARK_PURPLE);
            case '6': return st.applyFormat(ChatFormatting.GOLD);
            case '7': return st.applyFormat(ChatFormatting.GRAY);
            case '8': return st.applyFormat(ChatFormatting.DARK_GRAY);
            case '9': return st.applyFormat(ChatFormatting.BLUE);
            case 'a': return st.applyFormat(ChatFormatting.GREEN);
            case 'b': return st.applyFormat(ChatFormatting.AQUA);
            case 'c': return st.applyFormat(ChatFormatting.RED);
            case 'd': return st.applyFormat(ChatFormatting.LIGHT_PURPLE);
            case 'e': return st.applyFormat(ChatFormatting.YELLOW);
            case 'f': return st.applyFormat(ChatFormatting.WHITE);
            case 'k': return st.withObfuscated(true);
            case 'l': return st.withBold(true);
            case 'm': return st.withStrikethrough(true);
            case 'n': return st.applyFormat(ChatFormatting.UNDERLINE);
            case 'o': return st.withItalic(true);
            case 'r': return Style.EMPTY;
            default: return st;
        }
    }

    // 判断格式代码
    private static boolean isFormatCode(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')
            || (c >= 'k' && c <= 'o') || (c >= 'A' && c <= 'F')
            || (c >= 'K' && c <= 'O');
    }

    // 提取本地路径
    private static String extractLocalPath(String cicode) {
        int start = cicode.indexOf("url=file:///");
        if (start < 0) return null;
        start += "url=file:///".length();
        int end = cicode.indexOf("]]", start);
        if (end < 0) end = cicode.length();
        String path = cicode.substring(start, end);
        if (path.startsWith("/") && path.length() > 1 && path.charAt(1) == ':') return path.substring(1);
        return path;
    }

    // 发送消息
    private void sendMessage() {
        String raw = chatField.getValue().trim();
        if (raw.isEmpty()) return;
        if (raw.contains("[[CICode,url=file://")) {
            String localPath = extractLocalPath(raw);
            if (localPath == null || !new java.io.File(localPath).isFile()) {
                ChatMessageStore.debugLog("[e33chat] upload skip | not a live file | raw=" + raw);
                sendMessageText(raw);
                return;
            }
            if (uploadQueue.enqueue(new com.niuqu.chatbubble.image.UploadQueue.UploadJob(new java.io.File(localPath), null, null, false, raw))) {
                chatField.setValue("");
                savedInput = "";
                ScreenCompat.displayMessage(Component.translatable("e33chat.upload.wait"));
                ChatMessageStore.debugLog("[e33chat] upload block | queued=" + uploadQueue.pending() + " | raw=" + raw);
            } else {
                ScreenCompat.displayMessage(Component.translatable("e33chat.upload.queue_full"));
            }
            return;
        }
        sendMessageText(raw);
    }

    // 发送文本消息
    private void sendMessageText(String text) {
        String raw = text;
        var cfg = Services.config();
        if (whisperPartner != null && !text.startsWith("/")) {
            text = "/msg " + whisperPartner + " " + text;
        }
        String groupTarget = null;
        if (whisperPartner == null && !text.startsWith("/") && com.niuqu.chatbubble.chat.GroupChannelState.supported()) {
            String tab = com.niuqu.chatbubble.chat.GroupChannelState.active();
            if (com.niuqu.chatbubble.chat.GroupChannelState.TAB_SYSTEM.equals(tab)) {
                ScreenCompat.displayMessage(Component.translatable("e33chat.group.system_readonly"));
                return;
            }
            if (tab != null
                    && !com.niuqu.chatbubble.chat.GroupChannelState.TAB_ALL.equals(tab)
                    && !com.niuqu.chatbubble.chat.GroupChannelState.TAB_WORLD.equals(tab)) {
                groupTarget = tab;
                text = "/e33chat group msg " + groupTarget + " " + text;
            }
        }
        String whisperTarget = null;
        String displayText = text;
        if (text.startsWith("/msg ") || text.startsWith("/tell ") || text.startsWith("/w ")) {
            String[] parts = text.split(" ", 3);
            if (parts.length >= 3) { whisperTarget = parts[1]; displayText = parts[2]; }
        }
        boolean localBubble = !text.startsWith("/") || whisperTarget != null;
        if (replyTargetIndex >= 0) {
            if (localBubble || groupTarget != null) {
                ChatMessageStore.ChatMessage target = ChatMessageStore.getMessageAt(replyTargetIndex);
                if (target != null) {
                    String quoteSender = (target.rawPlayerName() != null && !target.rawPlayerName().isEmpty())
                        ? target.rawPlayerName() : target.senderName().getString();
                    String quoted = ChatMessageStore.singleLine(target.content().getString());
                    if (localBubble) ChatMessageStore.setPendingReply(quoted, quoteSender);
                    ClientActions.sendQuote(quoteSender, quoted, displayText);
                }
            }
            replyTargetIndex = -1;
        }
        if (text.startsWith("/"))
            ClientActions.sendCommand(text.substring(1));
        else
            ClientActions.sendChat(text);
        chatHud().addRecentChat(text);
        historyPos = chatHud().getRecentChat().size();
        ChatMessageStore.debugLog("[e33chat] Send | cmd='" + text + "' | display='" + displayText + "' | whisperTarget=" + whisperTarget + " | localBubble=" + localBubble);
        if (localBubble) {
            Component contentForSend = cfg != null && cfg.colorCodes() ? parseColorCodes(displayText) : Component.literal(displayText);
            String playerName = Minecraft.getInstance().player.getName().getString();
            String replySender = ChatMessageStore.getPendingReplySender();
            ChatMessageStore.addMessage(contentForSend,
                Minecraft.getInstance().player.getUUID(),
                ChatMessageStore.ownDisplayName(),
                false,
                playerName,
                whisperTarget != null, whisperTarget, true);
            ChatMessageStore.incrementPendingEcho(text);
        }
        if (whisperTarget != null) ChatMessageStore.markPendingWhisperEcho(whisperTarget);
        chatField.setValue("");
        savedInput = "";
        scrollToBottom = true;
        if (cfg != null && cfg.closeChatOnSend()) onClose();
    }

    // 设置历史输入
    public void setChatFromHistory(int offset) {
        int size = chatHud().getRecentChat().size();
        int newPos = Mth.clamp(historyPos + offset, 0, size);
        if (newPos != historyPos) {
            if (newPos == size) {
                historyPos = size;
                chatField.setValue(historyBuffer);
            } else {
                if (historyPos == size) historyBuffer = chatField.getValue();
                chatField.setValue(chatHud().getRecentChat().get(newPos));
                if (commandSuggestions != null) SuggestorCompat.setWindowActive(commandSuggestions, false);
                showMentions = false;
                historyPos = newPos;
            }
        }
    }

    // 调整界面尺寸
    public void resize(int width, int height) {
        this.width = width;
        this.height = height;
        String cur = chatField == null ? "" : chatField.getValue();
        init();
        if (chatField != null) chatField.setValue(cur);
    }

    // 取聊天栏组件
    private static ChatComponent chatHud() {
        Object chat = ScreenCompat.getChat();
        return chat instanceof ChatComponent value ? value : null;
    }

    // 界面移除清理
    public void removed() {
        if (Services.config().preserveInput()) savedInput = chatField.getValue();
        ChatMessageStore.setScreenOpen(false);
        if (hudHidden) {
            com.niuqu.chatbubble.render.HudVisibility.pop();
            hudHidden = false;
        }
        if (Minecraft.getInstance().level != null && Minecraft.getInstance().gui != null
            && chatHud() != null) {
            ScreenCompat.clearChat(chatHud());
        }
    }

    // 关闭聊天界面
    public void onClose() {
        if (Services.config().preserveInput()) savedInput = chatField.getValue();
        if (!Services.config().animationEnabled()) {
            ScreenCompat.setScreen(null); return;
        }
        if (closing) return;
        closing = true;
        animStart = ScreenCompat.now();
    }

    // 判断是否暂停
    public boolean shouldPause() { return false; }

    // 可点击文本片段
    private static class ClickableSpan {
        final int x, y, w, h;
        final Style style;
        // 构造可点击片段
        ClickableSpan(int x, int y, int w, int h, Style style) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.style = style;
        }
    }
}
