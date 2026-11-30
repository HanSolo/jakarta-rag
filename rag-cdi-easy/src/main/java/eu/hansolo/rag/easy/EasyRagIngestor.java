package eu.hansolo.rag.easy;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.filter.Filter;
import dev.langchain4j.store.embedding.filter.MetadataFilterBuilder;
import eu.hansolo.rag.cdi.DocumentParserProvider;
import eu.hansolo.rag.cdi.DocumentParserRegistry;
import eu.hansolo.rag.cdi.RagConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Initialized;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;


/**
 * Loads the documents below rag.source.path, splits them into segments, embeds them and stores them in the
 * EmbeddingStore. Runs once at application start unless rag.ingest.on-startup=false. Can also be injected and
 * called manually.
 *
 * Which file types are read depends on the parsers that are installed: plain text and Markdown are built in, other
 * formats come from modules such as rag-cdi-pdf or from your own DocumentParserProvider (ServiceLoader or CDI bean).
 * A file that cannot be parsed is skipped with a warning, the other files are still ingested.
 *
 * Every segment gets the metadata "rag_source" (path of the file below rag.source.path), "rag_hash" (SHA-256 of the file) and "rag_model"
 * (a fingerprint of the EmbeddingModel, see modelFingerprint). Unless rag.ingest.skip-unchanged=false, a file whose path, hash and model
 * are already in the store is not ingested again, and the segments of a file that has changed, or that were embedded with another model, are replaced. This makes a restart with a persistent EmbeddingStore cheap and avoids duplicates. It needs
 * a store that supports metadata filters (all common ones do). Segments of files that were deleted are not removed.
 */
@ApplicationScoped
public class EasyRagIngestor {
    private static final Logger LOGGER          = Logger.getLogger(EasyRagIngestor.class.getName());
    public  static final String METADATA_SOURCE = "rag_source";
    public  static final String METADATA_HASH   = "rag_hash";
    public  static final String METADATA_MODEL  = "rag_model";
    private static final String PROBE_TEXT      = "rag";

    @Inject private EmbeddingModel                   embeddingModel;
    @Inject private EmbeddingStore<TextSegment>      embeddingStore;
    @Inject private Instance<DocumentParserProvider> parserProviders;
    @Inject private Instance<EasyRagExtension>       extension;

    private volatile boolean filtersSupported = true;


    void onStartup(@Observes @Initialized(ApplicationScoped.class) final Object event) {
        final RagConfig config = new RagConfig();
        if (!config.isEnabled() || !config.isIngestOnStartup()) { return; }

        final Optional<Path> sourcePath = config.getSourcePath();
        if (sourcePath.isEmpty()) {
            LOGGER.info("rag.source.path is not set, skipping startup ingestion");
            return;
        }

        if (config.isIngestAsync()) { runAsync(() -> safeIngest(sourcePath.get())); } else { safeIngest(sourcePath.get()); }
    }

    /**
     * @return the number of documents that were ingested
     */
    public int ingest(final Path sourcePath) {
        final RagConfig config = new RagConfig();
        if (!Files.isDirectory(sourcePath)) {
            LOGGER.warning("RAG source path is not a directory: " + sourcePath.toAbsolutePath());
            return 0;
        }

        final DocumentParserRegistry registry   = createRegistry();
        final Set<String>            extensions = resolveExtensions(config, registry);
        LOGGER.info("Ingesting file types " + extensions + " from " + sourcePath.toAbsolutePath());

        final List<Path> files;
        try (Stream<Path> paths = Files.walk(sourcePath)) {
            files = paths.filter(Files::isRegularFile).filter(file -> extensions.contains(DocumentParserRegistry.extensionOf(file))).sorted().toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read RAG source path " + sourcePath, e);
        }

        final boolean        skipUnchanged = config.isIngestSkipUnchanged();
        final List<Document> documents     = new ArrayList<>();
        int                  skipped       = 0;
        final Embedding      probe         = embeddingModel.embed(PROBE_TEXT).content();
        final String         modelId       = config.getEmbeddingId().orElseGet(() -> modelFingerprint(probe.vector()));
        LOGGER.info("Using EmbeddingModel " + embeddingModel.getClass().getName() + ", " + probe.dimension() + " dimensions, model id " + modelId + (config.getEmbeddingId().isPresent() ? " (from rag.embedding.id)" : " (fingerprint)"));
        for (Path file : files) {
            try {
                final String source = sourcePath.relativize(file).toString().replace('\\', '/');
                final String hash   = sha256(file);
                if (skipUnchanged && isInStore(probe, source, hash, modelId)) { skipped++; continue; }
                final Document document = FileSystemDocumentLoader.loadDocument(file, registry.find(DocumentParserRegistry.extensionOf(file)).orElseThrow());
                document.metadata().put(METADATA_SOURCE, source).put(METADATA_HASH, hash).put(METADATA_MODEL, modelId);
                // Parsing worked, so the old segments of an earlier version of this file can go
                if (skipUnchanged) { removeFromStore(source); }
                documents.add(document);
            } catch (RuntimeException | LinkageError | IOException e) {
                LOGGER.log(Level.WARNING, "Skipping " + file + ", it could not be parsed", e);
            }
        }

        if (documents.isEmpty()) {
            if (skipped > 0) {
                LOGGER.info("Nothing to ingest, " + skipped + " document(s) are already in the store and unchanged");
            } else {
                LOGGER.warning("No documents with extensions " + extensions + " found in " + sourcePath.toAbsolutePath());
            }
            return 0;
        }

        EmbeddingStoreIngestor.builder().documentSplitter(DocumentSplitters.recursive(config.getSegmentSize(), config.getSegmentOverlap())).embeddingModel(embeddingModel).embeddingStore(embeddingStore).build().ingest(documents);
        if (extension.isResolvable()) { extension.get().saveSnapshot(); }
        LOGGER.info("Ingested " + documents.size() + " document(s) from " + sourcePath.toAbsolutePath() + (skipped > 0 ? ", " + skipped + " unchanged document(s) were already in the store" : ""));
        return documents.size();
    }

    /**
     * Describes the embedding model by what it does, not by its class: the dimension plus the signs of the first components of the vector
     * for a fixed text. Two models of the same class with another model name give another fingerprint, the same model gives the same one
     * on every start and on every server. Components close to zero are ignored, so that tiny differences between runs do not matter.
     * Set rag.embedding.id to use your own name instead.
     */
    static String modelFingerprint(final float[] vector) {
        final StringBuilder signs = new StringBuilder();
        for (int i = 0; i < Math.min(64, vector.length); i++) { signs.append(vector[i] > 0.02f ? '+' : vector[i] < -0.02f ? '-' : '.'); }
        try {
            final byte[] digest = MessageDigest.getInstance("SHA-256").digest(signs.toString().getBytes(StandardCharsets.UTF_8));
            return "d" + vector.length + "-" + HexFormat.of().formatHex(digest, 0, 6);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private boolean isInStore(final Embedding probe, final String source, final String hash, final String modelId) {
        if (!filtersSupported) { return false; }
        try {
            final Filter filter = MetadataFilterBuilder.metadataKey(METADATA_SOURCE).isEqualTo(source).and(MetadataFilterBuilder.metadataKey(METADATA_HASH).isEqualTo(hash)).and(MetadataFilterBuilder.metadataKey(METADATA_MODEL).isEqualTo(modelId));
            return !embeddingStore.search(EmbeddingSearchRequest.builder().queryEmbedding(probe).filter(filter).maxResults(1).minScore(0.0).build()).matches().isEmpty();
        } catch (RuntimeException e) {
            filtersSupported = false;
            LOGGER.log(Level.WARNING, "The EmbeddingStore does not support metadata filters, every file is ingested again at each start. Set rag.ingest.skip-unchanged=false to silence this.", e);
            return false;
        }
    }

    private void removeFromStore(final String source) {
        if (!filtersSupported) { return; }
        try {
            embeddingStore.removeAll(MetadataFilterBuilder.metadataKey(METADATA_SOURCE).isEqualTo(source));
        } catch (RuntimeException e) {
            filtersSupported = false;
            LOGGER.log(Level.WARNING, "The EmbeddingStore cannot remove segments by metadata, the segments of changed files are not replaced.", e);
        }
    }

    private static String sha256(final Path file) throws IOException {
        try (InputStream inputStream = Files.newInputStream(file)) {
            final MessageDigest digest = MessageDigest.getInstance("SHA-256");
            final byte[]        buffer = new byte[8192];
            int                 read;
            while ((read = inputStream.read(buffer)) != -1) { digest.update(buffer, 0, read); }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    // Providers found through ServiceLoader come first, CDI beans last so that they can replace the built-in parsers
    private DocumentParserRegistry createRegistry() {
        final List<DocumentParserProvider> providers = new ArrayList<>(DocumentParserRegistry.loadProviders(Thread.currentThread().getContextClassLoader(), EasyRagIngestor.class.getClassLoader()));
        parserProviders.forEach(providers::add);
        return new DocumentParserRegistry(providers);
    }

    private static Set<String> resolveExtensions(final RagConfig config, final DocumentParserRegistry registry) {
        final Optional<List<String>> configured = config.getSourceExtensions();
        if (configured.isEmpty()) { return registry.getExtensions(); }

        final Set<String> extensions = new LinkedHashSet<>();
        for (String extension : configured.get()) {
            if (registry.find(extension).isPresent()) {
                extensions.add(extension);
            } else {
                LOGGER.warning("No document parser for file type '" + extension + "' (installed: " + registry.getExtensions() + "). Add a parser module such as rag-cdi-pdf or provide a DocumentParserProvider.");
            }
        }
        return extensions;
    }

    private void safeIngest(final Path sourcePath) {
        try {
            ingest(sourcePath);
        } catch (RuntimeException e) {
            LOGGER.log(Level.SEVERE, "RAG ingestion failed", e);
        }
    }

    // Prefer the container's managed executor, fall back to a plain daemon thread where it is not available
    private static void runAsync(final Runnable task) {
        try {
            final Executor executor = InitialContext.doLookup("java:comp/DefaultManagedExecutorService");
            executor.execute(task);
        } catch (NamingException | RuntimeException e) {
            final Thread thread = new Thread(task, "rag-ingest");
            thread.setDaemon(true);
            thread.start();
        }
    }
}
