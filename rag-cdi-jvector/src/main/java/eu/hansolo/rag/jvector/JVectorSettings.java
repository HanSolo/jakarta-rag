package eu.hansolo.rag.jvector;

import java.util.Optional;
import java.util.function.Function;


/**
 * The rag.jvector.* settings. Without a path the index lives in memory only.
 */
record JVectorSettings(Optional<String> path, int dimension) {
    static final String KEY_PATH      = "rag.jvector.path";
    static final String KEY_DIMENSION = "rag.jvector.dimension";

    /** all-MiniLM-L6-v2, the default embedding model of rag-cdi-easy */
    static final int DEFAULT_DIMENSION = 384;


    static JVectorSettings from(final Function<String, Optional<String>> lookup) {
        return new JVectorSettings(lookup.apply(KEY_PATH).map(String::trim).filter(value -> !value.isEmpty()), lookup.apply(KEY_DIMENSION).map(String::trim).filter(value -> !value.isEmpty()).map(Integer::parseInt).orElse(DEFAULT_DIMENSION));
    }
}
