package dev.novera.trainer.algorithms.linkedlist;

import dev.novera.trainer.algorithms.support.ListNode;

/**
 * Развернуть односвязный список.
 * <p>
 * {@code 1 → 2 → 3} становится {@code 3 → 2 → 1}. Пустой список и список из одного узла не меняются.
 * Новые узлы создавать не нужно.
 * <p>
 * Ограничения: длина до 10<sup>4</sup>.
 * <p>
 * Цель: три указателя, время O(n), дополнительная память O(1).
 */
public final class ReverseLinkedList {
    private ReverseLinkedList() {
    }

    public static ListNode reverse(ListNode head) {
        ListNode previous = null;
        ListNode current = head;
        while (current != null) {
            ListNode next = current.next;
            current.next = previous;
            previous = current;
            current = next;
        }
        return previous;
    }
}
