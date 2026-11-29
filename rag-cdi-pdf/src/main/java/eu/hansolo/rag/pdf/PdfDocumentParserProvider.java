package eu.hansolo.rag.pdf;

import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import eu.hansolo.rag.cdi.DocumentParserProvider;

import java.util.Set;


/**
 * Reads the text layer of PDF files with Apache PDFBox. Text inside images (scanned pages) is not recognized, that would need OCR.
 */
public class PdfDocumentParserProvider implements DocumentParserProvider {
    private final DocumentParser parser = new ApachePdfBoxDocumentParser();


    @Override public Set<String> getExtensions() { return Set.of("pdf"); }

    @Override public DocumentParser getParser() { return parser; }
}
