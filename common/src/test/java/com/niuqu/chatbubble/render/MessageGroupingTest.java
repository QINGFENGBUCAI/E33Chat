package com.niuqu.chatbubble.render;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MessageGroupingTest {

    @Test
    void groupedGapHasMinimumOfTwo() {
        // messageGap/3 小于 2 时钳制到 2
        assertEquals(2, MessageGrouping.groupedGap(0));
        assertEquals(2, MessageGrouping.groupedGap(1));
        assertEquals(2, MessageGrouping.groupedGap(3)); // 3/3=1 -> max(2,1)=2
    }

    @Test
    void groupedGapScalesWithInput() {
        assertEquals(3, MessageGrouping.groupedGap(9));   // 9/3=3
        assertEquals(10, MessageGrouping.groupedGap(30)); // 30/3=10
    }
}
