package dev.novera.trainer.javacore.immutability;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OrderImmutabilityTest {

    @Test
    void inputCollectionsAndReturnedViewsCannotChangeTheOrder() {
        List<String> items = new ArrayList<>(List.of("a", "b"));
        Date created = new Date(1_700_000_000_000L);
        Order order = new Order("o-1", items, created);

        items.add("c");
        created.setTime(0L);

        assertThat(order.items()).containsExactly("a", "b");
        assertThat(order.createdAt().getTime()).isEqualTo(1_700_000_000_000L);

        List<String> view = order.items();
        try {
            view.add("z");
        } catch (UnsupportedOperationException ignored) {
            // unmodifiable view is a valid defensive choice
        }
        Date leaked = order.createdAt();
        leaked.setTime(5L);

        assertThat(order.items()).containsExactly("a", "b");
        assertThat(order.createdAt().getTime()).isEqualTo(1_700_000_000_000L);
    }

    @Test
    void rejectsNullParts() {
        assertThatThrownBy(() -> new Order(null, List.of("a"), new Date()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Order("id", null, new Date()))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new Order("id", List.of("a"), null))
                .isInstanceOf(NullPointerException.class);
    }
}
