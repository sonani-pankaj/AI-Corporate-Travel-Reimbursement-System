package net.aigrama.travel.reimburse.repositories;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import net.aigrama.travel.reimburse.entities.EmbeddingEntityType;

@Repository
public class EmbeddingVectorJdbcRepository {

    private static final RowMapper<VectorSimilarityMatch> MATCH_ROW_MAPPER = new RowMapper<>() {
        @Override
        public VectorSimilarityMatch mapRow(ResultSet rs, int rowNum) throws SQLException {
            return new VectorSimilarityMatch(
                rs.getLong("id"),
                rs.getString("entity_type"),
                rs.getLong("entity_id"),
                rs.getString("content_text"),
                rs.getDouble("distance")
            );
        }
    };

    private final JdbcTemplate jdbcTemplate;

    public EmbeddingVectorJdbcRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public long insert(
        EmbeddingEntityType entityType,
        long entityId,
        String contentText,
        String modelName,
        List<Double> embedding
    ) {
        String sql = """
            INSERT INTO embedding_records (entity_type, entity_id, content_text, model_name, embedding)
            VALUES (?, ?, ?, ?, ?::vector)
            RETURNING id
            """;

        Long id = jdbcTemplate.queryForObject(
            sql,
            Long.class,
            entityType.name(),
            entityId,
            contentText,
            modelName,
            toVectorLiteral(embedding)
        );

        if (id == null) {
            throw new IllegalStateException("Failed to insert embedding record");
        }

        return id;
    }

    public List<VectorSimilarityMatch> findNearest(
        EmbeddingEntityType entityType,
        List<Double> queryEmbedding,
        int limit
    ) {
        String vectorLiteral = toVectorLiteral(queryEmbedding);
        String sql = """
            SELECT id, entity_type, entity_id, content_text, embedding <=> ?::vector AS distance
            FROM embedding_records
            WHERE entity_type = ?
            ORDER BY embedding <=> ?::vector
            LIMIT ?
            """;

        return jdbcTemplate.query(
            sql,
            MATCH_ROW_MAPPER,
            vectorLiteral,
            entityType.name(),
            vectorLiteral,
            limit
        );
    }

    private String toVectorLiteral(List<Double> values) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException("Embedding vector must not be null or empty");
        }

        return values.stream()
            .map(value -> String.format(Locale.ROOT, "%s", value))
            .collect(Collectors.joining(",", "[", "]"));
    }
}
