# Draft issue for https://github.com/langchain4j/langchain4j-cdi

**Title:** Proposal: zero-config RAG defaults and startup ingestion ("Easy RAG") for portable CDI

*Review this draft before posting. Statements about langchain4j-cdi are based on its documentation page and a community article, not on its source code, so please check them against the repository first.*

---

## Summary

Quarkus LangChain4j offers an "Easy RAG" experience: with an `EmbeddingModel` and an `EmbeddingStore` in place, a `RetrievalAugmentor` is wired automatically, and a few config keys ingest a folder of documents at startup. I would like to offer the same experience on any CDI 4.x server through langchain4j-cdi, and I have a working prototype.

## What exists today (as far as I can tell)

- RAG is possible with langchain4j-cdi: a `ContentRetriever` is configured under `dev.langchain4j.cdi.plugin.<beanName>` and attached to an AI service with the `contentRetrieverName` attribute of `@RegisterAIService`.
- The application has to produce the `EmbeddingModel`, the `EmbeddingStore` and the ingestion code itself.

## What the prototype adds

Two small modules (about five classes, no own RAG abstraction, only LangChain4j types):

1. **Core extension (portable CDI extension).** If the application does not provide its own beans, it registers a default `ContentRetriever` and `RetrievalAugmentor`, built from the `EmbeddingModel` and `EmbeddingStore<TextSegment>` beans found at runtime. User beans always win. Settings come from MicroProfile Config (`rag.max-results`, `rag.min-score`, `rag.enabled`).
2. **Easy RAG module.** Registers an in-memory `EmbeddingStore` and an in-process ONNX `EmbeddingModel` (all-MiniLM-L6-v2) if the application has none, and ingests the folder in `rag.source.path` at startup (async). Plain text and Markdown are built in, other formats are added through a small `DocumentParserProvider` interface (ServiceLoader or CDI bean) that maps file extensions to LangChain4j `DocumentParser`s, with an opt-in PDF module (PDFBox) as the first example. Keys: `rag.source.path`, `rag.source.extensions`, `rag.segment.size`, `rag.segment.overlap`.

## Evidence

The same unchanged WAR (JAX-RS resource, retrieval and an Ollama-backed AI service) was verified by hand on:

- Payara Micro
- Open Liberty 26.0.0.x (`webProfile-11.0` + `mpConfig-3.1`)
- WildFly 41 (Galleon layers `jaxrs-server` + `microprofile-config`)
- Eclipse GlassFish 8.0.3 (no extra configuration needed)

with LangChain4j 1.18.1 (first verified with 1.0.1). A scripted smoke test passes on all four: questions whose answers exist only in the sample documents (Markdown, text, PDF via PDFBox, Word via Apache POI) were answered correctly, and a question whose answer is not in the documents was declined. A relevance threshold (`rag.min-score=0.6`) filters unrelated questions, but within a topic unrelated segments can still pass, so the LLM has to ignore them.

Prototype: <link to repository or zip, to be added>

## Open questions for the maintainers

1. Does this belong in langchain4j-cdi (new modules), or is a separate project better?
2. How should the default beans fit the existing naming scheme? The defaults are currently unnamed `@Default` beans. Should they also be registered under a well-known name (for example `default`) so that `@RegisterAIService(contentRetrieverName = ...)` can use them, or should `@RegisterAIService` pick up a `RetrievalAugmentor` bean automatically?
3. Should the config prefix be `rag.*` or follow the existing `dev.langchain4j.cdi.plugin.*` convention?
4. Is a portable extension the right mechanism, or do you prefer producers and the existing SPI?
5. Which document formats should ship by default? The prototype keeps the dependency tree small (plain text and Markdown built in, everything else as opt-in modules) on purpose, because large dependency trees such as Apache Tika's can cause classloading problems on application servers. Would you rather have the formats as part of langchain4j-cdi, or reuse the existing LangChain4j parser modules through a mapping like this?

## Known limitations

- Tested with LangChain4j 1.18.1 and 1.0.1 on four servers through a smoke test script that starts each server by hand-written scripts, not through automated container tests (Arquillian or Testcontainers).
- PDF covers the text layer only (no OCR); Word covers docx and doc. Other formats need their own parser module.
- Ingestion reads from the file system only, not from the classpath.
- Only the in-memory embedding store is provided by default. Other stores are left to the application.
- `rag.min-score` has no default yet, because it depends on the embedding model and the documents.

I am happy to turn this into a pull request in whatever shape you prefer.
