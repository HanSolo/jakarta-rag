package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.inject.Produces;


@ApplicationScoped
public class StoreProducer {

    @Produces @ApplicationScoped
    public EmbeddingStore<TextSegment> embeddingStore() { return new InMemoryEmbeddingStore<>(); }
}
