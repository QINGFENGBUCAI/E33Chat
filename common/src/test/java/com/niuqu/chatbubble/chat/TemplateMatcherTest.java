package com.niuqu.chatbubble.chat;

import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TemplateMatcherTest {

    private TemplateMatcher.NameResolver knows(String... names) {
        return name -> List.of(names).contains(name);
    }

    private TemplateMatcher.CompiledTemplate ok(String raw) {
        TemplateMatcher.CompileResult r = TemplateMatcher.compile(raw);
        assertNull(r.error(), "模板应编译成功: " + raw);
        assertNotNull(r.template());
        return r.template();
    }

    private void assertNull(String s, String msg) {
        // 与 Assertions.assertNull 同义，便于统一断言消息
        if (s != null) throw new AssertionError(msg + " -> 实际错误: " + s);
    }

    private Optional<TemplateMatcher.TemplateResult> matchChat(String text, String tpl,
            TemplateMatcher.NameResolver resolver) {
        return TemplateMatcher.match(text, List.of(ok(tpl)), List.of(), resolver);
    }

    private Optional<TemplateMatcher.TemplateResult> matchWhisper(String text, String tpl,
            TemplateMatcher.NameResolver resolver) {
        return TemplateMatcher.match(text, List.of(), List.of(ok(tpl)), resolver);
    }

    // ---- 编译校验 ----

    @Test
    void rejectsBlankTemplates() {
        assertEquals("模板不能为空", TemplateMatcher.compile("").error());
        assertEquals("模板不能为空", TemplateMatcher.compile(null).error());
    }

    @Test
    void requiresContentField() {
        assertEquals("模板必须包含至少一个字段占位符",
            TemplateMatcher.compile("plain text").error());
        assertEquals("模板必须包含 {content}（消息正文）",
            TemplateMatcher.compile("{display_name}: hi").error());
    }

    @Test
    void rejectsMultipleContentAndConflictingNameFields() {
        assertEquals("模板只能包含一个 {content}",
            TemplateMatcher.compile("{display_name}: {content} {content}").error());
        assertEquals("不能同时使用 {display_name} 和 {name}，请二选一",
            TemplateMatcher.compile("{display_name} {name}: {content}").error());
    }

    @Test
    void requiresDisplayNameForChatTemplate() {
        assertEquals("聊天模板必须包含 {display_name}、{name} 或 {external}",
            TemplateMatcher.compile("{content}").error());
    }

    @Test
    void recordsUnknownFields() {
        TemplateMatcher.CompiledTemplate t = ok("{xyz}{display_name}: {content}");
        assertTrue(t.unknownFields().contains("xyz"));
    }

    // ---- 匹配校验 ----

    @Test
    void matchesSimpleChatTemplate() {
        Optional<TemplateMatcher.TemplateResult> r =
            matchChat("Steve: hello world", "{display_name}: {content}", knows("Steve"));
        assertTrue(r.isPresent());
        TemplateMatcher.TemplateResult res = r.get();
        assertEquals("Steve", res.displayName());
        assertEquals("Steve", res.verifiedName());
        assertEquals("hello world", res.content());
        assertFalse(res.whisper());
    }

    @Test
    void chatTemplateFailsWhenNameUnknown() {
        Optional<TemplateMatcher.TemplateResult> r =
            matchChat("Steve: hi", "{display_name}: {content}", knows("Alice"));
        assertFalse(r.isPresent());
    }

    @Test
    void externalTemplateMatchesWithoutResolver() {
        Optional<TemplateMatcher.TemplateResult> r =
            matchChat("Anything: hi", "{external}: {content}", knows());
        assertTrue(r.isPresent());
        assertEquals("Anything", r.get().displayName());
        assertEquals("Anything", r.get().verifiedName());
    }

    @Test
    void matchesWhisperTemplate() {
        Optional<TemplateMatcher.TemplateResult> r = matchWhisper(
            "Alice 悄悄说 hi there", "{sender} 悄悄说 {content}", knows("Alice"));
        assertTrue(r.isPresent());
        TemplateMatcher.TemplateResult res = r.get();
        assertTrue(res.whisper());
        assertEquals("Alice", res.sender());
        assertEquals("Alice", res.verifiedName());
        assertEquals("hi there", res.content());
    }

    @Test
    void whisperMatchesAgainstTarget() {
        Optional<TemplateMatcher.TemplateResult> r = matchWhisper(
            "Bob -> Alice: secret", "{sender} -> {target}: {content}", knows("Alice"));
        assertTrue(r.isPresent());
        assertEquals("Alice", r.get().target());
        assertEquals("Alice", r.get().verifiedName());
    }

    @Test
    void returnsEmptyForNullInput() {
        assertFalse(TemplateMatcher.match(null, List.of(), List.of(), knows("x")).isPresent());
    }
}
