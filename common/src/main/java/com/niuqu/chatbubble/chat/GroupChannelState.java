package com.niuqu.chatbubble.chat;
import com.niuqu.chatbubble.service.Services;
import com.niuqu.chatbubble.store.ChatMessageStore;
import com.niuqu.chatbubble.store.ChatMessageStore.ChatMessage;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// 群组频道状态
public final class GroupChannelState {
    public static final String TAB_ALL = "#all";
    public static final String TAB_WORLD = "#world";
    public static final String TAB_SYSTEM = "#system";

    public static volatile boolean enabled;

    public static final Set<String> knownGroups = new LinkedHashSet<>();
    public static final Set<String> myGroups = new LinkedHashSet<>();
    public static final Set<String> inviteOnlyGroups = new LinkedHashSet<>();
    public static final Set<String> invitedGroups = new LinkedHashSet<>();
    public static final Map<String, String> groupRoles = new LinkedHashMap<>();
    public static final Map<String, List<MemberView>> groupMembers = new LinkedHashMap<>();
    public static final Map<String, Integer> unreadCounts = new LinkedHashMap<>();
    private static volatile int memberTotal;

    // 成员视图
    public record MemberView(String name, String role) {}

    private static String active = TAB_ALL;

    // 私有构造
    private GroupChannelState() {}

    // 是否支持群组
    public static boolean supported() {
        return enabled;
    }

    // 当前频道
    public static String active() {
        return enabled ? active : null;
    }

    // 设置当前频道
    public static boolean setActive(String tab) {
        if (tab == null) tab = TAB_ALL;
        unreadCounts.remove(tab);
        if (tab.equals(active)) return false;
        active = tab;
        return true;
    }

    // 应用频道目录
    public static void applyDirectory(List<String> names, List<Integer> counts, List<String> mine) {
        knownGroups.clear();
        if (names != null) knownGroups.addAll(names);
        myGroups.clear();
        if (mine != null) myGroups.addAll(mine);
        inviteOnlyGroups.clear();
        invitedGroups.clear();
        groupRoles.clear();
        groupMembers.keySet().removeIf(k -> !knownGroups.contains(k));
        unreadCounts.keySet().removeIf(k -> !knownGroups.contains(k));
        if (active != null && !isPseudoTab(active) && !knownGroups.contains(active)) {
            active = TAB_ALL;
        }
    }

    // 应用群组状态
    public static void applyState(List<String> groups, List<Boolean> inviteOnly,
                                  List<Boolean> invited, List<String> roles) {
        inviteOnlyGroups.clear();
        invitedGroups.clear();
        groupRoles.clear();
        if (groups == null) return;
        for (int i = 0; i < groups.size(); i++) {
            String name = groups.get(i);
            if (name == null || !knownGroups.contains(name)) continue;
            if (inviteOnly != null && i < inviteOnly.size() && Boolean.TRUE.equals(inviteOnly.get(i))) {
                inviteOnlyGroups.add(name);
            }
            if (invited != null && i < invited.size() && Boolean.TRUE.equals(invited.get(i))) {
                invitedGroups.add(name);
            }
            String role = roles != null && i < roles.size() && roles.get(i) != null ? roles.get(i) : "";
            if (!role.isEmpty()) groupRoles.put(name, role);
        }
    }

    // 是否私密群组
    public static boolean isInviteOnly(String name) {
        return name != null && inviteOnlyGroups.contains(name);
    }

    // 是否受邀
    public static boolean isInvited(String name) {
        return name != null && invitedGroups.contains(name);
    }

    // 取成员身份
    public static String role(String name) {
        return name == null ? "" : groupRoles.getOrDefault(name, "");
    }

    // 应用成员列表
    public static void applyMembers(String group, int total, List<String> names, List<String> roles) {
        if (group == null) return;
        List<MemberView> list = new ArrayList<>();
        if (names != null) {
            for (int i = 0; i < names.size(); i++) {
                String role = roles != null && i < roles.size() && roles.get(i) != null ? roles.get(i) : "";
                list.add(new MemberView(names.get(i), role));
            }
        }
        groupMembers.put(group, list);
        memberTotal = total;
    }

    // 取成员列表
    public static List<MemberView> membersOf(String group) {
        List<MemberView> list = group == null ? null : groupMembers.get(group);
        return list == null ? List.of() : list;
    }

    // 取成员总数
    public static int memberTotal() {
        return memberTotal;
    }

    // 标记未读
    public static void markUnread(String group) {
        if (group == null || group.isEmpty() || group.equals(active)) return;
        unreadCounts.merge(group, 1, Integer::sum);
    }

    // 取未读数
    public static int unread(String group) {
        Integer n = group == null ? null : unreadCounts.get(group);
        return n == null ? 0 : n;
    }

    // 清除未读
    public static void clearUnread(String group) {
        if (group != null) unreadCounts.remove(group);
    }

    // 重置状态
    public static void reset() {
        enabled = false;
        knownGroups.clear();
        myGroups.clear();
        inviteOnlyGroups.clear();
        invitedGroups.clear();
        groupRoles.clear();
        groupMembers.clear();
        unreadCounts.clear();
        memberTotal = 0;
        active = TAB_ALL;
    }

    // 是否伪频道
    public static boolean isPseudoTab(String tab) {
        return TAB_WORLD.equals(tab) || TAB_SYSTEM.equals(tab);
    }

    // 取消息所属频道
    public static String channelOf(ChatMessage msg) {
        if (msg == null) return TAB_WORLD;
        if (msg.group() != null && !msg.group().isEmpty()) return msg.group();
        if (msg.isSystem()) return TAB_SYSTEM;
        return TAB_WORLD;
    }

    private static int filterCacheVersion = -1;
    private static String filterCacheTab;
    private static List<ChatMessage> filterCacheSource;
    private static List<ChatMessage> filterCache = List.of();

    // 按频道过滤消息
    public static List<ChatMessage> filterMessages(List<ChatMessage> publicMessages, String activeTab) {
        if (activeTab == null) return publicMessages;
        int version = ChatMessageStore.listVersion();
        if (version == filterCacheVersion && activeTab.equals(filterCacheTab)
                && filterCacheSource == publicMessages) {
            return filterCache;
        }
        List<ChatMessage> out = new ArrayList<>();
        if (TAB_ALL.equals(activeTab)) {
            for (ChatMessage m : publicMessages) {
                if (m.group() == null || m.group().isEmpty()) out.add(m);
            }
        } else {
            for (ChatMessage m : publicMessages) {
                if (activeTab.equals(channelOf(m))) out.add(m);
            }
        }
        filterCache = out;
        filterCacheSource = publicMessages;
        filterCacheVersion = version;
        filterCacheTab = activeTab;
        return out;
    }
}
