package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.output.Response;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;


/**
 * A model whose vector can be changed in the test, to simulate a switch to another embedding model.
 */
@ApplicationScoped
public class SwitchableEmbeddingModel implements EmbeddingModel {
    public static volatile float[] vector = { 0.5f, 0.5f, -0.5f, -0.5f };


    @Override public Response<List<Embedding>> embedAll(final List<TextSegment> textSegments) {
        final float[] current = vector;
        return Response.from(textSegments.stream().map(segment -> Embedding.from(current.clone())).toList());
    }
}
