package eu.hansolo.rag.cdi;

import dev.langchain4j.data.document.DocumentParser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;


/**
 * Maps file extensions to parsers. Later providers replace earlier ones for the same extension.
 */
public final class DocumentParserRegistry {
    private static final Logger LOGGER = Logger.getLogger(DocumentParserRegistry.class.getName());

    private final Map<String, DocumentParser> parsers = new LinkedHashMap<>();


    public DocumentParserRegistry(final Iterable<DocumentParserProvider> providers) {
        for (DocumentParserProvider provider : providers) {
            try {
                final DocumentParser parser = provider.getParser();
                for (String extension : provider.getExtensions()) { parsers.put(normalize(extension), parser); }
            } catch (RuntimeException | LinkageError e) {
                // A parser whose libraries are missing or broken must not stop the other formats from working
                LOGGER.log(Level.WARNING, "Ignoring document parser provider " + provider.getClass().getName(), e);
            }
        }
    }


    public Optional<DocumentParser> find(final String extension) { return Optional.ofNullable(parsers.get(normalize(extension))); }

    public Set<String> getExtensions() { return Collections.unmodifiableSet(parsers.keySet()); }

    /**
     * @return the lower case extension of the file without the dot, or an empty string if it has none
     */
    public static String extensionOf(final Path file) {
        final String name = file.getFileName().toString();
        final int    dot  = name.lastIndexOf('.');
        return dot < 0 ? "" : normalize(name.substring(dot + 1));
    }

    /**
     * Finds the providers registered through ServiceLoader. Several class loaders can be given (for example the context
     * class loader and the one of the library), each provider class is returned once.
     */
    public static List<DocumentParserProvider> loadProviders(final ClassLoader... classLoaders) {
        final Map<String, DocumentParserProvider> providers = new LinkedHashMap<>();
        for (ClassLoader classLoader : classLoaders) {
            if (classLoader == null) { continue; }
            try {
                for (DocumentParserProvider provider : ServiceLoader.load(DocumentParserProvider.class, classLoader)) { providers.putIfAbsent(provider.getClass().getName(), provider); }
            } catch (ServiceConfigurationError e) {
                LOGGER.log(Level.WARNING, "Could not load all document parser providers", e);
            }
        }
        return sortByPriority(new ArrayList<>(providers.values()));
    }

    /**
     * Sorts the providers by priority, lowest first. Providers with the same priority keep their order.
     */
    public static List<DocumentParserProvider> sortByPriority(final List<DocumentParserProvider> providers) {
        final List<DocumentParserProvider> sorted = new ArrayList<>(providers);
        sorted.sort(Comparator.comparingInt(DocumentParserProvider::getPriority));
        return sorted;
    }

    private static String normalize(final String extension) {
        final String value = extension.trim().toLowerCase(Locale.ROOT);
        return value.startsWith(".") ? value.substring(1) : value;
    }
}
