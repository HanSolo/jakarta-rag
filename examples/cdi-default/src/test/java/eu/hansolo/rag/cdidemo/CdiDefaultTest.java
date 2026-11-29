package eu.hansolo.rag.cdidemo;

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
 * Needs a running server with the cdi-default WAR, Ollama and -Drag.base-url=http://localhost:8080/rag-cdi-demo.
 * Use run-cdi-test.sh, it does all of that.
 */
class CdiDefaultTest {
    private static final String BASE_URL = System.getProperty("rag.base-url", "").trim();

    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();


    @Test
    void registeredAiServiceUsesTheDefaultRetrievalAugmentor() throws Exception {
        assumeTrue(!BASE_URL.isEmpty(), "rag.base-url is not set");
        final String question = URLEncoder.encode("When is the pond office open on Saturdays?", StandardCharsets.UTF_8);
        // Ingestion is asynchronous, so the first answers can come back without sources: poll until sources > 0
        final Instant deadline = Instant.now().plus(Duration.ofMinutes(3));
        String body = "";
        while (Instant.now().isBefore(deadline)) {
            try {
                final HttpRequest request = HttpRequest.newBuilder(URI.create(BASE_URL + "/api/cdi/ask?q=" + question)).timeout(Duration.ofMinutes(5)).GET().build();
                final HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
                body = response.statusCode() + " " + response.body();
                if (response.statusCode() == 200 && !response.body().contains("\"sources\":0")) { break; }
            } catch (IOException e) {
                body = "IOException: " + e.getMessage();
            }
            Thread.sleep(3000);
        }
        assertTrue(body.startsWith("200") && !body.contains("\"sources\":0"), "Expected sources > 0 (the #default augmentor was wired), got: " + body);
        assertTrue(body.contains("09:00"), "Expected the Saturday opening time in the answer, got: " + body);
    }
}
