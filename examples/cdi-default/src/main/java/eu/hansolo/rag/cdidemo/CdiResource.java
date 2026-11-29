package eu.hansolo.rag.cdidemo;

import dev.langchain4j.service.Result;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;


/**
 * /api/cdi/status      answers without calling the LLM, 200 means the application started and the AI service bean could be injected
 * /api/cdi/ask?q=...   asks through the @RegisterAIService interface. "sources" is the number of segments the retrieval augmentor added,
 *                      0 means the "#default" augmentor was NOT wired
 */
@Path("cdi")
@ApplicationScoped
public class CdiResource {
    @Inject private CdiAssistant assistant;


    @GET
    @Path("status")
    @Produces(MediaType.TEXT_PLAIN)
    public String status() {
        return assistant == null ? "no assistant" : "ok";
    }

    @GET
    @Path("ask")
    @Produces(MediaType.APPLICATION_JSON)
    public CdiAnswer ask(@QueryParam("q") final String question) {
        final Result<String> result = assistant.chat(question);
        return new CdiAnswer(result.content(), result.sources() == null ? 0 : result.sources().size());
    }
}
