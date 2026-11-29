package eu.hansolo.rag.word;

import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.parser.apache.poi.ApachePoiDocumentParser;
import eu.hansolo.rag.cdi.DocumentParserProvider;

import java.util.Set;


/**
 * Reads Excel (xlsx, xls) and PowerPoint (pptx, ppt) files with Apache POI. Only the text is extracted: spreadsheets lose their
 * table layout (the cells of a row come out as running text), pictures and charts are ignored.
 */
public class OfficeDocumentParserProvider implements DocumentParserProvider {
    private final DocumentParser parser = new ApachePoiDocumentParser();


    @Override public Set<String> getExtensions() { return Set.of("xlsx", "xls", "pptx", "ppt"); }

    @Override public DocumentParser getParser() { return parser; }
}
