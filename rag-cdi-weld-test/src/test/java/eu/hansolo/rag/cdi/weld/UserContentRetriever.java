package eu.hansolo.rag.cdi.weld;

import dev.langchain4j.rag.content.Content;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.query.Query;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;


/**
 * A ContentRetriever of the application, the extension must not register its own next to it.
 */
@ApplicationScoped
public class UserContentRetriever implements ContentRetriever {

    @Override public List<Content> retrieve(final Query query) { return List.of(Content.from("from the user's retriever")); }
}
