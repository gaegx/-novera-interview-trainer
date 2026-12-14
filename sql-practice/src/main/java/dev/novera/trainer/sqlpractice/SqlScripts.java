package dev.novera.trainer.sqlpractice;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/** Читает запрос, который нужно написать в {@code src/main/resources/sql}. */
public final class SqlScripts {
    private SqlScripts() {
    }

    public static String load(String name) {
        String path = "/sql/" + name;
        try (InputStream in = SqlScripts.class.getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException(path);
            }
            String sql = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            if (sql.contains("exercise")) {
                throw new UnsupportedOperationException("exercise");
            }
            return sql;
        } catch (IOException ex) {
            throw new IllegalStateException(path, ex);
        }
    }
}
