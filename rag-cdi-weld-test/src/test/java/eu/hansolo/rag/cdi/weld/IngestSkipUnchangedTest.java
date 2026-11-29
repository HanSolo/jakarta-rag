package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import eu.hansolo.rag.easy.EasyRagIngestor;
import io.smallrye.config.inject.ConfigExtension;
import jakarta.inject.Inject;
import org.jboss.weld.junit5.WeldInitiator;
import org.jboss.weld.junit5.WeldJunit5Extension;
import org.jboss.weld.junit5.WeldSetup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * Ingesting the same folder again must not add the segments a second time, a changed file must replace its old segments.
 */
@ExtendWith(WeldJunit5Extension.class)
class IngestSkipUnchangedTest {
    @Inject EasyRagIngestor            ingestor;
    @Inject EmbeddingStore<TextSegment> store;

    @TempDir Path docs;

    @WeldSetup
    public WeldInitiator weld = WeldInitiator.from(ConfigExtension.class, FakeEmbeddingModel.class, StoreProducer.class, EasyRagIngestor.class).build();


    @Test
    void unchangedFilesAreNotIngestedTwice() throws IOException {
        Files.writeString(docs.resolve("ducks.txt"), "Ducks like oats and peas.");
        assertEquals(1, ingestor.ingest(docs));
        final int segments = segmentTexts().size();
        assertTrue(segments > 0);

        assertEquals(0, ingestor.ingest(docs));
        assertEquals(segments, segmentTexts().size());
    }

    @Test
    void changedFileReplacesItsOldSegments() throws IOException {
        Files.writeString(docs.resolve("animals.txt"), "Alpha text about ducks.");
        Files.writeString(docs.resolve("other.txt"), "Text about the pond that stays the same.");
        assertEquals(2, ingestor.ingest(docs));

        Files.writeString(docs.resolve("animals.txt"), "Beta text about geese.");
        assertEquals(1, ingestor.ingest(docs));

        final List<String> texts = segmentTexts();
        assertTrue(texts.stream().anyMatch(text -> text.contains("Beta")));
        assertFalse(texts.stream().anyMatch(text -> text.contains("Alpha")));
        assertTrue(texts.stream().anyMatch(text -> text.contains("stays the same")));
    }

    @Test
    void newFileIsIngestedNextToUnchangedOnes() throws IOException {
        Files.writeString(docs.resolve("first.txt"), "First document.");
        assertEquals(1, ingestor.ingest(docs));

        Files.writeString(docs.resolve("second.md"), "# Second\nSecond document.");
        assertEquals(1, ingestor.ingest(docs));
        assertEquals(2, segmentTexts().size());
    }

    private List<String> segmentTexts() {
        final EmbeddingSearchRequest request = EmbeddingSearchRequest.builder().queryEmbedding(Embedding.from(new float[] { 1f, 0f })).maxResults(100).minScore(0.0).build();
        return store.search(request).matches().stream().map(match -> match.embedded().text()).toList();
    }
}
