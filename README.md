# Jakarta RAG (eu.hansolo.rag)

A thin CDI layer that gives Jakarta EE applications an "Easy RAG" experience on top of LangChain4j.

**Status: verified by hand** on Payara Micro, Open Liberty, WildFly 41 and GlassFish 8.0.3 with LangChain4j 1.18.1 (search, PDF, Word; earlier 1.0.1), including the scripted smoke test with PDF and Word support. OCR (scanned documents) is not covered.

## Modules

| Module | Package | What it does |
|---|---|---|
| `rag-cdi-core` | `eu.hansolo.rag.cdi` | Portable CDI extension. Registers a default `ContentRetriever` and `RetrievalAugmentor` built from the `EmbeddingModel` and `EmbeddingStore<TextSegment>` beans. Your own beans always win. |
| `rag-cdi-easy` | `eu.hansolo.rag.easy` | Default in-memory store, in-process ONNX embedding model (all-MiniLM-L6-v2) and startup ingestion of a folder. |
| `rag-cdi-pdf` | `eu.hansolo.rag.pdf` | Opt-in PDF support (text layer, via Apache PDFBox). Verified on all four servers. |
| `rag-cdi-word` | `eu.hansolo.rag.word` | Opt-in Office support via Apache POI: Word (`docx`, `doc`, verified on all four servers), Excel (`xlsx`, `xls`) and PowerPoint (`pptx`, `ppt`) (verified on all four servers). The name says Word for historical reasons. |
| `rag-cdi-docling` | `eu.hansolo.rag.docling` | Opt-in OCR and table support through a docling-serve instance (PDF, Word, Excel, PowerPoint and images). Active only if `rag.docling.url` is set. Verified on all four servers. |
| `rag-cdi-pgvector` | `eu.hansolo.rag.pgvector` | Opt-in persistent store: PostgreSQL with pgvector, used with `rag.store.type=pgvector`. Restart test passed on Payara Micro, not yet on the other three. |
| `rag-cdi-jvector` | `eu.hansolo.rag.jvector` | Opt-in embedded JVector index, optionally on disk, used with `rag.store.type=jvector`. Only built with `-Pjvector`. **Untested.** |
| `examples/payara-micro` | `eu.hansolo.rag.demo` | WAR with `/api/rag/search` (retrieval only), `/api/rag/search-scored` (retrieval with scores and source file names) and `/api/rag/ask` (Ollama + RAG, the answer ends with the source files). Verified on Payara Micro. Also holds the smoke test. |
| `examples/liberty` | – | No code. Runs the same WAR on Open Liberty (`server.xml` with `webProfile-11.0` and `mpConfig-3.1`). Verified. |
| `examples/wildfly` | – | No code. Provisions a trimmed WildFly with Galleon and runs the same WAR. Verified. |
| `examples/glassfish` | – | No code. Unpacks Eclipse GlassFish 8 and runs the same WAR. Verified. |
| `examples/cdi-default` | `eu.hansolo.rag.cdidemo` | Only with `-Pcdi`. Checks that langchain4j-cdi's `@RegisterAIService(retrievalAugmentorName = "#default")` uses our default `RetrievalAugmentor`. Verified on Payara Micro. |

## Config (MicroProfile Config, env vars work too)

| Key | Default | Meaning |
|---|---|---|
| `rag.enabled` | `true` | Switch everything off |
| `rag.source.path` | – | Folder to ingest (env: `RAG_SOURCE_PATH`) |
| `rag.source.extensions` | all types an installed parser can read (`txt,md,markdown`, plus `pdf` with `rag-cdi-pdf`, `docx`/`doc`, `xlsx`/`xls`, `pptx`/`ppt` with `rag-cdi-word`) | File types to ingest |
| `rag.segment.size` / `rag.segment.overlap` | `300` / `30` | Splitter settings (characters) |
| `rag.max-results` | `3` | Segments per query |
| `rag.min-score` | – | Minimum similarity score |
| `rag.ingest.on-startup` / `rag.ingest.async` | `true` / `true` | Ingestion behaviour |
| `rag.ingest.skip-unchanged` | `true` | Do not ingest files again that are already in the store with the same content, replace the segments of changed files |
| `rag.embedding.id` | fingerprint | A name for your embedding model. By default the ingestor computes a fingerprint of the model (see below). Change the value to force all files to be embedded again |
| `rag.store.file` | none | File for a snapshot of the default in-memory store: loaded at startup, written after each ingestion that added documents |
| `rag.store.type` | `in-memory` | `pgvector` uses the `rag-cdi-pgvector` module, any other value other than `in-memory` registers no store (yours or a module's is used) |

Demo only: `demo.ollama.url` (default `http://localhost:11434`), `demo.ollama.model` (default `qwen3.8:27b`, must match the tag shown by `ollama list`).

## Run the demo on Payara Micro

```
mvn clean package
RAG_SOURCE_PATH=examples/payara-micro/docs java -jar payara-micro.jar --deploy examples/payara-micro/target/rag-demo.war
curl "http://localhost:8080/rag-demo/api/rag/search?q=opening+hours"
curl "http://localhost:8080/rag-demo/api/rag/ask?q=Can+I+feed+the+ducks+bread"
```

`/search` works without Ollama. `/ask` needs a running Ollama with the configured model.

`./start-payara.sh` does the same and finds the jar through `PAYARA_MICRO_JAR`, or `$PAYARA_HOME` if that is set.

## Run the demo on Open Liberty

```
./start-liberty.sh
curl "http://localhost:9080/rag-demo/api/rag/search?q=opening+hours"
curl -G "http://localhost:9080/rag-demo/api/rag/ask" --data-urlencode "q=Can I feed the ducks bread?"
```

The script builds the project (if `examples/payara-micro/target/rag-demo.war` does not exist yet), then runs `liberty:create liberty:install-feature` from `examples/liberty` and starts the server with `examples/liberty/target/liberty/wlp/bin/server run ragDemo`. The versions of `liberty-maven-plugin` (3.12.0) and the Open Liberty runtime (26.0.0.8) in `examples/liberty/pom.xml` were verified by hand (2026-11-29). If a feature is not found, check the feature names in `server.xml`.

## Run the demo on WildFly

```
./start-wildfly.sh
curl "http://localhost:8080/rag-demo/api/rag/search?q=opening+hours"
curl -G "http://localhost:8080/rag-demo/api/rag/ask" --data-urlencode "q=Can I feed the ducks bread?"
```

The script provisions a trimmed WildFly 41 (layers `jaxrs-server` and `microprofile-config`) into `examples/wildfly/target/server` with the wildfly-maven-plugin, copies the demo WAR into `standalone/deployments` and starts the server. It uses port 8080 like Payara Micro, so stop that one first or set `PORT`. WildFly 41.0.0.Final with wildfly-maven-plugin 6.0.0.Beta3 was verified by hand (2026-11-29).

## Run the demo on GlassFish

```
./start-glassfish.sh
curl "http://localhost:8080/rag-demo/api/rag/search?q=opening+hours"
curl -G "http://localhost:8080/rag-demo/api/rag/ask" --data-urlencode "q=Can I feed the ducks bread?"
```

The script unpacks Eclipse GlassFish 8.0.3 into `examples/glassfish/target/glassfish-server` with the maven-dependency-plugin, starts the `domain1` domain, deploys the demo WAR with `asadmin deploy` and follows the server log. Ctrl+C stops the domain. GlassFish 8 needs JDK 21 or higher and uses port 8080, so stop Payara Micro and WildFly first.

GlassFish 8.0.3 was verified by hand (2026-11-29). It provides MicroProfile Config itself, so the WAR needs no extra configuration library. If a different GlassFish version fails with a MicroProfile Config error (for example "Config provider not found"), the WAR would have to bundle an implementation such as SmallRye Config.

## Document formats

The ingestor reads every file type for which a parser is installed. Plain text and Markdown (`txt`, `md`, `markdown`) are built in. Anything else is added by dropping a module on the classpath, nothing needs to be configured:

```xml
<dependency>
    <groupId>eu.hansolo.rag</groupId>
    <artifactId>rag-cdi-pdf</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

`rag-cdi-pdf` reads the text layer of PDF files with Apache PDFBox. Pictures in a PDF are ignored, and so is text inside pictures (scanned pages), that would need OCR. Tables and multi-column layouts can come out in a confusing order.

`rag-cdi-word` reads Word files (`docx`, and the old `doc`), Excel files (`xlsx`, `xls`) and PowerPoint files (`pptx`, `ppt`) with Apache POI. Only text is extracted: pictures and charts are ignored. A spreadsheet loses its table layout (the cells of a row come out as running text), so sentences in cells are found better than bare numbers next to labels. A large workbook becomes a large document, so keep an eye on the ingestion time. Excel and PowerPoint are covered by unit tests (files are created with POI in the test) and by smoke tests with `rental-prices.xlsx` and `pond-festival.pptx`; the smoke tests pass on all four servers.

**Your own format:** implement `eu.hansolo.rag.cdi.DocumentParserProvider` (extensions and a LangChain4j `DocumentParser`) and register it either in `META-INF/services/eu.hansolo.rag.cdi.DocumentParserProvider` or as a CDI bean. A CDI bean replaces a built-in parser for the same extension. A file that cannot be parsed is skipped with a warning, the other files are still ingested. If `rag.source.extensions` names a type without a parser, a warning lists the installed ones.

**Try it with the demo:** the demo folder contains `boat-rental.pdf`. It is only picked up if the WAR is built with PDF support:

```
mvn clean package -Ppdf
./start-payara.sh        # or any of the other start scripts
curl -G "http://localhost:8080/rag-demo/api/rag/search" --data-urlencode "q=How much does a rowing boat cost?"
```

The first result should be the boat rental segment ("A rowing boat costs 12 EUR per hour"). For the smoke test use `RAG_TEST_PDF=true ./run-smoke-test.sh <server>` after building with `-Ppdf`. PDFBox adds libraries to the WAR. It was checked on all four servers and no library clashes showed up, but the profile stays off by default so that the default WAR stays small.

**Docling (OCR and tables), verified on all four servers:** `rag-cdi-docling` sends files to a [docling-serve](https://github.com/docling-project/docling-serve) instance, which reads scanned pages and images with OCR and keeps tables as tables. Docling runs as a separate service, so you have to start it:

```
docker run -p 5001:5001 quay.io/docling-project/docling-serve
mvn clean package -Ppdf,word,docling
RAG_DOCLING_URL=http://localhost:5001 ./start-payara.sh
```

`rag.docling.url` (environment variable `RAG_DOCLING_URL`) switches the module on. Without it the module registers no file types and the PDF and Word modules work as before. With it, Docling takes over `pdf, docx, pptx, xlsx, png, jpg, jpeg, tif, tiff` (change the list with `rag.docling.extensions`) and the old formats `doc`, `xls` and `ppt` stay with POI. The demo file `lost-and-found.png` is ingested only then. The first conversion can take a while, Docling loads its models on demand. On GlassFish the Docling client fails with "password is null" unless the JVM has `-Djavax.net.ssl.keyStorePassword` (GlassFish sets the keystore but no password): `start-glassfish.sh` sets it to `changeit`, use `GLASSFISH_KEYSTORE_PASSWORD` if your keystore has another one. If the Docling provider cannot start, it is logged and ignored, the other parsers keep working. The module depends on a beta artifact of LangChain4j: the version of `docling-serve-client` (property `docling-serve-client.version` in the parent pom) must match the `docling-serve-api` that the parser brings in, check with `mvn dependency:tree -pl rag-cdi-docling`. Test: `RAG_DOCLING_URL=http://localhost:5001 RAG_TEST_DOCLING=true RAG_TEST_PDF=true RAG_TEST_WORD=true ./run-smoke-test.sh payara`.

**Word, Excel and PowerPoint demo:** `night-tour.docx`, `rental-prices.xlsx` and `pond-festival.pptx` are only picked up if the WAR is built with `-Pword` (combine with PDF: `-Ppdf,word`):

```
mvn clean package -Pword
RAG_TEST_WORD=true ./run-smoke-test.sh payara
```

Manual check: `curl -G "http://localhost:8080/rag-demo/api/rag/search" --data-urlencode "q=How much does a night tour cost?"` should return the segment with "8 EUR per person". "How much does a pedal boat cost?" finds the Excel sheet ("15 EUR per hour") and "When is the pond festival?" the PowerPoint slide ("14 June"). POI is a large library and brings its own XML libraries. It was checked on all four servers (also together with `-Ppdf`, Word, Excel and PowerPoint) and no library clashes showed up. If the segment is missing, run `./score-check.sh` and check the scores against `rag.min-score`.

## Persistent embedding store

The default store is in memory, so by default everything is ingested again at every start. Two ways to avoid that, both verified with `run-store-test.sh` on Payara Micro (not yet on the other three servers):

**1. Snapshot file (no database).** Set `rag.store.file=/var/lib/myapp/rag-store.json` (environment variable `RAG_STORE_FILE`). The in-memory store is loaded from that file at startup and written to it after each ingestion that added documents (to a temporary file first, then moved, so a crash cannot leave a half written file). Together with the skip-unchanged check below, a restart parses and embeds only files that are new or changed. The snapshot holds the vectors of one embedding model: delete it when you change the model. It is a plain JSON file and grows with the documents, so this is for small and medium folders. A snapshot that cannot be read is logged and ignored, the store starts empty and everything is ingested again.

**2. PostgreSQL with pgvector (`rag-cdi-pgvector`).** For real use. Add the module (`mvn clean package -Ppgvector` in the demo), start a database and configure it:

```
docker run -d --name rag-pg -e POSTGRES_PASSWORD=rag -e POSTGRES_DB=rag -p 5432:5432 pgvector/pgvector:pg17
docker exec rag-pg psql -U postgres -d rag -c "CREATE EXTENSION IF NOT EXISTS vector"
```

```
rag.store.type=pgvector
rag.pgvector.host=localhost
rag.pgvector.port=5432
rag.pgvector.database=rag
rag.pgvector.user=postgres
rag.pgvector.password=rag
rag.pgvector.table=rag_segments
rag.pgvector.dimension=384
rag.pgvector.create-table=true
```

Only the host is required, the values above are the defaults except for the password. The dimension must match the embedding model: 384 for the default all-MiniLM-L6-v2, set it if you use another model. The table is created if `create-table` is true. As environment variables: `RAG_STORE_TYPE=pgvector`, `RAG_PGVECTOR_HOST=localhost` and so on. The module registers its store only if your application has no `EmbeddingStore` of its own, and `rag-cdi-easy` registers no in-memory store while `rag.store.type` is something else than `in-memory`. The restart test checked that the second start finds the documents without ingesting again. It did not change a document between the starts, so replacing a **changed** file (which needs `removeAll(Filter)` in the store) is not verified for pgvector: if the store does not support it, the ingestor logs a warning and the changed file is added next to its old segments. The module depends on a beta artifact (`langchain4j-pgvector`).

**3. A store you already have (JVector, Qdrant, Elasticsearch, ...).** If your application already has an `EmbeddingStore<TextSegment>` as a CDI bean, you do not need a module: the retriever, the ingestor and the augmentor use it, and `rag-cdi-easy` registers no store of its own. If you only have the store object, produce it:

```java
@ApplicationScoped
public class StoreProducer {
    @Produces @ApplicationScoped
    public EmbeddingStore<TextSegment> embeddingStore() {
        // JVector from langchain4j-community-jvector, method names from the docs, check them against your version
        return JVectorEmbeddingStore.builder().dimension(384).persistencePath("/var/lib/myapp/rag-index").build();
    }
}
```

Three things to check with a store that already holds data:
- **The embedding model must be the one that created the vectors.** The default is all-MiniLM-L6-v2. If your index was built with another model, produce that `EmbeddingModel` as a bean too, otherwise the search compares vectors of different models and returns nonsense without an error. If the application has its own store but no model bean, the log says so with a WARNING at startup. Nothing can check this for vectors that were not created by this project, the store does not record the model.
- **Do you want startup ingestion at all?** If the index is filled by something else, set `rag.ingest.on-startup=false` and only the retrieval part is used.
- **Metadata filters.** The skip-unchanged check and the replacement of changed files need a store that supports metadata filters and `removeAll(Filter)`. If yours does not, the ingestor logs a warning and ingests everything at every start, which duplicates segments in a persistent store: set `rag.ingest.skip-unchanged=false` and ingest only when you want to.

**JVector module (verified on Payara Micro with `./run-store-test.sh jvector`).** If you do not have a store bean and want JVector without writing the producer: `mvn clean package -Pjvector`, then `rag.store.type=jvector`, `rag.jvector.path=/var/lib/myapp/rag-index` (without it the index stays in memory) and `rag.jvector.dimension=384`. It uses a community artifact (`langchain4j-community-jvector`) that is not in the LangChain4j BOM, its version is the property `langchain4j-community-jvector.version` in the parent pom and may not match `langchain4j.version`. Test: `./run-store-test.sh jvector`. If JVector complains about the Vector API in the server log, the JVM may need `--add-modules jdk.incubator.vector`.

**Restarts and duplicates:** every segment gets the metadata `rag_source` (path of the file below `rag.source.path`) `rag_hash` (SHA-256 of the file) and `rag_model` (a fingerprint of the embedding model). At startup, a file whose path, hash and model are already in the store is skipped, and a changed file replaces its old segments, so restarting with a persistent store neither duplicates nor re-embeds anything. This needs a store that supports metadata filters and `removeAll(Filter)`. Verified with the in-memory store (container tests in `rag-cdi-weld-test`), not yet with a database store such as pgvector. If yours does not support them, the ingestor logs a warning and ingests everything again. Set `rag.ingest.skip-unchanged=false` to turn the check off. Segments of files that were **deleted** from the folder stay in the store, that case is not handled. Documents in a store from before the hash and model metadata existed have neither and are ingested once more, their old segments are then replaced. **Changing the embedding model** is handled for the segments this project created: the fingerprint is the dimension plus the signs of the first components of the vector for a fixed text, so another model (also one of the same class with another model name) gives another fingerprint, and all files are embedded again and their old segments replaced. Verified: the fingerprint of the default MiniLM model stays the same across restarts (`run-store-test.sh snapshot` and `pgvector` on Payara Micro) and a switch between two models re-embeds the files (container test `ModelChangeTest`); not tried with a real second model. The startup log shows the model and its id (`Using EmbeddingModel ..., 384 dimensions, model id d384-...`). Set `rag.embedding.id` to use your own name instead of the fingerprint: it is also the way to force re-embedding. The fingerprint is not verified against a remote model whose output changes slightly between calls, if that makes files embed again at every start, set `rag.embedding.id`.

## Unit tests

```
mvn test                 # unit tests of rag-cdi-core: parser registry, configuration
mvn -Pweld test          # additionally the container tests of the extension (Weld), see below
```

The unit tests need no server and no Ollama. The Weld tests (`rag-cdi-weld-test`) check that the default retriever and augmentor are registered and that your own beans win. They use the combination Weld 5.1.7, weld-junit5 4.0.6, CDI API 4.0.1 and SmallRye Config 3.8.1 that langchain4j-cdi uses for its own extension tests. Both pass (`mvn clean verify` and `mvn -Pweld test`). The Weld tests stay in a profile so that a normal build needs no Weld libraries.

## Smoke tests

`RagSmokeTest` (in `examples/payara-micro/src/test`) calls a running demo and is skipped unless `-Drag.base-url` is set, so a normal `mvn package` is not affected. `run-smoke-test.sh` starts a server in the background, waits until it answers, runs the test and stops the server:

```
./run-smoke-test.sh payara     # needs PAYARA_MICRO_JAR or PAYARA_HOME
./run-smoke-test.sh liberty
./run-smoke-test.sh wildfly
./run-smoke-test.sh glassfish
RAG_TEST_ASK=true ./run-smoke-test.sh liberty    # also tests /ask, needs Ollama
```

For the PDF and Word tests, build the WAR with `mvn clean package -Ppdf,word` first and add the flags: `RAG_TEST_PDF=true RAG_TEST_WORD=true ./run-smoke-test.sh payara`. With all three flags (`RAG_TEST_ASK` too) no test is skipped. The script only builds a WAR if none exists.

The server output is written to `target/smoke-<server>.log`. Stop other servers first, because Payara Micro, WildFly and GlassFish all use port 8080.

## Tuning `rag.min-score`

Without `rag.min-score` the retriever always returns `rag.max-results` segments, even irrelevant ones. The library has no default, because a good value depends on the embedding model and the documents. The demo sets `rag.min-score=0.6` in its `microprofile-config.properties`, measured with `score-check.sh` (irrelevant questions peaked at 0.564, the best segment of each relevant question was at least 0.645). The margin is thin and based on a handful of questions. To measure your own values:

```
./score-check.sh                           # Payara Micro and WildFly
./score-check.sh http://localhost:9080/rag-demo   # Open Liberty
```

The script prints the scores of relevant and irrelevant questions. Pick a threshold between the two groups and start the demo with it, for example `RAG_MIN_SCORE=0.5 ./start-payara.sh`.

With all demo documents (including the PDF and Word samples) the threshold still removes every unrelated question, but it cannot remove unrelated segments within a topic: for "opening hours" the night tour segment (0.616) still passes. The LLM has to ignore such segments, or lower `rag.max-results`. The scores are the same with LangChain4j 1.18.1 as with 1.0.1.

## Using it with langchain4j-cdi (`"#default"` test)

`examples/cdi-default` checks that `@RegisterAIService(retrievalAugmentorName = "#default")` of [langchain4j-cdi](https://github.com/langchain4j/langchain4j-cdi) picks up the default `RetrievalAugmentor` of this project, without any retriever configuration. It is only built with `-Pcdi`, because it needs langchain4j-cdi. Verified on Payara Micro with langchain4j-cdi 1.3.4 and LangChain4j 1.18.1 (needs Ollama):

```
./run-cdi-test.sh
```

The script builds the module, starts it on Payara Micro (needs `PAYARA_HOME` or `PAYARA_MICRO_JAR`), asks a question through the `@RegisterAIService` interface and checks that retrieved segments were added to the prompt (`sources > 0`). The langchain4j-cdi version is a property (`langchain4j.cdi.version`, default 1.3.4, verified); override it with `LANGCHAIN4J_CDI_VERSION=1.6.0-SNAPSHOT ./run-cdi-test.sh` after building the main branch of langchain4j-cdi. If you get `NoSuchMethodError`, the LangChain4j version of this project (`-Dlangchain4j.version=...`) has to match the one langchain4j-cdi was built with.

## Known gaps / things to verify

- `langchain4j.version` in the parent POM is 1.18.1. The smoke test (search, PDF, Word) passes with it on all four servers, `/ask` was verified on Payara Micro and `score-check.sh` gives the same scores as with 1.0.1. Override with `-Dlangchain4j.version=...` to try another version.
- Plain text and Markdown are built in. PDF and Word are opt-in modules (verified on all four servers), Excel and PowerPoint come with the Word module (verified on all four servers). Scanned documents with OCR need the Docling module and a running docling-serve (verified on all four servers).
- Ingestion reads from the file system only, not from the classpath.
- langchain4j-cdi supports RAG explicitly: a retriever is configured under `dev.langchain4j.cdi.plugin.<beanName>` and attached with `contentRetrieverName`. The default beans of this project are unnamed, and `@RegisterAIService(retrievalAugmentorName = "#default")` picks them up (see above, verified with langchain4j-cdi 1.3.4 on Payara Micro only, not on the other three servers and not on the main branch of langchain4j-cdi). A blank name is ignored by langchain4j-cdi, so the defaults are not used without `"#default"`. The demo itself builds its AI service with `AiServices`.
- Quarkus is not supported: its CDI container (ArC) does not run portable extensions. Quarkus LangChain4j has its own Easy RAG. A build-compatible extension would be a separate piece of work. Helidon is not tested.
- All four servers pass the scripted smoke test, including PDF and Word, and `/ask` with Ollama was verified by hand on all four (and by script on Payara Micro with LangChain4j 1.18.1). No dependency clashes (Jackson, HTTP client, ONNX runtime, PDFBox, POI) showed up.
- On Liberty the managed executor (`java:comp/DefaultManagedExecutorService`) may not be available with `webProfile-11.0`. Ingestion then falls back to a plain daemon thread, which is fine for the demo.
