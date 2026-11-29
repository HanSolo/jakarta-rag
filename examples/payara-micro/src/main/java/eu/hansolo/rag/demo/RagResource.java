package eu.hansolo.rag.demo;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.ollama.OllamaChatModel;
import dev.langchain4j.rag.RetrievalAugmentor;
import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.ContentMetadata;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.Result;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.List;
import java.util.stream.Collectors;


/**
 * /api/rag/search?q=...         returns the segments the retriever finds (no LLM needed)
 * /api/rag/search-scored?q=...  same, with the similarity score and the source file of each segment (to tune rag.min-score)
 * /api/rag/ask?q=...            asks the Ollama model, with the retrieved segments added to the prompt, and lists the source files at the end
 */
@Path("rag")
@ApplicationScoped
public class RagResource {
    @Inject private ContentRetriever   contentRetriever;
    @Inject private RetrievalAugmentor retrievalAugmentor;

    @Inject @ConfigProperty(name = "demo.ollama.url", defaultValue = "http://localhost:11434") private String ollamaUrl;
    @Inject @ConfigProperty(name = "demo.ollama.model", defaultValue = "qwen3.8:27b") private String ollamaModel;

    // Document metadata that the file loader sets, the segments inherit it when the document is split
    private static final String FILE_NAME = "file_name";

    private volatile Assistant assistant;


    @GET
    @Path("search")
    @Produces(MediaType.APPLICATION_JSON)
    public List<String> search(@QueryParam("q") final String question) {
        return contentRetriever.retrieve(Query.from(question)).stream().map(content -> content.textSegment().text()).toList();
    }

    @GET
    @Path("search-scored")
    @Produces(MediaType.APPLICATION_JSON)
    public List<ScoredSegment> searchScored(@QueryParam("q") final String question) {
        return contentRetriever.retrieve(Query.from(question)).stream().map(content -> new ScoredSegment(content.metadata().get(ContentMetadata.SCORE) instanceof Double score ? score : null, sourceOf(content), content.textSegment().text())).toList();
    }

    @GET
    @Path("ask")
    @Produces(MediaType.TEXT_PLAIN)
    public String ask(@QueryParam("q") final String question) {
        final Result<String> result  = getAssistant().chat(question);
        final String         sources = result.sources() == null ? "" : result.sources().stream().map(RagResource::sourceOf).filter(name -> name != null).distinct().collect(Collectors.joining(", "));
        return sources.isEmpty() ? result.content() : result.content() + "\n\nSources: " + sources;
    }

    private static String sourceOf(final Content content) { return content.textSegment().metadata().getString(FILE_NAME); }

    private Assistant getAssistant() {
        if (assistant == null) {
            synchronized (this) {
                if (assistant == null) {
                    final ChatModel model = OllamaChatModel.builder().baseUrl(ollamaUrl).modelName(ollamaModel).build();
                    assistant = AiServices.builder(Assistant.class).chatModel(model).retrievalAugmentor(retrievalAugmentor).build();
                }
            }
        }
        return assistant;
    }
}
