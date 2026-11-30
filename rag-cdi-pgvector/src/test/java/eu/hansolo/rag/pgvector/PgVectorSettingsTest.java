package eu.hansolo.rag.pgvector;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


class PgVectorSettingsTest {

    private static PgVectorSettings settings(final Map<String, String> values) { return PgVectorSettings.from(key -> Optional.ofNullable(values.get(key))); }


    @Test
    void defaultsMatchTheDockerCommandOfTheReadme() {
        final PgVectorSettings settings = settings(Map.of());
        assertEquals("localhost", settings.host());
        assertEquals(5432, settings.port());
        assertEquals("rag", settings.database());
        assertEquals("postgres", settings.user());
        assertEquals("", settings.password());
        assertEquals("rag_segments", settings.table());
        assertEquals(384, settings.dimension());
        assertTrue(settings.createTable());
    }

    @Test
    void configuredValuesAreRead() {
        final PgVectorSettings settings = settings(Map.of(PgVectorSettings.KEY_HOST, "db", PgVectorSettings.KEY_PORT, "6543", PgVectorSettings.KEY_DATABASE, "docs", PgVectorSettings.KEY_USER, "app", PgVectorSettings.KEY_PASSWORD, "secret", PgVectorSettings.KEY_TABLE, "segments", PgVectorSettings.KEY_DIMENSION, "768", PgVectorSettings.KEY_CREATE_TABLE, "false"));
        assertEquals("db", settings.host());
        assertEquals(6543, settings.port());
        assertEquals("docs", settings.database());
        assertEquals("app", settings.user());
        assertEquals("secret", settings.password());
        assertEquals("segments", settings.table());
        assertEquals(768, settings.dimension());
        assertFalse(settings.createTable());
    }

    @Test
    void blankValuesCountAsNotSet() { assertEquals("localhost", settings(Map.of(PgVectorSettings.KEY_HOST, "  ")).host()); }
}
