package eu.hansolo.rag.easy;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.embedding.onnx.allminilml6v2.AllMiniLmL6V2EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import eu.hansolo.rag.cdi.BeanTypes;
import eu.hansolo.rag.cdi.RagConfig;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Default;
import jakarta.enterprise.inject.spi.AfterBeanDiscovery;
import jakarta.enterprise.inject.spi.Extension;
import jakarta.enterprise.inject.spi.ProcessBean;
import jakarta.enterprise.util.TypeLiteral;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * Registers an in-memory EmbeddingStore and an in-process ONNX EmbeddingModel (all-MiniLM-L6-v2) unless the
 * application already provides its own beans of these types.
 *
 * With rag.store.file the in-memory store is loaded from that file at startup and written again after each ingestion that
 * added documents. With rag.store.type set to something else than "in-memory" (for example "pgvector" from the rag-cdi-pgvector
 * module) no in-memory store is registered, the store then comes from the module or from the application.
 */
public class EasyRagExtension implements Extension {
    private static final Logger LOGGER = Logger.getLogger(EasyRagExtension.class.getName());

    private boolean hasEmbeddingStore;
    private boolean hasEmbeddingModel;

    private volatile InMemoryEmbeddingStore<TextSegment> defaultStore;
    private volatile Path                                snapshotFile;


    <X> void onProcessBean(@Observes final ProcessBean<X> event) {
        if (BeanTypes.containsRawType(event.getBean().getTypes(), EmbeddingStore.class)) { hasEmbeddingStore = true; }
        if (BeanTypes.containsRawType(event.getBean().getTypes(), EmbeddingModel.class)) { hasEmbeddingModel = true; }
    }

    void onAfterBeanDiscovery(@Observes final AfterBeanDiscovery event) {
        if (!new RagConfig().isEnabled()) { return; }

        final RagConfig config = new RagConfig();
        if (hasEmbeddingStore) {
            config.getStoreFile().ifPresent(file -> LOGGER.warning("rag.store.file only applies to the default in-memory store, the application has its own EmbeddingStore, so " + file + " is not used"));
        } else if (!RagConfig.STORE_TYPE_IN_MEMORY.equals(config.getStoreType())) {
            LOGGER.info("rag.store.type=" + config.getStoreType() + ": not registering the in-memory EmbeddingStore, a store module (for example rag-cdi-pgvector) or the application has to provide it");
        } else {
            snapshotFile = config.getStoreFile().orElse(null);
            LOGGER.info("Registering default in-memory EmbeddingStore<TextSegment>" + (snapshotFile == null ? "" : " with a snapshot in " + snapshotFile.toAbsolutePath()));
            event.<EmbeddingStore<TextSegment>>addBean().beanClass(InMemoryEmbeddingStore.class).types(new TypeLiteral<EmbeddingStore<TextSegment>>() {}.getType(), Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> createDefaultStore());
        }

        if (!hasEmbeddingModel) {
            if (hasEmbeddingStore) {
                LOGGER.warning("The application provides its own EmbeddingStore but no EmbeddingModel, so the default in-process model all-MiniLM-L6-v2 (384 dimensions) is used. If the store already holds vectors from another model, produce that EmbeddingModel as a CDI bean: vectors of different models can not be compared and searches return wrong results without an error.");
            }
            LOGGER.info("Registering default in-process EmbeddingModel (all-MiniLM-L6-v2)");
            event.<EmbeddingModel>addBean().beanClass(AllMiniLmL6V2EmbeddingModel.class).types(EmbeddingModel.class, Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> new AllMiniLmL6V2EmbeddingModel());
        }
    }

    private synchronized InMemoryEmbeddingStore<TextSegment> createDefaultStore() {
        if (snapshotFile != null && Files.isRegularFile(snapshotFile)) { LOGGER.info("Loading the store snapshot " + snapshotFile.toAbsolutePath()); }
        defaultStore = snapshotFile == null ? new InMemoryEmbeddingStore<>() : StoreSnapshot.load(snapshotFile);
        return defaultStore;
    }

    /**
     * Writes the default in-memory store to the file in rag.store.file. Does nothing without that setting or if the application has its
     * own store. Called by the ingestor after documents were added, can also be called manually.
     *
     * @return true if a snapshot was written
     */
    public synchronized boolean saveSnapshot() {
        if (snapshotFile == null || defaultStore == null) { return false; }
        try {
            StoreSnapshot.save(defaultStore, snapshotFile);
            LOGGER.info("Wrote the store snapshot " + snapshotFile.toAbsolutePath());
            return true;
        } catch (RuntimeException e) {
            LOGGER.log(Level.WARNING, "Could not write the store snapshot", e);
            return false;
        }
    }
}
