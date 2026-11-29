package eu.hansolo.rag.demo;

/**
 * A retrieved text segment together with its similarity score (null if the retriever did not report one) and the name of the file it came from (null if unknown).
 */
public record ScoredSegment(Double score, String source, String text) {
}
