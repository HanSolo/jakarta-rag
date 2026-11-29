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

import java.util.logging.Logger;


/**
 * Registers an in-memory EmbeddingStore and an in-process ONNX EmbeddingModel (all-MiniLM-L6-v2) unless the
 * application already provides its own beans of these types.
 */
public class EasyRagExtension implements Extension {
    private static final Logger LOGGER = Logger.getLogger(EasyRagExtension.class.getName());

    private boolean hasEmbeddingStore;
    private boolean hasEmbeddingModel;


    <X> void onProcessBean(@Observes final ProcessBean<X> event) {
        if (BeanTypes.containsRawType(event.getBean().getTypes(), EmbeddingStore.class)) { hasEmbeddingStore = true; }
        if (BeanTypes.containsRawType(event.getBean().getTypes(), EmbeddingModel.class)) { hasEmbeddingModel = true; }
    }

    void onAfterBeanDiscovery(@Observes final AfterBeanDiscovery event) {
        if (!new RagConfig().isEnabled()) { return; }

        if (!hasEmbeddingStore) {
            LOGGER.info("Registering default in-memory EmbeddingStore<TextSegment>");
            event.<EmbeddingStore<TextSegment>>addBean().beanClass(InMemoryEmbeddingStore.class).types(new TypeLiteral<EmbeddingStore<TextSegment>>() {}.getType(), Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> new InMemoryEmbeddingStore<TextSegment>());
        }

        if (!hasEmbeddingModel) {
            LOGGER.info("Registering default in-process EmbeddingModel (all-MiniLM-L6-v2)");
            event.<EmbeddingModel>addBean().beanClass(AllMiniLmL6V2EmbeddingModel.class).types(EmbeddingModel.class, Object.class).scope(ApplicationScoped.class).qualifiers(Default.Literal.INSTANCE, Any.Literal.INSTANCE).createWith(creationalContext -> new AllMiniLmL6V2EmbeddingModel());
        }
    }
}
