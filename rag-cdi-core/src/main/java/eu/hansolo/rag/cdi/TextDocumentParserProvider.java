package eu.hansolo.rag.cdi;

import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.parser.TextDocumentParser;

import java.util.Set;


/**
 * Built-in provider for plain text and Markdown files.
 */
public class TextDocumentParserProvider implements DocumentParserProvider {
    private final DocumentParser parser = new TextDocumentParser();


    @Override public Set<String> getExtensions() { return Set.of("txt", "md", "markdown"); }

    @Override public DocumentParser getParser() { return parser; }
}
