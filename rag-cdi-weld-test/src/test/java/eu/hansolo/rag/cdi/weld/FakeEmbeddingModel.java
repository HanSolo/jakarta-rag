package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;


/**
 * Gives every text the same tiny vector, enough to run a retrieval against an empty store.
 */
@ApplicationScoped
public class FakeEmbeddingModel implements EmbeddingModel {

    @Override public Response<List<Embedding>> embedAll(final List<TextSegment> textSegments) {
        return Response.from(textSegments.stream().map(segment -> Embedding.from(new float[] { 1f, 0f })).toList());
    }
}
