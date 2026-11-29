package eu.hansolo.rag.docling;

import ai.docling.serve.api.DoclingServeApi;
import dev.langchain4j.data.document.DocumentParser;
import dev.langchain4j.data.document.parser.docling.DoclingDocumentParser;
import eu.hansolo.rag.cdi.DocumentParserProvider;
import org.eclipse.microprofile.config.ConfigProvider;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;


/**
 * Reads documents through a docling-serve instance, which adds OCR for scanned pages and images and keeps tables as tables.
 * It is only active if <code>rag.docling.url</code> is set (for example http://localhost:5001). Without the URL it registers
 * no file types, so the PDF and Word modules keep working as before. With the URL it has a higher priority than they have
 * and takes over the file types in <code>rag.docling.extensions</code>.
 */
public class DoclingDocumentParserProvider implements DocumentParserProvider {
    public  static final String      KEY_URL                = "rag.docling.url";
    public  static final String      KEY_EXTENSIONS         = "rag.docling.extensions";
    public  static final Set<String> DEFAULT_EXTENSIONS     = Set.of("pdf", "docx", "pptx", "xlsx", "png", "jpg", "jpeg", "tif", "tiff");
    public  static final int         PRIORITY               = 100;
    private static final DocumentParser NOT_CONFIGURED      = inputStream -> { throw new UnsupportedOperationException("rag.docling.url is not set"); };

    private final Function<String, Optional<String>> lookup;
    private       DocumentParser                     parser;


    public DoclingDocumentParserProvider() { this(key -> ConfigProvider.getConfig().getOptionalValue(key, String.class)); }

    DoclingDocumentParserProvider(final Function<String, Optional<String>> lookup) { this.lookup = lookup; }


    @Override public Set<String> getExtensions() {
        if (getUrl().isEmpty()) { return Set.of(); }
        final Optional<String> configured = lookup.apply(KEY_EXTENSIONS).map(String::trim).filter(value -> !value.isEmpty());
        if (configured.isEmpty()) { return DEFAULT_EXTENSIONS; }
        final Set<String> extensions = new LinkedHashSet<>();
        Arrays.stream(configured.get().split(",")).map(String::trim).map(String::toLowerCase).filter(item -> !item.isEmpty()).forEach(extensions::add);
        return extensions;
    }

    @Override public synchronized DocumentParser getParser() {
        final Optional<String> url = getUrl();
        if (url.isEmpty()) { return NOT_CONFIGURED; }
        if (parser == null) {
            final DoclingServeApi api = DoclingServeApi.builder().baseUrl(url.get()).build();
            // The builder exists only in newer LangChain4j versions, the constructor works in 1.18.1 (it is deprecated in newer ones)
            parser = new DoclingDocumentParser(api);
        }
        return parser;
    }

    @Override public int getPriority() { return PRIORITY; }

    private Optional<String> getUrl() { return lookup.apply(KEY_URL).map(String::trim).filter(value -> !value.isEmpty()); }
}
