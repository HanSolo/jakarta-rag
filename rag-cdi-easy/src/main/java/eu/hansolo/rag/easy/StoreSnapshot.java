package eu.hansolo.rag.easy;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * Keeps the content of an in-memory EmbeddingStore in a JSON file, so that a restart does not have to parse and embed all documents again.
 * The file contains the segments with their metadata and vectors. It is only valid for the EmbeddingModel that created it: delete it if you
 * change the model.
 */
final class StoreSnapshot {
    private static final Logger LOGGER = Logger.getLogger(StoreSnapshot.class.getName());


    private StoreSnapshot() {}


    /**
     * @return the store from the file, or an empty store if the file does not exist or cannot be read
     */
    static InMemoryEmbeddingStore<TextSegment> load(final Path file) {
        if (!Files.isRegularFile(file)) { return new InMemoryEmbeddingStore<>(); }
        try {
            return InMemoryEmbeddingStore.fromJson(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException e) {
            LOGGER.log(Level.WARNING, "Could not read the store snapshot " + file.toAbsolutePath() + ", starting with an empty store", e);
            return new InMemoryEmbeddingStore<>();
        }
    }

    /**
     * Writes to a temporary file first, so that a crash during writing never leaves a half written snapshot behind.
     */
    static void save(final InMemoryEmbeddingStore<TextSegment> store, final Path file) {
        try {
            final Path absolute = file.toAbsolutePath();
            if (absolute.getParent() != null) { Files.createDirectories(absolute.getParent()); }
            final Path temp = absolute.resolveSibling(absolute.getFileName() + ".tmp");
            Files.writeString(temp, store.serializeToJson(), StandardCharsets.UTF_8);
            try {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, absolute, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not write the store snapshot " + file.toAbsolutePath(), e);
        }
    }
}
