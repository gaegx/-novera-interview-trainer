package dev.novera.trainer.javacore.generics;

import java.util.Collection;
import java.util.List;
import java.util.function.Predicate;

public final class CollectionOps {
    private CollectionOps() {
    }

    /** Appends {@code src} to {@code dest} preserving order. Existing dest elements stay in front. */
    public static <T> void copy(List<? extends T> src, List<? super T> dest) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        dest.addAll(src);
    }

    public static <T> int countMatching(Collection<? extends T> items, Predicate<? super T> predicate) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        int matched = 0;
        for (T item : items) {
            if (predicate.test(item)) {
                matched++;
            }
        }
        return matched;
    }
}
