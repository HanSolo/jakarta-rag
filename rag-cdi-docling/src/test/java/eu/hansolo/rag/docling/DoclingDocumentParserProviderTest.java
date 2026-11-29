package eu.hansolo.rag.docling;

import eu.hansolo.rag.cdi.DocumentParserProvider;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;


class DoclingDocumentParserProviderTest {

    private static DoclingDocumentParserProvider provider(final Map<String, String> values) { return new DoclingDocumentParserProvider(key -> Optional.ofNullable(values.get(key))); }


    @Test
    void registersNothingWithoutUrl() {
        final DoclingDocumentParserProvider provider = provider(Map.of());
        assertTrue(provider.getExtensions().isEmpty());
        assertNotNull(provider.getParser());
        assertThrows(UnsupportedOperationException.class, () -> provider.getParser().parse(null));
    }

    @Test
    void blankUrlCountsAsNotSet() { assertTrue(provider(Map.of(DoclingDocumentParserProvider.KEY_URL, "  ")).getExtensions().isEmpty()); }

    @Test
    void usesDefaultExtensionsWithUrl() {
        final Set<String> extensions = provider(Map.of(DoclingDocumentParserProvider.KEY_URL, "http://localhost:5001")).getExtensions();
        assertTrue(extensions.contains("pdf"));
        assertTrue(extensions.contains("png"));
    }

    @Test
    void usesConfiguredExtensions() {
        final Set<String> extensions = provider(Map.of(DoclingDocumentParserProvider.KEY_URL, "http://localhost:5001", DoclingDocumentParserProvider.KEY_EXTENSIONS, " PDF, png ,, ")).getExtensions();
        assertEquals(Set.of("pdf", "png"), extensions);
    }

    @Test
    void hasHigherPriorityThanTheDefault() {
        final DocumentParserProvider plain = new DocumentParserProvider() {
            @Override public Set<String> getExtensions() { return Set.of(); }
            @Override public dev.langchain4j.data.document.DocumentParser getParser() { return null; }
        };
        assertTrue(provider(Map.of()).getPriority() > plain.getPriority());
    }

    /** Builds the real parser. It does not call the server, but fails if the docling-serve-client version does not match the parser. */
    @Test
    void buildsTheParserWithUrl() {
        final DoclingDocumentParserProvider provider = provider(Map.of(DoclingDocumentParserProvider.KEY_URL, "http://localhost:5001"));
        assertNotNull(provider.getParser());
        assertSame(provider.getParser(), provider.getParser());
    }
}
