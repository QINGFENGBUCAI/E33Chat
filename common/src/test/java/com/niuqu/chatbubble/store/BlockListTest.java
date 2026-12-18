package com.niuqu.chatbubble.store;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlockListTest {

    @Test
    void matchesExactName() {
        List<String> blocked = List.of("Alice", "Steve");
        assertTrue(BlockList.matchesBlocked("Steve", blocked));
        assertTrue(BlockList.matchesBlocked("Alice", blocked));
        assertFalse(BlockList.matchesBlocked("Bob", blocked));
    }

    @Test
    void isCaseInsensitive() {
        List<String> blocked = List.of("Steve");
        assertTrue(BlockList.matchesBlocked("steve", blocked));
        assertTrue(BlockList.matchesBlocked("STEVE", blocked));
    }

    @Test
    void stripsColorCodesBeforeComparison() {
        // 名字带 § 颜色码，屏蔽列表里是纯名
        List<String> blocked = List.of("Steve");
        assertTrue(BlockList.matchesBlocked("§cSteve", blocked));
        assertTrue(BlockList.matchesBlocked("§4§lSteve§r", blocked));
        // 屏蔽项也可能带颜色码
        List<String> coloredBlock = List.of("§aAlice");
        assertTrue(BlockList.matchesBlocked("Alice", coloredBlock));
    }

    @Test
    void doesNotMatchPartialName() {
        List<String> blocked = List.of("Steve");
        assertFalse(BlockList.matchesBlocked("Ste", blocked));
        assertFalse(BlockList.matchesBlocked("SteveJr", blocked));
    }

    @Test
    void rejectsNullAndEmptyInputs() {
        assertFalse(BlockList.matchesBlocked(null, List.of("Steve")));
        assertFalse(BlockList.matchesBlocked("", List.of("Steve")));
        assertFalse(BlockList.matchesBlocked("Steve", null));
        assertFalse(BlockList.matchesBlocked("Steve", List.of()));
    }

    @Test
    void skipsBlankEntries() {
        List<String> blocked = List.of("", "  ", "Steve");
        assertTrue(BlockList.matchesBlocked("Steve", blocked));
        assertFalse(BlockList.matchesBlocked("", blocked));
    }
}
