package eu.hansolo.rag.word;

import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.parser.apache.poi.ApachePoiDocumentParser;
import eu.hansolo.rag.cdi.DocumentParserProvider;

import java.util.Set;


/**
 * Reads Word files (docx and the old doc format) with Apache POI. Only the text is extracted, pictures are ignored.
 */
public class WordDocumentParserProvider implements DocumentParserProvider {
    private final DocumentParser parser = new ApachePoiDocumentParser();


    @Override public Set<String> getExtensions() { return Set.of("docx", "doc"); }

    @Override public DocumentParser getParser() { return parser; }
}
