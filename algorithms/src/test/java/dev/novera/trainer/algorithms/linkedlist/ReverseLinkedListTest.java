package dev.novera.trainer.algorithms.linkedlist;

import dev.novera.trainer.algorithms.support.ListNode;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReverseLinkedListTest {

    @Test
    void reversesAndKeepsEdges() {
        assertThat(ListNode.toList(ReverseLinkedList.reverse(ListNode.of(1, 2, 3)))).containsExactly(3, 2, 1);
        assertThat(ListNode.toList(ReverseLinkedList.reverse(ListNode.of(1)))).containsExactly(1);
        assertThat(ReverseLinkedList.reverse(null)).isNull();
        assertThat(ListNode.toList(ReverseLinkedList.reverse(ListNode.of(1, 2)))).containsExactly(2, 1);
    }
}
