package eu.hansolo.rag.demo;

/**
 * A retrieved text segment together with its similarity score (null if the retriever did not report one).
 */
public record ScoredSegment(Double score, String text) {
}
