package eu.hansolo.rag.cdi;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


class RagConfigTest {

    @Test
    void defaultsAreUsedWhenNothingIsConfigured() {
        final RagConfig config = new RagConfig(new MapConfig(Map.of()));
        assertTrue(config.isEnabled());
        assertEquals(3, config.getMaxResults());
        assertTrue(config.getMinScore().isEmpty());
        assertTrue(config.getSourcePath().isEmpty());
        assertTrue(config.getSourceExtensions().isEmpty());
        assertEquals(300, config.getSegmentSize());
        assertEquals(30, config.getSegmentOverlap());
        assertTrue(config.isIngestOnStartup());
        assertTrue(config.isIngestAsync());
        assertTrue(config.isIngestSkipUnchanged());
        assertEquals("in-memory", config.getStoreType());
        assertTrue(config.getStoreFile().isEmpty());
        assertTrue(config.getEmbeddingId().isEmpty());
    }

    @Test
    void embeddingIdIsRead() {
        assertEquals("openai-3-small", new RagConfig(new MapConfig(Map.of(RagConfig.KEY_EMBEDDING_ID, " openai-3-small "))).getEmbeddingId().orElseThrow());
        assertTrue(new RagConfig(new MapConfig(Map.of(RagConfig.KEY_EMBEDDING_ID, "  "))).getEmbeddingId().isEmpty());
    }

    @Test
    void storeSettingsAreRead() {
        final RagConfig config = new RagConfig(new MapConfig(Map.of(RagConfig.KEY_STORE_TYPE, " PgVector ", RagConfig.KEY_STORE_FILE, "target/store.json")));
        assertEquals("pgvector", config.getStoreType());
        assertEquals(Path.of("target/store.json"), config.getStoreFile().orElseThrow());
    }

    @Test
    void configuredValuesAreRead() {
        final RagConfig config = new RagConfig(new MapConfig(Map.of(RagConfig.KEY_ENABLED, "false", RagConfig.KEY_MAX_RESULTS, "5", RagConfig.KEY_MIN_SCORE, "0.6", RagConfig.KEY_SOURCE_PATH, "docs", RagConfig.KEY_SEGMENT_SIZE, "500", RagConfig.KEY_SEGMENT_OVERLAP, "50", RagConfig.KEY_INGEST_ON_STARTUP, "false", RagConfig.KEY_INGEST_ASYNC, "false", RagConfig.KEY_INGEST_SKIP_UNCHANGED, "false")));
        assertFalse(config.isEnabled());
        assertEquals(5, config.getMaxResults());
        assertEquals(0.6, config.getMinScore().orElseThrow());
        assertEquals(Path.of("docs"), config.getSourcePath().orElseThrow());
        assertEquals(500, config.getSegmentSize());
        assertEquals(50, config.getSegmentOverlap());
        assertFalse(config.isIngestOnStartup());
        assertFalse(config.isIngestAsync());
        assertFalse(config.isIngestSkipUnchanged());
    }

    @Test
    void blankSourcePathCountsAsNotSet() {
        assertTrue(new RagConfig(new MapConfig(Map.of(RagConfig.KEY_SOURCE_PATH, "   "))).getSourcePath().isEmpty());
    }

    @Test
    void extensionsAreTrimmedAndLowerCased() {
        final RagConfig config = new RagConfig(new MapConfig(Map.of(RagConfig.KEY_SOURCE_EXTENSIONS, " PDF, Md ,,docx ")));
        assertEquals(List.of("pdf", "md", "docx"), config.getSourceExtensions().orElseThrow());
    }

    @Test
    void emptyExtensionListCountsAsNotSet() {
        assertTrue(new RagConfig(new MapConfig(Map.of(RagConfig.KEY_SOURCE_EXTENSIONS, " , "))).getSourceExtensions().isEmpty());
    }
}
