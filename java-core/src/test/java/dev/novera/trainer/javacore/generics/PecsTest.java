package dev.novera.trainer.javacore.generics;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PecsTest {

    @Test
    void copyAppendsProducersIntoConsumersWithoutReversingOrClearing() {
        List<Integer> src = List.of(1, 2, 3);
        List<Number> dest = new ArrayList<>();
        dest.add(9);

        CollectionOps.copy(src, dest);

        assertThat(dest).containsExactly(9, 1, 2, 3);
    }

    @Test
    void countMatchingAcceptsSuperPredicate() {
        List<Integer> values = List.of(1, 2, 3, 4);
        PredicateNumber even = new PredicateNumber();
        assertThat(CollectionOps.countMatching(values, even)).isEqualTo(2);
    }

    @Test
    void stackPushAllAndPopAllRespectWildcardDirection() {
        Stack<Number> stack = new Stack<>();
        stack.pushAll(List.of(1, 2, 3));
        assertThat(stack.size()).isEqualTo(3);

        List<Object> dest = new ArrayList<>();
        dest.add("keep");
        stack.popAll(dest);

        assertThat(dest).containsExactly("keep", 3, 2, 1);
        assertThat(stack.size()).isZero();
        assertThatThrownBy(stack::pop).isInstanceOf(IllegalStateException.class);
    }

    /** Predicate declared on Number, applied to Integer — classic {@code ? super T}. */
    private static final class PredicateNumber implements java.util.function.Predicate<Number> {
        @Override
        public boolean test(Number number) {
            return number.intValue() % 2 == 0;
        }
    }
}
