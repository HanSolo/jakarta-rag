package eu.hansolo.rag.easy;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.loader.FileSystemDocumentLoader;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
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
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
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
 */
@ApplicationScoped
public class EasyRagIngestor {
    private static final Logger LOGGER = Logger.getLogger(EasyRagIngestor.class.getName());

    @Inject private EmbeddingModel                   embeddingModel;
    @Inject private EmbeddingStore<TextSegment>      embeddingStore;
    @Inject private Instance<DocumentParserProvider> parserProviders;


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

        final List<Document> documents = new ArrayList<>();
        for (Path file : files) {
            try {
                documents.add(FileSystemDocumentLoader.loadDocument(file, registry.find(DocumentParserRegistry.extensionOf(file)).orElseThrow()));
            } catch (RuntimeException | LinkageError e) {
                LOGGER.log(Level.WARNING, "Skipping " + file + ", it could not be parsed", e);
            }
        }

        if (documents.isEmpty()) {
            LOGGER.warning("No documents with extensions " + extensions + " found in " + sourcePath.toAbsolutePath());
            return 0;
        }

        EmbeddingStoreIngestor.builder().documentSplitter(DocumentSplitters.recursive(config.getSegmentSize(), config.getSegmentOverlap())).embeddingModel(embeddingModel).embeddingStore(embeddingStore).build().ingest(documents);
        LOGGER.info("Ingested " + documents.size() + " document(s) from " + sourcePath.toAbsolutePath());
        return documents.size();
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
