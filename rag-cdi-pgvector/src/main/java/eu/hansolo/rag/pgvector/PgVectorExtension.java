package eu.hansolo.rag.pgvector;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.pgvector.PgVectorEmbeddingStore;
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

import java.util.logging.Logger;


/**
 * Registers an EmbeddingStore backed by PostgreSQL with the pgvector extension if rag.store.type=pgvector and the application has no
 * EmbeddingStore of its own. The connection is configured with rag.pgvector.* (see PgVectorSettings), the table is created if
 * rag.pgvector.create-table is true (default).
 *
 * The vector dimension must match the EmbeddingModel: the default is 384 for the all-MiniLM-L6-v2 model of rag-cdi-easy, set
 * rag.pgvector.dimension if you use another model.
 */
public class PgVectorExtension implements Extension {
    public  static final String TYPE   = "pgvector";
    private static final Logger LOGGER = Logger.getLogger(PgVectorExtension.class.getName());

    private boolean hasEmbeddingStore;


    <X> void onProcessBean(@Observes final ProcessBean<X> event) {
        if (BeanTypes.containsRawType(event.getBean().getTypes(), EmbeddingStore.class)) { hasEmbeddingStore = true; }
    }

    void onAfterBeanDiscovery(@Observes final AfterBeanDiscovery event) {
        final RagConfig config = new RagConfig();
        if (!config.isEnabled() || !TYPE.equals(config.getStoreType())) { return; }
        if (hasEmbeddingStore) {
            LOGGER.info("rag.store.type=pgvector, but the application has its own EmbeddingStore, so the pgvector store is not registered");
            return;
        }

        final PgVectorSettings settings = PgVectorSettings.from(key -> ConfigProvider.getConfig().getOptionalValue(key, String.class));
        LOGGER.info("Registering pgvector EmbeddingStore<TextSegment> on " + settings.host() + ":" + settings.port() + "/" + settings.database() + ", table " + settings.table() + ", dimension " + settings.dimension());
        event.<EmbeddingStore<TextSegment>>addBean().beanClass(PgVectorEmbeddingStore.class).types(new TypeLiteral<EmbeddingStore<TextSegment>>() {}.getType(), Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> create(settings));
    }

    private static EmbeddingStore<TextSegment> create(final PgVectorSettings settings) {
        return PgVectorEmbeddingStore.builder().host(settings.host()).port(settings.port()).database(settings.database()).user(settings.user()).password(settings.password()).table(settings.table()).dimension(settings.dimension()).createTable(settings.createTable()).build();
    }
}
