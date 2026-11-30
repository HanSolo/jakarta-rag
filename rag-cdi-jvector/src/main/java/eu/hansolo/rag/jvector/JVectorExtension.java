package eu.hansolo.rag.jvector;

import dev.langchain4j.community.store.embedding.jvector.JVectorEmbeddingStore;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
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
import org.eclipse.microprofile.config.ConfigProvider;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;


/**
 * Registers an EmbeddingStore backed by an embedded JVector index if rag.store.type=jvector and the application has no EmbeddingStore
 * of its own. With rag.jvector.path the index is saved to and loaded from that location, without it the index stays in memory.
 * The dimension (rag.jvector.dimension, default 384 for all-MiniLM-L6-v2) must match the EmbeddingModel.
 *
 * If your application already has a JVector store, you do not need this module: produce it as a CDI bean and it is used.
 */
public class JVectorExtension implements Extension {
    public  static final String TYPE   = "jvector";
    private static final Logger LOGGER = Logger.getLogger(JVectorExtension.class.getName());

    private boolean hasEmbeddingStore;


    <X> void onProcessBean(@Observes final ProcessBean<X> event) {
        if (BeanTypes.containsRawType(event.getBean().getTypes(), EmbeddingStore.class)) { hasEmbeddingStore = true; }
    }

    void onAfterBeanDiscovery(@Observes final AfterBeanDiscovery event) {
        final RagConfig config = new RagConfig();
        if (!config.isEnabled() || !TYPE.equals(config.getStoreType())) { return; }
        if (hasEmbeddingStore) {
            LOGGER.info("rag.store.type=jvector, but the application has its own EmbeddingStore, so the JVector store is not registered");
            return;
        }

        final JVectorSettings settings = JVectorSettings.from(key -> ConfigProvider.getConfig().getOptionalValue(key, String.class));
        LOGGER.info("Registering JVector EmbeddingStore<TextSegment>, dimension " + settings.dimension() + (settings.path().isPresent() ? ", index at " + settings.path().get() : ", in memory only"));
        event.<EmbeddingStore<TextSegment>>addBean().beanClass(JVectorEmbeddingStore.class).types(new TypeLiteral<EmbeddingStore<TextSegment>>() {}.getType(), Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> create(settings));
    }

    private static EmbeddingStore<TextSegment> create(final JVectorSettings settings) {
        final JVectorEmbeddingStore.Builder builder = JVectorEmbeddingStore.builder().dimension(settings.dimension());
        if (settings.path().isPresent()) {
            final Path parent = Path.of(settings.path().get()).toAbsolutePath().getParent();
            try {
                if (parent != null) { Files.createDirectories(parent); }
            } catch (IOException e) {
                throw new UncheckedIOException("Could not create the folder of the JVector index " + settings.path().get(), e);
            }
            builder.persistencePath(settings.path().get());
        }
        return builder.build();
    }
}
