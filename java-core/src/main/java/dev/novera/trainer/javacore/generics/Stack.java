package dev.novera.trainer.javacore.generics;

import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;

/**
 * Упражнение 02 «PECS: copy и Stack».
 * pushAll принимает коллекцию extends E и кладёт элементы в стек.
 * Реализуйте {@code pushAll}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Заглушки {@code UnsupportedOperationException("exercise")} нет: {@code popAll}.
 * Тест: {@code ./mvnw -pl java-core test -Dtest=PecsTest}.
 */
public final class Stack<E> {
    private final Deque<E> data = new ArrayDeque<>();

    public void push(E value) {
        data.push(value);
    }

    public E pop() {
        if (data.isEmpty()) {
            throw new IllegalStateException("empty");
        }
        return data.pop();
    }

    public void pushAll(Collection<? extends E> src) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        for (E value : src) {
            push(value);
        }
    }

    /** Pops everything, appending to {@code dest} from top to bottom. Does not clear {@code dest}. */
    public void popAll(Collection<? super E> dest) {
        while (!data.isEmpty()) {
            dest.add(pop());
        }
    }

    public int size() {
        return data.size();
    }
}
