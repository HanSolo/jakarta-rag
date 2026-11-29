# Draft issue for https://github.com/langchain4j/langchain4j-cdi

Uses the repository's feature request template (title prefix `[FEATURE] `). Statements about langchain4j-cdi below were checked against the source of the `main` branch zip (CLAUDE.md, `CdiLookupHelper`, `CommonAIServiceCreator`, `RegisterAIService`, the `*-car-booking` examples). The `"#default"` wiring was tested against langchain4j-cdi 1.3.4 on Payara Micro (see question 2).

---

**Title:** [FEATURE] Zero-config RAG defaults and startup ingestion ("Easy RAG") for CDI

**Is your feature request related to a problem? Please describe.**

RAG already works with langchain4j-cdi, but every application has to rebuild the same plumbing. All nine `*-car-booking` examples contain their own `DocRagIngestor` that produces an `EmbeddingModel` and an `InMemoryEmbeddingStore`, loads a folder with `TextDocumentParser` and ingests it with `DocumentSplitters.recursive(300, 30)`. The retriever is then declared as `dev.langchain4j.cdi.plugin.docRagRetriever.*` properties (`maxResults=3`, `minScore=0.6`, `lookup:@default` for store and model). Only plain text is supported, so a folder with PDF or Word files cannot be ingested without writing a parser mapping by hand. Quarkus LangChain4j has an "Easy RAG" extension for exactly this, and Spring AI has a comparable experience, so it is the main gap Jakarta EE developers notice.

**Describe the solution you'd like**

An optional module, with no change to the existing modules, that offers the same experience on any CDI 4.x server. I have a working prototype (about ten small classes, only LangChain4j types, no own RAG abstraction):

1. **Core extension (portable CDI extension).** If the application provides no `ContentRetriever` or `RetrievalAugmentor` bean, it registers defaults (`EmbeddingStoreContentRetriever` wrapped in `DefaultRetrievalAugmentor`), built from the `EmbeddingModel` and `EmbeddingStore<TextSegment>` beans found at runtime. User beans always win. Settings via MicroProfile Config: `rag.enabled`, `rag.max-results` (3), `rag.min-score`.
2. **Easy RAG module.** Registers an in-memory store and the in-process all-MiniLM-L6-v2 model if the application has none, and ingests `rag.source.path` at startup (async). Keys: `rag.source.extensions`, `rag.segment.size` (300), `rag.segment.overlap` (30). Every segment gets a source path and a file hash as metadata, so a restart with a persistent store skips unchanged files and replaces the segments of changed ones (`rag.ingest.skip-unchanged`, default true).
3. **Per-extension parser SPI.** A `DocumentParserProvider` (file extensions → LangChain4j `DocumentParser`), found through ServiceLoader or a CDI bean. Plain text and Markdown are built in. PDF (PDFBox) and Word (Apache POI) are separate opt-in modules, each just a dependency.

**Describe alternatives you've considered**

- Documenting the existing pattern (producers + `docRagRetriever` properties) and shipping `DocRagIngestor` as a library class instead of copying it into each example. Smaller, but it keeps the manual wiring.
- A separate project outside langchain4j-cdi. I would rather not fragment the ecosystem.
- Using Apache Tika for all formats: one dependency, but a large tree that can cause classloading problems on application servers, which is why the prototype keeps formats opt-in.

**Additional context**

Prototype: https://github.com/HanSolo/jakarta-rag (Apache-2.0). The same unchanged WAR (JAX-RS resource, retrieval, Ollama-backed AI service) passes a scripted smoke test on Payara Micro, Open Liberty 26.0.0.x (`webProfile-11.0` + `mpConfig-3.1`), WildFly 41 and GlassFish 8.0.3 with LangChain4j 1.18.1 (first verified with 1.0.1): search over Markdown, text, PDF and Word, and an LLM answer that is grounded in the documents, with a question outside them declined. `rag.min-score=0.6` filters unrelated questions, the same value as in your examples. Within one topic, unrelated segments can still pass the threshold. Tests: unit tests of the parser registry and the configuration, and Weld container tests (weld-junit5) that check that the defaults are registered, that user beans win and that unchanged files are not ingested twice. GitHub Actions runs `mvn verify` with the PDF and Word modules and the Weld tests, all green. Not tested: Helidon, and database stores such as pgvector (the skip-unchanged check was verified with the in-memory store only). Quarkus is out of scope for the portable extension, because ArC does not support portable extensions (a build-compatible variant would be a separate piece of work, and Quarkus LangChain4j has its own Easy RAG).

Open questions:

1. **Scope.** Does this belong in langchain4j-cdi as new modules? CONTRIBUTING asks to discuss large features first, so I am asking before opening a PR.
2. **Wiring.** `CdiLookupHelper` resolves `"#default"` with `lookup.select(type)`. I tested it: with langchain4j-cdi 1.3.4 on Payara Micro (LangChain4j 1.18.1), `@RegisterAIService(chatModelName = "chat-model", retrievalAugmentorName = "#default")` on an interface with no retriever configuration picks up the unnamed default `RetrievalAugmentor` bean of the prototype. The AI service returns `Result<String>` and `sources()` is not empty, so the retrieved segments reached the prompt (`examples/cdi-default` in the prototype, `./run-cdi-test.sh`). Not tested on the other three servers or on the main branch. I do not propose changing the blank default (blank means "ignore"), because that would be a breaking change. Is explicit `"#default"` the intended way?
3. **Config prefix.** `rag.*` (short, matches the Quarkus style) or the existing `dev.langchain4j.cdi.plugin.*` convention?
4. **Mechanism.** Portable extension, or producers plus the existing SPI? The prototype uses a portable extension because it needs to register beans only when the application has none.
5. **Dependencies.** CONTRIBUTING asks to avoid new dependencies. The core needs none beyond LangChain4j, and PDF/Word are opt-in modules. Is that acceptable, or should they live in a separate repository?

**Known limitations**

- Smoke test is script-based (no Arquillian/Testcontainers yet). Your integration test setup would be the right place for real tests.
- PDF covers the text layer only (no OCR), Word covers `docx` and `doc`.
- Ingestion reads the file system only, not the classpath.
- Segments of files that were deleted from the source folder are not removed from a persistent store.
- Only the in-memory embedding store is provided by default.
- `rag.min-score` has no default in the library, because it depends on the embedding model and the documents.

I am happy to turn this into a draft PR in whatever shape you prefer.
