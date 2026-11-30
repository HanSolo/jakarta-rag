package eu.hansolo.rag.easy;

import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;


class StoreSnapshotTest {
    @TempDir Path directory;


    private static List<TextSegment> all(final InMemoryEmbeddingStore<TextSegment> store) {
        return store.search(EmbeddingSearchRequest.builder().queryEmbedding(Embedding.from(new float[] { 1f, 0f })).maxResults(100).minScore(0.0).build()).matches().stream().map(match -> match.embedded()).toList();
    }


    @Test
    void savedStoreComesBackWithSegmentsAndMetadata() {
        final InMemoryEmbeddingStore<TextSegment> store   = new InMemoryEmbeddingStore<>();
        final TextSegment                         segment = TextSegment.from("Ducks like oats.", new Metadata().put(EasyRagIngestor.METADATA_SOURCE, "ducks.txt").put(EasyRagIngestor.METADATA_HASH, "abc"));
        store.add(Embedding.from(new float[] { 1f, 0f }), segment);

        final Path file = directory.resolve("sub/store.json");
        StoreSnapshot.save(store, file);
        assertTrue(Files.isRegularFile(file));
        assertFalse(Files.exists(directory.resolve("sub/store.json.tmp")));

        final List<TextSegment> loaded = all(StoreSnapshot.load(file));
        assertEquals(1, loaded.size());
        assertEquals("Ducks like oats.", loaded.get(0).text());
        assertEquals("ducks.txt", loaded.get(0).metadata().getString(EasyRagIngestor.METADATA_SOURCE));
        assertEquals("abc", loaded.get(0).metadata().getString(EasyRagIngestor.METADATA_HASH));
    }

    @Test
    void missingFileGivesAnEmptyStore() { assertTrue(all(StoreSnapshot.load(directory.resolve("none.json"))).isEmpty()); }

    @Test
    void brokenFileGivesAnEmptyStoreInsteadOfAnError() throws IOException {
        final Path file = directory.resolve("broken.json");
        Files.writeString(file, "this is not json");
        assertTrue(all(StoreSnapshot.load(file)).isEmpty());
    }
}
