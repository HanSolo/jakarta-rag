package eu.hansolo.rag.cdi;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentParser;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;


class DocumentParserRegistryTest {
    // Held in a static field, otherwise the logger (and its level) could be garbage collected during the test
    private static final Logger REGISTRY_LOGGER = Logger.getLogger(DocumentParserRegistry.class.getName());

    private static DocumentParserProvider provider(final DocumentParser parser, final String... extensions) {
        return new DocumentParserProvider() {
            @Override public Set<String> getExtensions() { return Set.of(extensions); }
            @Override public DocumentParser getParser() { return parser; }
        };
    }

    private static DocumentParser parserReturning(final String text) { return inputStream -> Document.from(text); }


    @Test
    void findsParserIgnoringCaseAndDot() {
        final DocumentParser           parser   = parserReturning("a");
        final DocumentParserRegistry   registry = new DocumentParserRegistry(List.of(provider(parser, "pdf")));
        assertSame(parser, registry.find("pdf").orElseThrow());
        assertSame(parser, registry.find("PDF").orElseThrow());
        assertSame(parser, registry.find(".pdf").orElseThrow());
        assertTrue(registry.find("docx").isEmpty());
    }

    @Test
    void sortByPriorityPutsTheHighestPriorityLastAndKeepsTheOrderOfEqualOnes() {
        final DocumentParserProvider first  = provider(parserReturning("a"), "pdf");
        final DocumentParserProvider second = provider(parserReturning("b"), "pdf");
        final DocumentParserProvider high   = new DocumentParserProvider() {
            @Override public Set<String> getExtensions() { return Set.of("pdf"); }
            @Override public DocumentParser getParser() { return parserReturning("high"); }
            @Override public int getPriority() { return 100; }
        };
        final List<DocumentParserProvider> sorted = DocumentParserRegistry.sortByPriority(List.of(high, first, second));
        assertSame(first, sorted.get(0));
        assertSame(second, sorted.get(1));
        assertSame(high, sorted.get(2));
    }

    @Test
    void laterProviderReplacesEarlierOneForTheSameExtension() {
        final DocumentParser         builtIn  = parserReturning("built-in");
        final DocumentParser         custom   = parserReturning("custom");
        final DocumentParserRegistry registry = new DocumentParserRegistry(List.of(provider(builtIn, "md", "txt"), provider(custom, "md")));
        assertSame(custom, registry.find("md").orElseThrow());
        assertSame(builtIn, registry.find("txt").orElseThrow());
    }

    @Test
    void brokenProviderIsIgnoredAndTheOthersStillWork() {
        final DocumentParser   good           = parserReturning("good");
        final DocumentParserProvider throwing = new DocumentParserProvider() {
            @Override public Set<String> getExtensions() { return Set.of("bad"); }
            @Override public DocumentParser getParser() { throw new IllegalStateException("broken"); }
        };
        final DocumentParserProvider missingLib = new DocumentParserProvider() {
            @Override public Set<String> getExtensions() { return Set.of("worse"); }
            @Override public DocumentParser getParser() { throw new NoClassDefFoundError("org/example/Missing"); }
        };
        // The registry logs a warning with a stack trace for each broken provider, which is expected here and only clutters the build output
        final Level                  level    = REGISTRY_LOGGER.getLevel();
        REGISTRY_LOGGER.setLevel(Level.OFF);
        final DocumentParserRegistry registry;
        try {
            registry = new DocumentParserRegistry(List.of(throwing, provider(good, "ok"), missingLib));
        } finally {
            REGISTRY_LOGGER.setLevel(level);
        }
        assertSame(good, registry.find("ok").orElseThrow());
        assertTrue(registry.find("bad").isEmpty());
        assertTrue(registry.find("worse").isEmpty());
        assertEquals(Set.of("ok"), registry.getExtensions());
    }

    @Test
    void extensionOfUsesTheLastDotAndLowerCase() {
        assertEquals("pdf", DocumentParserRegistry.extensionOf(Path.of("docs", "Report.PDF")));
        assertEquals("gz", DocumentParserRegistry.extensionOf(Path.of("backup.tar.gz")));
        assertEquals("", DocumentParserRegistry.extensionOf(Path.of("README")));
    }

    @Test
    void serviceLoaderFindsTheBuiltInTextProviderOnlyOnce() {
        final ClassLoader classLoader = DocumentParserRegistryTest.class.getClassLoader();
        final List<DocumentParserProvider> providers = DocumentParserRegistry.loadProviders(classLoader, classLoader, null, Thread.currentThread().getContextClassLoader());
        assertEquals(1, providers.stream().filter(provider -> provider instanceof TextDocumentParserProvider).count());
    }

    @Test
    void builtInTextProviderParsesPlainTextAndMarkdown() {
        final DocumentParserRegistry registry = new DocumentParserRegistry(DocumentParserRegistry.loadProviders(DocumentParserRegistryTest.class.getClassLoader()));
        assertTrue(registry.getExtensions().containsAll(Set.of("txt", "md", "markdown")));
        final Document document = registry.find("md").orElseThrow().parse(new ByteArrayInputStream("# Title\nSome text".getBytes(StandardCharsets.UTF_8)));
        assertEquals("# Title\nSome text", document.text());
    }
}
