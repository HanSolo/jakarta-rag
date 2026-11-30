package eu.hansolo.rag.jvector;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


class JVectorSettingsTest {

    private static JVectorSettings settings(final Map<String, String> values) { return JVectorSettings.from(key -> Optional.ofNullable(values.get(key))); }


    @Test
    void withoutSettingsTheIndexIsInMemoryWithTheDefaultDimension() {
        final JVectorSettings settings = settings(Map.of());
        assertTrue(settings.path().isEmpty());
        assertEquals(384, settings.dimension());
    }

    @Test
    void configuredValuesAreRead() {
        final JVectorSettings settings = settings(Map.of(JVectorSettings.KEY_PATH, " /var/rag/index ", JVectorSettings.KEY_DIMENSION, "768"));
        assertEquals("/var/rag/index", settings.path().orElseThrow());
        assertEquals(768, settings.dimension());
    }

    @Test
    void blankPathCountsAsNotSet() { assertTrue(settings(Map.of(JVectorSettings.KEY_PATH, "  ")).path().isEmpty()); }
}
