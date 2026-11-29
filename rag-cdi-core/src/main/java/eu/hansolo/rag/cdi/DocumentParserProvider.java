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

    /**
     * Providers found through ServiceLoader are sorted by this value (lowest first), so that the one with the highest value wins
     * for an extension, no matter in which order the jars are on the class path. CDI beans always come after all of them.
     */
    default int getPriority() { return 0; }
}
