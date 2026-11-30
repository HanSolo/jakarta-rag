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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * A file that is unchanged but was embedded with another model must be embedded again, and its old segments must go.
 */
@ExtendWith(WeldJunit5Extension.class)
class ModelChangeTest {
    @Inject EasyRagIngestor             ingestor;
    @Inject EmbeddingStore<TextSegment> store;

    @TempDir Path docs;

    @WeldSetup
    public WeldInitiator weld = WeldInitiator.from(ConfigExtension.class, SwitchableEmbeddingModel.class, StoreProducer.class, EasyRagIngestor.class).build();


    @AfterEach
    void resetModel() { SwitchableEmbeddingModel.vector = new float[] { 0.5f, 0.5f, -0.5f, -0.5f }; }


    @Test
    void anotherModelEmbedsUnchangedFilesAgainAndReplacesTheOldSegments() throws IOException {
        Files.writeString(docs.resolve("ducks.txt"), "Ducks like oats and peas.");
        assertEquals(1, ingestor.ingest(docs));
        assertEquals(0, ingestor.ingest(docs));
        final int segments = segmentTexts().size();

        SwitchableEmbeddingModel.vector = new float[] { -0.5f, 0.5f, 0.5f, -0.5f };
        assertEquals(1, ingestor.ingest(docs));
        assertEquals(segments, segmentTexts().size());
        assertEquals(0, ingestor.ingest(docs));
    }

    @Test
    void sameModelKeepsSkippingUnchangedFiles() throws IOException {
        Files.writeString(docs.resolve("geese.txt"), "Geese are loud.");
        assertEquals(1, ingestor.ingest(docs));
        assertEquals(0, ingestor.ingest(docs));
        assertTrue(segmentTexts().size() > 0);
    }

    private List<String> segmentTexts() {
        final EmbeddingSearchRequest request = EmbeddingSearchRequest.builder().queryEmbedding(Embedding.from(new float[] { 0.5f, 0.5f, -0.5f, -0.5f })).maxResults(100).minScore(0.0).build();
        return store.search(request).matches().stream().map(match -> match.embedded().text()).toList();
    }
}
