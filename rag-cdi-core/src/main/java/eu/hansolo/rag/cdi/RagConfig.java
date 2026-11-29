package eu.hansolo.rag.cdi;

import org.eclipse.microprofile.config.Config;
import org.eclipse.microprofile.config.ConfigProvider;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;


/**
 * Reads the "rag.*" MicroProfile Config keys. Environment variables work too (e.g. RAG_SOURCE_PATH).
 */
public final class RagConfig {
    public static final String  KEY_ENABLED               = "rag.enabled";
    public static final String  KEY_MAX_RESULTS           = "rag.max-results";
    public static final String  KEY_MIN_SCORE             = "rag.min-score";
    public static final String  KEY_SOURCE_PATH           = "rag.source.path";
    public static final String  KEY_SOURCE_EXTENSIONS     = "rag.source.extensions";
    public static final String  KEY_SEGMENT_SIZE          = "rag.segment.size";
    public static final String  KEY_SEGMENT_OVERLAP       = "rag.segment.overlap";
    public static final String  KEY_INGEST_ON_STARTUP     = "rag.ingest.on-startup";
    public static final String  KEY_INGEST_ASYNC          = "rag.ingest.async";
    public static final String  KEY_INGEST_SKIP_UNCHANGED = "rag.ingest.skip-unchanged";

    public static final boolean DEFAULT_ENABLED               = true;
    public static final int     DEFAULT_MAX_RESULTS           = 3;
    public static final int     DEFAULT_SEGMENT_SIZE          = 300;
    public static final int     DEFAULT_SEGMENT_OVERLAP       = 30;
    public static final boolean DEFAULT_INGEST_ON_STARTUP     = true;
    public static final boolean DEFAULT_INGEST_ASYNC          = true;
    public static final boolean DEFAULT_INGEST_SKIP_UNCHANGED = true;

    private final Config config;


    public RagConfig() { this(ConfigProvider.getConfig()); }


    public RagConfig(final Config config) { this.config = config; }


    public boolean isEnabled() { return config.getOptionalValue(KEY_ENABLED, Boolean.class).orElse(DEFAULT_ENABLED); }

    public int getMaxResults() { return config.getOptionalValue(KEY_MAX_RESULTS, Integer.class).orElse(DEFAULT_MAX_RESULTS); }

    public Optional<Double> getMinScore() { return config.getOptionalValue(KEY_MIN_SCORE, Double.class); }

    public Optional<Path> getSourcePath() { return config.getOptionalValue(KEY_SOURCE_PATH, String.class).map(String::trim).filter(value -> !value.isEmpty()).map(Path::of); }

    /**
     * @return the configured extensions, or empty if rag.source.extensions is not set (then every extension that an installed parser can read is ingested)
     */
    public Optional<List<String>> getSourceExtensions() { return config.getOptionalValue(KEY_SOURCE_EXTENSIONS, String.class).map(value -> Arrays.stream(value.split(",")).map(String::trim).map(String::toLowerCase).filter(item -> !item.isEmpty()).toList()).filter(list -> !list.isEmpty()); }

    public int getSegmentSize() { return config.getOptionalValue(KEY_SEGMENT_SIZE, Integer.class).orElse(DEFAULT_SEGMENT_SIZE); }

    public int getSegmentOverlap() { return config.getOptionalValue(KEY_SEGMENT_OVERLAP, Integer.class).orElse(DEFAULT_SEGMENT_OVERLAP); }

    public boolean isIngestOnStartup() { return config.getOptionalValue(KEY_INGEST_ON_STARTUP, Boolean.class).orElse(DEFAULT_INGEST_ON_STARTUP); }

    public boolean isIngestAsync() { return config.getOptionalValue(KEY_INGEST_ASYNC, Boolean.class).orElse(DEFAULT_INGEST_ASYNC); }

    /**
     * @return true if files that are already in the store with the same content are not ingested again, and the segments of a changed file are replaced
     */
    public boolean isIngestSkipUnchanged() { return config.getOptionalValue(KEY_INGEST_SKIP_UNCHANGED, Boolean.class).orElse(DEFAULT_INGEST_SKIP_UNCHANGED); }
}
