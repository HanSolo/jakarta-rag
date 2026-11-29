package eu.hansolo.rag.cdi;

import dev.langchain4j.data.document.DocumentParser;

import java.util.Set;


/**
 * Tells the ingestor which file extensions a parser can read. Providers are found through java.util.ServiceLoader
 * (META-INF/services/eu.hansolo.rag.cdi.DocumentParserProvider) and as CDI beans. If two providers handle the same
 * extension, the one found last wins and CDI beans come after ServiceLoader providers, so an application can always
 * replace a built-in parser by producing its own provider bean.
 */
public interface DocumentParserProvider {

    /**
     * @return the supported file extensions without the dot, for example "pdf"
     */
    Set<String> getExtensions();

    DocumentParser getParser();
}
