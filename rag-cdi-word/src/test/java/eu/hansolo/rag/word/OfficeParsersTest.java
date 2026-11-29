package eu.hansolo.rag.word;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import eu.hansolo.rag.cdi.DocumentParserProvider;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;


/**
 * Creates small Office files with Apache POI and reads them back through the providers, so no sample files are needed.
 */
class OfficeParsersTest {

    @Test
    void wordProviderReadsDocx() throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XWPFDocument document = new XWPFDocument()) {
            document.createParagraph().createRun().setText("The night tour costs 8 EUR.");
            document.write(out);
        }
        assertTrue(parse(new WordDocumentParserProvider(), out).text().contains("night tour costs 8 EUR"));
    }

    @Test
    void officeProviderReadsXlsx() throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            final XSSFSheet sheet = workbook.createSheet("Rentals");
            sheet.createRow(0).createCell(0).setCellValue("A pedal boat costs 15 EUR per hour.");
            workbook.write(out);
        }
        assertTrue(parse(new OfficeDocumentParserProvider(), out).text().contains("pedal boat costs 15 EUR"));
    }

    @Test
    void officeProviderReadsPptx() throws IOException {
        final ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (XMLSlideShow slideShow = new XMLSlideShow()) {
            final XSLFSlide   slide = slideShow.createSlide();
            final XSLFTextBox box   = slide.createTextBox();
            box.setText("The pond festival takes place on 14 June.");
            slideShow.write(out);
        }
        assertTrue(parse(new OfficeDocumentParserProvider(), out).text().contains("pond festival takes place on 14 June"));
    }

    @Test
    void providersCoverTheExpectedExtensions() {
        assertEquals(Set.of("docx", "doc"), new WordDocumentParserProvider().getExtensions());
        assertEquals(Set.of("xlsx", "xls", "pptx", "ppt"), new OfficeDocumentParserProvider().getExtensions());
    }

    private static Document parse(final DocumentParserProvider provider, final ByteArrayOutputStream bytes) {
        final DocumentParser parser = provider.getParser();
        return parser.parse(new ByteArrayInputStream(bytes.toByteArray()));
    }
}
