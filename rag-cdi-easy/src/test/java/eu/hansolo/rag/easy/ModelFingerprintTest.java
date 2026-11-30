package eu.hansolo.rag.easy;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


class ModelFingerprintTest {

    private static float[] vector(final int length, final float first) {
        final float[] vector = new float[length];
        for (int i = 0; i < length; i++) { vector[i] = (i % 2 == 0 ? 1 : -1) * 0.1f; }
        vector[0] = first;
        return vector;
    }


    @Test
    void sameVectorGivesTheSameFingerprint() { assertEquals(EasyRagIngestor.modelFingerprint(vector(384, 0.3f)), EasyRagIngestor.modelFingerprint(vector(384, 0.3f))); }

    @Test
    void fingerprintContainsTheDimension() { assertTrue(EasyRagIngestor.modelFingerprint(vector(384, 0.3f)).startsWith("d384-")); }

    @Test
    void tinyDifferencesBetweenRunsDoNotChangeIt() { assertEquals(EasyRagIngestor.modelFingerprint(vector(384, 0.3f)), EasyRagIngestor.modelFingerprint(vector(384, 0.30001f))); }

    @Test
    void componentsCloseToZeroAreIgnored() { assertEquals(EasyRagIngestor.modelFingerprint(vector(384, 0.001f)), EasyRagIngestor.modelFingerprint(vector(384, -0.001f))); }

    @Test
    void anotherSignPatternGivesAnotherFingerprint() { assertNotEquals(EasyRagIngestor.modelFingerprint(vector(384, 0.3f)), EasyRagIngestor.modelFingerprint(vector(384, -0.3f))); }

    @Test
    void anotherDimensionGivesAnotherFingerprint() { assertNotEquals(EasyRagIngestor.modelFingerprint(vector(384, 0.3f)), EasyRagIngestor.modelFingerprint(vector(768, 0.3f))); }
}
