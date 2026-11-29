package eu.hansolo.rag.demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;


/**
 * Smoke test against an already running demo. It is skipped unless -Drag.base-url=... is set, for example
 * -Drag.base-url=http://localhost:8080/rag-demo. Use run-smoke-test.sh to start a server, run this test and stop the server.
 * The /ask test additionally needs Ollama and -Drag.test.ask=true. The PDF test needs a WAR built with "mvn package -Ppdf"
 * and -Drag.test.pdf=true. The image (OCR) test needs a WAR built with "mvn package -Pdocling", a running docling-serve, RAG_DOCLING_URL set for the server and -Drag.test.docling=true. The Word, Excel and PowerPoint tests need a WAR built with "mvn package -Pword" and -Drag.test.word=true.
 */
class RagSmokeTest {
    private static final String BASE_URL = System.getProperty("rag.base-url", "").trim();

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();


    @Test
    void searchFindsOpeningHours() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        final String body = waitForBody("/api/rag/search?q=" + encode("opening hours"), "08:00 to 17:00", Duration.ofSeconds(120));
        assertTrue(body.contains("08:00 to 17:00"), "Expected the opening hours segment, got: " + body);
    }

    @Test
    void searchFindsFeedingRules() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        final String body = waitForBody("/api/rag/search?q=" + encode("Can I feed the ducks bread?"), "Bread is not allowed", Duration.ofSeconds(120));
        assertTrue(body.contains("Bread is not allowed"), "Expected the feeding rules segment, got: " + body);
    }

    @Test
    void searchFindsPdfContent() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        assumeTrue("true".equals(System.getProperty("rag.test.pdf")), "rag.test.pdf is not true (the WAR must be built with -Ppdf)");
        final String body = waitForBody("/api/rag/search?q=" + encode("How much does a rowing boat cost?"), "rowing boat", Duration.ofSeconds(120));
        assertTrue(body.contains("rowing boat"), "Expected the segment from boat-rental.pdf, got: " + body);
    }

    @Test
    void searchFindsWordContent() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        assumeTrue("true".equals(System.getProperty("rag.test.word")), "rag.test.word is not true (the WAR must be built with -Pword)");
        final String body = waitForBody("/api/rag/search?q=" + encode("How much does a night tour cost?"), "night tour", Duration.ofSeconds(120));
        assertTrue(body.contains("night tour"), "Expected the segment from night-tour.docx, got: " + body);
    }

    @Test
    void searchFindsExcelContent() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        assumeTrue("true".equals(System.getProperty("rag.test.word")), "rag.test.word is not true (the WAR must be built with -Pword)");
        final String body = waitForBody("/api/rag/search?q=" + encode("How much does a pedal boat cost?"), "pedal boat", Duration.ofSeconds(120));
        assertTrue(body.contains("pedal boat"), "Expected the segment from rental-prices.xlsx, got: " + body);
    }

    @Test
    void searchFindsPowerPointContent() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        assumeTrue("true".equals(System.getProperty("rag.test.word")), "rag.test.word is not true (the WAR must be built with -Pword)");
        final String body = waitForBody("/api/rag/search?q=" + encode("When is the pond festival?"), "14 June", Duration.ofSeconds(120));
        assertTrue(body.contains("14 June"), "Expected the segment from pond-festival.pptx, got: " + body);
    }

    @Test
    void searchFindsTextInAnImage() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        assumeTrue("true".equals(System.getProperty("rag.test.docling")), "rag.test.docling is not true (the WAR must be built with -Pdocling and the server started with RAG_DOCLING_URL)");
        final String body = waitForBody("/api/rag/search?q=" + encode("When is the lost and found office open?"), "10:00", Duration.ofSeconds(300));
        assertTrue(body.contains("10:00"), "Expected the OCR text from lost-and-found.png, got: " + body);
    }

    @Test
    void scoredSearchReturnsScores() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        final String body = waitForBody("/api/rag/search-scored?q=" + encode("opening hours"), "\"score\"", Duration.ofSeconds(120));
        assertTrue(body.contains("\"score\":") && body.contains("08:00 to 17:00"), "Expected scored segments, got: " + body);
        assertTrue(body.contains("\"source\":\"pond-handbook.md\""), "Expected the source file name of the segment, got: " + body);
    }

    @Test
    void askAnswersFromTheDocuments() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        assumeTrue("true".equals(System.getProperty("rag.test.ask")), "rag.test.ask is not true (needs Ollama)");
        waitForBody("/api/rag/search?q=" + encode("opening hours"), "08:00 to 17:00", Duration.ofSeconds(120));
        final String answer = get("/api/rag/ask?q=" + encode("When is the pond office open on Saturdays?")).body();
        assertTrue(answer.contains("09:00"), "Expected the Saturday opening time in the answer, got: " + answer);
        assertTrue(answer.contains("Sources: ") && answer.contains("pond-handbook.md"), "Expected the source file at the end of the answer, got: " + answer);
    }

    // Ingestion runs asynchronously at startup, so the documents may not be searchable yet: poll until the text shows up
    private String waitForBody(final String path, final String expected, final Duration timeout) throws Exception {
        final Instant deadline = Instant.now().plus(timeout);
        String body = "";
        while (Instant.now().isBefore(deadline)) {
            try {
                final HttpResponse<String> response = get(path);
                body = response.body();
                if (response.statusCode() == 200 && body.contains(expected)) { return body; }
            } catch (IOException e) {
                body = "IOException: " + e.getMessage();
            }
            Thread.sleep(2000);
        }
        return body;
    }

    private HttpResponse<String> get(final String path) throws IOException, InterruptedException {
        final HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + path)).timeout(Duration.ofMinutes(5)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String encode(final String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
