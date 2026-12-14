package dev.novera.trainer.ms.trace;

import java.util.concurrent.Callable;

/**
 * Упражнение 05 «traceparent между потоками».
 * wrap переносит traceparent на поток executor.
 * Реализуйте {@code wrap}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl microservices-patterns test -Dtest=MicroservicePatternTest}.
 *
 * W3C traceparent on a thread-local. Propagation across threads and events is explicit:
 * {@link #wrap} captures the header at scheduling time. OpenTelemetry / Micrometer Tracing
 * do the same job with a real propagator.
 */
public final class TraceContext {
    private static final ThreadLocal<String> CURRENT = new ThreadLocal<>();

    private TraceContext() {
    }

    public static void open(String traceId) {
        CURRENT.set(header(traceId, "0000000000000001"));
    }

    public static String currentTraceId() {
        String header = CURRENT.get();
        if (header == null) {
            return null;
        }
        String[] parts = header.split("-");
        return parts.length >= 3 ? parts[1] : null;
    }

    public static String traceparent() {
        return CURRENT.get();
    }

    public static void restore(String traceparent) {
        if (traceparent == null) {
            CURRENT.remove();
        } else {
            CURRENT.set(traceparent);
        }
    }

    public static void clear() {
        CURRENT.remove();
    }

    public static <T> Callable<T> wrap(Callable<T> task) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        String captured = traceparent();
        return () -> {
            String previous = traceparent();
            restore(captured);
            try {
                return task.call();
            } finally {
                restore(previous);
            }
        };
    }

    public static void run(Runnable task) {
        try {
            wrap(() -> {
                task.run();
                return null;
            }).call();
        } catch (RuntimeException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String header(String traceId, String spanId) {
        return "00-" + traceId + "-" + spanId + "-01";
    }
}
