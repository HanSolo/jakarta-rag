package eu.hansolo.rag.pgvector;

import java.util.Optional;
import java.util.function.Function;


/**
 * The rag.pgvector.* settings. Only the host is required, everything else has a default that matches the Docker command in the README.
 */
record PgVectorSettings(String host, int port, String database, String user, String password, String table, int dimension, boolean createTable) {
    static final String KEY_HOST         = "rag.pgvector.host";
    static final String KEY_PORT         = "rag.pgvector.port";
    static final String KEY_DATABASE     = "rag.pgvector.database";
    static final String KEY_USER         = "rag.pgvector.user";
    static final String KEY_PASSWORD     = "rag.pgvector.password";
    static final String KEY_TABLE        = "rag.pgvector.table";
    static final String KEY_DIMENSION    = "rag.pgvector.dimension";
    static final String KEY_CREATE_TABLE = "rag.pgvector.create-table";

    /** all-MiniLM-L6-v2, the default embedding model of rag-cdi-easy */
    static final int DEFAULT_DIMENSION = 384;


    static PgVectorSettings from(final Function<String, Optional<String>> lookup) {
        return new PgVectorSettings(value(lookup, KEY_HOST, "localhost"), Integer.parseInt(value(lookup, KEY_PORT, "5432")), value(lookup, KEY_DATABASE, "rag"), value(lookup, KEY_USER, "postgres"), value(lookup, KEY_PASSWORD, ""), value(lookup, KEY_TABLE, "rag_segments"), Integer.parseInt(value(lookup, KEY_DIMENSION, String.valueOf(DEFAULT_DIMENSION))), Boolean.parseBoolean(value(lookup, KEY_CREATE_TABLE, "true")));
    }

    private static String value(final Function<String, Optional<String>> lookup, final String key, final String defaultValue) { return lookup.apply(key).map(String::trim).filter(item -> !item.isEmpty()).orElse(defaultValue); }
}
