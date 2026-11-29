package eu.hansolo.rag.cdi;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.DefaultRetrievalAugmentor;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Any;
import jakarta.enterprise.inject.Default;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.spi.AfterBeanDiscovery;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.enterprise.inject.spi.Extension;
import jakarta.enterprise.inject.spi.ProcessBean;
import jakarta.enterprise.util.TypeLiteral;

import java.util.logging.Logger;


/**
 * Portable CDI extension. If the application does not provide its own ContentRetriever / RetrievalAugmentor beans,
 * it registers defaults that are built from the EmbeddingModel and EmbeddingStore&lt;TextSegment&gt; beans found at runtime.
 * User beans always win. Set rag.enabled=false to switch the extension off.
 */
public class RagExtension implements Extension {
    private static final Logger  LOGGER = Logger.getLogger(RagExtension.class.getName());

    private boolean hasContentRetriever;
    private boolean hasRetrievalAugmentor;


    <X> void onProcessBean(@Observes final ProcessBean<X> event) {
        if (BeanTypes.containsRawType(event.getBean().getTypes(), ContentRetriever.class)) { hasContentRetriever = true; }
        if (BeanTypes.containsRawType(event.getBean().getTypes(), RetrievalAugmentor.class)) { hasRetrievalAugmentor = true; }
    }

    void onAfterBeanDiscovery(@Observes final AfterBeanDiscovery event) {
        final RagConfig config = new RagConfig();
        if (!config.isEnabled()) {
            LOGGER.info("RAG extension disabled (rag.enabled=false)");
            return;
        }

        if (!hasContentRetriever) {
            LOGGER.info("Registering default ContentRetriever");
            event.<ContentRetriever>addBean().beanClass(EmbeddingStoreContentRetriever.class).types(ContentRetriever.class, Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> createContentRetriever(new RagConfig()));
        }

        if (!hasRetrievalAugmentor) {
            LOGGER.info("Registering default RetrievalAugmentor");
            event.<RetrievalAugmentor>addBean().beanClass(DefaultRetrievalAugmentor.class).types(RetrievalAugmentor.class, Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> createRetrievalAugmentor());
        }
    }

    private static ContentRetriever createContentRetriever(final RagConfig config) {
        final Instance<EmbeddingModel>             models = CDI.current().select(EmbeddingModel.class);
        final Instance<EmbeddingStore<TextSegment>> stores = CDI.current().select(new TypeLiteral<EmbeddingStore<TextSegment>>() {});
        if (models.isUnsatisfied()) { throw new IllegalStateException("No EmbeddingModel bean found. Add rag-cdi-easy to get a default one or produce your own EmbeddingModel bean."); }
        if (models.isAmbiguous()) { throw new IllegalStateException("More than one EmbeddingModel bean found. Mark one as @Default or produce your own ContentRetriever."); }
        if (stores.isUnsatisfied()) { throw new IllegalStateException("No EmbeddingStore<TextSegment> bean found. Add rag-cdi-easy to get an in-memory one or produce your own."); }
        if (stores.isAmbiguous()) { throw new IllegalStateException("More than one EmbeddingStore<TextSegment> bean found. Mark one as @Default or produce your own ContentRetriever."); }

        final var builder = EmbeddingStoreContentRetriever.builder().embeddingModel(models.get()).embeddingStore(stores.get()).maxResults(config.getMaxResults());
        config.getMinScore().ifPresent(builder::minScore);
        return builder.build();
    }

    private static RetrievalAugmentor createRetrievalAugmentor() {
        final Instance<ContentRetriever> retrievers = CDI.current().select(ContentRetriever.class);
        if (retrievers.isUnsatisfied()) { throw new IllegalStateException("No ContentRetriever bean found."); }
        if (retrievers.isAmbiguous()) { throw new IllegalStateException("More than one ContentRetriever bean found. Produce your own RetrievalAugmentor to decide how they are combined."); }
        return DefaultRetrievalAugmentor.builder().contentRetriever(retrievers.get()).build();
    }
}
