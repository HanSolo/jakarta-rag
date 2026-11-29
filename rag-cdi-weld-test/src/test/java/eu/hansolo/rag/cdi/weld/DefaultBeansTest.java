package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import eu.hansolo.rag.cdi.RagExtension;
import io.smallrye.config.inject.ConfigExtension;
import jakarta.inject.Inject;
import org.jboss.weld.junit5.WeldInitiator;
import org.jboss.weld.junit5.WeldJunit5Extension;
import org.jboss.weld.junit5.WeldSetup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * An application with an EmbeddingModel and an EmbeddingStore, but without its own retriever: the extension must provide the defaults.
 */
@ExtendWith(WeldJunit5Extension.class)
class DefaultBeansTest {
    @Inject ContentRetriever   contentRetriever;
    @Inject RetrievalAugmentor retrievalAugmentor;

    @WeldSetup
    public WeldInitiator weld = WeldInitiator.from(RagExtension.class, ConfigExtension.class, FakeEmbeddingModel.class, StoreProducer.class).build();


    @Test
    void defaultRetrieverAndAugmentorAreRegistered() {
        assertNotNull(contentRetriever);
        assertNotNull(retrievalAugmentor);
    }

    @Test
    void defaultRetrieverWorksAgainstTheEmptyStore() {
        assertTrue(contentRetriever.retrieve(Query.from("anything")).isEmpty());
    }
}
