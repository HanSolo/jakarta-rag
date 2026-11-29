package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import eu.hansolo.rag.cdi.RagExtension;
import io.smallrye.config.inject.ConfigExtension;
import jakarta.enterprise.inject.Instance;
import jakarta.inject.Inject;
import org.jboss.weld.junit5.WeldInitiator;
import org.jboss.weld.junit5.WeldJunit5Extension;
import org.jboss.weld.junit5.WeldSetup;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * The application has its own ContentRetriever: no second one may be registered (that would make injection ambiguous), but the
 * RetrievalAugmentor is still provided, built from the application's retriever.
 */
@ExtendWith(WeldJunit5Extension.class)
class UserBeansWinTest {
    @Inject Instance<ContentRetriever> contentRetrievers;
    @Inject RetrievalAugmentor         retrievalAugmentor;

    @WeldSetup
    public WeldInitiator weld = WeldInitiator.from(RagExtension.class, ConfigExtension.class, FakeEmbeddingModel.class, StoreProducer.class, UserContentRetriever.class).build();


    @Test
    void onlyTheUsersRetrieverExists() {
        assertTrue(contentRetrievers.isResolvable());
        assertFalse(contentRetrievers.isAmbiguous());
        assertEquals("from the user's retriever", contentRetrievers.get().retrieve(Query.from("anything")).get(0).textSegment().text());
    }

    @Test
    void augmentorIsStillProvided() {
        assertNotNull(retrievalAugmentor);
    }
}
