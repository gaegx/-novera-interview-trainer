package dev.novera.trainer.rag;

import com.pgvector.PGvector;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Упражнение 03 «Поиск в Postgres».
 * searchVector ищет ближайшие строки в Postgres через pgvector.
 * Реализуйте {@code searchVector}. Сейчас там заглушка {@code UnsupportedOperationException("exercise")}.
 * Тест: {@code ./mvnw -pl ai-rag test -Dtest=RagTest}.
 *
 * pgvector cosine distance ({@code <=>}). The Python equivalent is a pgvector collection in LlamaIndex/LangChain.
 */
public final class PgVectorStore {
    private final DataSource dataSource;
    private final DeterministicEmbedder embedder;

    public PgVectorStore(DataSource dataSource, DeterministicEmbedder embedder) {
        this.dataSource = dataSource;
        this.embedder = embedder;
    }

    public void migrate() {
        withConnection(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("create extension if not exists vector");
                statement.execute("create table if not exists rag_doc (id text primary key, content text not null, embedding vector(32) not null, tsv tsvector)");
            }
        });
    }

    public void add(String id, String content) {
        float[] embedding = embedder.embed(content);
        withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(
                    "insert into rag_doc(id, content, embedding, tsv) values (?, ?, ?, to_tsvector('simple', ?))")) {
                statement.setString(1, id);
                statement.setString(2, content);
                statement.setObject(3, new PGvector(embedding));
                statement.setString(4, content);
                statement.executeUpdate();
            }
        });
    }

    public List<String> searchVector(String query, int limit) {
        if (Boolean.parseBoolean("true")) {
            throw new UnsupportedOperationException("exercise");
        }
        float[] embedding = embedder.embed(query);
        return query(
                "select id from rag_doc order by embedding <=> ? limit ?",
                statement -> {
                    statement.setObject(1, new PGvector(embedding));
                    statement.setInt(2, limit);
                });
    }

    public List<String> searchLexical(String query, int limit) {
        return query(
                "select id from rag_doc where tsv @@ plainto_tsquery('simple', ?) order by ts_rank(tsv, plainto_tsquery('simple', ?)) desc, id limit ?",
                statement -> {
                    statement.setString(1, query);
                    statement.setString(2, query);
                    statement.setInt(3, limit);
                });
    }

    private List<String> query(String sql, Binder binder) {
        List<String> ids = new ArrayList<>();
        withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                binder.bind(statement);
                try (ResultSet rows = statement.executeQuery()) {
                    while (rows.next()) {
                        ids.add(rows.getString(1));
                    }
                }
            }
        });
        return ids;
    }

    private void withConnection(SqlWork work) {
        try (Connection connection = dataSource.getConnection()) {
            PGvector.addVectorType(connection);
            work.run(connection);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    @FunctionalInterface
    private interface SqlWork {
        void run(Connection connection) throws Exception;
    }

    @FunctionalInterface
    private interface Binder {
        void bind(PreparedStatement statement) throws Exception;
    }
}
