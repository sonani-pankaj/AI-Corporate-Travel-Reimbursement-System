package net.aigrama.travel.reimburse.repositories;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import net.aigrama.travel.reimburse.entities.EmbeddingEntityType;

@Testcontainers(disabledWithoutDocker = true)
class EmbeddingVectorJdbcRepositoryIntegrationTest {

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("pgvector/pgvector:pg16")
        .withDatabaseName("travel_test")
        .withUsername("test")
        .withPassword("test");

    private EmbeddingVectorJdbcRepository repository;

    @BeforeEach
    void setUp() {
        DriverManagerDataSource dataSource = new DriverManagerDataSource(
            postgres.getJdbcUrl(),
            postgres.getUsername(),
            postgres.getPassword()
        );

        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
        this.repository = new EmbeddingVectorJdbcRepository(jdbcTemplate);

        jdbcTemplate.execute("DROP TABLE IF EXISTS embedding_records");
        jdbcTemplate.execute("CREATE EXTENSION IF NOT EXISTS vector");
        jdbcTemplate.execute("""
            CREATE TABLE embedding_records (
                id BIGSERIAL PRIMARY KEY,
                entity_type VARCHAR(32) NOT NULL,
                entity_id BIGINT NOT NULL,
                content_text TEXT NOT NULL,
                model_name VARCHAR(80) NOT NULL,
                embedding VECTOR(3) NOT NULL,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
            )
            """);
    }

    @Test
    void shouldInsertAndFindNearestByCosineDistance() {
        repository.insert(
            EmbeddingEntityType.REIMBURSEMENT,
            101L,
            "taxi ride downtown",
            "nomic-embed-text",
            List.of(1.0, 0.0, 0.0)
        );

        repository.insert(
            EmbeddingEntityType.REIMBURSEMENT,
            102L,
            "hotel stay airport",
            "nomic-embed-text",
            List.of(0.0, 1.0, 0.0)
        );

        List<VectorSimilarityMatch> matches = repository.findNearest(
            EmbeddingEntityType.REIMBURSEMENT,
            List.of(0.9, 0.1, 0.0),
            2
        );

        assertFalse(matches.isEmpty());
        assertEquals(101L, matches.get(0).entityId());
        assertTrue(matches.get(0).distance() <= matches.get(1).distance());
    }
}
